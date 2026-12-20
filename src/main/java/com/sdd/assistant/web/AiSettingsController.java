package com.sdd.assistant.web;

import com.sdd.assistant.model.AppUser;
import com.sdd.assistant.model.AiSetting;
import com.sdd.assistant.service.AiConfig;
import com.sdd.assistant.service.AiSettingsService;
import com.sdd.assistant.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Optional;

@Controller
public class AiSettingsController {
    private final AiSettingsService aiSettingsService;
    private final UserService userService;

    public AiSettingsController(AiSettingsService aiSettingsService, UserService userService) {
        this.aiSettingsService = aiSettingsService;
        this.userService = userService;
    }

    private long userId(Authentication auth) {
        return userService.findByUsername(auth.getName())
                .map(AppUser::getId)
                .orElseThrow(() -> new IllegalStateException("未登录"));
    }

    @GetMapping("/settings/ai")
    public String page(Authentication auth, Model model) {
        long uid = userId(auth);
        Optional<AiSetting> setting = aiSettingsService.findAccountSetting(uid);
        AiConfig resolved = aiSettingsService.resolve(uid);
        model.addAttribute("setting", setting.orElse(null));
        model.addAttribute("hasKey", setting.isPresent());
        model.addAttribute("effectiveSource", resolved == null ? "未配置" : resolved.getSource());
        return "ai-settings";
    }

    @PostMapping("/settings/ai")
    public String save(Authentication auth,
                       @RequestParam String baseUrl,
                       @RequestParam("model") String modelName,
                       @RequestParam(required = false) String apiKey,
                       RedirectAttributes ra) {
        try {
            aiSettingsService.save(userId(auth), baseUrl, modelName, apiKey);
            ra.addFlashAttribute("success", "模型配置已保存，只对当前账号生效");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/settings/ai";
    }

    @PostMapping("/settings/ai/clear")
    public String clear(Authentication auth, RedirectAttributes ra) {
        aiSettingsService.clear(userId(auth));
        ra.addFlashAttribute("success", "已清除当前账号的模型配置");
        return "redirect:/settings/ai";
    }
}
