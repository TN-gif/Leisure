package com.bangboo.ai.service;

import com.bangboo.ai.client.MarketplaceAssistantClient;
import com.bangboo.ai.dto.assistant.ApplyTaskPayload;
import com.bangboo.ai.dto.assistant.AssistantCard;
import com.bangboo.ai.dto.assistant.CancelTaskPayload;
import com.bangboo.ai.dto.assistant.CourtCaseDraftPayload;
import com.bangboo.ai.dto.assistant.TaskDraftPayload;
import com.bangboo.common.exception.BusinessException;
import com.bangboo.common.security.CurrentUser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
public class AssistantToolService {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final MarketplaceAssistantClient marketplaceClient;
    private final AssistantActionService actionService;
    private final AssistantCardFactory cardFactory;

    public AssistantToolService(
            MarketplaceAssistantClient marketplaceClient,
            AssistantActionService actionService,
            AssistantCardFactory cardFactory
    ) {
        this.marketplaceClient = marketplaceClient;
        this.actionService = actionService;
        this.cardFactory = cardFactory;
    }

    public AssistantCard executeTool(CurrentUser user, String toolName, String arguments, String message, Long routeTaskId, Long routeContractId) {
        JsonNode args = readArgs(arguments);
        return switch (toolName) {
            case "draft_create_task" -> draftCreateTask(user, args, message);
            case "search_my_published_tasks", "prepare_cancel_task_action" -> cancelTask(user, args, message);
            case "recommend_tasks" -> recommendTasks(user);
            case "prepare_apply_task_action" -> applyTask(user, args, message, routeTaskId);
            case "draft_create_court_case", "prepare_create_court_case_action" -> courtCase(user, args, message, routeContractId);
            default -> rule(user, message, routeTaskId, routeContractId);
        };
    }

    public boolean isBusinessIntent(String message) {
        String text = message == null ? "" : message.toLowerCase(Locale.ROOT);
        return containsAny(text, "取消", "删除", "撤销", "不发", "推荐", "找任务", "接单", "申请", "报名", "我来做", "小法庭", "纠纷", "投诉", "起诉", "仲裁", "发布", "发个", "委托", "悬赏");
    }

    public AssistantCard rule(CurrentUser user, String message, Long routeTaskId, Long routeContractId) {
        String text = message == null ? "" : message.toLowerCase(Locale.ROOT);
        if (containsAny(text, "取消", "删除", "撤销", "不发")) {
            return cancelTask(user, MAPPER.createObjectNode(), message);
        }
        if (containsAny(text, "推荐", "找任务", "接单", "有什么任务")) {
            return recommendTasks(user);
        }
        if (containsAny(text, "申请", "报名", "我来做")) {
            return applyTask(user, MAPPER.createObjectNode(), message, routeTaskId);
        }
        if (containsAny(text, "小法庭", "纠纷", "投诉", "起诉", "仲裁")) {
            return courtCase(user, MAPPER.createObjectNode(), message, routeContractId);
        }
        if (containsAny(text, "发布", "发个", "委托", "悬赏", "帮我")) {
            return draftCreateTask(user, MAPPER.createObjectNode(), message);
        }
        return cardFactory.text("智能布提示", "你可以让我帮你发布委托、取消自己的委托、推荐可申请的委托，或基于契约起草小法庭申请。 ");
    }

    private AssistantCard draftCreateTask(CurrentUser user, JsonNode args, String message) {
        TaskDraftPayload draft = new TaskDraftPayload(
                text(args, "title", inferTitle(message)),
                text(args, "description", message == null ? "请补充委托描述。" : message),
                normalizeCategory(text(args, "category", "OTHER")),
                normalizeDifficulty(text(args, "difficulty", "D")),
                number(args, "bountyAmount", inferBounty(message)),
                normalizeBountyType(text(args, "bountyType", "POINT")),
                text(args, "location", null),
                null,
                text(args, "completionStandard", "按双方约定完成并由委托人确认"),
                text(args, "evidenceRequirement", "上传完成凭证或文字说明"),
                text(args, "coverImageUrl", null)
        );
        String actionId = actionService.create(user, "CREATE_TASK", draft, draft, "MEDIUM", "确认发布");
        return cardFactory.createTask(draft, actionId);
    }

