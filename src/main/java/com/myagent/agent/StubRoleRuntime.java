package com.myagent.agent;

import com.myagent.plan.po.PlannedTaskPO;
import com.myagent.repository.po.RepositoryBindingPO;
import com.myagent.request.po.DevelopmentRequestPO;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 测试用角色替身。按角色返回固定中文产物，避免测试依赖真实模型。
 */
@Component
@ConditionalOnProperty(name = "myagent.lead.runtime", havingValue = "stub")
public class StubRoleRuntime implements RoleRuntime {

    /**
     * 按角色给出可控中文产物。
     *
     * @param request          研发请求
     * @param repository       目标仓库
     * @param task             分派任务
     * @param currentArtifacts 当前已有产物摘要
     * @param memorySummary    已确认记忆摘要
     * @param knowledgeSummary 仓库文档检索摘要
     * @return 角色产物
     */
    @Override
    public RoleResult execute(
            DevelopmentRequestPO request,
            RepositoryBindingPO repository,
            PlannedTaskPO task,
            String currentArtifacts,
            String memorySummary,
            String knowledgeSummary
    ) {
        // 需求角色产出中文需求澄清。
        if ("REQUIREMENT".equals(task.getRole())) {
            return new RoleResult(
                    "REQUIREMENT_CLARIFICATION",
                    "需求澄清",
                    "目标：给示例事项列表增加按状态筛选。验收：能按状态看到对应事项。"
            );
        }
        // 产品角色产出中文产品方案。
        if ("PRODUCT".equals(task.getRole())) {
            return new RoleResult(
                    "PRODUCT_PLAN",
                    "产品方案",
                    "列表页增加状态筛选，默认展示全部事项，选择状态后只显示对应事项。"
            );
        }
        // 后端角色只在请求工作区改示例查询接口。
        if ("BACKEND".equals(task.getRole())) {
            return changeBackendInWorktree(request);
        }
        // 前端角色只在请求工作区改示例列表页。
        if ("FRONTEND".equals(task.getRole())) {
            return changeFrontendInWorktree(request);
        }
        // 测试角色给出中文测试说明，真正的通过或失败由执行服务判定。
        if ("TEST".equals(task.getRole())) {
            return new RoleResult(
                    "TEST_REPORT",
                    "测试报告",
                    "已在请求工作区执行验证。测试未通过时不得提交工作分支。"
            );
        }
        // 未识别的角色直接失败，避免静默跳过。
        throw new IllegalStateException("当前工单不执行角色：" + task.getRole());
    }

    /**
     * 在工作区修改示例查询接口，主工作区保持不动。
     *
     * @param request 研发请求
     * @return 后端改动说明
     */
    private RoleResult changeBackendInWorktree(DevelopmentRequestPO request) {
        try {
            // 没有工作区时不能改代码。
            if (request.getWorktreePath() == null || request.getWorktreePath().isBlank()) {
                throw new IllegalStateException("工作区尚未创建，不能改代码");
            }
            // 只改工作区里的示例查询接口。
            Path file = Path.of(request.getWorktreePath(), "src/main/java/demo/ItemQuery.java");
            String original = Files.readString(file);
            // 给查询结果加上筛选说明，形成可观察的代码改动。
            String updated = original.replace("核对接口", "按状态筛选事项");
            Files.writeString(file, updated);
            // 返回中文后端改动说明。
            return new RoleResult(
                    "BACKEND_CHANGE",
                    "后端改动",
                    "已在工作分支修改示例事项查询接口，主工作区未改动。"
            );
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("后端角色改代码失败", ex);
        }
    }

    /**
     * 在工作区修改示例列表页，主工作区保持不动。
     *
     * @param request 研发请求
     * @return 前端改动说明
     */
    private RoleResult changeFrontendInWorktree(DevelopmentRequestPO request) {
        try {
            // 没有工作区时不能改页面。
            if (request.getWorktreePath() == null || request.getWorktreePath().isBlank()) {
                throw new IllegalStateException("工作区尚未创建，不能改页面");
            }
            // 只改工作区里的示例列表页。
            Path file = Path.of(request.getWorktreePath(), "web/index.html");
            // 读出工作区当前页面内容。
            String original = Files.readString(file);
            // 把“全部事项”改成按状态筛选，形成可观察的页面改动。
            String updated = original.replace("全部事项", "按状态筛选");
            Files.writeString(file, updated);
            // 返回中文前端改动说明。
            return new RoleResult(
                    "FRONTEND_CHANGE",
                    "前端改动",
                    "已在工作分支修改示例事项列表页，主工作区未改动。"
            );
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("前端角色改页面失败", ex);
        }
    }
}
