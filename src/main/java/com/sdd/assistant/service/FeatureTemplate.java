package com.sdd.assistant.service;

public class FeatureTemplate {
    private final String id;
    private final String name;
    private final String description;
    private final String requirementName;
    private final String requirementText;
    private final String constraintsText;

    public FeatureTemplate(String id, String name, String description, String requirementName,
                           String requirementText, String constraintsText) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.requirementName = requirementName;
        this.requirementText = requirementText;
        this.constraintsText = constraintsText;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getRequirementName() { return requirementName; }
    public String getRequirementText() { return requirementText; }
    public String getConstraintsText() { return constraintsText; }
}
