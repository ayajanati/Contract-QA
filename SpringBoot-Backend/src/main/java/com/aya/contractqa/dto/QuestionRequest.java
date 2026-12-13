package com.aya.contractqa.dto;

import jakarta.validation.constraints.NotBlank;

public record QuestionRequest(
        @NotBlank(message = "Question cannot be empty")
        String question
) {
}