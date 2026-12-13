
package com.aya.contractqa.service;

import com.aya.contractqa.dto.AnswerResponse;
import com.aya.contractqa.dto.CitationResponse;
import com.aya.contractqa.dto.RagEvaluationResponse;
import com.aya.contractqa.entity.Contract;
import com.aya.contractqa.entity.ContractChunk;
import com.aya.contractqa.entity.ProcessingStatus;
import com.aya.contractqa.repository.ChunkVectorRepository;
import com.aya.contractqa.repository.ContractChunkRepository;
import com.aya.contractqa.repository.ContractRepository;
import com.aya.contractqa.repository.SimilarChunk;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class RagService {

    private final ContractRepository contractRepository;
    private final ContractChunkRepository chunkRepository;
    private final ChunkVectorRepository vectorRepository;
    private final GeminiService geminiService;

    private final int topK;
    private final double maxCosineDistance;

    private static final String INSUFFICIENT_CONTEXT =
            "The uploaded contract does not contain sufficient "
                    + "information to answer this question.";

    public RagService(
            ContractRepository contractRepository,
            ContractChunkRepository chunkRepository,
            ChunkVectorRepository vectorRepository,
            GeminiService geminiService,
            @Value("${rag.top-k:5}") int topK,
            @Value("${rag.max-cosine-distance:0.55}")
            double maxCosineDistance) {

        this.contractRepository = contractRepository;
        this.chunkRepository = chunkRepository;
        this.vectorRepository = vectorRepository;
        this.geminiService = geminiService;
        this.topK = topK;
        this.maxCosineDistance = maxCosineDistance;
    }

    // ==========================================
    // 1. NORMAL QUESTION ENDPOINT
    // ==========================================

    @Transactional(readOnly = true)
    public AnswerResponse ask(Long contractId, String question) {

        return executeQuestion(contractId, question).response();
    }

    // ==========================================
    // 2. EVALUATION QUESTION ENDPOINT
    // ==========================================

    @Transactional(readOnly = true)
    public RagEvaluationResponse askForEvaluation(
            Long contractId,
            String question) {

        RagExecutionResult result =
                executeQuestion(contractId, question);

        return new RagEvaluationResponse(
                contractId,
                question,
                result.response().answer(),
                result.retrievedContexts(),
                result.response().citations(),
                result.abstained()
        );
    }

    // ==========================================
    // 3. SHARED RAG PIPELINE
    // ==========================================

    private RagExecutionResult executeQuestion(
            Long contractId,
            String question) {

        Contract contract = contractRepository.findById(contractId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Contract not found: " + contractId
                        )
                );

        if (contract.getStatus() != ProcessingStatus.COMPLETED) {
            throw new IllegalStateException(
                    "This contract has not finished processing."
            );
        }

        // 1. Generate question embedding

        List<Double> questionEmbedding =
                geminiService.embed(question);

        // 2. Retrieve nearest chunks WITH their distances

        List<SimilarChunk> matches =
                vectorRepository.findSimilar(
                        contractId,
                        questionEmbedding,
                        topK
                );

        // 3. Reject empty or insufficiently similar results

        List<SimilarChunk> acceptedMatches = matches.stream()
                .filter(match ->
                        match.distance() <= maxCosineDistance
                )
                .toList();

        if (acceptedMatches.isEmpty()) {

            return abstentionResult(
                    contractId,
                    question,
                    List.of()
            );
        }

        // 4. Retrieve accepted chunk entities

        List<UUID> matchingIds = acceptedMatches.stream()
                .map(SimilarChunk::chunkId)
                .toList();

        List<ContractChunk> foundChunks =
                chunkRepository.findAllById(matchingIds);

        Map<UUID, ContractChunk> chunksById = new HashMap<>();

        for (ContractChunk chunk : foundChunks) {
            chunksById.put(chunk.getId(), chunk);
        }

        // Preserve retrieval order

        List<ContractChunk> relevantChunks = matchingIds.stream()
                .map(chunksById::get)
                .filter(Objects::nonNull)
                .toList();

        if (relevantChunks.isEmpty()) {

            return abstentionResult(
                    contractId,
                    question,
                    List.of()
            );
        }

        // 5. Construct context and citation mapping

        StringBuilder context = new StringBuilder();

        Map<String, CitationResponse> citationMap =
                new LinkedHashMap<>();

        // New: keep each retrieved passage separately for RAGAS

        List<String> retrievedContexts = new ArrayList<>();

        for (int i = 0; i < relevantChunks.size(); i++) {

            ContractChunk chunk = relevantChunks.get(i);

            String source = "S" + (i + 1);

            String chunkContext =
                    "[" + source + "] Page "
                            + chunk.getPageNumber()
                            + "\n"
                            + chunk.getContent();

            // Add the passage to the complete context
            // used by Gemini

            context.append(chunkContext)
                    .append("\n\n");

            // New: save the same passage for evaluation

            retrievedContexts.add(chunkContext);

            citationMap.put(
                    source,
                    new CitationResponse(
                            source,
                            chunk.getId(),
                            chunk.getPageNumber(),
                            chunk.getContent()
                    )
            );
        }

        String documentContext = context.toString();

        // 6. Verify that the context actually answers the question

        boolean answerable = geminiService.canAnswer(
                question,
                documentContext
        );

        if (!answerable) {

            return abstentionResult(
                    contractId,
                    question,
                    retrievedContexts
            );
        }

        // 7. Generate grounded answer

        String answer = geminiService.generateAnswer(
                question,
                documentContext
        );

        // 8. Only return citations referenced in the answer

        List<CitationResponse> citations =
                extractCitations(answer, citationMap);

        if (citations.isEmpty()) {

            return abstentionResult(
                    contractId,
                    question,
                    retrievedContexts
            );
        }

        // 9. Successful answer

        AnswerResponse response = new AnswerResponse(
                contractId,
                question,
                answer,
                citations
        );

        return new RagExecutionResult(
                response,
                List.copyOf(retrievedContexts),
                false
        );
    }

    // ==========================================
    // 4. CONSISTENT ABSTENTION RESPONSE
    // ==========================================

    private RagExecutionResult abstentionResult(
            Long contractId,
            String question,
            List<String> retrievedContexts) {

        AnswerResponse response = new AnswerResponse(
                contractId,
                question,
                INSUFFICIENT_CONTEXT,
                List.of()
        );

        return new RagExecutionResult(
                response,
                List.copyOf(retrievedContexts),
                true
        );
    }

    // ==========================================
    // 5. EXTRACT VALID CITATIONS
    // ==========================================

    private List<CitationResponse> extractCitations(
            String answer,
            Map<String, CitationResponse> citationMap) {

        Set<String> referencedSources = new LinkedHashSet<>();

        Pattern pattern = Pattern.compile(
                "\\[(S\\d+)\\]"
        );

        Matcher matcher = pattern.matcher(answer);

        while (matcher.find()) {

            String source = matcher.group(1);

            if (citationMap.containsKey(source)) {
                referencedSources.add(source);
            }
        }

        return referencedSources.stream()
                .map(citationMap::get)
                .toList();
    }

    // ==========================================
    // 6. INTERNAL RESULT FOR THE SHARED PIPELINE
    // ==========================================

    private record RagExecutionResult(
            AnswerResponse response,
            List<String> retrievedContexts,
            boolean abstained
    ) {
    }
}
