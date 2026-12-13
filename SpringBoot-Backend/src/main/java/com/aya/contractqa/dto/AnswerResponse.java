package com.aya.contractqa.dto;

import java.util.List;

public record AnswerResponse(
        Long contractId,
        String question,
        String answer,
        List<CitationResponse> citations
) {
}