package com.bangboo.ai.dto.assistant;

import java.util.List;
import java.util.Map;

public record AssistantCard(
        String cardId,
        String type,
        String title,
        String summary,
        String riskLevel,
        List<Map<String, Object>> items,
        Object draft,
        Map<String, Object> target,
        AssistantActionRef primaryAction,
        AssistantActionRef secondaryAction
) {
}
