package com.sdd.assistant.service;

public class AiConfig {
    private final String baseUrl;
    private final String apiKey;
    private final String model;
    private final String source;

    public AiConfig(String baseUrl, String apiKey, String model, String source) {
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.model = model;
        this.source = source;
    }

    public String getBaseUrl() { return baseUrl; }
    public String getApiKey() { return apiKey; }
    public String getModel() { return model; }
    public String getSource() { return source; }
}
