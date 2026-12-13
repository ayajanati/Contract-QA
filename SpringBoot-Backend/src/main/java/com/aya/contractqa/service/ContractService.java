
package com.aya.contractqa.service;

import com.aya.contractqa.entity.Contract;
import com.aya.contractqa.entity.ContractChunk;
import com.aya.contractqa.entity.ProcessingStatus;
import com.aya.contractqa.exception.ContractNotFoundException;
import com.aya.contractqa.repository.ChunkVectorRepository;
import com.aya.contractqa.repository.ContractChunkRepository;
import com.aya.contractqa.repository.ContractRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.UUID;

@Service
public class ContractService {

    private final ContractRepository contractRepository;
    private final ContractChunkRepository chunkRepository;
    private final ChunkVectorRepository vectorRepository;
    private final PdfExtractionService pdfExtractionService;
    private final ChunkingService chunkingService;
    private final GeminiService geminiService;

    private final Path storageDirectory;

    public ContractService(
            ContractRepository contractRepository,
            ContractChunkRepository chunkRepository,
            ChunkVectorRepository vectorRepository,
            PdfExtractionService pdfExtractionService,
            ChunkingService chunkingService,
            GeminiService geminiService,
            @Value("${app.storage.contracts-dir}") String storageDirectory) {

        this.contractRepository = contractRepository;
        this.chunkRepository = chunkRepository;
        this.vectorRepository = vectorRepository;
        this.pdfExtractionService = pdfExtractionService;
        this.chunkingService = chunkingService;
        this.geminiService = geminiService;

        this.storageDirectory = Paths.get(storageDirectory)
                .toAbsolutePath()
                .normalize();
    }

    @Transactional(rollbackFor = IOException.class)
    public Contract upload(MultipartFile file) throws IOException {

        validatePdf(file);

        Files.createDirectories(storageDirectory);

        String originalFileName = file.getOriginalFilename();
        String storedFileName = UUID.randomUUID() + ".pdf";

        Path destination = storageDirectory
                .resolve(storedFileName)
                .normalize();

        if (!destination.startsWith(storageDirectory)) {
            throw new IOException("Invalid storage path.");
        }

        boolean fileSaved = false;

        try {
            byte[] pdfBytes = file.getBytes();

            Files.write(destination, pdfBytes);
            fileSaved = true;

            // 1. Create and persist the contract
            Contract contract = new Contract(
                    originalFileName,
                    storedFileName
            );

            final Contract savedContract =
                    contractRepository.saveAndFlush(contract);

            // 2. Extract text from the PDF
            var pages = pdfExtractionService.extract(pdfBytes);

            // 3. Split extracted text into chunks
            var textChunks = chunkingService.split(pages);

            if (textChunks.isEmpty()) {
                throw new IllegalArgumentException(
                        "No usable text was found in the PDF."
                );
            }

            // 4. Create and persist chunk entities
            List<ContractChunk> chunks = textChunks.stream()
                    .map(chunk -> new ContractChunk(
                            savedContract,
                            chunk.content(),
                            chunk.pageNumber(),
                            chunk.chunkIndex()
                    ))
                    .toList();

            chunks = chunkRepository.saveAllAndFlush(chunks);

            // 5. Generate and save embeddings
            for (ContractChunk chunk : chunks) {

                List<Double> embedding =
                        geminiService.embed(chunk.getContent());

                vectorRepository.save(
                        chunk.getId(),
                        savedContract.getId(),
                        embedding
                );
            }

            // 6. Mark the contract as completed
            savedContract.setStatus(ProcessingStatus.COMPLETED);

            return contractRepository.save(savedContract);

        } catch (IOException | RuntimeException exception) {

            if (fileSaved) {
                try {
                    Files.deleteIfExists(destination);
                } catch (IOException cleanupException) {
                    exception.addSuppressed(cleanupException);
                }
            }

            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public List<Contract> getAllContracts() {
        return contractRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Contract getContractById(Long id) {
        return contractRepository.findById(id)
                .orElseThrow(() ->
                        new ContractNotFoundException(id)
                );
    }

    @Transactional(rollbackFor = IOException.class)
    public void deleteContract(Long id) throws IOException {

        Contract contract = getContractById(id);

        vectorRepository.deleteByContractId(id);
        chunkRepository.deleteByContractId(id);
        contractRepository.delete(contract);

        Path file = storageDirectory
                .resolve(contract.getStoredFileName())
                .normalize();

        if (file.startsWith(storageDirectory)) {
            Files.deleteIfExists(file);
        }
    }

    private void validatePdf(MultipartFile file) throws IOException {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(
                    "Please select a PDF file."
            );
        }

        if (file.getSize() > 10 * 1024 * 1024) {
            throw new IllegalArgumentException(
                    "The PDF must not exceed 10 MB."
            );
        }

        byte[] header = file.getBytes();

        if (header.length < 5 ||
                header[0] != '%' ||
                header[1] != 'P' ||
                header[2] != 'D' ||
                header[3] != 'F' ||
                header[4] != '-') {

            throw new IllegalArgumentException(
                    "The uploaded file is not a valid PDF."
            );
        }
    }
}
