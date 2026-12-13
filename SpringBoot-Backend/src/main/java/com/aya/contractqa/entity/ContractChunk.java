package com.aya.contractqa.entity;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "contract_chunks")
public class ContractChunk {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contract_id", nullable = false)
    private Contract contract;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(nullable = false)
    private int pageNumber;

    @Column(nullable = false)
    private int chunkIndex;

    protected ContractChunk() {
    }

    public ContractChunk(Contract contract,
                         String content,
                         int pageNumber,
                         int chunkIndex) {
        this.id = UUID.randomUUID();
        this.contract = contract;
        this.content = content;
        this.pageNumber = pageNumber;
        this.chunkIndex = chunkIndex;
    }

    public UUID getId() {
        return id;
    }

    public Contract getContract() {
        return contract;
    }

    public String getContent() {
        return content;
    }

    public int getPageNumber() {
        return pageNumber;
    }

    public int getChunkIndex() {
        return chunkIndex;
    }
}