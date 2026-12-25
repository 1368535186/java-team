package com.myagent.event;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.myagent.event.mapper.ProgressEventMapper;
import com.myagent.event.po.ProgressEventPO;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 进度事件写入与查询。
 */
@Service
public class ProgressEventService {

    /** 状态变化。 */
    public static final String STATUS_CHANGED = "STATUS_CHANGED";
    /** 角色开始。 */
    public static final String ROLE_STARTED = "ROLE_STARTED";
    /** 角色结束。 */
    public static final String ROLE_FINISHED = "ROLE_FINISHED";
    /** 产物生成。 */
    public static final String ARTIFACT_CREATED = "ARTIFACT_CREATED";
    /** 等待确认。 */
    public static final String WAITING_CONFIRM = "WAITING_CONFIRM";

    /** 进度事件表访问。 */
    private final ProgressEventMapper progressEventMapper;

    /**
     * 注入进度事件 Mapper。
     *
     * @param progressEventMapper 进度事件表访问
     */
    public ProgressEventService(ProgressEventMapper progressEventMapper) {
        // 保存进度事件表访问。
        this.progressEventMapper = progressEventMapper;
    }

    /**
     * 追加一条进度事件。
     *
     * @param requestId 研发请求 ID
     * @param eventType 事件类型
     * @param payload   事件内容
     */
    public void append(UUID requestId, String eventType, String payload) {
        // 组装只追加的进度事件。
        ProgressEventPO event = new ProgressEventPO();
        event.setId(UUID.randomUUID());
        event.setRequestId(requestId);
        event.setEventType(eventType);
        event.setPayload(payload == null ? "" : payload);
        event.setCreatedAt(OffsetDateTime.now());
        progressEventMapper.insert(event);
    }

    /**
     * 按研发请求查出进度事件，时间从早到晚。
     *
     * @param requestId 研发请求 ID
     * @return 进度事件
     */
    public List<ProgressEventPO> listByRequestId(UUID requestId) {
        // 只查这一条请求的事件，按时间顺序返回。
        return progressEventMapper.selectList(
                Wrappers.lambdaQuery(ProgressEventPO.class)
                        .eq(ProgressEventPO::getRequestId, requestId)
                        .orderByAsc(ProgressEventPO::getCreatedAt)
        );
    }
}
