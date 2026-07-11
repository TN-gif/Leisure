package com.bangboo.ai.service;

import com.bangboo.ai.client.CourtAssistantClient;
import com.bangboo.ai.client.MarketplaceAssistantClient;
import com.bangboo.ai.dto.assistant.ApplyTaskPayload;
import com.bangboo.ai.dto.assistant.CancelTaskPayload;
import com.bangboo.ai.dto.assistant.ConfirmAssistantActionRequest;
import com.bangboo.ai.dto.assistant.ConfirmAssistantActionResponse;
import com.bangboo.ai.dto.assistant.CourtCaseDraftPayload;
import com.bangboo.ai.dto.assistant.TaskDraftPayload;
import com.bangboo.ai.entity.AssistantPendingAction;
import com.bangboo.ai.repository.AssistantPendingActionRepository;
import com.bangboo.common.exception.BusinessException;
import com.bangboo.common.exception.ResourceNotFoundException;
import com.bangboo.common.security.CurrentUser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class AssistantActionService {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String PENDING = "PENDING";
    private static final String CONFIRMED = "CONFIRMED";
    private static final String EXPIRED = "EXPIRED";
    private static final String FAILED = "FAILED";

    private final AssistantPendingActionRepository repository;
    private final MarketplaceAssistantClient marketplaceClient;
    private final CourtAssistantClient courtClient;
    private final AiAuthService authService;

    public AssistantActionService(
            AssistantPendingActionRepository repository,
            MarketplaceAssistantClient marketplaceClient,
            CourtAssistantClient courtClient,
            AiAuthService authService
    ) {
        this.repository = repository;
        this.marketplaceClient = marketplaceClient;
        this.courtClient = courtClient;
        this.authService = authService;
    }

    @Transactional
    public String create(CurrentUser user, String operation, Object payload, Object preview, String riskLevel, String confirmText) {
        AssistantPendingAction action = new AssistantPendingAction();
        action.setId("act_" + UUID.randomUUID().toString().replace("-", ""));
        action.setUserId(user.uid());
        action.setOperation(operation);
        action.setStatus(PENDING);
        action.setPayloadJson(write(payload));
        action.setPreviewJson(write(preview == null ? payload : preview));
        action.setRiskLevel(riskLevel);
        action.setConfirmText(confirmText);
        action.setExpiresAt(Instant.now().plusSeconds(30 * 60));
        repository.save(action);
        return action.getId();
    }

    @Transactional
    public ConfirmAssistantActionResponse confirm(String actionId, ConfirmAssistantActionRequest request) {
        CurrentUser user = authService.requireUser();
        AssistantPendingAction action = repository.findByIdAndUserId(actionId, user.uid())
                .orElseThrow(() -> new ResourceNotFoundException("待确认操作不存在"));
        if (!PENDING.equals(action.getStatus())) {
            throw new BusinessException(409, "该操作已处理或不可重复确认");
        }
        if (action.getExpiresAt() != null && action.getExpiresAt().isBefore(Instant.now())) {
            action.setStatus(EXPIRED);
            repository.save(action);
            throw new BusinessException(409, "该操作已过期，请重新让智能布生成");
        }

        try {
            JsonNode result = execute(user, action);
            action.setStatus(CONFIRMED);
            action.setConfirmedAt(Instant.now());
            action.setResultJson(write(result));
            repository.save(action);
            Long targetId = targetId(action.getOperation(), result);
            return new ConfirmAssistantActionResponse(
                    successReply(action.getOperation()),
                    "ACTION_RESULT",
                    true,
                    action.getOperation(),
                    targetId,
                    detailRoute(action.getOperation(), targetId),
                    result
            );
        } catch (RuntimeException ex) {
            action.setStatus(FAILED);
            action.setConfirmedAt(Instant.now());
            action.setErrorMessage(ex.getMessage());
            repository.save(action);
            throw ex;
        }
    }

    private JsonNode execute(CurrentUser user, AssistantPendingAction action) {
        return switch (action.getOperation()) {
            case "CREATE_TASK" -> marketplaceClient.createTask(user, read(action.getPayloadJson(), TaskDraftPayload.class));
            case "CANCEL_TASK" -> marketplaceClient.cancelTask(user, read(action.getPayloadJson(), CancelTaskPayload.class));
            case "APPLY_TASK" -> marketplaceClient.applyTask(user, read(action.getPayloadJson(), ApplyTaskPayload.class));
            case "CREATE_COURT_CASE" -> courtClient.createCase(user, read(action.getPayloadJson(), CourtCaseDraftPayload.class));
            default -> throw new BusinessException(400, "不支持的智能布操作");
        };
    }

    private Long targetId(String operation, JsonNode result) {
        if ("APPLY_TASK".equals(operation) && result.path("taskId").isNumber()) {
            return result.path("taskId").asLong();
        }
        return result.path("id").isNumber() ? result.path("id").asLong() : null;
    }

    private Map<String, Object> detailRoute(String operation, Long targetId) {
        if (targetId == null) {
            return Map.of();
        }
        return switch (operation) {
            case "CREATE_TASK", "CANCEL_TASK" -> Map.of("name", "task-detail", "params", Map.of("id", targetId));
            case "CREATE_COURT_CASE" -> Map.of("name", "court-detail", "params", Map.of("id", targetId));
            case "APPLY_TASK" -> Map.of("name", "task-detail", "params", Map.of("id", targetId));
            default -> Map.of();
        };
    }

    private String successReply(String operation) {
        return switch (operation) {
            case "CREATE_TASK" -> "委托已提交发布，等待审核通过后会出现在任务大厅。";
            case "CANCEL_TASK" -> "委托已取消，公开列表中将不再展示。";
            case "APPLY_TASK" -> "申请已提交，等待委托人选择。";
            case "CREATE_COURT_CASE" -> "小法庭案件已发起。";
            default -> "操作已完成。";
        };
    }

    private String write(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (Exception ex) {
            throw new IllegalStateException("序列化智能布操作失败: " + ex.getMessage(), ex);
        }
    }

    private <T> T read(String json, Class<T> type) {
        try {
            return MAPPER.readValue(json, type);
        } catch (Exception ex) {
            throw new IllegalStateException("解析智能布操作失败: " + ex.getMessage(), ex);
        }
    }
}
