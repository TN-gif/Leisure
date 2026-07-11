package com.bangboo.ai.service;

import com.bangboo.ai.dto.assistant.AssistantActionRef;
import com.bangboo.ai.dto.assistant.AssistantCard;
import com.bangboo.ai.dto.assistant.CourtCaseDraftPayload;
import com.bangboo.ai.dto.assistant.TaskDraftPayload;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class AssistantCardFactory {
    public AssistantCard text(String title, String summary) {
        return new AssistantCard(cardId(), "TEXT", title, summary, "LOW", List.of(), null, Map.of(), null, null);
    }

    public AssistantCard createTask(TaskDraftPayload draft, String actionId) {
        return new AssistantCard(
                cardId(),
                "CREATE_TASK",
                "发布委托：" + safeTitle(draft.title(), "新委托"),
                summaryTask(draft),
                "MEDIUM",
                List.of(),
                draft,
                Map.of(),
                new AssistantActionRef("确认发布", "CREATE_TASK", actionId, true, null, null),
                new AssistantActionRef("查看详情", "VIEW_DRAFT", null, false, Map.of("name", "task-publish"), "task")
        );
    }

    public AssistantCard cancelTask(JsonNode task, String actionId) {
        Long id = task.path("id").asLong();
        return new AssistantCard(
                cardId(),
                "DELETE_TASK",
                "确认取消委托",
                task.path("title").asText("委托") + "｜赏金 " + task.path("bountyAmount").asDouble(0) + "｜状态：" + task.path("status").asText(""),
                "HIGH",
                List.of(),
                null,
                Map.of("taskId", id, "title", task.path("title").asText("")),
                new AssistantActionRef("确认取消", "CANCEL_TASK", actionId, true, null, null),
                new AssistantActionRef("查看详情", "VIEW_DETAIL", null, false, Map.of("name", "task-detail", "params", Map.of("id", id)), null)
        );
    }

    public AssistantCard cancelTaskCandidates(List<JsonNode> tasks) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (JsonNode task : tasks) {
            Long id = task.path("id").asLong();
            items.add(Map.of(
                    "taskId", id,
                    "title", task.path("title").asText("委托"),
                    "summary", task.path("status").asText("") + "｜赏金 " + task.path("bountyAmount").asDouble(0),
                    "route", Map.of("name", "task-detail", "params", Map.of("id", id))
            ));
        }
        return new AssistantCard(cardId(), "DELETE_TASK_CANDIDATES", "没有找到完全匹配的委托", "我先列出你当前可选的委托，请选中具体要取消的一条。", "HIGH", items, null, Map.of(), null, null);
    }

    public AssistantCard courtCaseCandidates(List<JsonNode> contracts) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (JsonNode contract : contracts) {
            Long id = contract.path("id").asLong();
            items.add(Map.of(
                    "contractId", id,
                    "title", contract.path("taskTitle").asText("契约"),
                    "summary", contract.path("status").asText("") + "｜契约号 " + contract.path("contractNo").asText(""),
                    "route", Map.of("name", "contract-detail", "params", Map.of("id", id))
            ));
        }
        return new AssistantCard(cardId(), "CREATE_COURT_CASE_CANDIDATES", "没有找到完全匹配的契约", "我先列出相关契约，请选中具体要发起小法庭的那一条。", "HIGH", items, null, Map.of(), null, null);
    }

    public AssistantCard recommendTasks(List<JsonNode> tasks) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (JsonNode task : tasks) {
            Long id = task.path("id").asLong();
            items.add(Map.of(
                    "taskId", id,
                    "title", task.path("title").asText("委托"),
                    "summary", task.path("description").asText(""),
                    "bountyAmount", task.path("bountyAmount").asDouble(0),
                    "category", task.path("category").asText("OTHER"),
                    "route", Map.of("name", "task-detail", "params", Map.of("id", id))
            ));
        }
        return new AssistantCard(
                cardId(),
                "RECOMMEND_TASKS",
                "推荐委托",
                tasks.isEmpty() ? "暂时没有找到合适的可申请委托。" : "我找到了 " + tasks.size() + " 个可以看看或申请的委托。",
                "LOW",
                items,
                null,
                Map.of(),
                null,
                null
        );
    }

    public AssistantCard applyTask(JsonNode task, String actionId, Object draft) {
        Long id = task.path("id").asLong();
        return new AssistantCard(
                cardId(),
                "APPLY_TASK",
                "申请委托：" + task.path("title").asText("委托"),
                "我已整理好申请说明，确认后会提交给委托人。",
                "MEDIUM",
                List.of(),
                draft,
                Map.of("taskId", id),
                new AssistantActionRef("确认申请", "APPLY_TASK", actionId, true, null, null),
                new AssistantActionRef("查看详情", "VIEW_DETAIL", null, false, Map.of("name", "task-detail", "params", Map.of("id", id)), null)
        );
    }

    public AssistantCard createCourtCase(CourtCaseDraftPayload draft, String actionId) {
        return new AssistantCard(
                cardId(),
                "CREATE_COURT_CASE",
                "发起小法庭：" + safeTitle(draft.caseTitle(), "契约纠纷"),
                "基于契约 #" + draft.contractId() + " 的小法庭申请草稿。",
                "HIGH",
                List.of(),
                draft,
                Map.of("contractId", draft.contractId()),
                new AssistantActionRef("确认发起", "CREATE_COURT_CASE", actionId, true, null, null),
                new AssistantActionRef("查看详情", "VIEW_DRAFT", null, false, Map.of("name", "court-create"), "court")
        );
    }

    private String summaryTask(TaskDraftPayload draft) {
        return safeTitle(draft.description(), "委托草稿") + "｜分类 " + draft.category() + "｜赏金 " + draft.bountyAmount();
    }

    private String safeTitle(String text, String fallback) {
        if (text == null || text.isBlank()) {
            return fallback;
        }
        return text.length() > 40 ? text.substring(0, 40) + "…" : text;
    }

    private String cardId() {
        return "card_" + UUID.randomUUID().toString().replace("-", "");
    }
}
