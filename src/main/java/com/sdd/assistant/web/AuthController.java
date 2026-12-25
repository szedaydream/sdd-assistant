package com.sdd.assistant.web;

import com.sdd.assistant.service.RegistrationRateLimitService;
import com.sdd.assistant.service.UserService;
import com.sdd.assistant.security.ClientIpResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AuthController {
    private final UserService userService;
    private final RegistrationRateLimitService rateLimitService;
    private final ClientIpResolver clientIpResolver;

    public AuthController(UserService userService, RegistrationRateLimitService rateLimitService,
                          ClientIpResolver clientIpResolver) {
        this.userService = userService;
        this.rateLimitService = rateLimitService;
        this.clientIpResolver = clientIpResolver;
    }

    @GetMapping("/")
    public String root() {
        return "redirect:/projects";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/register")
    public String registerPage() {
        return "register";
    }

    @PostMapping("/register")
    public String register(@RequestParam String username,
                           @RequestParam String password,
                           @RequestParam String confirmPassword,
                           @RequestParam String inviteCode,
                           HttpServletRequest request,
                           RedirectAttributes redirectAttributes) {
        try {
            rateLimitService.check(clientIpResolver.resolve(request));
            userService.register(username, password, confirmPassword, inviteCode);
            redirectAttributes.addFlashAttribute("success", "注册成功，请登录");
            return "redirect:/login";
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
            return "redirect:/register";
        }
    }
}
