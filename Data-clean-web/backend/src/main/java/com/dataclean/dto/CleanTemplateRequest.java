package com.dataclean.dto;

public class CleanTemplateRequest {
    private String templateName;
    private String description;
    private CleanRequest rules;

    public String getTemplateName() { return templateName; }
    public void setTemplateName(String templateName) { this.templateName = templateName; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public CleanRequest getRules() { return rules; }
    public void setRules(CleanRequest rules) { this.rules = rules; }
}
