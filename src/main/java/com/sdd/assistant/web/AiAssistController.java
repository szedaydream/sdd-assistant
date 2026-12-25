package com.sdd.assistant.web;

import com.sdd.assistant.model.AppUser;
import com.sdd.assistant.model.Project;
import com.sdd.assistant.model.Specification;
import com.sdd.assistant.repository.SpecRepository;
import com.sdd.assistant.service.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")
public class AiAssistController {
    private final AiService aiService;
    private final AiSettingsService aiSettingsService;
    private final UserService userService;
    private final ProjectService projectService;
    private final SpecRepository specRepository;
    private final AiRateLimitService aiRateLimitService;

    public AiAssistController(AiService aiService, AiSettingsService aiSettingsService, UserService userService,
                              ProjectService projectService, SpecRepository specRepository,
                              AiRateLimitService aiRateLimitService) {
        this.aiService = aiService;
        this.aiSettingsService = aiSettingsService;
        this.userService = userService;
        this.projectService = projectService;
        this.specRepository = specRepository;
        this.aiRateLimitService = aiRateLimitService;
    }

    private long userId(Authentication auth) {
        return userService.findByUsername(auth.getName())
                .map(AppUser::getId)
                .orElseThrow(() -> new IllegalStateException("未登录"));
    }

    @PostMapping("/test-connection")
    public ResponseEntity<Map<String, Object>> testConnection(Authentication auth, @RequestBody Map<String, Object> body) {
        try {
            long uid = userId(auth);
            String baseUrl = str(body.get("baseUrl"));
            String model = str(body.get("model"));
            String apiKey = str(body.get("apiKey"));
            AiConfig config = aiSettingsService.buildCandidate(uid, baseUrl, model, apiKey);
            aiRateLimitService.check(uid);
            String message = aiService.testConnection(config);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("ok", true);
            out.put("message", message);
            return ResponseEntity.ok(out);
        } catch (IllegalArgumentException e) {
            return error(HttpStatus.BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            return error(HttpStatus.BAD_GATEWAY, "连接失败，请检查配置或稍后重试");
        }
    }

    @PostMapping("/assist")
    public ResponseEntity<Map<String, Object>> assist(Authentication auth, @RequestBody Map<String, Object> body) {
        try {
            long uid = userId(auth);
            String field = str(body.get("field"));
            Map<String, String> labels = fieldLabels();
            if (!labels.containsKey(field)) {
                return error(HttpStatus.BAD_REQUEST, "不支持的字段");
            }
            AiConfig config = aiSettingsService.resolve(uid);
            if (config == null) {
                return error(HttpStatus.BAD_REQUEST, "当前账号未配置模型，请先到模型设置保存配置");
            }
            aiRateLimitService.check(uid);

            Long projectId = parseLong(body.get("projectId"));
            Long specId = parseLong(body.get("specId"));
            StringBuilder context = new StringBuilder();
            Project project = null;
            if (projectId != null) {
                project = projectService.requireOwned(projectId, uid);
                context.append("项目名称：").append(nvl(project.getName())).append("\n");
                context.append("项目背景：").append(nvl(project.getBackground())).append("\n");
                context.append("技术栈：").append(nvl(project.getTechStack())).append("\n");
                context.append("功能名称：").append(nvl(project.getRequirementName())).append("\n");
                context.append("一句话需求：").append(nvl(project.getRequirementText())).append("\n");
                context.append("补充约束：").append(nvl(project.getConstraintsText())).append("\n");
            }
            if (specId != null) {
                Specification spec = specRepository.findById(specId)
                        .filter(s -> projectId != null && s.getProjectId() != null && s.getProjectId().equals(projectId))
                        .orElseThrow(() -> new IllegalArgumentException("规格不存在或无权访问"));
            }
            Object contextObj = body.get("context");
            if (contextObj instanceof Map<?, ?> ctx) {
                for (Map.Entry<String, String> label : labels.entrySet()) {
                    Object v = ctx.get(label.getKey());
                    if (v != null) {
                        String text = v.toString();
                        if (text.length() > 2000) {
                            text = text.substring(0, 2000);
                        }
                        context.append(label.getValue()).append("：").append(text).append("\n");
                    }
                }
            }
            String hint = str(body.get("hint"));
            if (hint.length() > 500) {
                hint = hint.substring(0, 500);
            }
            String content = aiService.assistField(config, labels.get(field), context.toString(), hint);
            if (content == null || content.isBlank()) {
                return error(HttpStatus.BAD_GATEWAY, "模型没有返回内容");
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("ok", true);
            out.put("content", content);
            out.put("source", "AI生成");
            return ResponseEntity.ok(out);
        } catch (IllegalArgumentException e) {
            return error(HttpStatus.BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            return error(HttpStatus.BAD_GATEWAY, "AI调用失败，请稍后重试");
        }
    }

    private Map<String, String> fieldLabels() {
        Map<String, String> labels = new LinkedHashMap<>();
        labels.put("name", "项目名称");
        labels.put("background", "项目背景");
        labels.put("techStack", "技术栈");
        labels.put("requirementName", "功能名称");
        labels.put("requirementText", "一句话需求");
        labels.put("constraintsText", "约束补充");
        labels.put("functionalDescription", "功能描述");
        labels.put("inputsOutputs", "输入输出");
        labels.put("constraints", "约束条件");
        labels.put("acceptanceCriteria", "验收标准");
        return labels;
    }

    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String message) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", false);
        out.put("error", message == null ? "请求失败" : message);
        return ResponseEntity.status(status).body(out);
    }

    private String str(Object o) {
        return o == null ? "" : o.toString().trim();
    }

    private Long parseLong(Object o) {
        if (o == null) {
            return null;
        }
        try {
            return Long.parseLong(o.toString());
        } catch (Exception e) {
            return null;
        }
    }

    private String nvl(String s) {
        return s == null ? "" : s;
    }
}
