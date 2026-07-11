package com.bangboo.ai.client;

import com.bangboo.ai.config.AiProperties;
import com.bangboo.ai.dto.assistant.CourtCaseDraftPayload;
import com.bangboo.common.security.CurrentUser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.List;

@Component
public class CourtAssistantClient {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final WebClient webClient;
    private final AiProperties properties;

    public CourtAssistantClient(WebClient webClient, AiProperties properties) {
        this.webClient = webClient;
        this.properties = properties;
    }

    public JsonNode createCase(CurrentUser user, CourtCaseDraftPayload payload) {
        String raw = withUserHeaders(webClient.post()
                        .uri(properties.getCourtBaseUrl() + "/court-cases")
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(payload), user)
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(5))
                .block();
        return data(raw);
    }

    private WebClient.RequestHeadersSpec<?> withUserHeaders(WebClient.RequestHeadersSpec<?> spec, CurrentUser user) {
        return spec.header("X-User-Id", String.valueOf(user.uid()))
                .header("X-User-Roles", String.join(",", user.roles() == null ? List.of() : user.roles()))
                .header("X-User-Status", user.status() == null ? "" : user.status())
                .header("X-Campus-Verified", String.valueOf(user.campusVerified()))
                .header("X-Internal-Token", properties.getInternalToken());
    }

    private JsonNode data(String raw) {
        try {
            JsonNode root = MAPPER.readTree(raw == null ? "{}" : raw);
            JsonNode data = root.path("data");
            return data.isMissingNode() ? root : data;
        } catch (Exception ex) {
            throw new IllegalStateException("解析 court 响应失败: " + ex.getMessage(), ex);
        }
    }
}
