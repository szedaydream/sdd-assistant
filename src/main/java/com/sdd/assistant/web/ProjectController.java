package com.sdd.assistant.web;

import com.sdd.assistant.model.*;
import com.sdd.assistant.repository.SpecRepository;
import com.sdd.assistant.service.ProjectService;
import com.sdd.assistant.service.SpecService;
import com.sdd.assistant.service.TemplateService;
import com.sdd.assistant.service.UserService;
import com.sdd.assistant.service.VibePackService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.charset.StandardCharsets;
import java.util.*;

@Controller
public class ProjectController {
    private final ProjectService projectService;
    private final SpecService specService;
    private final SpecRepository specRepository;
    private final UserService userService;
    private final TemplateService templateService;
    private final VibePackService vibePackService;

    public ProjectController(ProjectService projectService, SpecService specService,
                             SpecRepository specRepository, UserService userService,
                             TemplateService templateService, VibePackService vibePackService) {
        this.projectService = projectService;
        this.specService = specService;
        this.specRepository = specRepository;
        this.userService = userService;
        this.templateService = templateService;
        this.vibePackService = vibePackService;
    }

    private long userId(Authentication auth) {
        return userService.findByUsername(auth.getName())
                .map(AppUser::getId)
                .orElseThrow(() -> new IllegalStateException("未登录"));
    }

    @GetMapping("/projects")
    public String list(Authentication auth, Model model) {
        long uid = userId(auth);
        List<Project> projects = projectService.listOwned(uid);
        Map<Long, Specification> latestSpecs = new HashMap<>();
        for (Project p : projects) {
            specRepository.findLatestByProject(p.getId()).ifPresent(s -> latestSpecs.put(p.getId(), s));
        }
        model.addAttribute("projects", projects);
        model.addAttribute("latestSpecs", latestSpecs);
        return "projects";
    }

    @GetMapping("/projects/new")
    public String newProject(@RequestParam(required = false) String template, Model model) {
        Project project = new Project();
        templateService.find(template).ifPresent(t -> {
            project.setName(t.getName() + "项目");
            project.setBackground(t.getDescription());
            project.setRequirementName(t.getRequirementName());
            project.setRequirementText(t.getRequirementText());
            project.setConstraintsText(t.getConstraintsText());
        });
        model.addAttribute("project", project);
        model.addAttribute("editing", false);
        model.addAttribute("formAction", "/projects");
        model.addAttribute("templates", templateService.list());
        return "project-form";
    }

    @PostMapping("/projects")
    public String create(Authentication auth, Project project, Model model) {
        try {
            long id = projectService.create(userId(auth), project);
            return "redirect:/projects/" + id;
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("project", project);
            model.addAttribute("editing", false);
            model.addAttribute("formAction", "/projects");
            model.addAttribute("templates", templateService.list());
            return "project-form";
        }
    }

    @PostMapping("/projects/demo")
    public String createDemo(Authentication auth, RedirectAttributes ra) {
        Project project = new Project();
        project.setName("示例：天气海报生成");
        project.setBackground("给社团活动生成天气分享海报");
        project.setTechStack("Java+SpringBoot+MySQL");
        project.setRequirementName("天气海报生成");
        project.setRequirementText("做一个天气海报生成功能，要分享方便");
        project.setConstraintsText("单机演示");
        long id = projectService.create(userId(auth), project);
        Project saved = projectService.requireOwned(id, userId(auth));
        specService.generateDraft(saved, userId(auth));
        ra.addFlashAttribute("success", "已创建示例项目并生成规格草稿");
        return "redirect:/projects/" + id + "/spec";
    }

    @GetMapping("/projects/{id}")
    public String detail(Authentication auth, @PathVariable long id, Model model) {
        Project project = projectService.requireOwned(id, userId(auth));
        Specification spec = specRepository.findLatestByProject(id).orElse(null);
        model.addAttribute("project", project);
        model.addAttribute("spec", spec);
        return "project-detail";
    }

    @GetMapping("/projects/{id}/edit")
    public String edit(Authentication auth, @PathVariable long id, Model model) {
        Project project = projectService.requireOwned(id, userId(auth));
        model.addAttribute("project", project);
        model.addAttribute("editing", true);
        model.addAttribute("formAction", "/projects/" + id);
        model.addAttribute("templates", templateService.list());
        return "project-form";
    }

    @PostMapping("/projects/{id}")
    public String update(Authentication auth, @PathVariable long id, Project project, Model model) {
        project.setId(id);
        try {
            projectService.update(userId(auth), project);
            return "redirect:/projects/" + id;
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("project", project);
            model.addAttribute("editing", true);
            model.addAttribute("formAction", "/projects/" + id);
            model.addAttribute("templates", templateService.list());
            return "project-form";
        }
    }

