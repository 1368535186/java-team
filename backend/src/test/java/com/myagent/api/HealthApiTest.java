package com.myagent.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 健康检查接口测试。走真实 Spring 上下文和数据库。
 */
@SpringBootTest
@AutoConfigureMockMvc
class HealthApiTest {

    /** 模拟 HTTP 调用，不启动真实端口。 */
    @Autowired
    private MockMvc mockMvc;

    /**
     * 应用和数据库都可用时，健康检查返回 UP。
     */
    @Test
    void healthReportsApplicationAndDatabaseAvailable() throws Exception {
        // 健康检查不需要登录。
        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                // 整体状态、应用状态、数据库状态都应是 UP。
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.application").value("UP"))
                .andExpect(jsonPath("$.database").value("UP"))
                // Docker 可用性也要暴露出来，方便判断测试执行环境。
                .andExpect(jsonPath("$.docker").value("UP"));
    }
}
