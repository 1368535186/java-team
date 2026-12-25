package com.myagent.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.myagent.repository.mapper.RepositoryBindingMapper;
import com.myagent.repository.po.RepositoryBindingPO;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class RepositoryService {

    private final RepositoryBindingMapper repositoryBindingMapper;

    public RepositoryService(RepositoryBindingMapper repositoryBindingMapper) {
        this.repositoryBindingMapper = repositoryBindingMapper;
    }

    public List<RepositoryController.RepositoryResponse> list() {
        return repositoryBindingMapper.selectList(
                        Wrappers.lambdaQuery(RepositoryBindingPO.class)
                                .orderByAsc(RepositoryBindingPO::getName)
                )
                .stream()
                .map(binding -> new RepositoryController.RepositoryResponse(
                        binding.getId(),
                        binding.getName(),
                        binding.getSourceType(),
                        binding.getDefaultBranch()
                ))
                .toList();
    }
}
