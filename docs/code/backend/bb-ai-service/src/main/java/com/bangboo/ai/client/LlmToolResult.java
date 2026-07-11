package com.bangboo.ai.client;

import java.util.List;

public record LlmToolResult(
        String content,
        List<LlmToolCall> toolCalls,
        Integer promptTokens,
        Integer completionTokens,
        int latencyMs
) {
    public boolean hasToolCalls() {
        return toolCalls != null && !toolCalls.isEmpty();
    }
}
