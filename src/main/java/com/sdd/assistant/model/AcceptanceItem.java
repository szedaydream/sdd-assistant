package com.sdd.assistant.model;

public class AcceptanceItem {
    private Long id;
    private Long specId;
    private String item;
    private String status;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSpecId() { return specId; }
    public void setSpecId(Long specId) { this.specId = specId; }
    public String getItem() { return item; }
    public void setItem(String item) { this.item = item; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
