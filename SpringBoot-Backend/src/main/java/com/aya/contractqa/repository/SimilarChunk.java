package com.aya.contractqa.repository;

import java.util.UUID;

public record SimilarChunk(
        UUID chunkId,
        double distance
) {
}