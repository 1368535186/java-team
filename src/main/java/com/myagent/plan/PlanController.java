package com.myagent.plan;

import com.myagent.request.RequestAppService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * 当前负责人计划与分派任务查询。
 */
@RestController
@RequestMapping("/api/v1/requests")
public class PlanController {

    /** 研发请求应用服务，负责校验归属并查出当前计划。 */
    private final RequestAppService requestAppService;

    /**
     * 注入研发请求应用服务。
     *
     * @param requestAppService 研发请求应用服务
     */
    public PlanController(RequestAppService requestAppService) {
        // 保存请求服务，查询前先确认请求属于当前工程师。
        this.requestAppService = requestAppService;
    }

    /**
     * 返回当前有效的负责人计划和任务。
     *
     * @param id 研发请求 ID
     * @return 当前计划
     */
    @GetMapping("/{id}/plan")
    public PlanResponse current(@PathVariable UUID id) {
        // 查询交给应用服务，控制器只负责转发。
        return requestAppService.currentPlan(id);
    }

    /**
     * 当前负责人计划。
     *
     * @param id              计划主键
     * @param versionNo       计划版本
     * @param mode            计划模式
     * @param summary         计划说明
     * @param needsCodeChange 是否改代码
     * @param status          计划状态
     * @param tasks           分派任务
     */
    public record PlanResponse(
            UUID id,
            Integer versionNo,
            String mode,
            String summary,
            Boolean needsCodeChange,
            String status,
            List<TaskResponse> tasks
    ) {
    }

    /**
     * 分派任务。
     *
     * @param id          任务主键
     * @param role        角色
     * @param title       标题
     * @param instruction 分派说明
     * @param status      任务状态
     * @param sortNo      顺序
     */
    public record TaskResponse(
            UUID id,
            String role,
            String title,
            String instruction,
            String status,
            Integer sortNo
    ) {
    }
}
