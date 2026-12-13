
package com.aya.contractqa.controller;

import com.aya.contractqa.dto.QuestionRequest;
import com.aya.contractqa.dto.RagEvaluationResponse;
import com.aya.contractqa.service.RagService;

import jakarta.validation.Valid;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/evaluation/contracts")
@ConditionalOnProperty(
        name = "app.evaluation.enabled",
        havingValue = "true"
)
public class RagEvaluationController {

    private final RagService ragService;

    public RagEvaluationController(RagService ragService) {
        this.ragService = ragService;
    }

    @PostMapping("/{id}/questions")
    public RagEvaluationResponse evaluateQuestion(
            @PathVariable Long id,
            @Valid @RequestBody QuestionRequest request) {

        return ragService.askForEvaluation(
                id,
                request.question()
        );
    }
}
