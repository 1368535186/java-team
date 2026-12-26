package com.myagent.agent;

/**
 * 负责人分派的一条任务草稿。
 *
 * @param role        REQUIREMENT / PRODUCT / BACKEND / FRONTEND / TEST
 * @param title       任务标题
 * @param instruction 分派说明
 */
public record PlannedTaskDraft(String role, String title, String instruction) {
}
