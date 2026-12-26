package com.myagent.artifact;

import com.myagent.request.RequestAppService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 研发请求的产物查询。
 */
@RestController
@RequestMapping("/api/v1/requests")
public class ArtifactController {

    /** 研发请求应用服务，负责校验归属并查出产物。 */
    private final RequestAppService requestAppService;

    /**
     * 注入研发请求应用服务。
     *
     * @param requestAppService 研发请求应用服务
     */
    public ArtifactController(RequestAppService requestAppService) {
        // 保存请求服务，查询前先确认请求属于当前工程师。
        this.requestAppService = requestAppService;
    }

    /**
     * 返回指定研发请求的产物列表。
     *
     * @param id 研发请求 ID
     * @return 产物列表
     */
    @GetMapping("/{id}/artifacts")
    public List<ArtifactResponse> list(@PathVariable UUID id) {
        // 查询交给应用服务，控制器只负责转发。
        return requestAppService.artifacts(id);
    }

    /**
     * 产物列表项。
     *
     * @param id           产物主键
     * @param artifactType 产物类型
     * @param versionNo    版本号
     * @param status       产物状态
     * @param title        标题
     * @param contentMd    Markdown 正文
     * @param createdAt    创建时间
     */
    public record ArtifactResponse(
            UUID id,
            String artifactType,
            Integer versionNo,
            String status,
            String title,
            String contentMd,
            OffsetDateTime createdAt
    ) {
    }
}