    @PostMapping("/projects/{id}/delete")
    public String delete(Authentication auth, @PathVariable long id, RedirectAttributes ra) {
        try {
            projectService.delete(id, userId(auth));
            ra.addFlashAttribute("success", "项目已删除");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/projects";
    }

    @PostMapping("/projects/{id}/generate")
    public String generate(Authentication auth, @PathVariable long id, RedirectAttributes ra) {
        Project project = projectService.requireOwned(id, userId(auth));
        Specification spec = specService.generateDraft(project, userId(auth));
        SpecContent content = specService.loadContent(spec);
        String msg = "已生成规格书草稿（" + content.getSource() + "）";
        if (content.getSource() != null && content.getSource().contains("降级")) {
            msg = "AI生成失败，已使用规则模板草稿";
        }
        ra.addFlashAttribute("success", msg);
        return "redirect:/projects/" + id + "/spec";
    }

    @GetMapping("/projects/{id}/spec")
    public String spec(Authentication auth, @PathVariable long id, Model model, RedirectAttributes ra) {
        Project project = projectService.requireOwned(id, userId(auth));
        Specification spec = specRepository.findLatestByProject(id).orElse(null);
        if (spec == null) {
            ra.addFlashAttribute("error", "请先生成规格书草稿");
            return "redirect:/projects/" + id;
        }
        model.addAttribute("project", project);
        model.addAttribute("spec", spec);
        model.addAttribute("content", specService.loadContent(spec));
        return "spec";
    }

    @PostMapping("/projects/{id}/spec/save")
    public String saveSpec(Authentication auth, @PathVariable long id,
                           @RequestParam String functionalDescription,
                           @RequestParam String inputsOutputs,
                           @RequestParam String constraints,
                           @RequestParam String acceptanceCriteria,
                           RedirectAttributes ra) {
        Project project = projectService.requireOwned(id, userId(auth));
        Specification spec = specRepository.findLatestByProject(id).orElseThrow();
        SpecContent content = specService.loadContent(spec);
        content.setFunctionalDescription(functionalDescription);
        content.setInputsOutputs(inputsOutputs);
        content.setConstraints(constraints);
        content.setAcceptanceCriteria(acceptanceCriteria);
        try {
            specService.saveDraft(spec, content);
            ra.addFlashAttribute("success", "草稿已保存，请运行审查");
            return "redirect:/projects/" + id + "/review";
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/projects/" + id + "/spec";
        }
    }

    @GetMapping("/projects/{id}/review")
    public String review(Authentication auth, @PathVariable long id, Model model, RedirectAttributes ra) {
        Project project = projectService.requireOwned(id, userId(auth));
        Specification spec = specRepository.findLatestByProject(id).orElse(null);
        if (spec == null) {
            ra.addFlashAttribute("error", "请先生成规格书草稿");
            return "redirect:/projects/" + id;
        }
        List<Review> reviews = specService.reviews(spec.getId());
        Map<String, List<Review>> byRole = new LinkedHashMap<>();
        for (String role : List.of("产品", "开发", "测试", "安全")) {
            byRole.put(role, new ArrayList<>());
        }
        for (Review r : reviews) {
            byRole.computeIfAbsent(r.getRole(), k -> new ArrayList<>()).add(r);
        }
        boolean hasP0 = reviews.stream().anyMatch(r -> "P0".equals(r.getPriority()));
        model.addAttribute("project", project);
        model.addAttribute("spec", spec);
        model.addAttribute("content", specService.loadContent(spec));
        model.addAttribute("reviews", reviews);
        model.addAttribute("byRole", byRole);
        model.addAttribute("quality", specService.checkQuality(spec, project));
        model.addAttribute("hasP0", hasP0);
        model.addAttribute("reviewed", !reviews.isEmpty());
        return "review";
    }

    @PostMapping("/projects/{id}/review")
    public String runReview(Authentication auth, @PathVariable long id, RedirectAttributes ra) {
        Project project = projectService.requireOwned(id, userId(auth));
        Specification spec = specRepository.findLatestByProject(id).orElseThrow();
        specService.runReview(spec, project);
        ra.addFlashAttribute("success", "四角色审查已完成");
        return "redirect:/projects/" + id + "/review";
    }

    @PostMapping("/projects/{id}/confirm")
    public String confirm(Authentication auth, @PathVariable long id, RedirectAttributes ra) {
        Project project = projectService.requireOwned(id, userId(auth));
        Specification spec = specRepository.findLatestByProject(id).orElseThrow();
        try {
            specService.confirm(spec, userId(auth));
            ra.addFlashAttribute("success", "规格已确认并保存快照");
            return "redirect:/projects/" + id + "/export";
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/projects/" + id + "/review";
        }
    }

    @GetMapping("/projects/{id}/export")
    public String export(Authentication auth, @PathVariable long id, Model model, RedirectAttributes ra) {
        Project project = projectService.requireOwned(id, userId(auth));
        Specification spec = specRepository.findLatestByProject(id).orElse(null);
        if (spec == null || !"CONFIRMED".equals(spec.getStatus())) {
            ra.addFlashAttribute("error", "请先确认规格后再导出");
            return "redirect:/projects/" + id + "/review";
        }
        SpecContent content = specService.loadContent(spec);
        model.addAttribute("project", project);
        model.addAttribute("spec", spec);
        model.addAttribute("content", content);
        model.addAttribute("prompt", specService.buildPrompt(project, spec, content));
        model.addAttribute("items", specService.acceptanceItems(spec.getId()));
        return "export";
    }

    @GetMapping("/projects/{id}/download/{type}")
    public ResponseEntity<byte[]> download(Authentication auth, @PathVariable long id,
                                           @PathVariable String type) {
        Project project = projectService.requireOwned(id, userId(auth));
        Specification spec = specRepository.findLatestByProject(id).orElseThrow();
        if (!"CONFIRMED".equals(spec.getStatus())) {
            throw new IllegalArgumentException("请先确认规格后再下载");
        }
        SpecContent content = specService.loadContent(spec);
        String body;
        String ext;
        if ("spec".equals(type)) {
            body = specService.specMarkdown(project, spec, content);
            ext = "md";
        } else if ("review".equals(type)) {
            body = specService.reviewMarkdown(project, spec, specService.reviews(spec.getId()));
            ext = "md";
        } else if ("prompt".equals(type)) {
            body = specService.buildPrompt(project, spec, content);
            ext = "txt";
        } else {
            throw new IllegalArgumentException("不支持的下载类型");
        }
        String filename = "sdd-" + type + "-v" + spec.getVersionNo() + "." + ext;
        HttpHeaders headers = new HttpHeaders();
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build());
        headers.setContentType(MediaType.parseMediaType("text/plain;charset=UTF-8"));
        return ResponseEntity.ok().headers(headers).body(body.getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/projects/{id}/download/pack")
    public ResponseEntity<byte[]> downloadPack(Authentication auth, @PathVariable long id) throws java.io.IOException {
        Project project = projectService.requireOwned(id, userId(auth));
        Specification spec = specRepository.findLatestByProject(id).orElseThrow();
        if (!"CONFIRMED".equals(spec.getStatus())) {
            throw new IllegalArgumentException("请先确认规格后再下载");
        }
        SpecContent content = specService.loadContent(spec);
        List<Review> reviews = specService.reviews(spec.getId());
        List<AcceptanceItem> items = specService.acceptanceItems(spec.getId());
        String prompt = specService.buildPrompt(project, spec, content);
        byte[] zip = vibePackService.buildPack(project, spec, content, reviews, items, prompt);
        String filename = "sdd-vibe-pack-v" + spec.getVersionNo() + ".zip";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build());
        headers.setContentType(MediaType.parseMediaType("application/zip"));
        return ResponseEntity.ok().headers(headers).body(zip);
    }

    @GetMapping("/projects/{id}/archive")
    public String archive(Authentication auth, @PathVariable long id, Model model) {
        Project project = projectService.requireOwned(id, userId(auth));
        List<Specification> confirmed = specRepository.findByProject(id).stream()
                .filter(s -> s.getConfirmedAt() != null)
                .toList();
        model.addAttribute("project", project);
        model.addAttribute("specs", confirmed);
        model.addAttribute("records", specService.archiveRecords(id));
        return "archive";
    }

    @GetMapping("/projects/{id}/versions")
    public String versions(Authentication auth, @PathVariable long id, Model model) {
        Project project = projectService.requireOwned(id, userId(auth));
        model.addAttribute("project", project);
        model.addAttribute("versions", specService.versions(id));
        return "versions";
    }

    @GetMapping("/projects/{id}/versions/compare")
    public String compare(Authentication auth, @PathVariable long id,
                          @RequestParam long from, @RequestParam long to, Model model) {
        Project project = projectService.requireOwned(id, userId(auth));
        Specification a = specRepository.findById(from)
                .filter(s -> s.getProjectId() != null && s.getProjectId() == id)
                .orElseThrow(() -> new IllegalArgumentException("版本不存在或无权访问"));
        Specification b = specRepository.findById(to)
                .filter(s -> s.getProjectId() != null && s.getProjectId() == id)
                .orElseThrow(() -> new IllegalArgumentException("版本不存在或无权访问"));
        model.addAttribute("project", project);
        model.addAttribute("fromSpec", a);
        model.addAttribute("toSpec", b);
        model.addAttribute("diffs", specService.compare(a, b));
        return "compare";
    }

    @PostMapping("/projects/{id}/versions/{verId}/rollback")
    public String rollback(Authentication auth, @PathVariable long id, @PathVariable long verId, RedirectAttributes ra) {
        Project project = projectService.requireOwned(id, userId(auth));
        Specification source = specRepository.findById(verId)
                .filter(s -> s.getProjectId() != null && s.getProjectId() == id)
                .orElseThrow(() -> new IllegalArgumentException("版本不存在或无权访问"));
        Specification copy = specService.rollback(project, source);
        ra.addFlashAttribute("success", "已从v" + source.getVersionNo() + "回滚为v" + copy.getVersionNo() + "草稿，请重新审查");
        return "redirect:/projects/" + id + "/spec";
    }
}
