package com.bangboo.ai.client;

public record LlmToolCall(
        String id,
        String name,
        String arguments
) {
}
