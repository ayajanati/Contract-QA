package com.aya.contractqa.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public class ChunkVectorRepository {

    private final JdbcTemplate jdbcTemplate;

    public ChunkVectorRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void save(UUID chunkId,
                     Long contractId,
                     List<Double> embedding) {

        String vector = toVector(embedding);

        String sql = """
            INSERT INTO contract_chunk_vectors
                (chunk_id, contract_id, embedding)
            VALUES (?, ?, ?::vector)
            ON CONFLICT (chunk_id)
            DO UPDATE SET embedding = EXCLUDED.embedding
            """;

        jdbcTemplate.update(
                sql,
                chunkId,
                contractId,
                vector
        );
    }

    public List<SimilarChunk> findSimilar(
            Long contractId,
            List<Double> questionEmbedding,
            int limit) {

        String vector = toVector(questionEmbedding);

        String sql = """
        SELECT chunk_id,
               embedding <=> ?::vector AS distance
        FROM contract_chunk_vectors
        WHERE contract_id = ?
        ORDER BY embedding <=> ?::vector
        LIMIT ?
        """;

        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new SimilarChunk(
                        UUID.fromString(rs.getString("chunk_id")),
                        rs.getDouble("distance")
                ),
                vector,
                contractId,
                vector,
                limit
        );
    }

    public void deleteByContractId(Long contractId) {

        jdbcTemplate.update(
                "DELETE FROM contract_chunk_vectors WHERE contract_id = ?",
                contractId
        );
    }

    private String toVector(List<Double> values) {
        return "[" + String.join(
                ",",
                values.stream()
                        .map(String::valueOf)
                        .toList()
        ) + "]";
    }
}