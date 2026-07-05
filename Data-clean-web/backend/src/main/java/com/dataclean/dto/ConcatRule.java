package com.dataclean.dto;

public class ConcatRule {
    private boolean enabled = true;
    private String fieldName;
    private String prefix;
    private String suffix;
    private boolean skipBlank = true;

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getFieldName() { return fieldName; }
    public void setFieldName(String fieldName) { this.fieldName = fieldName; }
    public String getPrefix() { return prefix; }
    public void setPrefix(String prefix) { this.prefix = prefix; }
    public String getSuffix() { return suffix; }
    public void setSuffix(String suffix) { this.suffix = suffix; }
    public boolean isSkipBlank() { return skipBlank; }
    public void setSkipBlank(boolean skipBlank) { this.skipBlank = skipBlank; }
}
