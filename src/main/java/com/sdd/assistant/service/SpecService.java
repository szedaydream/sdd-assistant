package com.sdd.assistant.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sdd.assistant.model.*;
import com.sdd.assistant.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class SpecService {
    private static final int MAX_VERSIONS_PER_PROJECT = 50;
    private final SpecRepository specRepository;
    private final ReviewRepository reviewRepository;
    private final AcceptanceRepository acceptanceRepository;
    private final ArchiveRepository archiveRepository;
    private final QualityChecker qualityChecker;
    private final AiService aiService;
    private final ObjectMapper objectMapper;

    public SpecService(SpecRepository specRepository, ReviewRepository reviewRepository,
                       AcceptanceRepository acceptanceRepository, ArchiveRepository archiveRepository,
                       QualityChecker qualityChecker, AiService aiService, ObjectMapper objectMapper) {
        this.specRepository = specRepository;
        this.reviewRepository = reviewRepository;
        this.acceptanceRepository = acceptanceRepository;
        this.archiveRepository = archiveRepository;
        this.qualityChecker = qualityChecker;
        this.aiService = aiService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public Specification generateDraft(Project project, long userId) {
        SpecContent content = buildRuleContent(project);
        if (aiService.isEnabled(userId)) {
            try {
                SpecContent ai = aiService.generate(project, userId);
                if (ai != null) {
                    content = ai;
                }
            } catch (Exception e) {
                System.err.println("AI生成失败，已降级规则模板: " + e.getClass().getSimpleName());
                content.setSource("规则模板（AI生成失败已降级）");
            }
        }
        String json = toJson(content);
        validateContent(content);
        Specification latest = specRepository.findLatestByProject(project.getId()).orElse(null);
        long id;
        if (latest != null && !"CONFIRMED".equals(latest.getStatus())) {
            specRepository.updateContent(latest.getId(), json);
            id = latest.getId();
        } else {
            checkVersionLimit(project.getId());
            id = specRepository.insert(project.getId(), specRepository.nextVersion(project.getId()), json);
        }
        reviewRepository.deleteBySpecId(id);
        acceptanceRepository.deleteBySpecId(id);
        return specRepository.findById(id).orElseThrow();
    }

    public SpecContent loadContent(Specification spec) {
        try {
            return objectMapper.readValue(spec.getContentJson(), SpecContent.class);
        } catch (Exception e) {
            throw new IllegalStateException("规格书内容无法解析");
        }
    }

    public String toJson(SpecContent content) {
        try {
            return objectMapper.writeValueAsString(content);
        } catch (Exception e) {
            throw new IllegalStateException("规格书内容无法保存");
        }
    }

    @Transactional
    public void saveDraft(Specification spec, SpecContent content) {
        if ("CONFIRMED".equals(spec.getStatus())) {
            throw new IllegalArgumentException("已确认版本不能修改，请重新生成新版本");
        }
        validateContent(content);
        specRepository.updateContent(spec.getId(), toJson(content));
        reviewRepository.deleteBySpecId(spec.getId());
        acceptanceRepository.deleteBySpecId(spec.getId());
    }

    public List<Finding> checkQuality(Specification spec, Project project) {
        return qualityChecker.check(loadContent(spec), project.getRequirementText());
    }

    @Transactional
    public void runReview(Specification spec, Project project) {
        List<Finding> findings = new ArrayList<>(qualityChecker.check(loadContent(spec), project.getRequirementText()));
        List<String> roles = List.of("产品", "开发", "测试", "安全");
        for (String role : roles) {
            boolean has = findings.stream().anyMatch(f -> role.equals(f.getRole()));
            if (!has) {
                findings.add(new Finding(role, "P2", "未发现明显问题", "通过"));
            }
        }
        reviewRepository.deleteBySpecId(spec.getId());
        for (Finding f : findings) {
            reviewRepository.insert(spec.getId(), f);
        }
        specRepository.updateStatus(spec.getId(), "REVIEWED");
    }

    @Transactional
    public void confirm(Specification spec, long userId) {
        List<Review> reviews = reviewRepository.findBySpecId(spec.getId());
        if (reviews.isEmpty()) {
            throw new IllegalArgumentException("请先运行四角色审查");
        }
        boolean hasP0 = reviews.stream().anyMatch(r -> "P0".equals(r.getPriority()));
        if (hasP0) {
            throw new IllegalArgumentException("存在未关闭的P0问题，不能确认导出");
        }
        SpecContent content = loadContent(spec);
        List<String> items = splitAcceptance(content.getAcceptanceCriteria());
        acceptanceRepository.deleteBySpecId(spec.getId());
        for (String item : items) {
            acceptanceRepository.insert(spec.getId(), item);
        }
        LocalDateTime now = LocalDateTime.now();
        specRepository.confirm(spec.getId(), now);
        archiveRepository.insert(spec.getId(), userId);
    }

    public List<AcceptanceItem> acceptanceItems(long specId) {
        return acceptanceRepository.findBySpecId(specId);
    }

    public List<Review> reviews(long specId) {
        return reviewRepository.findBySpecId(specId);
    }

    public List<Specification> versions(long projectId) {
        return specRepository.findByProject(projectId);
    }

    @Transactional
    public Specification rollback(Project project, Specification source) {
        checkVersionLimit(project.getId());
        SpecContent copy = loadContent(source);
        copy.setSource("回滚自 v" + source.getVersionNo());
        String json = toJson(copy);
        long id = specRepository.insert(project.getId(), specRepository.nextVersion(project.getId()), json);
        reviewRepository.deleteBySpecId(id);
        acceptanceRepository.deleteBySpecId(id);
        return specRepository.findById(id).orElseThrow();
    }

    public List<FieldDiff> compare(Specification from, Specification to) {
        SpecContent a = loadContent(from);
        SpecContent b = loadContent(to);
        List<FieldDiff> diffs = new ArrayList<>();
        diffs.add(diff("功能描述", a.getFunctionalDescription(), b.getFunctionalDescription()));
        diffs.add(diff("输入输出", a.getInputsOutputs(), b.getInputsOutputs()));
        diffs.add(diff("约束条件", a.getConstraints(), b.getConstraints()));
        diffs.add(diff("验收标准", a.getAcceptanceCriteria(), b.getAcceptanceCriteria()));
        return diffs;
    }

    private void checkVersionLimit(long projectId) {
        if (specRepository.countByProject(projectId) >= MAX_VERSIONS_PER_PROJECT) {
            throw new IllegalArgumentException("每个项目最多保存50个规格版本");
        }
    }

    private void validateContent(SpecContent c) {
        if (c == null) {
            throw new IllegalArgumentException("规格内容不能为空");
        }
        checkField(c.getFunctionalDescription(), "功能描述");
        checkField(c.getInputsOutputs(), "输入输出");
        checkField(c.getConstraints(), "约束条件");
        checkField(c.getAcceptanceCriteria(), "验收标准");
    }

    private void checkField(String text, String label) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(label + "不能为空");
        }
        if (text.length() > AiService.MAX_FIELD_LENGTH) {
            throw new IllegalArgumentException(label + "不能超过10000字符");
        }
    }

    private FieldDiff diff(String label, String a, String b) {
        String oldText = a == null ? "" : a;
        String newText = b == null ? "" : b;
        return new FieldDiff(label, oldText, newText, !oldText.equals(newText));
    }

    public List<Map<String, Object>> archiveRecords(long projectId) {
        return archiveRepository.findByProject(projectId);
    }

    public String buildPrompt(Project project, Specification spec, SpecContent content) {
        StringBuilder sb = new StringBuilder();
        sb.append("请按照以下SDD规格书实现功能，不要擅自改变规格中的约束和验收标准。\n\n");
        sb.append("项目：").append(project.getName()).append("\n");
        sb.append("背景：").append(project.getBackground()).append("\n");
        sb.append("技术栈：").append(project.getTechStack()).append("\n");
        sb.append("功能：").append(project.getRequirementName()).append("\n\n");
        sb.append("一、功能描述\n").append(content.getFunctionalDescription()).append("\n\n");
        sb.append("二、输入输出\n").append(content.getInputsOutputs()).append("\n\n");
        sb.append("三、约束条件\n").append(content.getConstraints()).append("\n\n");
        sb.append("四、验收标准\n").append(content.getAcceptanceCriteria()).append("\n\n");
        sb.append("实现完成后逐条验证验收标准，并说明结果。");
        return sb.toString();
    }

    public String specMarkdown(Project project, Specification spec, SpecContent c) {
        return "# " + project.getRequirementName() + " 规格书\n\n"
                + "- 项目：" + project.getName() + "\n- 版本：v" + spec.getVersionNo() + "\n- 状态：" + spec.getStatus() + "\n\n"
                + "## 一、功能描述\n\n" + c.getFunctionalDescription() + "\n\n"
                + "## 二、输入输出\n\n" + c.getInputsOutputs() + "\n\n"
                + "## 三、约束条件\n\n" + c.getConstraints() + "\n\n"
                + "## 四、验收标准\n\n" + c.getAcceptanceCriteria() + "\n";
    }

    public String reviewMarkdown(Project project, Specification spec, List<Review> reviews) {
        StringBuilder sb = new StringBuilder();
        sb.append("# 审查报告\n\n- 项目：").append(project.getName())
                .append("\n- 规格版本：v").append(spec.getVersionNo()).append("\n\n");
        sb.append("| 角色 | 优先级 | 问题 | 结论 |\n|---|---|---|---|\n");
        for (Review r : reviews) {
            sb.append("| ").append(r.getRole()).append(" | ").append(r.getPriority())
                    .append(" | ").append(r.getFinding().replace("|", "/")).append(" | ")
                    .append(r.getVerdict()).append(" |\n");
        }
        return sb.toString();
    }

    private SpecContent buildRuleContent(Project p) {
        SpecContent c = new SpecContent();
        c.setFunctionalDescription("功能名称：" + p.getRequirementName() + "。需求原文：" + p.getRequirementText()
                + "。项目背景：" + p.getBackground() + "。");
        c.setInputsOutputs("输入：待补充（请说明需要哪些输入数据）；输出：待补充（请说明输出格式和尺寸）。");
        c.setConstraints("性能/频率限制：待补充；异常处理：待补充；安全约束：待补充。补充约束：" + nvl(p.getConstraintsText()));
        c.setAcceptanceCriteria("验收标准：功能可用，体验良好（请改成输入、条件和期望结果）。");
        c.setSource("规则模板");
        return c;
    }

    private List<String> splitAcceptance(String text) {
        List<String> out = new ArrayList<>();
        if (text != null) {
            for (String line : text.split("[\\n；;]")) {
                String t = line.trim();
                if (!t.isEmpty()) {
                    out.add(t);
                }
            }
        }
        if (out.isEmpty()) {
            out.add("按验收标准逐项验证");
        }
        return out;
    }

    private String nvl(String s) {
        return s == null ? "" : s;
    }
}
