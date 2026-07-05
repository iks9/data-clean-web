package com.dataclean.dto;

import java.util.LinkedHashMap;
import java.util.Map;

public class CleanRuleFlowRequest {
    private String flowName;
    private String description;
    private Boolean enabled = true;
    private Map<String, Object> flow = new LinkedHashMap<String, Object>();

    public String getFlowName() { return flowName; }
    public void setFlowName(String flowName) { this.flowName = flowName; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public Map<String, Object> getFlow() { return flow; }
    public void setFlow(Map<String, Object> flow) { this.flow = flow; }
}
