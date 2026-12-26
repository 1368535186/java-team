package com.myagent.agent;

/**
 * 角色执行结果。
 *
 * @param artifactType 产物类型
 * @param title        产物标题
 * @param contentMd    中文 Markdown 正文
 */
public record RoleResult(String artifactType, String title, String contentMd) {
}
