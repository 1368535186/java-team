package com.myagent.memory;

import com.myagent.request.RequestAppService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 当前工程师的正式记忆查询。
 */
@RestController
@RequestMapping("/api/v1/memories")
public class MemoryController {

    /** 研发请求应用服务，负责查出当前工程师记忆。 */
    private final RequestAppService requestAppService;

    /**
     * 注入研发请求应用服务。
     *
     * @param requestAppService 研发请求应用服务
     */
    public MemoryController(RequestAppService requestAppService) {
        // 保存请求服务，记忆查询按当前登录工程师过滤。
        this.requestAppService = requestAppService;
    }

    /**
     * 返回当前工程师的正式记忆。
     *
     * @return 记忆列表
     */
    @GetMapping
    public List<MemoryResponse> list() {
        // 查询交给应用服务。
        return requestAppService.memories();
    }

    /**
     * 正式记忆列表项。
     *
     * @param id               记忆主键
     * @param requestId        来源请求
     * @param memoryType       记忆类型
     * @param content          记忆正文
     * @param sourceArtifactId 来源产物
     * @param createdAt        创建时间
     */
    public record MemoryResponse(
            UUID id,
            UUID requestId,
            String memoryType,
            String content,
            UUID sourceArtifactId,
            OffsetDateTime createdAt
    ) {
    }
}
