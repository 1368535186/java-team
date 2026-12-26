package com.myagent.sample;

import com.myagent.ProjectPaths;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 本地查看示例仓库当前列表页。事项数据只存在示例仓库，不进入应用库。
 */
@RestController
public class SamplePageController {

    /**
     * 返回示例仓库主工作区的列表页，方便 IDEA 启动后直接打开。
     *
     * @return 示例列表页 HTML
     */
    @GetMapping(value = "/sample/item-list", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> itemListPage() throws Exception {
        // 示例页面放在示例仓库里，不写入应用数据库。
        Path page = ProjectPaths.resolve("samples/item-list/web/index.html");
        // 页面缺失时按未找到处理。
        if (!Files.isRegularFile(page)) {
            return ResponseEntity.notFound().build();
        }
        // 按 UTF-8 读出当前主工作区页面。
        String html = Files.readString(page, StandardCharsets.UTF_8);
        // 把示例列表页返回给浏览器。
        return ResponseEntity.ok(html);
    }
}
