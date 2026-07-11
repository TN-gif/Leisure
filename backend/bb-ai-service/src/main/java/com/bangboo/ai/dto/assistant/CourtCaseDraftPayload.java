package com.bangboo.ai.dto.assistant;

public record CourtCaseDraftPayload(
        Long contractId,
        String type,
        String caseTitle,
        String content,
        String contact
) {
}
