package com.myagent.auth;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.myagent.auth.mapper.EngineerAccountMapper;
import com.myagent.auth.po.EngineerAccountPO;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class AuthService {

    private final EngineerAccountMapper engineerAccountMapper;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public AuthService(EngineerAccountMapper engineerAccountMapper) {
        this.engineerAccountMapper = engineerAccountMapper;
    }

    public Optional<AuthController.LoginResponse> login(String username, String password) {
        EngineerAccountPO account = engineerAccountMapper.selectOne(
                Wrappers.lambdaQuery(EngineerAccountPO.class)
                        .eq(EngineerAccountPO::getUsername, username)
        );
        if (account == null) {
            return Optional.empty();
        }
        if (!"ACTIVE".equals(account.getStatus()) || !passwordEncoder.matches(password, account.getPasswordHash())) {
            return Optional.empty();
        }
        StpUtil.login(account.getId().toString());
        return Optional.of(new AuthController.LoginResponse(StpUtil.getTokenValue(), account.getDisplayName()));
    }

    public void logout() {
        StpUtil.logout();
    }
}
