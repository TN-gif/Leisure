package com.bangboo.ai.dto.assistant;

public record CancelTaskPayload(
        Long taskId,
        String reason
) {
}
