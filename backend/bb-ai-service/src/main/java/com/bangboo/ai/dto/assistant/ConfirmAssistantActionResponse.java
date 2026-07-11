package com.bangboo.ai.dto.assistant;

import java.util.Map;

public record ConfirmAssistantActionResponse(
        String reply,
        String type,
        boolean success,
        String operation,
        Long targetId,
        Map<String, Object> detailRoute,
        Object result
) {
}
