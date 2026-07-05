package com.dataclean.dto;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class FieldOperationRequest {
    private Map<String, String> renameFields = new LinkedHashMap<String, String>();
    private List<String> deleteFields = new ArrayList<String>();

    public Map<String, String> getRenameFields() { return renameFields; }
    public void setRenameFields(Map<String, String> renameFields) { this.renameFields = renameFields; }
    public List<String> getDeleteFields() { return deleteFields; }
    public void setDeleteFields(List<String> deleteFields) { this.deleteFields = deleteFields; }
}
