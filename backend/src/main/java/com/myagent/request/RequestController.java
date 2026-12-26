package com.myagent.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * 研发请求的提交、列表、详情和取消。
 */
@RestController
@RequestMapping("/api/v1/requests")
public class RequestController {

    /** 研发请求应用服务。 */
    private final RequestAppService requestAppService;

    /**
     * 注入研发请求应用服务。
     *
     * @param requestAppService 研发请求应用服务
     */
    public RequestController(RequestAppService requestAppService) {
        // 保存服务引用，后续接口都转给它处理。
        this.requestAppService = requestAppService;
    }

    /**
     * 提交一条研发请求。已有未结束请求时返回 409。
     *
     * @param request 仓库、标题和原始说明
     * @return 新建的研发请求
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RequestResponse submit(@Valid @RequestBody SubmitRequest request) {
        // 提交逻辑由应用服务完成，包括仓库校验和全局锁。
        return requestAppService.submit(request);
    }

    /**
     * 当前工程师的研发请求列表，新的在前。
     *
     * @return 研发请求列表
     */
    @GetMapping
    public List<RequestResponse> list() {
        // 列表只返回当前登录工程师自己的请求。
        return requestAppService.list();
    }

    /**
     * 研发请求详情，包含当前状态和可执行动作。
     *
     * @param id 研发请求 ID
     * @return 详情
     */
    @GetMapping("/{id}")
    public RequestDetailResponse detail(@PathVariable UUID id) {
        // 详情校验请求归属，并返回当前可执行动作。
        return requestAppService.detail(id);
    }

    /**
     * 返回当前请求工作区相对起点的 diff。
     *
     * @param id 研发请求 ID
     * @return 当前 diff
     */
    @GetMapping("/{id}/diff")
    public DiffResponse diff(@PathVariable UUID id) {
        // diff 查询交给应用服务，并校验请求归属。
        return requestAppService.diff(id);
    }

    /**
     * 取消尚未结束的研发请求。取消后可以再提交下一条。
     *
     * @param id 研发请求 ID
     * @return 取消后的研发请求
     */
    @PostMapping("/{id}/cancel")
    public RequestResponse cancel(@PathVariable UUID id) {
        // 取消会把请求置为 CANCELLED，并释放全局锁。
        return requestAppService.cancel(id);
    }

    /**
     * 回答负责人的补充提问。回答后负责人会重新规划。
     *
     * @param id      研发请求 ID
     * @param request 补充回答
     * @return 回答后的研发请求
     */
    @PostMapping("/{id}/reply")
    public RequestResponse reply(@PathVariable UUID id, @Valid @RequestBody ReplyRequest request) {
        // 补充回答交给应用服务，随后异步重规划。
        return requestAppService.reply(id, request);
    }

    /**
     * 确认通过负责人发起的确认。可附带改稿正文。
     *
     * @param id      研发请求 ID
     * @param request 确认说明，可空
     * @return 确认后的研发请求
     */
    @PostMapping("/{id}/confirm")
    public RequestResponse confirm(@PathVariable UUID id, @RequestBody(required = false) ConfirmRequest request) {
        // 确认交给应用服务处理。
        return requestAppService.confirm(id, request == null ? new ConfirmRequest(null, null) : request);
    }

    /**
     * 退回负责人发起的确认，并留下原因。
     *
     * @param id      研发请求 ID
     * @param request 退回原因
     * @return 退回后的研发请求
     */
    @PostMapping("/{id}/reject-confirm")
    public RequestResponse rejectConfirm(@PathVariable UUID id, @Valid @RequestBody RejectConfirmRequest request) {
        // 退回交给应用服务处理。
        return requestAppService.rejectConfirm(id, request);
    }

    /**
     * 提交研发请求的请求体。
     *
     * @param repositoryId 目标仓库绑定 ID
     * @param title        请求标题
     * @param rawRequest   工程师提交的原始说明
     */
    public record SubmitRequest(
            @NotNull UUID repositoryId,
            @NotBlank String title,
            @NotBlank String rawRequest
    ) {
    }

    /**
     * 回答负责人补充提问的请求体。
     *
     * @param answer 工程师补充回答
     */
    public record ReplyRequest(
            @NotBlank String answer
    ) {
    }

    /**
     * 确认或改稿确认的请求体。
     *
     * @param comment          备注，可空
     * @param editedContentMd  工程师改稿后的正文，可空
     */
    public record ConfirmRequest(
            String comment,
            String editedContentMd
    ) {
    }

    /**
     * 退回确认的请求体。
     *
     * @param comment 退回原因
     */
    public record RejectConfirmRequest(
            @NotBlank String comment
    ) {
    }

    /**
     * 研发请求列表项和提交/取消后的响应。
     *
     * @param id           研发请求 ID
     * @param repositoryId 目标仓库绑定 ID
     * @param title        请求标题
     * @param rawRequest   原始说明
     * @param status       当前状态
     */
    public record RequestResponse(
            UUID id,
            UUID repositoryId,
            String title,
            String rawRequest,
            String status
    ) {
    }

    /**
     * 研发请求详情。
     *
     * @param id               研发请求 ID
     * @param repositoryId     目标仓库绑定 ID
     * @param title            请求标题
     * @param rawRequest       原始说明
     * @param status           当前状态
     * @param availableActions 当前可执行动作，未结束时包含 CANCEL
     * @param workBranch       工作分支，直接回答时为空
     * @param directAnswer     负责人直接回答，尚未作答时为空
     * @param testStatus       最近一次测试状态，尚未执行时为空
     */
    public record RequestDetailResponse(
            UUID id,
            UUID repositoryId,
            String title,
            String rawRequest,
            String status,
            List<String> availableActions,
            String workBranch,
            String directAnswer,
            String testStatus
    ) {
    }

    /**
     * 当前代码改动。
     *
     * @param diff unified diff 正文
     */
    public record DiffResponse(String diff) {
    }
}
