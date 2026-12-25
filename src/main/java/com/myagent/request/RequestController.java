package com.myagent.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/requests")
public class RequestController {

    private final RequestAppService requestAppService;

    public RequestController(RequestAppService requestAppService) {
        this.requestAppService = requestAppService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RequestResponse submit(@Valid @RequestBody SubmitRequest request) {
        return requestAppService.submit(request);
    }

    @GetMapping
    public List<RequestResponse> list() {
        return requestAppService.list();
    }

    @GetMapping("/{id}")
    public RequestDetailResponse detail(@PathVariable UUID id) {
        return requestAppService.detail(id);
    }

    @PostMapping("/{id}/cancel")
    public RequestResponse cancel(@PathVariable UUID id) {
        return requestAppService.cancel(id);
    }

    public record SubmitRequest(
            @NotNull UUID repositoryId,
            @NotBlank String title,
            @NotBlank String rawRequest
    ) {
    }

    public record RequestResponse(
            UUID id,
            UUID repositoryId,
            String title,
            String rawRequest,
            String status
    ) {
    }

    public record RequestDetailResponse(
            UUID id,
            UUID repositoryId,
            String title,
            String rawRequest,
            String status,
            List<String> availableActions
    ) {
    }
}
