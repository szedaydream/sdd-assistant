package com.sdd.assistant.model;

public class Review {
    private Long id;
    private Long specId;
    private String role;
    private String priority;
    private String finding;
    private String verdict;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSpecId() { return specId; }
    public void setSpecId(Long specId) { this.specId = specId; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public String getFinding() { return finding; }
    public void setFinding(String finding) { this.finding = finding; }
    public String getVerdict() { return verdict; }
    public void setVerdict(String verdict) { this.verdict = verdict; }
}
