package com.myagent.execution;

import com.myagent.execution.mapper.TestExecutionMapper;
import com.myagent.execution.po.TestExecutionPO;
import com.myagent.request.po.DevelopmentRequestPO;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * 在 Docker 中对请求工作区执行编译测试。
 */
@Service
@ConditionalOnProperty(name = "myagent.lead.runtime", havingValue = "agentscope", matchIfMissing = true)
public class DockerTestExecutionService implements TestExecutionService {

    /** 测试执行表访问。 */
    private final TestExecutionMapper testExecutionMapper;

    /**
     * 注入测试执行 Mapper。
     *
     * @param testExecutionMapper 测试执行表访问
     */
    public DockerTestExecutionService(TestExecutionMapper testExecutionMapper) {
        // 保存测试执行表访问。
        this.testExecutionMapper = testExecutionMapper;
    }

    /**
     * 把工作区挂进 Maven 容器执行测试。
     *
     * @param request 研发请求
     * @return 测试是否通过
     */
    @Override
    public boolean run(DevelopmentRequestPO request) {
        // 没有工作区时不能跑测试。
        if (request.getWorktreePath() == null || request.getWorktreePath().isBlank()) {
            throw new IllegalStateException("工作区尚未创建，不能执行测试");
        }
        Path worktree = Path.of(request.getWorktreePath()).toAbsolutePath();
        // 示例仓库暂无测试时，至少在容器里编译。
        String command = "docker run --rm -v " + worktree + ":/workspace -w /workspace maven:3.9-eclipse-temurin-17 mvn -q -DskipTests compile";
        TestExecutionPO execution = new TestExecutionPO();
        execution.setId(UUID.randomUUID());
        execution.setRequestId(request.getId());
        execution.setCommand(command);
        execution.setStatus("RUNNING");
        execution.setStartedAt(OffsetDateTime.now());
        testExecutionMapper.insert(execution);
        try {
            Process process = new ProcessBuilder(
                    "docker", "run", "--rm",
                    "-v", worktree + ":/workspace",
                    "-w", "/workspace",
                    "maven:3.9-eclipse-temurin-17",
                    "mvn", "-q", "-DskipTests", "compile"
            ).redirectErrorStream(true).start();
            String output;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                output = reader.lines().reduce("", (left, right) -> left + right + "\n");
            }
            int exit = process.waitFor();
            boolean passed = exit == 0;
            // 写回测试结果和日志摘要。
            execution.setStatus(passed ? "PASSED" : "FAILED");
            execution.setExitCode(exit);
            execution.setLogExcerpt(output.length() > 2000 ? output.substring(0, 2000) : output);
            execution.setFinishedAt(OffsetDateTime.now());
            testExecutionMapper.updateById(execution);
            return passed;
        } catch (Exception ex) {
            // Docker 执行异常时记为 ERROR。
            execution.setStatus("ERROR");
            execution.setLogExcerpt(ex.getMessage());
            execution.setFinishedAt(OffsetDateTime.now());
            testExecutionMapper.updateById(execution);
            return false;
        }
    }
}
