package com.bangboo.ai.dto.assistant;

public record AssistantChatRequest(
        String message,
        String context,
        String routeName,
        Long taskId,
        Long contractId,
        Long courtCaseId
) {
}
