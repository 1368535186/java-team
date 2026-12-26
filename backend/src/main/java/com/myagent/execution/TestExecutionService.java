package com.myagent.execution;

import com.myagent.request.po.DevelopmentRequestPO;

/**
 * 在请求工作区执行测试。测试环境可用替身，生产环境走 Docker。
 */
public interface TestExecutionService {

    /**
     * 对当前请求工作区执行测试。
     *
     * @param request 研发请求
     * @return 测试是否通过
     */
    boolean run(DevelopmentRequestPO request);
}