    private AssistantCard cancelTask(CurrentUser user, JsonNode args, String message) {
        Long taskId = longValue(args, "taskId", extractNumber(message, "任务"));
        List<JsonNode> tasks = marketplaceClient.myPublishedTasks(user);
        if (tasks.isEmpty()) {
            return cardFactory.text("没有可取消的委托", "你当前没有自己发布的委托，或任务服务暂时没有返回数据。 ");
        }
        if (taskId != null) {
            JsonNode exact = tasks.stream().filter(t -> t.path("id").asLong() == taskId).findFirst().orElse(null);
            if (exact != null) {
                CancelTaskPayload payload = new CancelTaskPayload(exact.path("id").asLong(), text(args, "reason", "用户通过智能布请求取消委托"));
                String actionId = actionService.create(user, "CANCEL_TASK", payload, exact, "HIGH", "确认取消");
                return cardFactory.cancelTask(exact, actionId);
            }
        }
        List<JsonNode> matches = filterTasks(tasks, message);
        if (matches.isEmpty()) {
            return cardFactory.cancelTaskCandidates(tasks.stream().limit(Math.min(5, tasks.size())).collect(Collectors.toList()));
        }
        if (matches.size() == 1) {
            JsonNode task = matches.get(0);
            CancelTaskPayload payload = new CancelTaskPayload(task.path("id").asLong(), text(args, "reason", "用户通过智能布请求取消委托"));
            String actionId = actionService.create(user, "CANCEL_TASK", payload, task, "HIGH", "确认取消");
            return cardFactory.cancelTask(task, actionId);
        }
        return cardFactory.cancelTaskCandidates(matches);
    }

    private AssistantCard recommendTasks(CurrentUser user) {
        return cardFactory.recommendTasks(marketplaceClient.recommendations(user));
    }

    private AssistantCard applyTask(CurrentUser user, JsonNode args, String message, Long routeTaskId) {
        Long taskId = longValue(args, "taskId", routeTaskId);
        if (taskId == null) {
            List<JsonNode> tasks = marketplaceClient.recommendations(user);
            if (tasks.isEmpty()) {
                return cardFactory.text("暂时没有可申请的委托", "可以稍后再试，或去任务大厅看看最新委托。 ");
            }
            taskId = tasks.get(0).path("id").asLong();
        }
        JsonNode task = marketplaceClient.task(user, taskId);
        ApplyTaskPayload payload = new ApplyTaskPayload(
                taskId,
                text(args, "applyMessage", inferApplyMessage(message)),
                null
        );
        String actionId = actionService.create(user, "APPLY_TASK", payload, payload, "MEDIUM", "确认申请");
        return cardFactory.applyTask(task, actionId, payload);
    }

    private AssistantCard courtCase(CurrentUser user, JsonNode args, String message, Long routeContractId) {
        Long contractId = longValue(args, "contractId", routeContractId != null ? routeContractId : extractNumber(message, "契约"));
        List<JsonNode> contracts = marketplaceClient.myContracts(user);
        if (contracts.isEmpty()) {
            return cardFactory.text("没有找到可发起小法庭的契约", "小法庭必须基于已有契约。请先进入相关契约详情页，或告诉我契约编号。 ");
        }
        if (contractId == null) {
            List<JsonNode> matches = filterContracts(contracts, message);
            if (matches.size() == 1) {
                contractId = matches.get(0).path("id").asLong();
            } else {
                return cardFactory.courtCaseCandidates(matches.isEmpty() ? contracts.stream().limit(Math.min(3, contracts.size())).collect(Collectors.toList()) : matches);
            }
        }
        final Long resolvedContractId = contractId;
        JsonNode contract = contracts.stream().filter(c -> c.path("id").asLong() == resolvedContractId).findFirst().orElse(null);
        if (contract == null) {
            return cardFactory.text("没有找到对应契约", "请确认契约编号是否正确，或者先从契约详情页进入后再让我处理。 ");
        }
        CourtCaseDraftPayload draft = new CourtCaseDraftPayload(
                contractId,
                normalizeCourtType(text(args, "type", "PERFORMANCE_DISPUTE")),
                text(args, "caseTitle", "关于《" + contract.path("taskTitle").asText("委托") + "》的履约纠纷"),
                text(args, "content", message == null ? "请补充纠纷经过和诉求。" : message),
                text(args, "contact", null)
        );
        String actionId = actionService.create(user, "CREATE_COURT_CASE", draft, draft, "HIGH", "确认发起");
        return cardFactory.createCourtCase(draft, actionId);
    }

    private List<JsonNode> filterContracts(List<JsonNode> contracts, String message) {
        if (message == null || message.isBlank()) {
            return contracts.stream().limit(Math.min(3, contracts.size())).collect(Collectors.toList());
        }
        String normalizedMessage = normalizeForMatch(message);
        List<JsonNode> matches = contracts.stream()
                .filter(c -> {
                    String normalizedTitle = normalizeForMatch(c.path("taskTitle").asText(""));
                    return !normalizedTitle.isBlank()
                            && (normalizedMessage.contains(normalizedTitle) || normalizedTitle.contains(normalizedMessage));
                })
                .collect(Collectors.toList());
        if (!matches.isEmpty()) {
            return matches;
        }
        return contracts.stream().limit(Math.min(3, contracts.size())).collect(Collectors.toList());
    }

