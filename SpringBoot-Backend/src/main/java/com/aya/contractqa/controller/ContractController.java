package com.aya.contractqa.controller;

import com.aya.contractqa.dto.ContractResponse;
import com.aya.contractqa.entity.Contract;
import com.aya.contractqa.service.ContractService;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/contracts")
public class ContractController {

    private final ContractService contractService;

    public ContractController(ContractService contractService) {
        this.contractService = contractService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ContractResponse> upload(
            @RequestParam("file") MultipartFile file)
            throws IOException {

        Contract contract = contractService.upload(file);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ContractResponse.from(contract));
    }

    @GetMapping
    public List<ContractResponse> getAll() {

        return contractService.getAllContracts()
                .stream()
                .map(ContractResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    public ContractResponse getById(@PathVariable Long id) {

        return ContractResponse.from(
                contractService.getContractById(id)
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id)
            throws IOException {

        contractService.deleteContract(id);

        return ResponseEntity.noContent().build();
    }
}