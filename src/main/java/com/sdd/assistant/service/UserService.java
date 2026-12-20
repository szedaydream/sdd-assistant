package com.sdd.assistant.service;

import com.sdd.assistant.model.AppUser;
import com.sdd.assistant.repository.UserRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class UserService {
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_]{3,30}$");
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
        if (password == null || password.length() < 8) {
            throw new IllegalArgumentException("密码至少8位");
        }
        if (!password.equals(confirmPassword)) {
            throw new IllegalArgumentException("两次输入的密码不一致");
        }
        inviteService.consume(inviteCode);
        try {
            userRepository.insert(username, passwordEncoder.encode(password));
        } catch (DuplicateKeyException e) {
            throw new IllegalArgumentException("用户名已存在");
        }
    }
}
