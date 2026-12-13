package com.aya.contractqa.controller;

import com.aya.contractqa.dto.AnswerResponse;
import com.aya.contractqa.dto.QuestionRequest;
import com.aya.contractqa.dto.RagEvaluationResponse;
import com.aya.contractqa.service.RagService;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/contracts")
public class QuestionController {

    private final RagService ragService;

    public QuestionController(RagService ragService) {
        this.ragService = ragService;
    }

    @PostMapping("/{id}/questions")
    public AnswerResponse ask(
            @PathVariable Long id,
            @Valid @RequestBody QuestionRequest request) {

        return ragService.ask(id, request.question());
    }

}