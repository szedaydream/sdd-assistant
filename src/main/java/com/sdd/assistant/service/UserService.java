package com.sdd.assistant.service;

import com.sdd.assistant.model.AppUser;
import com.sdd.assistant.repository.UserRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class UserService {
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_]{3,30}$");
    private static final Set<String> COMMON_PASSWORDS = Set.of(
            "12345678", "123456789", "1234567890", "password", "password1", "passw0rd",
            "qwerty12", "qwerty123", "abc12345", "admin123", "11111111", "00000000",
            "iloveyou", "welcome1", "letmein1", "changeme");
    private final UserRepository userRepository;
    private final InviteService inviteService;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, InviteService inviteService, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.inviteService = inviteService;
        this.passwordEncoder = passwordEncoder;
    }

    public Optional<AppUser> findByUsername(String username) {
        return userRepository.findByUsername(username);
    }

    @Transactional
    public void register(String username, String password, String confirmPassword, String inviteCode) {
        if (username == null || !USERNAME_PATTERN.matcher(username).matches()) {
            throw new IllegalArgumentException("用户名需为3-30位字母、数字或下划线");
        }
        if (password == null || password.length() < 8 || password.length() > 128) {
            throw new IllegalArgumentException("密码长度需为8-128位");
        }
        if (password.toLowerCase(Locale.ROOT).contains(username.toLowerCase(Locale.ROOT))
                || COMMON_PASSWORDS.contains(password.toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("密码过于简单，请更换密码");
        }
        int classes = 0;
        if (password.matches(".*[a-z].*")) classes++;
        if (password.matches(".*[A-Z].*")) classes++;
        if (password.matches(".*[0-9].*")) classes++;
        if (password.matches(".*[^A-Za-z0-9].*")) classes++;
        if (password.length() < 10 && classes < 2) {
            throw new IllegalArgumentException("密码至少10位，或8位以上且包含两类字符");
        }
        if (!password.equals(confirmPassword)) {
            throw new IllegalArgumentException("两次输入的密码不一致");
        }
        inviteService.consume(inviteCode);
        try {
            userRepository.insert(username, passwordEncoder.encode(password));
        } catch (DuplicateKeyException e) {
            throw new IllegalArgumentException(InviteService.REGISTRATION_ERROR);
        }
    }
}
