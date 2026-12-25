package com.myagent.health;

import com.myagent.health.mapper.HealthMapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class HealthController {

    private final HealthMapper healthMapper;

    public HealthController(HealthMapper healthMapper) {
        this.healthMapper = healthMapper;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        String database = databaseStatus();
        String status = "UP".equals(database) ? "UP" : "DOWN";
        Map<String, String> body = new LinkedHashMap<>();
        body.put("status", status);
        body.put("application", "UP");
        body.put("database", database);
        HttpStatus httpStatus = "UP".equals(status) ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(httpStatus).body(body);
    }

    private String databaseStatus() {
        try {
            Integer ping = healthMapper.ping();
            return ping != null && ping == 1 ? "UP" : "DOWN";
        } catch (Exception ex) {
            return "DOWN";
        }
    }
}
