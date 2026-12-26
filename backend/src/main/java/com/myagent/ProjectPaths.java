package com.myagent;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 解析仓库根目录。后端可以在 {@code backend/} 启动，示例仓库和工作区仍放在根目录。
 */
public final class ProjectPaths {

    /**
     * 工具类不允许实例化。
     */
    private ProjectPaths() {
    }

    /**
     * 找到同时包含示例仓库的项目根目录。
     *
     * @return 项目根目录的绝对路径
     */
    public static Path root() {
        // 先看当前工作目录是不是项目根目录。
        Path cwd = Path.of("").toAbsolutePath().normalize();
        // Docker 或从根目录启动时，示例仓库就在当前目录下。
        if (Files.isDirectory(cwd.resolve("samples"))) {
            return cwd;
        }
        // 从 backend/ 启动时，示例仓库在上一级。
        Path parent = cwd.getParent();
        if (parent != null && Files.isDirectory(parent.resolve("samples"))) {
            return parent;
        }
        // 找不到示例目录时，退回当前工作目录。
        return cwd;
    }

    /**
     * 把相对项目根目录的路径解析成绝对路径。
     *
     * @param relative 相对项目根目录的路径
     * @return 绝对路径
     */
    public static Path resolve(String relative) {
        // 统一从项目根目录拼接，避免 backend 工作目录把路径算错。
        return root().resolve(relative).normalize();
    }
}
