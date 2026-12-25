package com.sdd.assistant.service;

import com.sdd.assistant.model.Project;
import com.sdd.assistant.repository.ProjectRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ProjectService {
    private static final int MAX_PROJECTS_PER_USER = 50;
    private final ProjectRepository projectRepository;

    public ProjectService(ProjectRepository projectRepository) {
        this.projectRepository = projectRepository;
    }

    public List<Project> listOwned(long ownerId) {
        return projectRepository.findByOwner(ownerId);
    }

    public Project requireOwned(long id, long ownerId) {
        return projectRepository.findByIdAndOwner(id, ownerId)
                .orElseThrow(() -> new IllegalArgumentException("项目不存在或无权访问"));
    }

    public long create(long ownerId, Project p) {
        p.setOwnerId(ownerId);
        validate(p);
        if (projectRepository.countByOwner(ownerId) >= MAX_PROJECTS_PER_USER) {
            throw new IllegalArgumentException("每个账号最多保存50个项目");
        }
        return projectRepository.insert(p);
    }

    public void update(long ownerId, Project p) {
        p.setOwnerId(ownerId);
        validate(p);
        if (!projectRepository.update(p)) {
            throw new IllegalArgumentException("项目不存在或无权修改");
        }
    }

    public void delete(long id, long ownerId) {
        if (!projectRepository.deleteByIdAndOwner(id, ownerId)) {
            throw new IllegalArgumentException("项目不存在或无权删除");
        }
    }

    private void validate(Project p) {
        p.setName(trim(p.getName()));
        p.setBackground(trim(p.getBackground()));
        p.setTechStack(trim(p.getTechStack()));
        p.setRequirementName(trim(p.getRequirementName()));
        p.setRequirementText(trim(p.getRequirementText()));
        p.setConstraintsText(trim(p.getConstraintsText()));
        if (p.getName().length() < 3 || p.getName().length() > 50) {
            throw new IllegalArgumentException("项目名称需为3-50个字符");
        }
        if (p.getBackground().isEmpty() || p.getBackground().length() > 2000) {
            throw new IllegalArgumentException("项目背景必填且不超过2000字符");
        }
        if (p.getTechStack().length() > 100) {
            throw new IllegalArgumentException("技术栈不超过100字符");
        }
        if (p.getRequirementName().length() < 3 || p.getRequirementName().length() > 50) {
            throw new IllegalArgumentException("功能名称需为3-50个字符");
        }
        if (p.getRequirementText().length() < 10 || p.getRequirementText().length() > 500) {
            throw new IllegalArgumentException("一句话需求需为10-500个字符");
        }
        if (p.getConstraintsText().length() > 500) {
            throw new IllegalArgumentException("约束补充不超过500字符");
        }
    }

    private String trim(String s) {
        return s == null ? "" : s.trim();
    }
}
