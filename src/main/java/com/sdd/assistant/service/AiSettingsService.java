package com.sdd.assistant.service;

import com.sdd.assistant.model.AiSetting;
import com.sdd.assistant.repository.AiSettingRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.util.Locale;
import java.util.Optional;

@Service
public class AiSettingsService {
    private final AiSettingRepository repository;
    private final CryptoService cryptoService;
    private final String serverBaseUrl;
    private final String serverApiKey;
    private final String serverModel;
    private final boolean allowPrivateHosts;

    public AiSettingsService(AiSettingRepository repository, CryptoService cryptoService,
                             @Value("${app.ai.base-url:}") String serverBaseUrl,
                             @Value("${app.ai.api-key:}") String serverApiKey,
                             @Value("${app.ai.model:}") String serverModel,
                             @Value("${app.ai.allow-private-hosts:false}") boolean allowPrivateHosts) {
        this.repository = repository;
        this.cryptoService = cryptoService;
        this.serverBaseUrl = serverBaseUrl == null ? "" : serverBaseUrl.trim();
        this.serverApiKey = serverApiKey == null ? "" : serverApiKey.trim();
        this.serverModel = serverModel == null ? "" : serverModel.trim();
        this.allowPrivateHosts = allowPrivateHosts;
    }

    public Optional<AiSetting> findAccountSetting(long userId) {
        return repository.findByUserId(userId);
    }

    public AiConfig resolve(long userId) {
        Optional<AiSetting> setting = repository.findByUserId(userId);
        if (setting.isPresent()) {
            AiSetting s = setting.get();
            if (!blank(s.getBaseUrl()) && !blank(s.getModel()) && !blank(s.getApiKeyEnc())) {
                return new AiConfig(s.getBaseUrl(), cryptoService.decrypt(s.getApiKeyEnc()), s.getModel(), "当前账号配置");
            }
        }
        if (!serverBaseUrl.isEmpty() && !serverApiKey.isEmpty() && !serverModel.isEmpty()) {
            return new AiConfig(serverBaseUrl, serverApiKey, serverModel, "部署者环境变量");
        }
        return null;
    }

    public void save(long userId, String baseUrl, String model, String apiKey) {
        String url = baseUrl == null ? "" : baseUrl.trim();
        String modelName = model == null ? "" : model.trim();
        String key = apiKey == null ? "" : apiKey.trim();
        validateBaseUrl(url);
        if (modelName.isEmpty() || modelName.length() > 100) {
            throw new IllegalArgumentException("模型名称必填且不超过100字符");
        }
        Optional<AiSetting> existing = repository.findByUserId(userId);
        String enc;
        if (!key.isEmpty()) {
            if (key.length() > 500) {
                throw new IllegalArgumentException("API密钥过长");
            }
            enc = cryptoService.encrypt(key);
        } else if (existing.isPresent()) {
            enc = existing.get().getApiKeyEnc();
        } else {
            throw new IllegalArgumentException("首次配置需要填写API密钥");
        }
        repository.upsert(userId, url, modelName, enc);
    }

    public AiConfig buildCandidate(long userId, String baseUrl, String model, String apiKey) {
        String url = baseUrl == null ? "" : baseUrl.trim();
        String modelName = model == null ? "" : model.trim();
        String key = apiKey == null ? "" : apiKey.trim();
        validateBaseUrl(url);
        if (modelName.isEmpty() || modelName.length() > 100) {
            throw new IllegalArgumentException("模型名称必填且不超过100字符");
        }
        if (key.isEmpty()) {
            AiSetting existing = repository.findByUserId(userId)
                    .orElseThrow(() -> new IllegalArgumentException("请先填写API密钥"));
            key = cryptoService.decrypt(existing.getApiKeyEnc());
        }
        return new AiConfig(url, key, modelName, "测试配置");
    }

    public void clear(long userId) {
        repository.deleteByUserId(userId);
    }

    public void validateBaseUrl(String url) {
        if (url.isEmpty() || url.length() > 255) {
            throw new IllegalArgumentException("API地址必填且不超过255字符");
        }
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || host == null || !(scheme.equalsIgnoreCase("https") || scheme.equalsIgnoreCase("http"))) {
                throw new IllegalArgumentException("API地址必须是合法的http或https地址");
            }
            if (uri.getUserInfo() != null) {
                throw new IllegalArgumentException("API地址不能包含用户信息");
            }
            String h = host.toLowerCase(Locale.ROOT);
            if (!allowPrivateHosts && (h.equals("localhost") || h.endsWith(".localhost") || h.equals("0.0.0.0") || h.equals("::1") || h.equals("[::1]")
                    || h.startsWith("fe80:") || h.startsWith("fc") || h.startsWith("fd")
                    || h.startsWith("127.") || h.startsWith("10.") || h.startsWith("192.168.")
                    || h.startsWith("169.254.") || isPrivate172(h))) {
                throw new IllegalArgumentException("API地址不能指向本机或内网地址");
            }
            if (uri.getQuery() != null || uri.getFragment() != null) {
                throw new IllegalArgumentException("API地址不能包含查询参数或片段");
            }
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("API地址格式不正确");
        }
    }

    private boolean isPrivate172(String host) {
        if (!host.startsWith("172.")) {
            return false;
        }
        String[] parts = host.split("\\.");
        if (parts.length < 2) {
            return false;
        }
        try {
            int second = Integer.parseInt(parts[1]);
            return second >= 16 && second <= 31;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
