package com.sdd.assistant.service;

public class FieldDiff {
    private final String label;
    private final String oldText;
    private final String newText;
    private final boolean changed;

    public FieldDiff(String label, String oldText, String newText, boolean changed) {
        this.label = label;
        this.oldText = oldText;
        this.newText = newText;
        this.changed = changed;
    }

    public String getLabel() { return label; }
    public String getOldText() { return oldText; }
    public String getNewText() { return newText; }
    public boolean isChanged() { return changed; }
}
