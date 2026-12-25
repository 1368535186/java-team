package com.myagent.agent;

import java.util.List;

/**
 * 负责人对一次研发请求的规划结果。
 *
 * @param mode              DIRECT_ANSWER、TASK_PLAN 或 ASK_ENGINEER
 * @param summary           计划说明
 * @param answerMd          直接回答的中文 Markdown；其他模式可空
 * @param question          向工程师追问的问题；不追问时为空
 * @param tasks             分派任务；直接回答或追问时可空
 * @param needsCodeChange   本次是否改代码
 * @param confirmWhenNeeded 负责人是否计划在必要时发起确认
 */
public record LeadDecision(
        String mode,
        String summary,
        String answerMd,
        String question,
        List<PlannedTaskDraft> tasks,
        boolean needsCodeChange,
        boolean confirmWhenNeeded
) {

    /** 直接回答。 */
    public static final String DIRECT_ANSWER = "DIRECT_ANSWER";
    /** 分派任务。 */
    public static final String TASK_PLAN = "TASK_PLAN";
    /** 信息不足，向工程师追问。 */
    public static final String ASK_ENGINEER = "ASK_ENGINEER";

    /**
     * 构造直接回答结果。
     *
     * @param summary  计划说明
     * @param answerMd 中文回答
     * @return 规划结果
     */
    public static LeadDecision directAnswer(String summary, String answerMd) {
        // 直接回答不分派任务，也不改代码。
        return new LeadDecision(DIRECT_ANSWER, summary, answerMd, null, List.of(), false, false);
    }

    /**
     * 构造任务计划结果。
     *
     * @param summary         计划说明
     * @param tasks           分派任务
     * @param needsCodeChange 是否改代码
     * @return 规划结果
     */
    public static LeadDecision taskPlan(String summary, List<PlannedTaskDraft> tasks, boolean needsCodeChange) {
        // 默认任务计划先不发起确认。
        return taskPlan(summary, tasks, needsCodeChange, false);
    }

    /**
     * 构造任务计划结果，并可声明是否需要确认。
     *
     * @param summary           计划说明
     * @param tasks             分派任务
     * @param needsCodeChange   是否改代码
     * @param confirmWhenNeeded 是否在必要时发起确认
     * @return 规划结果
     */
    public static LeadDecision taskPlan(
            String summary,
            List<PlannedTaskDraft> tasks,
            boolean needsCodeChange,
            boolean confirmWhenNeeded
    ) {
        // 任务计划带上本次真正需要的角色，以及是否需要确认。
        return new LeadDecision(
                TASK_PLAN,
                summary,
                null,
                null,
                tasks == null ? List.of() : tasks,
                needsCodeChange,
                confirmWhenNeeded
        );
    }

    /**
     * 构造追问结果。
     *
     * @param question 向工程师提出的问题
     * @return 规划结果
     */
    public static LeadDecision askEngineer(String question) {
        // 追问时先不落任务计划。
        return new LeadDecision(ASK_ENGINEER, "信息不足，需要工程师补充", null, question, List.of(), false, false);
    }
}
