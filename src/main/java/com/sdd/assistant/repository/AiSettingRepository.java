package com.sdd.assistant.repository;

import com.sdd.assistant.model.AiSetting;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class AiSettingRepository {
    private final JdbcTemplate jdbc;

    public AiSettingRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<AiSetting> findByUserId(long userId) {
        List<AiSetting> list = jdbc.query(
                "select user_id, base_url, model, api_key_enc from user_ai_settings where user_id = ?",
                (rs, rowNum) -> {
                    AiSetting s = new AiSetting();
                    s.setUserId(rs.getLong("user_id"));
                    s.setBaseUrl(rs.getString("base_url"));
                    s.setModel(rs.getString("model"));
                    s.setApiKeyEnc(rs.getString("api_key_enc"));
                    return s;
                }, userId);
        return list.stream().findFirst();
    }

    public void upsert(long userId, String baseUrl, String model, String apiKeyEnc) {
        jdbc.update("insert into user_ai_settings(user_id, base_url, model, api_key_enc) values (?, ?, ?, ?) "
                        + "on duplicate key update base_url = values(base_url), model = values(model), api_key_enc = values(api_key_enc), updated_at = current_timestamp",
                userId, baseUrl, model, apiKeyEnc);
    }

    public void deleteByUserId(long userId) {
        jdbc.update("delete from user_ai_settings where user_id = ?", userId);
    }
}
