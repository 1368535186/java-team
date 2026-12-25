package com.myagent.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/repositories")
public class RepositoryController {

    private final JdbcTemplate jdbcTemplate;

    public RepositoryController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public List<RepositoryResponse> list() {
        return jdbcTemplate.query(
                """
                        SELECT id, name, source_type, default_branch
                        FROM repository_binding
                        ORDER BY name
                        """,
                (rs, rowNum) -> new RepositoryResponse(
                        rs.getObject("id", UUID.class),
                        rs.getString("name"),
                        rs.getString("source_type"),
                        rs.getString("default_branch")
                )
        );
    }

    public record RepositoryResponse(UUID id, String name, String sourceType, String defaultBranch) {
    }
}
