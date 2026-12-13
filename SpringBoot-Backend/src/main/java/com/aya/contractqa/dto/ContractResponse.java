package com.aya.contractqa.dto;

import com.aya.contractqa.entity.Contract;
import com.aya.contractqa.entity.ProcessingStatus;

import java.time.LocalDateTime;

public record ContractResponse(
        Long id,
        String originalFileName,
        LocalDateTime uploadedAt,
        ProcessingStatus status
) {
    public static ContractResponse from(Contract contract) {
        return new ContractResponse(
                contract.getId(),
                contract.getOriginalFileName(),
                contract.getUploadedAt(),
                contract.getStatus()
        );
    }
}