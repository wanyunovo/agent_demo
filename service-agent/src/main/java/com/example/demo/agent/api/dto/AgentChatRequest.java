package com.example.demo.agent.api.dto;

import jakarta.validation.constraints.NotBlank;

public record AgentChatRequest(
        String conversationId,

        @NotBlank
        String message
) {
}
