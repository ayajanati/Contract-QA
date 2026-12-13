package com.aya.contractqa.repository;

import com.aya.contractqa.entity.ContractChunk;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ContractChunkRepository
        extends JpaRepository<ContractChunk, UUID> {

    List<ContractChunk> findByContractId(Long contractId);

    void deleteByContractId(Long contractId);
}
