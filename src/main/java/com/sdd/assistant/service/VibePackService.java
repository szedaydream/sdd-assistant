package com.sdd.assistant.service;

import com.sdd.assistant.model.AcceptanceItem;
import com.sdd.assistant.model.Project;
import com.sdd.assistant.model.Review;
import com.sdd.assistant.model.SpecContent;
import com.sdd.assistant.model.Specification;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
public class VibePackService {
    public byte[] buildPack(Project project, Specification spec, SpecContent content,
                            List<Review> reviews, List<AcceptanceItem> items, String prompt) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            write(zip, "SPEC.md", specMarkdown(project, spec, content));
            write(zip, "REVIEW.md", reviewMarkdown(project, spec, reviews));
            write(zip, "AGENT_PROMPT.md", agentPrompt(project, spec, prompt));
            write(zip, "ACCEPTANCE.md", acceptanceMarkdown(project, spec, items));
            write(zip, "SDD-PACK-README.md", packReadme(project, spec));
        }
        return out.toByteArray();
    }

    private void write(ZipOutputStream zip, String name, String text) throws IOException {
        ZipEntry entry = new ZipEntry(name);
        entry.setTime(System.currentTimeMillis());
        zip.putNextEntry(entry);
        zip.write((text == null ? "" : text).getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private String specMarkdown(Project project, Specification spec, SpecContent c) {
        return "# " + project.getRequirementName() + " 规格书\n\n"
                + "- 项目：" + project.getName() + "\n- 版本：v" + spec.getVersionNo()
                + "\n- 状态：" + spec.getStatus() + "\n- 来源：" + c.getSource() + "\n\n"
                + "## 一、功能描述\n\n" + c.getFunctionalDescription() + "\n\n"
                + "## 二、输入输出\n\n" + c.getInputsOutputs() + "\n\n"
                + "## 三、约束条件\n\n" + c.getConstraints() + "\n\n"
                + "## 四、验收标准\n\n" + c.getAcceptanceCriteria() + "\n";
    }

    private String reviewMarkdown(Project project, Specification spec, List<Review> reviews) {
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

    private String agentPrompt(Project project, Specification spec, String prompt) {
        return "# 给AI编码工具的Vibe Coding提示\n\n"
                + "请先阅读同目录的 `SPEC.md`、`REVIEW.md` 和 `ACCEPTANCE.md`。\n"
                + "按 `SPEC.md` 实现功能，按 `ACCEPTANCE.md` 逐条验证，完成后说明每一项的验证结果。\n"
                + "不要擅自修改规格中的约束和验收标准；如遇规格冲突，先指出冲突而不是自行更改。\n\n"
                + "---\n\n" + prompt + "\n";
    }

    private String acceptanceMarkdown(Project project, Specification spec, List<AcceptanceItem> items) {
        StringBuilder sb = new StringBuilder();
        sb.append("# 验收清单\n\n- 项目：").append(project.getName())
                .append("\n- 版本：v").append(spec.getVersionNo()).append("\n\n");
        for (AcceptanceItem item : items) {
            sb.append("- [ ] ").append(item.getItem()).append("\n");
        }
        return sb.toString();
    }

    private String packReadme(Project project, Specification spec) {
        return "# Vibe Coding导出包说明\n\n"
                + "这是“" + project.getName() + "”v" + spec.getVersionNo() + "的已确认规格导出包。\n\n"
                + "使用步骤：\n\n"
                + "1. 把压缩包解压到你的代码项目根目录。\n"
                + "2. 在DeepSeek Harness或Claude Code中让助手先阅读`SPEC.md`、`REVIEW.md`、`ACCEPTANCE.md`。\n"
                + "3. 或者直接把`AGENT_PROMPT.md`作为任务提示，让AI按规格实现。\n"
                + "4. 实现完成后，逐条核对`ACCEPTANCE.md`里的验收项，并记录验证结果。\n\n"
                + "导出时间：" + LocalDateTime.now() + "\n";
    }
}
