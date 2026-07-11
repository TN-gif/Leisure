package com.bangboo.ai.dto.assistant;

import java.time.Instant;

public record TaskDraftPayload(
        String title,
        String description,
        String category,
        String difficulty,
        Double bountyAmount,
        String bountyType,
        String location,
        Instant deadline,
        String completionStandard,
        String evidenceRequirement,
        String coverImageUrl
) {
}
