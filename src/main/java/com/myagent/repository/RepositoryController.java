package com.myagent.repository;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * 可协作仓库列表。当前种子数据里有示例仓库「示例事项列表」。
 */
@RestController
@RequestMapping("/api/v1/repositories")
public class RepositoryController {

    /** 仓库查询服务。 */
    private final RepositoryService repositoryService;

    /**
     * 注入仓库查询服务。
     *
     * @param repositoryService 仓库查询服务
     */
    public RepositoryController(RepositoryService repositoryService) {
        // 保存仓库查询服务。
        this.repositoryService = repositoryService;
    }

    /**
     * 返回全部可协作仓库。
     *
     * @return 仓库列表
     */
    @GetMapping
    public List<RepositoryResponse> list() {
        // 列表查询交给服务层，控制器只负责转发。
        return repositoryService.list();
    }

    /**
     * 仓库列表项。
     *
     * @param id            仓库绑定 ID，提交研发请求时使用
     * @param name          仓库显示名
     * @param sourceType    SAMPLE 或 LOCAL
     * @param defaultBranch 默认分支
     */
    public record RepositoryResponse(UUID id, String name, String sourceType, String defaultBranch) {
    }
}
