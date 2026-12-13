
package com.aya.contractqa.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;


import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class GeminiService {

    private final RestClient restClient;
    private final ChatClient chatClient;

    private final String embeddingModel;
    private final int embeddingDimensions;
    private final ChatModel chatModel;

    public GeminiService(
            RestClient geminiRestClient,
            ChatClient.Builder chatClientBuilder,
            @Value("${gemini.embedding-model}") String embeddingModel,
            @Value("${gemini.embedding-dimensions}") int embeddingDimensions, ChatModel chatModel) {

        this.restClient = geminiRestClient;

        // Spring AI ChatClient
        this.chatClient = chatClientBuilder.build();

        this.embeddingModel = embeddingModel;
        this.embeddingDimensions = embeddingDimensions;
        this.chatModel = chatModel;
    }

    // ==========================================
    // 1. GENERATE EMBEDDINGS
    // Existing Gemini REST implementation
    // ==========================================

    public List<Double> embed(String text) {

        Map<String, Object> request = Map.of(
                "content", Map.of(
                        "parts", List.of(
                                Map.of("text", text)
                        )
                ),
                "outputDimensionality", embeddingDimensions
        );

        JsonNode response = restClient.post()
                .uri("/models/{model}:embedContent", embeddingModel)
                .body(request)
                .retrieve()
                .body(JsonNode.class);

        if (response == null ||
                !response.has("embedding") ||
                !response.get("embedding").has("values")) {

            throw new IllegalStateException(
                    "Gemini did not return an embedding."
            );
        }

        JsonNode values = response
                .get("embedding")
                .get("values");

        List<Double> embedding = new ArrayList<>();

        values.forEach(value ->
                embedding.add(value.asDouble())
        );

        if (embedding.size() != embeddingDimensions) {

            throw new IllegalStateException(
                    "Unexpected embedding dimensions: "
                            + embedding.size()
            );
        }

        return embedding;
    }


    // ==========================================
    // 2. GENERATE ANSWER
    // NEW: Spring AI ChatClient
    // ==========================================

    public String generateAnswer(String question, String context) {

        return chatClient.prompt()
                .system("""
                You are a contract analysis assistant.

                Answer questions using ONLY the supplied contract passages.

                Rules:
                - Never invent contractual clauses or information.
                - Do not use external knowledge.
                - Support factual claims with the provided source labels,
                  such as [S1] or [S2].
                - If the context does not contain sufficient information,
                  clearly state that the contract does not provide the answer.
                - Distinguish explicit contractual terms from interpretation.
                - Do not present your answer as professional legal advice.
                """)
                .user("""
                Question:
                %s

                Contract context:
                %s
                """.formatted(question, context))
                .call()
                .content();
    }
    public boolean canAnswer(String question, String context) {

        String response = chatClient.prompt()
                .system("""
                You are an evaluator for a contract question-answering system.

                Your task is to determine whether the supplied contract
                passages contain sufficient information to answer the question.

                Rules:
                - Return YES only if the context directly contains sufficient
                  information to answer the question.
                - Return NO if the question is unrelated to the contract.
                - Return NO if the question concerns the contract but the
                  supplied passages do not provide the answer.
                - Do not use external knowledge.
                - Return exactly YES or NO, with no explanation.
                """)
                .user("""
                Question:
                %s

                Contract context:
                %s
                """.formatted(question, context))
                .call()
                .content();

        return response != null
                && response.trim().equalsIgnoreCase("YES");
    }
}