    private List<JsonNode> filterTasks(List<JsonNode> tasks, String message) {
        if (message == null || message.isBlank()) {
            return tasks.stream().limit(5).collect(Collectors.toList());
        }
        String normalizedMessage = normalizeForMatch(message);
        List<JsonNode> matches = tasks.stream()
                .filter(t -> {
                    String normalizedTitle = normalizeForMatch(t.path("title").asText(""));
                    return !normalizedTitle.isBlank()
                            && (normalizedMessage.contains(normalizedTitle) || normalizedTitle.contains(normalizedMessage));
                })
                .collect(Collectors.toList());
        if (!matches.isEmpty()) {
            return matches;
        }
        return tasks.stream().limit(Math.min(5, tasks.size())).collect(Collectors.toList());
    }

    private JsonNode readArgs(String arguments) {
        try {
            return MAPPER.readTree(arguments == null || arguments.isBlank() ? "{}" : arguments);
        } catch (Exception ex) {
            return MAPPER.createObjectNode();
        }
    }

    private String text(JsonNode node, String field, String fallback) {
        String value = node.path(field).asText("");
        return value.isBlank() ? fallback : value;
    }

    private Double number(JsonNode node, String field, Double fallback) {
        return node.has(field) && node.get(field).isNumber() ? node.get(field).asDouble() : fallback;
    }

    private Long longValue(JsonNode node, String field, Long fallback) {
        return node.has(field) && node.get(field).canConvertToLong() ? node.get(field).asLong() : fallback;
    }

    private Long extractNumber(String message, String prefix) {
        if (message == null) {
            return null;
        }
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("(\\d+)").matcher(message);
        return matcher.find() ? Long.valueOf(matcher.group(1)) : null;
    }

    private boolean containsAny(String text, String... words) {
        for (String word : words) {
            if (text.contains(word)) {
                return true;
            }
        }
        return false;
    }

    private String normalizeForMatch(String value) {
        if (value == null) {
            return "";
        }
        return value.toLowerCase(Locale.ROOT)
                .replace("“", "")
                .replace("”", "")
                .replace("\"", "")
                .replace("任务", "")
                .replace("委托", "")
                .replace("小法庭", "")
                .replace("发起", "")
                .replace("取消", "")
                .replace("删除", "")
                .replace("contract", "")
                .replace("task", "")
                .replace("api", "api")
                .replaceAll("[\\s\\p{Punct}]+", "")
                .trim();
    }

    private String inferTitle(String message) {
        if (message == null || message.isBlank()) {
            return "校园互助委托";
        }
        String cleaned = message.replace("帮我", "").replace("发布", "").replace("委托", "").trim();
        return cleaned.length() > 18 ? cleaned.substring(0, 18) : (cleaned.isBlank() ? "校园互助委托" : cleaned);
    }

    private Double inferBounty(String message) {
        if (message == null) {
            return 10D;
        }
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*(元|积分|块)?").matcher(message);
        return matcher.find() ? Double.valueOf(matcher.group(1)) : 10D;
    }

    private String inferApplyMessage(String message) {
        return message == null || message.isBlank()
                ? "你好，我对这个委托感兴趣，会按要求及时完成。"
                : message;
    }

    private String normalizeCategory(String value) {
        return switch (value == null ? "" : value) {
            case "ERRAND", "STUDY", "DESIGN", "COPYWRITING", "REPAIR", "ACTIVITY", "ONLINE", "URGENT", "OTHER" -> value;
            default -> "OTHER";
        };
    }

    private String normalizeDifficulty(String value) {
        return switch (value == null ? "" : value) {
            case "F", "E", "D", "C", "B", "A", "S" -> value;
            default -> "D";
        };
    }

    private String normalizeBountyType(String value) {
        return switch (value == null ? "" : value) {
            case "POINT", "CASH", "OFFLINE" -> value;
            default -> "POINT";
        };
    }

    private String normalizeCourtType(String value) {
        return switch (value == null ? "" : value) {
            case "PERFORMANCE_DISPUTE", "QUALITY_DISPUTE", "TIMEOUT_DISPUTE", "PAYMENT_DISPUTE", "EVIDENCE_DISPUTE", "MALICIOUS_TASK", "MALICIOUS_HUNTER", "OTHER" -> value;
            default -> "OTHER";
        };
    }
}
