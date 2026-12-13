package com.aya.contractqa.dto;

import java.util.List;

public record RagEvaluationResponse(
        Long contractId,
        String question,
        String answer,
        List<String> retrievedContexts,
        List<CitationResponse> citations,
        boolean abstained
) {}