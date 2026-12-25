package com.sdd.assistant.service;

import com.sdd.assistant.model.AiSetting;
import com.sdd.assistant.repository.AiSettingRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.Inet4Address;
import java.net.InetAddress;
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
                try {
                    validateBaseUrl(s.getBaseUrl());
                    return new AiConfig(s.getBaseUrl(), cryptoService.decrypt(s.getApiKeyEnc()), s.getModel(), "当前账号配置");
                } catch (IllegalArgumentException ignored) {
                    // A previously saved unsafe or unresolvable URL is not reused; fall through.
                }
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
            if (!sameBaseUrl(existing.get().getBaseUrl(), url)) {
                throw new IllegalArgumentException("API地址已变更，请重新填写API密钥");
            }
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
            if (!sameBaseUrl(existing.getBaseUrl(), url)) {
                throw new IllegalArgumentException("API地址已变更，请重新填写API密钥");
            }
            key = cryptoService.decrypt(existing.getApiKeyEnc());
        }
        return new AiConfig(url, key, modelName, "测试配置");
    }

    public void clear(long userId) {
        repository.deleteByUserId(userId);
    }

    public void validateBaseUrl(String url) {
        if (url == null || url.isEmpty() || url.length() > 255) {
            throw new IllegalArgumentException("API地址必填且不超过255字符");
        }
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || host == null || !(scheme.equalsIgnoreCase("https") || scheme.equalsIgnoreCase("http"))) {
                throw new IllegalArgumentException("API地址必须是合法的http或https地址");
            }
            if (!allowPrivateHosts && !scheme.equalsIgnoreCase("https")) {
                throw new IllegalArgumentException("API地址必须使用https");
            }
            if (uri.getUserInfo() != null) {
                throw new IllegalArgumentException("API地址不能包含用户信息");
            }
            if (uri.getQuery() != null || uri.getFragment() != null) {
                throw new IllegalArgumentException("API地址不能包含查询参数或片段");
            }
            String h = host.toLowerCase(Locale.ROOT);
            if (h.startsWith("[") && h.endsWith("]")) {
                h = h.substring(1, h.length() - 1);
            }
            if (h.isEmpty() || h.length() > 253) {
                throw new IllegalArgumentException("API地址格式不正确");
            }
            InetAddress[] addresses;
            try {
                addresses = InetAddress.getAllByName(h);
            } catch (Exception e) {
                throw new IllegalArgumentException("API地址无法解析");
            }
            if (addresses.length == 0) {
                throw new IllegalArgumentException("API地址无法解析");
            }
            if (!allowPrivateHosts) {
                for (InetAddress address : addresses) {
                    if (!isPublicAddress(address)) {
                        throw new IllegalArgumentException("API地址不能指向本机或内网地址");
                    }
                }
            }
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("API地址格式不正确");
        }
    }

    private boolean isPublicAddress(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || address.isMulticastAddress()) {
            return false;
        }
        byte[] b = address.getAddress();
        if (address instanceof Inet4Address || b.length == 4) {
            return isPublicIpv4(b);
        }
        int first = b[0] & 0xff;
        int second = b[1] & 0xff;
        if ((first & 0xfe) == 0xfc) {
            return false; // fc00::/7 unique local
        }
        if (first == 0xfe && (second & 0xc0) == 0x80) {
            return false; // fe80::/10 link-local
        }
        if (first == 0xff) {
            return false; // multicast
        }
        if (first == 0x20 && second == 0x01 && (b[2] & 0xff) == 0x0d && (b[3] & 0xff) == 0xb8) {
            return false; // 2001:db8 documentation
        }
        boolean allZeroPrefix = true;
        for (int i = 0; i < 10; i++) {
            if (b[i] != 0) {
                allZeroPrefix = false;
                break;
            }
        }
        if (allZeroPrefix && (b[10] & 0xff) == 0xff && (b[11] & 0xff) == 0xff) {
            byte[] v4 = new byte[]{b[12], b[13], b[14], b[15]};
            return isPublicIpv4(v4);
        }
        if (allZeroPrefix && (b[10] & 0xff) == 0 && (b[11] & 0xff) == 0) {
            byte[] v4 = new byte[]{b[12], b[13], b[14], b[15]};
            return isPublicIpv4(v4);
        }
        return true;
    }

    private boolean isPublicIpv4(byte[] b) {
        int a = b[0] & 0xff;
        int c = b[1] & 0xff;
        int d = b[2] & 0xff;
        if (a == 0 || a == 10 || a == 127 || a >= 224) {
            return false;
        }
        if (a == 100 && c >= 64 && c <= 127) {
            return false; // CGNAT
        }
        if (a == 169 && c == 254) {
            return false;
        }
        if (a == 172 && c >= 16 && c <= 31) {
            return false;
        }
        if (a == 192 && c == 168) {
            return false;
        }
        if (a == 192 && c == 0 && (d == 0 || d == 2)) {
            return false;
        }
        if (a == 198 && (c == 18 || c == 19)) {
            return false;
        }
        if (a == 198 && c == 51 && d == 100) {
            return false;
        }
        if (a == 203 && c == 0 && d == 113) {
            return false;
        }
        return true;
    }

    private boolean sameBaseUrl(String a, String b) {
        return a != null && b != null
                && a.trim().replaceAll("/+$", "").equalsIgnoreCase(b.trim().replaceAll("/+$", ""));
    }

    private boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
