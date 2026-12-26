package com.myagent.git;

import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

/**
 * 只在工作分支做本地提交和查看 diff。默认不推远程，也不合并主分支。
 */
@Service
public class GitService {

    /**
     * 把工作区改动提交到当前工作分支。
     *
     * @param worktreePath 工作区路径
     * @param message      提交说明
     * @return 提交后的 HEAD
     */
    public String commit(String worktreePath, String message) {
        try {
            Path worktree = Path.of(worktreePath);
            // 只暂存当前工作区改动。
            git(worktree, "add", "-A");
            // 没有改动时保持当前提交，避免空提交失败。
            String porcelain = git(worktree, "status", "--porcelain").trim();
            if (porcelain.isBlank()) {
                return git(worktree, "rev-parse", "HEAD").trim();
            }
            // 使用命令行身份提交，不改 Git 配置。
            git(worktree,
                    "-c", "user.name=myagent",
                    "-c", "user.email=myagent@local",
                    "commit", "-m", message);
            // 返回提交后的 HEAD。
            return git(worktree, "rev-parse", "HEAD").trim();
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("工作分支提交失败", ex);
        }
    }

    /**
     * 读取工作区相对起点的 diff。
     *
     * @param worktreePath 工作区路径
     * @param baseCommit   起点提交
     * @return unified diff
     */
    public String diff(String worktreePath, String baseCommit) {
        try {
            // 对比起点提交和当前工作区，包含尚未提交的改动。
            return git(Path.of(worktreePath), "diff", baseCommit);
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("读取 diff 失败", ex);
        }
    }

    /**
     * 在指定目录执行 Git 命令。
     *
     * @param repoPath 仓库或工作区路径
     * @param args     Git 参数
     * @return 标准输出
     */
    private String git(Path repoPath, String... args) throws Exception {
        // 组装 git 命令，工作目录限定在目标工作区。
        String[] command = new String[args.length + 1];
        command[0] = "git";
        System.arraycopy(args, 0, command, 1, args.length);
        Process process = new ProcessBuilder(command)
                .directory(repoPath.toFile())
                .redirectErrorStream(true)
                .start();
        String output;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            output = reader.lines().reduce("", (left, right) -> left + right + "\n");
        }
        int exit = process.waitFor();
        // Git 失败时把输出带回，便于排查。
        if (exit != 0) {
            throw new IllegalStateException("Git 命令失败：" + output);
        }
        return output;
    }
}
