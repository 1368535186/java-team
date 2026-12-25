package com.myagent.agent;

/**
 * 负责人对一次研发请求的规划结果。
 *
 * @param mode     DIRECT_ANSWER 或 TASK_PLAN
 * @param summary  计划说明
 * @param answerMd 直接回答的中文 Markdown；任务计划时可空
 */
public record LeadDecision(String mode, String summary, String answerMd) {

    /** 直接回答。 */
    public static final String DIRECT_ANSWER = "DIRECT_ANSWER";
    /** 分派任务。本工单只规划，不执行任务。 */
    public static final String TASK_PLAN = "TASK_PLAN";
}
