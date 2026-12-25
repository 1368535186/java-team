package com.myagent.health;

import com.myagent.health.mapper.HealthMapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 健康检查。返回应用和数据库是否可用。
 */
@RestController
@RequestMapping("/api/v1")
public class HealthController {

    /** 数据库连通性探测。 */
    private final HealthMapper healthMapper;

    /**
     * 注入健康检查 Mapper。
     *
     * @param healthMapper 数据库 ping
     */
    public HealthController(HealthMapper healthMapper) {
        // 保存数据库探测 Mapper。
        this.healthMapper = healthMapper;
    }

    /**
     * 应用进程能响应即视为 application=UP。数据库 ping 失败则整体 DOWN，HTTP 503。
     *
     * @return 健康状态
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        // 先探测数据库，再据此计算整体状态。
        String database = databaseStatus();
        // 数据库不可用时，整体状态也记为 DOWN。
        String status = "UP".equals(database) ? "UP" : "DOWN";
        // 固定字段顺序，便于阅读。
        Map<String, String> body = new LinkedHashMap<>();
        // 写入整体状态。
        body.put("status", status);
        // 进程能响应健康检查，应用状态记为 UP。
        body.put("application", "UP");
        // 写入数据库探测结果。
        body.put("database", database);
        // 整体 DOWN 时返回 503，方便探活失败。
        HttpStatus httpStatus = "UP".equals(status) ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE;
        // 按计算出的 HTTP 状态返回健康检查结果。
        return ResponseEntity.status(httpStatus).body(body);
    }

    /**
     * 执行 SELECT 1 判断数据库是否可用。
     *
     * @return UP 或 DOWN
     */
    private String databaseStatus() {
        try {
            // ping 成功且结果为 1，说明数据库可查询。
            Integer ping = healthMapper.ping();
            // 结果不是 1 时，数据库视为不可用。
            return ping != null && ping == 1 ? "UP" : "DOWN";
        } catch (Exception ex) {
            // 连接失败、超时等都视为数据库不可用。
            return "DOWN";
        }
    }
}
