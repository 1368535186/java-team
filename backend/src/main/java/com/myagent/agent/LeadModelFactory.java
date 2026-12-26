package com.myagent.agent;

import io.agentscope.core.model.Model;
import io.agentscope.core.model.ModelCreationContext;
import io.agentscope.core.model.ModelRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 按配置文件创建 DeepSeek 模型。优先使用配置里的 Key，没有时再回退到环境变量。
 */
@Component
@ConditionalOnProperty(name = "myagent.lead.runtime", havingValue = "agentscope", matchIfMissing = true)
public class LeadModelFactory {

    /** 模型标识，例如 deepseek:deepseek-v4-flash。 */
    private final String model;
    /** 配置文件或环境变量中的 DeepSeek Key。 */
    private final String apiKey;

    /**
     * 读取模型和 Key 配置。
     *
     * @param model  模型标识
     * @param apiKey DeepSeek Key，可空
     */
    public LeadModelFactory(
            @Value("${myagent.lead.model}") String model,
            @Value("${myagent.lead.api-key:}") String apiKey
    ) {
        // 保存模型标识。
        this.model = model;
        // 保存配置中的 Key，空白时后面再回退到环境变量。
        this.apiKey = apiKey;
    }

    /**
     * 创建可供负责人和角色复用的模型实例。
     *
     * @return 已解析的模型
     */
    public Model create() {
        // 配置文件里写了 Key 时，显式传给 AgentScope，不再只依赖环境变量。
        if (apiKey != null && !apiKey.isBlank()) {
            return ModelRegistry.resolve(
                    model,
                    ModelCreationContext.builder().apiKey(apiKey.trim()).build()
            );
        }
        // 配置文件没写 Key 时，保持原来的环境变量读取方式。
        return ModelRegistry.resolve(model);
    }
}
