package com.dataclean.service;

import com.dataclean.config.RequestUserContext;
import com.dataclean.dto.CleanRequest;
import com.dataclean.dto.TaskDownloadFile;
import com.dataclean.entity.TaskRecord;
import com.dataclean.repository.TaskRecordRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class TaskService {
    private final TaskRecordRepository taskRepository;
    private final TaskRunnerService taskRunnerService;
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();

    public TaskService(TaskRecordRepository taskRepository, TaskRunnerService taskRunnerService) {
        this.taskRepository = taskRepository;
        this.taskRunnerService = taskRunnerService;
    }

    public List<Map<String, Object>> listTasks() {
        List<TaskRecord> tasks = taskRepository.findTop100ByOwnerUsernameOrderByCreatedAtDesc(currentUsername());
        List<Map<String, Object>> result = new ArrayList<Map<String, Object>>();
        for (TaskRecord task : tasks) {
            result.add(taskMap(task));
        }
        return result;
    }

    public Map<String, Object> getTask(Long id) {
        return taskMap(ownedTask(id));
    }

    public Map<String, Object> startCleanTask(Long fileId, CleanRequest request) throws Exception {
        TaskRecord task = createTask("CLEAN", "清洗文件任务", "FILE", fileId, request);
        taskRunnerService.runCleanTask(task.getId(), fileId, request, task.getOwnerUsername());
        return taskMap(task);
    }

    public Map<String, Object> startExportTask(Long fileId, String format) throws Exception {
        String normalizedFormat = normalizeExportFormat(format);
        Map<String, String> request = new LinkedHashMap<String, String>();
        request.put("format", normalizedFormat);
        TaskRecord task = createTask("EXPORT_" + normalizedFormat.toUpperCase(), "导出文件任务 - " + normalizedFormat.toUpperCase(), "FILE", fileId, request);
        taskRunnerService.runExportTask(task.getId(), fileId, normalizedFormat, task.getOwnerUsername());
        return taskMap(task);
    }

    public Map<String, Object> startBatchExportTask(List<Long> fileIds) throws Exception {
        TaskRecord task = createTask("EXPORT_BATCH_ZIP", "批量导出 ZIP 任务", "FILE_BATCH", null, fileIds);
        taskRunnerService.runBatchExportTask(task.getId(), fileIds, task.getOwnerUsername());
        return taskMap(task);
    }

    public TaskDownloadFile downloadTaskResult(Long id) throws Exception {
        TaskRecord task = ownedTask(id);
        if (!"SUCCESS".equals(task.getStatus()) || isBlank(task.getResultFilePath())) {
            throw new IllegalArgumentException("任务尚未生成可下载结果");
        }
        Path resultPath = Paths.get(task.getResultFilePath());
        if (!Files.isRegularFile(resultPath)) {
            throw new IllegalArgumentException("任务结果文件已被清理或不存在，请重新提交导出任务");
        }
        byte[] bytes = Files.readAllBytes(resultPath);
        return new TaskDownloadFile(bytes, task.getResultFileName(), task.getResultContentType());
    }

    private TaskRecord createTask(String taskType, String title, String targetType, Long targetId, Object request) throws Exception {
        TaskRecord task = new TaskRecord();
        task.setOwnerUsername(currentUsername());
        task.setTaskType(taskType);
        task.setStatus("PENDING");
        task.setTitle(title);
        task.setTargetType(targetType);
        task.setTargetId(targetId);
        task.setProgress(0);
        task.setMessage("任务已提交，等待后台执行");
        task.setRequestJson(mapper.writeValueAsString(request));
        task.setCreatedAt(LocalDateTime.now());
        return taskRepository.save(task);
    }

    private TaskRecord ownedTask(Long id) {
        return taskRepository.findByIdAndOwnerUsername(id, currentUsername())
                .orElseThrow(() -> new IllegalArgumentException("任务不存在或无权访问"));
    }

    private String currentUsername() {
        return RequestUserContext.getUsername();
    }

    private String normalizeExportFormat(String format) {
        String value = format == null ? "csv" : format.trim().toLowerCase();
        if (!"csv".equals(value) && !"excel".equals(value) && !"report".equals(value)) {
            throw new IllegalArgumentException("导出格式仅支持 csv、excel、report");
        }
        return value;
    }

    private Map<String, Object> taskMap(TaskRecord task) {
        Map<String, Object> item = new LinkedHashMap<String, Object>();
        item.put("id", task.getId());
        item.put("ownerUsername", task.getOwnerUsername());
        item.put("taskType", task.getTaskType());
        item.put("status", task.getStatus());
        item.put("title", task.getTitle());
        item.put("targetType", task.getTargetType());
        item.put("targetId", task.getTargetId());
        item.put("progress", task.getProgress());
        item.put("message", task.getMessage());
        item.put("resultFileName", task.getResultFileName());
        item.put("resultContentType", task.getResultContentType());
        item.put("result", parseTaskResult(task.getResultJson()));
        item.put("createdAt", task.getCreatedAt());
        item.put("startedAt", task.getStartedAt());
        item.put("finishedAt", task.getFinishedAt());
        boolean hasResultPath = "SUCCESS".equals(task.getStatus()) && !isBlank(task.getResultFilePath());
        boolean downloadable = hasResultPath && Files.isRegularFile(Paths.get(task.getResultFilePath()));
        item.put("downloadable", downloadable);
        item.put("downloadHint", downloadHint(task, hasResultPath, downloadable));
        return item;
    }

    private Object parseTaskResult(String resultJson) {
        if (isBlank(resultJson)) {
            return null;
        }
        try {
            return mapper.readValue(resultJson, Object.class);
        } catch (Exception e) {
            return null;
        }
    }

    private String downloadHint(TaskRecord task, boolean hasResultPath, boolean downloadable) {
        if (downloadable) {
            return "可下载";
        }
        if ("FAILED".equals(task.getStatus())) {
            return "任务失败，无结果文件";
        }
        if ("RUNNING".equals(task.getStatus()) || "PENDING".equals(task.getStatus())) {
            return "任务尚未完成";
        }
        if ("CLEAN".equals(task.getTaskType())) {
            return "清洗任务已写入数据库，无独立下载文件";
        }
        if (hasResultPath) {
            return "结果文件已被清理或不存在";
        }
        return "无结果文件";
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
