package com.bangboo.ai.client;

import com.bangboo.ai.config.AiProperties;
import com.bangboo.ai.dto.assistant.ApplyTaskPayload;
import com.bangboo.ai.dto.assistant.CancelTaskPayload;
import com.bangboo.ai.dto.assistant.TaskDraftPayload;
import com.bangboo.common.security.CurrentUser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@Component
public class MarketplaceAssistantClient {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final WebClient webClient;
    private final AiProperties properties;

    public MarketplaceAssistantClient(WebClient webClient, AiProperties properties) {
        this.webClient = webClient;
        this.properties = properties;
    }

    public List<JsonNode> recommendations(CurrentUser user) {
        JsonNode data = get(user, "/tasks/recommendations");
        return data.isArray() ? MAPPER.convertValue(data, MAPPER.getTypeFactory().constructCollectionType(List.class, JsonNode.class)) : List.of();
    }

    public List<JsonNode> myPublishedTasks(CurrentUser user) {
        JsonNode data = get(user, "/tasks/my-published?page=0&size=20");
        JsonNode content = data.path("content");
        return content.isArray() ? MAPPER.convertValue(content, MAPPER.getTypeFactory().constructCollectionType(List.class, JsonNode.class)) : List.of();
    }

    public JsonNode task(CurrentUser user, Long taskId) {
        return get(user, "/tasks/" + taskId);
    }

    public JsonNode createTask(CurrentUser user, TaskDraftPayload payload) {
        return post(user, "/tasks", payload);
    }

    public JsonNode cancelTask(CurrentUser user, CancelTaskPayload payload) {
        return put(user, "/tasks/" + payload.taskId() + "/cancel", Map.of("reason", payload.reason() == null ? "" : payload.reason()));
    }

    public JsonNode applyTask(CurrentUser user, ApplyTaskPayload payload) {
        return post(user, "/tasks/" + payload.taskId() + "/applications", payload);
    }

    public List<JsonNode> myContracts(CurrentUser user) {
        List<JsonNode> published = contracts(user, "/contracts/my-published?page=0&size=20");
        List<JsonNode> accepted = contracts(user, "/contracts/my-accepted?page=0&size=20");
        java.util.ArrayList<JsonNode> all = new java.util.ArrayList<>(published);
        all.addAll(accepted);
        return all;
    }

    public JsonNode contract(CurrentUser user, Long contractId) {
        return get(user, "/contracts/" + contractId);
    }

    private List<JsonNode> contracts(CurrentUser user, String path) {
        JsonNode data = get(user, path);
        JsonNode content = data.path("content");
        return content.isArray() ? MAPPER.convertValue(content, MAPPER.getTypeFactory().constructCollectionType(List.class, JsonNode.class)) : List.of();
    }

    private JsonNode get(CurrentUser user, String path) {
        String raw = withUserHeaders(webClient.get()
                        .uri(properties.getMarketplaceBaseUrl() + path), user)
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(5))
                .block();
        return data(raw);
    }

    private JsonNode post(CurrentUser user, String path, Object body) {
        String raw = withUserHeaders(webClient.post()
                        .uri(properties.getMarketplaceBaseUrl() + path)
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(body), user)
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(5))
                .block();
        return data(raw);
    }

    private JsonNode put(CurrentUser user, String path, Object body) {
        String raw = withUserHeaders(webClient.put()
                        .uri(properties.getMarketplaceBaseUrl() + path)
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(body), user)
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
            throw new IllegalStateException("解析 marketplace 响应失败: " + ex.getMessage(), ex);
        }
    }
}
