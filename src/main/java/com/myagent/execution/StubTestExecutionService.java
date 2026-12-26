package com.myagent.execution;

import com.myagent.execution.mapper.TestExecutionMapper;
import com.myagent.execution.po.TestExecutionPO;
import com.myagent.request.po.DevelopmentRequestPO;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * 测试用执行替身。按请求原文决定通过或失败，避免测试依赖 Docker。
 */
@Service
@ConditionalOnProperty(name = "myagent.lead.runtime", havingValue = "stub")
public class StubTestExecutionService implements TestExecutionService {

    /** 测试执行表访问。 */
    private final TestExecutionMapper testExecutionMapper;

    /**
     * 注入测试执行 Mapper。
     *
     * @param testExecutionMapper 测试执行表访问
     */
    public StubTestExecutionService(TestExecutionMapper testExecutionMapper) {
        // 保存测试执行表访问。
        this.testExecutionMapper = testExecutionMapper;
    }

    /**
     * 按请求原文给出可控测试结果。
     *
     * @param request 研发请求
     * @return 测试是否通过
     */
    @Override
    public boolean run(DevelopmentRequestPO request) {
        String raw = request.getRawRequest() == null ? "" : request.getRawRequest();
        // 测试约定：原文包含“测试失败”时，本次验证不通过。
        boolean passed = !raw.contains("测试失败");
        // 记下本次替身测试结果。
        TestExecutionPO execution = new TestExecutionPO();
        execution.setId(UUID.randomUUID());
        execution.setRequestId(request.getId());
        execution.setCommand("stub-test");
        execution.setStatus(passed ? "PASSED" : "FAILED");
        execution.setExitCode(passed ? 0 : 1);
        execution.setLogExcerpt(passed ? "替身测试通过" : "替身测试失败");
        execution.setStartedAt(OffsetDateTime.now());
        execution.setFinishedAt(OffsetDateTime.now());
        testExecutionMapper.insert(execution);
        return passed;
    }
}
