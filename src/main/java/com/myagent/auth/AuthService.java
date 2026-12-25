package com.myagent.auth;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.myagent.auth.mapper.EngineerAccountMapper;
import com.myagent.auth.po.EngineerAccountPO;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * 登录鉴权。账号密码查 {@code engineer_account}，会话交给 Sa-Token 写入 Valkey。
 */
@Service
public class AuthService {

    /** 工程师账号表访问。 */
    private final EngineerAccountMapper engineerAccountMapper;
    /** 与种子数据相同的 bcrypt 校验器，可核对 $2a$ 哈希。 */
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    /**
     * 注入工程师账号 Mapper。
     *
     * @param engineerAccountMapper 工程师账号表访问
     */
    public AuthService(EngineerAccountMapper engineerAccountMapper) {
        // 保存账号表访问，登录时按用户名查询。
        this.engineerAccountMapper = engineerAccountMapper;
    }

    /**
     * 按用户名查找工程师账号。账号不存在、已停用或密码不匹配时返回空。
     * 通过后用工程师 ID 登录，令牌由 Sa-Token 生成。
     *
     * @param username 登录名
     * @param password 明文密码
     * @return 登录成功时的令牌和展示名；失败时为空
     */
    public Optional<AuthController.LoginResponse> login(String username, String password) {
        // 按登录名精确查找账号。
        EngineerAccountPO account = engineerAccountMapper.selectOne(
                Wrappers.lambdaQuery(EngineerAccountPO.class)
                        .eq(EngineerAccountPO::getUsername, username)
        );
        // 账号不存在时直接失败，不创建会话。
        if (account == null) {
            // 找不到账号时返回空，由控制器转成 401。
            return Optional.empty();
        }
        // 停用账号和密码错误对外都表现为登录失败，避免泄露账号是否存在。
        if (!"ACTIVE".equals(account.getStatus()) || !passwordEncoder.matches(password, account.getPasswordHash())) {
            // 状态或密码不通过时同样返回空，不创建会话。
            return Optional.empty();
        }
        // 用工程师 ID 作为 Sa-Token 的 loginId，会话写入 Valkey。
        StpUtil.login(account.getId().toString());
        // 把令牌和展示名返回给调用方，后续请求带上该令牌。
        return Optional.of(new AuthController.LoginResponse(StpUtil.getTokenValue(), account.getDisplayName()));
    }

    /**
     * 注销当前登录会话，Sa-Token 会从 Valkey 删除对应令牌。
     */
    public void logout() {
        // 注销当前请求上下文中的登录态。
        StpUtil.logout();
    }
}
