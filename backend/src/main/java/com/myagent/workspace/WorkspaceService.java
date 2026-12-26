package com.myagent.workspace;

import com.myagent.ProjectPaths;
import com.myagent.repository.po.RepositoryBindingPO;
import com.myagent.request.po.DevelopmentRequestPO;
import com.myagent.workspace.mapper.WorkspaceSnapshotMapper;
import com.myagent.workspace.po.WorkspaceSnapshotPO;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * 为改代码请求创建独立 worktree 和工作分支。主工作区保持不动。
 */
@Service
public class WorkspaceService {

    /** 工作区快照表访问。 */
    private final WorkspaceSnapshotMapper workspaceSnapshotMapper;

    /**
     * 注入工作区快照 Mapper。
     *
     * @param workspaceSnapshotMapper 工作区快照表访问
     */
    public WorkspaceService(WorkspaceSnapshotMapper workspaceSnapshotMapper) {
        // 保存工作区快照表访问。
        this.workspaceSnapshotMapper = workspaceSnapshotMapper;
    }

    /**
     * 从默认分支创建工作分支和 worktree。
     *
     * @param request    研发请求
     * @param repository 目标仓库
     * @return 工作区快照
     */
    public WorkspaceSnapshotPO create(DevelopmentRequestPO request, RepositoryBindingPO repository) {
        try {
            // 仓库路径相对项目根目录，后端在 backend/ 启动时也能找到示例仓库。
            Path repoPath = ProjectPaths.resolve(repository.getLocalPath());
            // 示例仓库必须已经是 Git 仓库。
            if (!Files.isDirectory(repoPath.resolve(".git")) && !Files.isRegularFile(repoPath.resolve(".git"))) {
                throw new IllegalStateException("目标仓库还不是 Git 仓库");
            }
            // 工作分支名使用请求短 ID，避免直接改主分支。
            String shortId = request.getId().toString().substring(0, 8);
            String workBranch = "req/" + shortId;
            // 工作区放在项目根目录的 .worktrees 下，和 frontend、samples 并列。
            Path worktreePath = ProjectPaths.resolve(".worktrees").resolve(request.getId().toString());
            Files.createDirectories(worktreePath.getParent());
            // 读取默认分支当前提交，作为工作分支起点。
            String baseCommit = git(repoPath, "rev-parse", repository.getDefaultBranch()).trim();
            // 创建独立 worktree，主工作区保持不动。
            git(repoPath, "worktree", "add", "-b", workBranch, worktreePath.toString(), repository.getDefaultBranch());
            // 记下工作区快照。
            WorkspaceSnapshotPO snapshot = new WorkspaceSnapshotPO();
            snapshot.setId(UUID.randomUUID());
            snapshot.setRequestId(request.getId());
            snapshot.setWorktreePath(worktreePath.toString());
            snapshot.setWorkBranch(workBranch);
            snapshot.setBaseCommit(baseCommit);
            snapshot.setHeadCommit(baseCommit);
            snapshot.setPushed(false);
            snapshot.setCreatedAt(OffsetDateTime.now());
            snapshot.setUpdatedAt(OffsetDateTime.now());
            workspaceSnapshotMapper.insert(snapshot);
            return snapshot;
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("创建工作分支失败", ex);
        }
    }

    /**
     * 在指定目录执行 Git 命令。
     *
     * @param repoPath 仓库路径
     * @param args     Git 参数
     * @return 标准输出
     */
    String git(Path repoPath, String... args) throws Exception {
        // 组装 git 命令，工作目录限定在目标仓库或 worktree。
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
