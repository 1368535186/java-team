package com.myagent.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.myagent.repository.mapper.RepositoryBindingMapper;
import com.myagent.repository.po.RepositoryBindingPO;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 查询可协作仓库，按名称排序。
 */
@Service
public class RepositoryService {

    /** 仓库绑定表访问。 */
    private final RepositoryBindingMapper repositoryBindingMapper;

    /**
     * 注入仓库绑定 Mapper。
     *
     * @param repositoryBindingMapper 仓库绑定表访问
     */
    public RepositoryService(RepositoryBindingMapper repositoryBindingMapper) {
        // 保存仓库绑定表访问。
        this.repositoryBindingMapper = repositoryBindingMapper;
    }

    /**
     * 查出全部可协作仓库，并转换成接口响应。
     *
     * @return 按名称升序的仓库列表
     */
    public List<RepositoryController.RepositoryResponse> list() {
        // 按名称排序，保证列表顺序稳定。
        return repositoryBindingMapper.selectList(
                        Wrappers.lambdaQuery(RepositoryBindingPO.class)
                                .orderByAsc(RepositoryBindingPO::getName)
                )
                .stream()
                // 只暴露列表需要的字段，不返回本地路径和远程地址。
                .map(binding -> new RepositoryController.RepositoryResponse(
                        // 提交研发请求时使用仓库绑定 ID。
                        binding.getId(),
                        // 界面展示仓库名称。
                        binding.getName(),
                        // 区分示例仓库和本地仓库。
                        binding.getSourceType(),
                        // 后续改代码时默认基于该分支。
                        binding.getDefaultBranch()
                ))
                // 收集成不可变列表返回。
                .toList();
    }
}
