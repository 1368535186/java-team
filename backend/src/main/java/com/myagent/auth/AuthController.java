package com.myagent.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * 研发工程师登录与退出接口。
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    /** 登录鉴权服务。 */
    private final AuthService authService;

    /**
     * 注入登录鉴权服务。
     *
     * @param authService 登录鉴权服务
     */
    public AuthController(AuthService authService) {
        // 保存鉴权服务，登录和退出都转给它处理。
        this.authService = authService;
    }

    /**
     * 校验账号密码。成功后返回 Sa-Token 令牌和显示名。
     *
     * @param request 登录名和密码
     * @return 令牌和展示名
     */
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        // 登录失败统一返回 401，不区分账号不存在还是密码错误。
        return authService.login(request.username(), request.password())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "账号或密码错误"));
    }

    /**
     * 注销当前会话。原令牌立即失效。
     */
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout() {
        // 退出依赖请求头里的当前令牌，由 Sa-Token 从 Valkey 删除会话。
        authService.logout();
    }

    /**
     * 登录请求体。
     *
     * @param username 登录名
     * @param password 明文密码，仅在本次请求中使用
     */
    public record LoginRequest(@NotBlank String username, @NotBlank String password) {
    }

    /**
     * 登录成功响应。
     *
     * @param token       Sa-Token 令牌，后续请求放在 Authorization: Bearer 中
     * @param displayName 工程师展示名
     */
    public record LoginResponse(String token, String displayName) {
    }
}
