package com.sdd.assistant.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.SecureRandom;
import java.util.Base64;

@Service
public class CryptoService {
    private final SecretKeySpec key;

    public CryptoService(@Value("${app.crypto.key:}") String envKey,
                         @Value("${app.crypto.key-file:.sdd-crypto.key}") String keyFile) {
        byte[] raw;
        if (envKey != null && !envKey.isBlank()) {
            raw = decodeConfiguredKey(envKey.trim());
        } else {
            raw = loadOrCreateKeyFile(Paths.get(keyFile));
        }
        this.key = new SecretKeySpec(raw, "AES");
    }

    public String encrypt(String plain) {
        if (plain == null) {
            return null;
        }
        try {
            byte[] iv = new byte[12];
            new SecureRandom().nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv));
            byte[] encrypted = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] combined = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(encrypted, 0, combined, iv.length, encrypted.length);
            return Base64.getEncoder().encodeToString(combined);
        } catch (Exception e) {
            throw new IllegalStateException("密钥加密失败");
        }
    }

    public String decrypt(String encoded) {
        if (encoded == null) {
            return null;
        }
        try {
            byte[] combined = Base64.getDecoder().decode(encoded);
            byte[] iv = new byte[12];
            byte[] cipherText = new byte[combined.length - iv.length];
            System.arraycopy(combined, 0, iv, 0, iv.length);
            System.arraycopy(combined, iv.length, cipherText, 0, cipherText.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, iv));
            return new String(cipher.doFinal(cipherText), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("密钥解密失败，请重新配置");
        }
    }

    private byte[] loadOrCreateKeyFile(Path path) {
        try {
            if (Files.exists(path)) {
                byte[] existing = Base64.getDecoder().decode(Files.readString(path, StandardCharsets.UTF_8).trim());
                if (existing.length != 32) {
                    throw new IllegalStateException("本地加密密钥长度不正确");
                }
                restrictPermissions(path);
                return existing;
            }
            byte[] generated = new byte[32];
            new SecureRandom().nextBytes(generated);
            Files.writeString(path, Base64.getEncoder().encodeToString(generated), StandardCharsets.UTF_8);
            restrictPermissions(path);
            return generated;
        } catch (Exception e) {
            throw new IllegalStateException("本地加密密钥初始化失败");
        }
    }

    private byte[] decodeConfiguredKey(String value) {
        try {
            byte[] decoded;
            if (value.matches("[0-9a-fA-F]{64}")) {
                decoded = new byte[32];
                for (int i = 0; i < 32; i++) {
                    decoded[i] = (byte) Integer.parseInt(value.substring(i * 2, i * 2 + 2), 16);
                }
            } else {
                decoded = Base64.getDecoder().decode(value);
            }
            if (decoded.length != 32) {
                throw new IllegalArgumentException("not 32 bytes");
            }
            return decoded;
        } catch (Exception e) {
            throw new IllegalStateException("APP_CRYPTO_KEY必须是Base64编码的32字节随机密钥或64位十六进制密钥");
        }
    }

    private void restrictPermissions(Path path) {
        try {
            Files.setPosixFilePermissions(path, java.nio.file.attribute.PosixFilePermissions.fromString("rw-------"));
        } catch (Exception ignored) {
            // Windows and non-POSIX filesystems do not support POSIX permissions.
        }
    }
}
