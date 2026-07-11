package com.bangboo.ai.dto.assistant;

import java.util.Map;

public record AssistantActionRef(
        String label,
        String operation,
        String actionId,
        boolean requiresConfirm,
        Map<String, Object> route,
        String draftStorageKey
) {
}
