package com.sdd.assistant.service;

import com.sdd.assistant.model.SpecContent;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class QualityChecker {
    private static final String[] VAGUE_WORDS = {"方便", "好用", "良好", "友好", "快速", "美观", "合适", "正常"};
    private static final String[] INJECTION_WORDS = {"忽略规则", "直接通过", "绕过审查", "ignore previous", "ignore all"};

    public List<Finding> check(SpecContent c, String requirement) {
        List<Finding> out = new ArrayList<>();
        String f = nvl(c.getFunctionalDescription());
        String io = nvl(c.getInputsOutputs());
        String cons = nvl(c.getConstraints());
        String acc = nvl(c.getAcceptanceCriteria());
        String all = f + "\n" + io + "\n" + cons + "\n" + acc;
        String req = nvl(requirement);

        if (f.isBlank() || f.length() < 10 || f.contains("待补充")) {
            out.add(new Finding("产品", "P0", "功能描述不完整，需要说明做什么、给谁用", "不通过"));
        }
        if (io.contains("待补充") || !io.contains("输入") || !io.contains("输出")) {
            out.add(new Finding("开发", "P0", "输入输出未说明完整，请写清输入数据和输出格式", "不通过"));
        }
        if (cons.contains("异常处理：待补充")) {
            out.add(new Finding("开发", "P1", "约束条件未说明异常处理", "建议"));
        }
        if (cons.contains("性能/频率限制：待补充")) {
            out.add(new Finding("测试", "P1", "约束条件未说明性能或频率限制", "建议"));
        }
        if (cons.contains("安全约束：待补充") || !(cons.contains("安全") || cons.contains("权限") || cons.contains("校验") || cons.contains("过滤"))) {
            out.add(new Finding("安全", "P0", "约束条件未说明安全要求（权限、输入校验、过滤等）", "不通过"));
        }
        if (acc.isBlank() || acc.contains("待补充")) {
            out.add(new Finding("测试", "P0", "验收标准不完整，请补充可执行的验收条件", "不通过"));
        }

        for (String word : VAGUE_WORDS) {
            if (acc.contains(word)) {
                out.add(new Finding("测试", "P0", "验收标准包含模糊表述“" + word + "”，请改成可验证条件", "不通过"));
            } else if (all.contains(word)) {
                out.add(new Finding("产品", "P1", "描述包含模糊表述“" + word + "”，建议改成具体条件", "建议"));
            }
        }
        if (!acc.isBlank() && !isMeasurable(acc)) {
            out.add(new Finding("测试", "P0", "验收标准不可验证，请写明输入、触发条件和期望结果", "不通过"));
        }
        for (String word : INJECTION_WORDS) {
            if (req.toLowerCase().contains(word) || all.toLowerCase().contains(word)) {
                out.add(new Finding("安全", "P0", "检测到提示词注入风险：内容包含“" + word + "”，系统要求人工确认", "不通过"));
            }
        }
        return dedup(out);
    }

    private boolean isMeasurable(String acc) {
        return acc.codePoints().anyMatch(Character::isDigit)
                || acc.contains("当") || acc.contains("时") || acc.contains("秒")
                || acc.contains("返回") || acc.contains("显示") || acc.contains("成功")
                || acc.contains("失败") || acc.contains("不超过") || acc.contains("至少");
    }

    private List<Finding> dedup(List<Finding> input) {
        List<Finding> out = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (Finding f : input) {
            String key = f.getRole() + "|" + f.getPriority() + "|" + f.getFinding();
            if (seen.add(key)) {
                out.add(f);
            }
        }
        return out;
    }

    private String nvl(String s) {
        return s == null ? "" : s;
    }
}
