package com.sdd.assistant.service;

public class Finding {
    private String role;
    private String priority;
    private String finding;
    private String verdict;

    public Finding(String role, String priority, String finding, String verdict) {
        this.role = role;
        this.priority = priority;
        this.finding = finding;
        this.verdict = verdict;
    }

    public String getRole() { return role; }
    public String getPriority() { return priority; }
    public String getFinding() { return finding; }
    public String getVerdict() { return verdict; }
}
