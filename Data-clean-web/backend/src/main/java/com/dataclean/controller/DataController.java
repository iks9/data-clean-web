package com.dataclean.controller;

import com.dataclean.dto.ApiResponse;
import com.dataclean.dto.CleanRequest;
import com.dataclean.dto.CleanRuleFlowRequest;
import com.dataclean.dto.CleanTemplateRequest;
import com.dataclean.dto.FieldOperationRequest;
import com.dataclean.dto.RowUpdateRequest;
import com.dataclean.dto.TaskDownloadFile;
import com.dataclean.entity.CleanIssueRecord;
import com.dataclean.entity.DataFile;
import com.dataclean.entity.OperationLog;
import com.dataclean.service.DataService;
import com.dataclean.service.TaskService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class DataController {
    private final DataService dataService;
    private final TaskService taskService;

    public DataController(DataService dataService, TaskService taskService) {
        this.dataService = dataService;
        this.taskService = taskService;
    }

    @GetMapping("/dashboard")
    public ApiResponse<Map<String, Object>> dashboard() {
        return ApiResponse.ok(dataService.dashboard());
    }

    @GetMapping("/files")
    public ApiResponse<List<DataFile>> files(@RequestParam(required = false) String keyword) {
        return ApiResponse.ok(dataService.listFiles(keyword));
    }

    @GetMapping("/system/health")
    public ApiResponse<Map<String, Object>> health() {
        return ApiResponse.ok(dataService.health());
    }

    @GetMapping("/audit/logs")
    public ApiResponse<List<OperationLog>> operationLogs() {
        return ApiResponse.ok(dataService.listOperationLogs());
    }

    @GetMapping("/tasks")
    public ApiResponse<List<Map<String, Object>>> tasks() {
        return ApiResponse.ok(taskService.listTasks());
    }

    @GetMapping("/tasks/{id}")
    public ApiResponse<Map<String, Object>> taskDetail(@PathVariable Long id) {
        return ApiResponse.ok(taskService.getTask(id));
    }

    @GetMapping("/tasks/{id}/download")
    public ResponseEntity<byte[]> downloadTaskResult(@PathVariable Long id) throws Exception {
        TaskDownloadFile file = taskService.downloadTaskResult(id);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(file.getContentType()));
        headers.setContentDisposition(ContentDisposition.attachment().filename(file.getFileName(), StandardCharsets.UTF_8).build());
        return ResponseEntity.ok().headers(headers).body(file.getBytes());
    }

    @GetMapping("/clean/templates")
    public ApiResponse<List<Map<String, Object>>> cleanTemplates() throws Exception {
        return ApiResponse.ok(dataService.listCleanTemplates());
    }

    @PostMapping("/clean/templates")
    public ApiResponse<Map<String, Object>> saveCleanTemplate(@RequestBody CleanTemplateRequest request) throws Exception {
        return ApiResponse.ok(dataService.saveCleanTemplate(request));
    }

    @DeleteMapping("/clean/templates/{id}")
    public ApiResponse<String> deleteCleanTemplate(@PathVariable Long id) {
        dataService.deleteCleanTemplate(id);
        return ApiResponse.ok("清洗模板已删除");
    }

    @GetMapping("/clean/rule-flows")
    public ApiResponse<List<Map<String, Object>>> cleanRuleFlows() throws Exception {
        return ApiResponse.ok(dataService.listCleanRuleFlows());
    }

    @PostMapping("/clean/rule-flows")
    public ApiResponse<Map<String, Object>> saveCleanRuleFlow(@RequestBody CleanRuleFlowRequest request) throws Exception {
        return ApiResponse.ok(dataService.saveCleanRuleFlow(request));
    }

    @DeleteMapping("/clean/rule-flows/{id}")
    public ApiResponse<String> deleteCleanRuleFlow(@PathVariable Long id) {
        dataService.deleteCleanRuleFlow(id);
        return ApiResponse.ok("规则流程已删除");
    }

    @PostMapping("/system/recalculate")
    public ApiResponse<Map<String, Object>> recalculateStats() throws Exception {
        return ApiResponse.ok(dataService.recalculateStats());
    }

    @DeleteMapping("/files/batch")
    public ApiResponse<String> batchDelete(@RequestBody List<Long> ids) throws Exception {
        int count = dataService.deleteFiles(ids);
        return ApiResponse.ok("已删除 " + count + " 个文件");
    }

    @DeleteMapping("/files/{id}")
    public ApiResponse<String> delete(@PathVariable Long id) throws Exception {
        dataService.deleteFile(id);
        return ApiResponse.ok("删除成功");
    }

    @PostMapping("/files/upload")
    public ApiResponse<DataFile> upload(@RequestParam("file") MultipartFile file,
                                        @RequestParam(required = false) String businessCategory,
                                        @RequestParam(required = false) String businessSource,
                                        @RequestParam(required = false) String tags) throws Exception {
        return ApiResponse.ok(dataService.upload(file, businessCategory, businessSource, tags));
    }

    @PostMapping("/files/upload/batch")
    public ApiResponse<List<Map<String, Object>>> uploadBatch(@RequestParam("files") MultipartFile[] files,
                                                              @RequestParam(required = false) String businessCategory,
                                                              @RequestParam(required = false) String businessSource,
                                                              @RequestParam(required = false) String tags) {
        if (files == null || files.length == 0) {
            throw new IllegalArgumentException("请至少选择一个文件");
        }
        List<Map<String, Object>> result = new ArrayList<Map<String, Object>>();
        for (MultipartFile file : files) {
            Map<String, Object> item = new LinkedHashMap<String, Object>();
            item.put("fileName", file == null ? "" : file.getOriginalFilename());
            try {
                DataFile saved = dataService.upload(file, businessCategory, businessSource, tags);
                item.put("success", true);
                item.put("message", "已入库");
                item.put("file", saved);
                item.put("fileId", saved.getId());
            } catch (Exception e) {
                item.put("success", false);
                item.put("message", e.getMessage() == null ? "上传失败" : e.getMessage());
            }
            result.add(item);
        }
        return ApiResponse.ok(result);
    }

    @GetMapping("/files/{id}/preview")
    public ApiResponse<Map<String, Object>> preview(@PathVariable Long id,
                                                    @RequestParam(defaultValue = "1") int page,
                                                    @RequestParam(defaultValue = "10") int size,
                                                    @RequestParam(required = false) String filterField,
                                                    @RequestParam(required = false) String filterOperator,
                                                    @RequestParam(required = false) String filterValue,
                                                    @RequestParam(required = false) String filterValue2) throws Exception {
        return ApiResponse.ok(dataService.preview(id, page, size, filterField, filterOperator, filterValue, filterValue2));
    }

    @PatchMapping("/files/{id}/rows/{rowIndex}")
    public ApiResponse<Map<String, Object>> updateRow(@PathVariable Long id,
                                                      @PathVariable Integer rowIndex,
                                                      @RequestBody RowUpdateRequest request) throws Exception {
        return ApiResponse.ok(dataService.updateRow(id, rowIndex, request));
    }

    @GetMapping("/files/{id}/profile")
    public ApiResponse<Map<String, Object>> profile(@PathVariable Long id) throws Exception {
        return ApiResponse.ok(dataService.profile(id));
    }

    @GetMapping("/files/{id}/smart-analysis")
    public ApiResponse<Map<String, Object>> smartAnalysis(@PathVariable Long id) throws Exception {
        return ApiResponse.ok(dataService.smartAnalysis(id));
    }

    @PostMapping("/files/{id}/clean")
    public ApiResponse<Map<String, Object>> clean(@PathVariable Long id, @RequestBody CleanRequest request) throws Exception {
        return ApiResponse.ok(dataService.clean(id, request));
    }

    @PostMapping("/files/{id}/clean/async")
    public ApiResponse<Map<String, Object>> cleanAsync(@PathVariable Long id, @RequestBody CleanRequest request) throws Exception {
        return ApiResponse.ok(taskService.startCleanTask(id, request));
    }

    @PostMapping("/files/{id}/clean/preview")
    public ApiResponse<Map<String, Object>> previewClean(@PathVariable Long id,
                                                         @RequestBody CleanRequest request,
                                                         @RequestParam(defaultValue = "20") int size) throws Exception {
        return ApiResponse.ok(dataService.previewClean(id, request, size));
    }

    @GetMapping("/files/{id}/versions")
    public ApiResponse<List<Map<String, Object>>> fileVersions(@PathVariable Long id) {
        return ApiResponse.ok(dataService.listFileVersions(id));
    }

    @PostMapping("/files/{id}/versions/{versionId}/restore")
    public ApiResponse<Map<String, Object>> restoreFileVersion(@PathVariable Long id, @PathVariable Long versionId) throws Exception {
        return ApiResponse.ok(dataService.restoreFileVersion(id, versionId));
    }

    @PostMapping("/files/{id}/fields")
    public ApiResponse<Map<String, Object>> applyFieldOperations(@PathVariable Long id, @RequestBody FieldOperationRequest request) throws Exception {
        return ApiResponse.ok(dataService.applyFieldOperations(id, request));
    }

    @GetMapping("/files/{id}/clean/issues")
    public ApiResponse<List<CleanIssueRecord>> cleanIssues(@PathVariable Long id) {
        return ApiResponse.ok(dataService.cleanIssues(id));
    }

    @GetMapping("/files/{id}/clean/issues/export")
    public ResponseEntity<byte[]> exportCleanIssues(@PathVariable Long id) throws Exception {
        byte[] bytes = dataService.exportCleanIssues(id);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType("text", "csv", StandardCharsets.UTF_8));
        headers.setContentDisposition(ContentDisposition.attachment().filename(dataService.exportCleanIssuesFileName(id), StandardCharsets.UTF_8).build());
        return ResponseEntity.ok().headers(headers).body(bytes);
    }

    @GetMapping("/files/{id}/analysis")
    public ApiResponse<Map<String, Object>> analysis(@PathVariable Long id,
                                                     @RequestParam(required = false) String dimension,
                                                     @RequestParam(required = false) String measure,
                                                     @RequestParam(defaultValue = "count") String aggregate,
                                                     @RequestParam(defaultValue = "20") int limit) throws Exception {
        return ApiResponse.ok(dataService.analysis(id, dimension, measure, aggregate, limit));
    }

    @GetMapping("/files/{id}/analysis/snapshots")
    public ApiResponse<List<Map<String, Object>>> analysisSnapshots(@PathVariable Long id) throws Exception {
        return ApiResponse.ok(dataService.listAnalysisSnapshots(id));
    }

    @GetMapping("/files/{id}/report")
    public ApiResponse<Map<String, Object>> report(@PathVariable Long id) throws Exception {
        return ApiResponse.ok(dataService.report(id));
    }

    @GetMapping("/files/{id}/export")
    public ResponseEntity<byte[]> exportCsv(@PathVariable Long id) throws Exception {
        byte[] bytes = dataService.exportCsv(id);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType("text", "csv", StandardCharsets.UTF_8));
        headers.setContentDisposition(ContentDisposition.attachment().filename(dataService.exportCsvFileName(id), StandardCharsets.UTF_8).build());
        return ResponseEntity.ok().headers(headers).body(bytes);
    }

    @PostMapping("/files/{id}/export/async")
    public ApiResponse<Map<String, Object>> exportAsync(@PathVariable Long id,
                                                        @RequestParam(defaultValue = "csv") String format) throws Exception {
        return ApiResponse.ok(taskService.startExportTask(id, format));
    }

    @GetMapping("/files/{id}/export/excel")
    public ResponseEntity<byte[]> exportExcel(@PathVariable Long id) throws Exception {
        byte[] bytes = dataService.exportExcel(id);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType("application", "vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        headers.setContentDisposition(ContentDisposition.attachment().filename(dataService.exportExcelFileName(id), StandardCharsets.UTF_8).build());
        return ResponseEntity.ok().headers(headers).body(bytes);
    }

    @GetMapping("/files/export/batch")
    public ResponseEntity<byte[]> exportBatch(@RequestParam List<Long> ids) throws Exception {
        byte[] bytes = dataService.exportBatchZip(ids);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType("application", "zip"));
        headers.setContentDisposition(ContentDisposition.attachment().filename("data_files_export.zip", StandardCharsets.UTF_8).build());
        return ResponseEntity.ok().headers(headers).body(bytes);
    }

    @PostMapping("/files/export/batch/async")
    public ApiResponse<Map<String, Object>> exportBatchAsync(@RequestBody List<Long> ids) throws Exception {
        return ApiResponse.ok(taskService.startBatchExportTask(ids));
    }

    @GetMapping("/files/{id}/report/export")
    public ResponseEntity<byte[]> exportReport(@PathVariable Long id) throws Exception {
        byte[] bytes = dataService.exportReportDoc(id);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType("application", "msword", StandardCharsets.UTF_8));
        headers.setContentDisposition(ContentDisposition.attachment().filename("analysis_report.doc", StandardCharsets.UTF_8).build());
        return ResponseEntity.ok().headers(headers).body(bytes);
    }
}
