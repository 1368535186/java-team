package com.myagent.event;

import com.myagent.event.po.ProgressEventPO;
import com.myagent.request.RequestAppService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.UUID;

/**
 * 研发请求进度订阅。
 */
@RestController
@RequestMapping("/api/v1/requests")
public class ProgressEventController {

    /** 研发请求应用服务，负责校验归属。 */
    private final RequestAppService requestAppService;
    /** 进度事件服务。 */
    private final ProgressEventService progressEventService;

    /**
     * 注入请求服务和进度事件服务。
     *
     * @param requestAppService    研发请求应用服务
     * @param progressEventService 进度事件服务
     */
    public ProgressEventController(RequestAppService requestAppService, ProgressEventService progressEventService) {
        // 保存请求服务，订阅前先确认请求属于当前工程师。
        this.requestAppService = requestAppService;
        // 保存进度事件服务。
        this.progressEventService = progressEventService;
    }

    /**
     * 订阅指定请求的进度事件。先回放已发生事件，再结束本次推送。
     *
     * @param id 研发请求 ID
     * @return SSE 推送
     */
    @GetMapping(path = "/{id}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter subscribe(@PathVariable UUID id) {
        // 先确认请求存在且属于当前工程师。
        requestAppService.detail(id);
        SseEmitter emitter = new SseEmitter(10_000L);
        try {
            // 回放已经落库的进度事件。
            for (ProgressEventPO event : progressEventService.listByRequestId(id)) {
                emitter.send(SseEmitter.event()
                        .name(event.getEventType())
                        .data(event.getEventType() + " " + event.getPayload()));
            }
            // 历史事件推完后结束本次订阅，客户端可再次连接。
            emitter.complete();
        } catch (IOException ex) {
            emitter.completeWithError(ex);
        }
        return emitter;
    }
}
