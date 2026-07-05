package com.dataclean.dto;

import java.util.ArrayList;
import java.util.List;

public class CleanRequest {
    private boolean trimSpaces = true;
    private boolean removeEmptyRows = true;
    private boolean removeDuplicates = true;
    private boolean fillBlank = true;
    private boolean normalizeSeparators = true;
    private boolean removeInvisibleChars = true;
    private boolean fullWidthToHalfWidth = true;
    private boolean normalizeDate = true;
    private boolean normalizeNumber = true;
    private boolean maskSensitive = false;
    private String fillValue = "未知";
    private String targetSeparator = ",";
    private String textCase = "none";
    private String defaultFieldType = "auto";
    private List<String> targetFields = new ArrayList<String>();
    private List<ReplacementRule> replacementRules = new ArrayList<ReplacementRule>();
    private List<ConcatRule> concatRules = new ArrayList<ConcatRule>();

    public boolean isTrimSpaces() { return trimSpaces; }
    public void setTrimSpaces(boolean trimSpaces) { this.trimSpaces = trimSpaces; }
    public boolean isRemoveEmptyRows() { return removeEmptyRows; }
    public void setRemoveEmptyRows(boolean removeEmptyRows) { this.removeEmptyRows = removeEmptyRows; }
    public boolean isRemoveDuplicates() { return removeDuplicates; }
    public void setRemoveDuplicates(boolean removeDuplicates) { this.removeDuplicates = removeDuplicates; }
    public boolean isFillBlank() { return fillBlank; }
    public void setFillBlank(boolean fillBlank) { this.fillBlank = fillBlank; }
    public boolean isNormalizeSeparators() { return normalizeSeparators; }
    public void setNormalizeSeparators(boolean normalizeSeparators) { this.normalizeSeparators = normalizeSeparators; }
    public boolean isRemoveInvisibleChars() { return removeInvisibleChars; }
    public void setRemoveInvisibleChars(boolean removeInvisibleChars) { this.removeInvisibleChars = removeInvisibleChars; }
    public boolean isFullWidthToHalfWidth() { return fullWidthToHalfWidth; }
    public void setFullWidthToHalfWidth(boolean fullWidthToHalfWidth) { this.fullWidthToHalfWidth = fullWidthToHalfWidth; }
    public boolean isNormalizeDate() { return normalizeDate; }
    public void setNormalizeDate(boolean normalizeDate) { this.normalizeDate = normalizeDate; }
    public boolean isNormalizeNumber() { return normalizeNumber; }
    public void setNormalizeNumber(boolean normalizeNumber) { this.normalizeNumber = normalizeNumber; }
    public boolean isMaskSensitive() { return maskSensitive; }
    public void setMaskSensitive(boolean maskSensitive) { this.maskSensitive = maskSensitive; }
    public String getFillValue() { return fillValue; }
    public void setFillValue(String fillValue) { this.fillValue = fillValue; }
    public String getTargetSeparator() { return targetSeparator; }
    public void setTargetSeparator(String targetSeparator) { this.targetSeparator = targetSeparator; }
    public String getTextCase() { return textCase; }
    public void setTextCase(String textCase) { this.textCase = textCase; }
    public String getDefaultFieldType() { return defaultFieldType; }
    public void setDefaultFieldType(String defaultFieldType) { this.defaultFieldType = defaultFieldType; }
    public List<String> getTargetFields() { return targetFields; }
    public void setTargetFields(List<String> targetFields) { this.targetFields = targetFields; }
    public List<ReplacementRule> getReplacementRules() { return replacementRules; }
    public void setReplacementRules(List<ReplacementRule> replacementRules) { this.replacementRules = replacementRules; }
    public List<ConcatRule> getConcatRules() { return concatRules; }
    public void setConcatRules(List<ConcatRule> concatRules) { this.concatRules = concatRules; }
}
