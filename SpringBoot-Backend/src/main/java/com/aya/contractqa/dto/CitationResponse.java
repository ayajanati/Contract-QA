package com.aya.contractqa.dto;

import java.util.UUID;

public record CitationResponse(
        String source,
        UUID chunkId,
        int pageNumber,
        String excerpt
) {
}