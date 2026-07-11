package com.bangboo.ai.dto.assistant;

import java.util.List;

public record AssistantChatResponse(
        String reply,
        String type,
        List<AssistantCard> cards,
        List<String> suggestions,
        String traceId
) {
}
