package com.bangboo.ai.dto.assistant;

import java.time.Instant;

public record ApplyTaskPayload(
        Long taskId,
        String applyMessage,
        Instant expectedFinishTime
) {
}
