package com.bangboo.ai.service;

import com.bangboo.ai.client.LlmClient;
import com.bangboo.ai.client.LlmResult;
import com.bangboo.ai.client.LlmToolCall;
import com.bangboo.ai.client.LlmToolResult;
import com.bangboo.ai.config.AiProperties;
import com.bangboo.ai.dto.assistant.AssistantCard;
import com.bangboo.ai.dto.assistant.AssistantChatRequest;
import com.bangboo.ai.dto.assistant.AssistantChatResponse;
import com.bangboo.common.security.CurrentUser;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AssistantAgentService {
    private final AiAuthService authService;
    private final LlmClient llmClient;
    private final AiProperties properties;
    private final AssistantToolService toolService;
    private final AssistantCardFactory cardFactory;
    private final AiPersistenceService persistence;

    public AssistantAgentService(
            AiAuthService authService,
            LlmClient llmClient,
            AiProperties properties,
            AssistantToolService toolService,
            AssistantCardFactory cardFactory,
            AiPersistenceService persistence
    ) {
        this.authService = authService;
        this.llmClient = llmClient;
        this.properties = properties;
        this.toolService = toolService;
        this.cardFactory = cardFactory;
        this.persistence = persistence;
    }

    public AssistantChatResponse chat(AssistantChatRequest request) {
        CurrentUser user = authService.requireUser();
        String traceId = "trace_" + UUID.randomUUID().toString().replace("-", "");
        if (!user.campusVerified()) {
            AssistantCard card = cardFactory.text("需要校园认证", "智能布的委托、申请和小法庭能力只对已认证用户开放。请先完成校园认证。 ");
            return new AssistantChatResponse("请先完成校园认证，认证后我就能帮你处理委托和小法庭事项。", "NEED_AUTH", List.of(card), List.of("去认证"), traceId);
        }

        String message = request == null ? "" : request.message();
        boolean businessIntent = toolService.isBusinessIntent(message);
        try {
            if (properties.isLlmEnabled() && properties.getLlm().isToolsEnabled()) {
                LlmToolResult result = llmClient.completeWithTools(systemPrompt(), userPrompt(request), tools(), 0.2);
                if (result.hasToolCalls()) {
                    LlmToolCall call = result.toolCalls().get(0);
                    AssistantCard card = toolService.executeTool(user, call.name(), call.arguments(), message, request == null ? null : request.taskId(), request == null ? null : request.contractId());
                    persistence.logCall(user.uid(), "ASSISTANT_CHAT", null, null, properties.getLlm().getModel(), properties.getLlm().getPromptVersion(), null, "SUCCESS", null);
                    return responseFor(card, traceId);
                }
                if (!businessIntent && result.content() != null && !result.content().isBlank()) {
                    AssistantCard card = cardFactory.text("智能布回答", result.content().trim());
                    persistence.logCall(user.uid(), "ASSISTANT_CHAT", null, null, properties.getLlm().getModel(), properties.getLlm().getPromptVersion(), null, "SUCCESS", null);
                    return responseFor(card, traceId);
                }
            }
        } catch (RuntimeException ex) {
            persistence.logCall(user.uid(), "ASSISTANT_CHAT", null, null, properties.isLlmEnabled() ? properties.getLlm().getModel() : "rule", properties.getLlm().getPromptVersion(), null, "DEGRADED", ex.getMessage());
            if (!businessIntent) {
                try {
                    if (properties.isLlmEnabled()) {
                        AssistantCard card = chatFallbackCard(message);
                        return responseFor(card, traceId);
                    }
                } catch (RuntimeException ignored) {
                }
            }
        }

        try {
            AssistantCard card = toolService.rule(user, message, request == null ? null : request.taskId(), request == null ? null : request.contractId());
            return responseFor(card, traceId);
        } catch (RuntimeException ex) {
            AssistantCard card = cardFactory.text("智能布提示", businessIntent
                    ? "没有找到完全匹配的委托或契约。我已经尽量列出候选项；如果仍不对，请从任务或契约详情页再试一次。"
                    : "我刚刚没有稳稳接住这个请求。你可以换个说法再试一次。");
            return responseFor(card, traceId);
        }
    }

    private AssistantCard chatFallbackCard(String message) {
        String sys = "你是校园平台赏金布的智能布。对于普通问答、知识解释、使用说明，直接用简洁中文回答。"
                + "如果是实时信息而你无法确定，请明确说明无法保证最新。不要编造平台业务数据。";
        LlmResult result = llmClient.complete(sys, message == null ? "" : message, false, 0.6);
        return cardFactory.text("智能布回答", result.content().trim());
    }

    private AssistantChatResponse responseFor(AssistantCard card, String traceId) {
        return new AssistantChatResponse(
                replyFor(card),
                card.type(),
                List.of(card),
                suggestionsFor(card.type()),
                traceId
        );
    }

    private String replyFor(AssistantCard card) {
        return switch (card.type()) {
            case "CREATE_TASK" -> "我整理了一份委托草稿，你可以确认发布，也可以查看详情后再编辑。";
            case "DELETE_TASK" -> "我找到了明确匹配的委托，请仔细确认后再操作。";
            case "DELETE_TASK_CANDIDATES" -> "我找到了几条可能匹配的委托，请先选中具体哪一条。";
            case "RECOMMEND_TASKS" -> "我按当前可申请委托整理了一组推荐。";
            case "APPLY_TASK" -> "我帮你准备好了申请说明，确认后会提交给委托人。";
            case "CREATE_COURT_CASE" -> "我整理了一份小法庭申请草稿，请确认契约和陈述内容。";
            case "CREATE_COURT_CASE_CANDIDATES" -> "我找到了几条相关契约，请先选中具体要发起小法庭的契约。";
            default -> card.summary();
        };
    }

    private List<String> suggestionsFor(String type) {
        return switch (type) {
            case "CREATE_TASK" -> List.of("查看详情", "确认发布", "修改赏金");
            case "DELETE_TASK", "DELETE_TASK_CANDIDATES" -> List.of("查看委托详情", "确认取消");
            case "RECOMMEND_TASKS" -> List.of("申请第一个", "换一批推荐");
            case "CREATE_COURT_CASE", "CREATE_COURT_CASE_CANDIDATES" -> List.of("查看详情", "确认发起");
            default -> List.of("发布委托", "推荐任务", "发起小法庭");
        };
    }

    private String systemPrompt() {
        return "你是校园互助平台赏金布的智能体智能布。普通知识问答、平台使用解释可以直接回答，不必调用工具。"
                + "涉及发布委托、取消委托、推荐并申请委托、基于契约发起小法庭等业务动作时，必须调用工具，不要编造业务数据。"
                + "删除任务和发起小法庭在对象不明确时，应该让系统返回候选项，而不是猜测。";
    }

    private String userPrompt(AssistantChatRequest request) {
        if (request == null) {
            return "";
        }
        return "用户消息：" + nullToEmpty(request.message())
                + "\n当前页面：" + nullToEmpty(request.routeName())
                + "\n当前任务ID：" + request.taskId()
                + "\n当前契约ID：" + request.contractId()
                + "\n上下文：" + nullToEmpty(request.context());
    }

    private List<Map<String, Object>> tools() {
        return List.of(
                tool("draft_create_task", "根据用户描述生成委托草稿", Map.of(
                        "title", str("委托标题"), "description", str("委托描述"), "category", str("任务分类枚举"),
                        "difficulty", str("难度 F/E/D/C/B/A/S"), "bountyAmount", num("赏金金额"),
                        "bountyType", str("POINT/CASH/OFFLINE"), "location", str("地点"),
                        "completionStandard", str("完成标准"), "evidenceRequirement", str("验收凭证要求")
                ), List.of("description")),
                tool("prepare_cancel_task_action", "查找并准备取消用户自己的委托", Map.of("taskId", num("任务ID，可省略"), "reason", str("取消原因")), List.of()),
                tool("recommend_tasks", "推荐当前用户可以申请的委托", Map.of("keyword", str("关键词，可省略")), List.of()),
                tool("prepare_apply_task_action", "准备申请某个委托", Map.of("taskId", num("任务ID"), "applyMessage", str("申请说明")), List.of()),
                tool("prepare_create_court_case_action", "基于已有契约准备小法庭申请", Map.of("contractId", num("契约ID"), "type", str("纠纷类型"), "caseTitle", str("案件标题"), "content", str("纠纷陈述")), List.of())
        );
    }

    private Map<String, Object> tool(String name, String description, Map<String, Object> properties, List<String> required) {
        return Map.of(
                "type", "function",
                "function", Map.of(
                        "name", name,
                        "description", description,
                        "parameters", Map.of(
                                "type", "object",
                                "properties", properties,
                                "required", required
                        )
                )
        );
    }

    private Map<String, Object> str(String description) {
        return Map.of("type", "string", "description", description);
    }

    private Map<String, Object> num(String description) {
        return Map.of("type", "number", "description", description);
    }

    private String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
