package com.sdd.assistant.model;

public class SpecContent {
    private String functionalDescription = "";
    private String inputsOutputs = "";
    private String constraints = "";
    private String acceptanceCriteria = "";
    private String source = "规则模板";

    public String getFunctionalDescription() { return functionalDescription; }
    public void setFunctionalDescription(String functionalDescription) { this.functionalDescription = functionalDescription; }
    public String getInputsOutputs() { return inputsOutputs; }
    public void setInputsOutputs(String inputsOutputs) { this.inputsOutputs = inputsOutputs; }
    public String getConstraints() { return constraints; }
    public void setConstraints(String constraints) { this.constraints = constraints; }
    public String getAcceptanceCriteria() { return acceptanceCriteria; }
    public void setAcceptanceCriteria(String acceptanceCriteria) { this.acceptanceCriteria = acceptanceCriteria; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
}
