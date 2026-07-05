package com.dataclean.service;

import com.dataclean.config.RequestUserContext;
import com.dataclean.dto.CleanRequest;
import com.dataclean.entity.TaskRecord;
import com.dataclean.repository.TaskRecordRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
public class TaskRunnerService {
    private final TaskRecordRepository taskRepository;
    private final DataService dataService;
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();

    @Value("${app.task-output-dir:runtime/task-outputs}")
    private String taskOutputDir;

    public TaskRunnerService(TaskRecordRepository taskRepository, DataService dataService) {
        this.taskRepository = taskRepository;
        this.dataService = dataService;
    }

    @Async("taskExecutor")
    public void runCleanTask(Long taskId, Long fileId, CleanRequest request, String username) {
        RequestUserContext.setUsername(username);
        try {
            markRunning(taskId, "正在执行清洗规则");
            Map<String, Object> result = dataService.clean(fileId, request);
            markSuccess(taskId, "清洗完成", result, null, null, null);
        } catch (Exception e) {
            markFailed(taskId, e);
        } finally {
            RequestUserContext.clear();
        }
    }

    @Async("taskExecutor")
    public void runExportTask(Long taskId, Long fileId, String format, String username) {
        RequestUserContext.setUsername(username);
        try {
            markRunning(taskId, "正在生成导出文件");
            ExportResult result;
            if ("excel".equals(format)) {
                result = new ExportResult(dataService.exportExcel(fileId), dataService.exportExcelFileName(fileId), "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "xlsx");
            } else if ("report".equals(format)) {
                result = new ExportResult(dataService.exportReportDoc(fileId), "analysis_report.doc", "application/msword;charset=UTF-8", "doc");
            } else {
                result = new ExportResult(dataService.exportCsv(fileId), dataService.exportCsvFileName(fileId), "text/csv;charset=UTF-8", "csv");
            }
            Path path = writeResultFile(taskId, result.extension, result.bytes);
            markSuccess(taskId, "导出文件已生成", null, path.toString(), result.fileName, result.contentType);
        } catch (Exception e) {
            markFailed(taskId, e);
        } finally {
            RequestUserContext.clear();
        }
    }

    @Async("taskExecutor")
    public void runBatchExportTask(Long taskId, List<Long> fileIds, String username) {
        RequestUserContext.setUsername(username);
        try {
            markRunning(taskId, "正在生成批量导出 ZIP");
            byte[] bytes = dataService.exportBatchZip(fileIds);
            Path path = writeResultFile(taskId, "zip", bytes);
            markSuccess(taskId, "批量导出 ZIP 已生成", null, path.toString(), "data_files_export.zip", "application/zip");
        } catch (Exception e) {
            markFailed(taskId, e);
        } finally {
            RequestUserContext.clear();
        }
    }

    private void markRunning(Long taskId, String message) {
        TaskRecord task = loadTask(taskId);
        task.setStatus("RUNNING");
        task.setProgress(10);
        task.setMessage(message);
        task.setStartedAt(LocalDateTime.now());
        taskRepository.save(task);
    }

    private void markSuccess(Long taskId, String message, Object result, String resultFilePath, String resultFileName, String contentType) throws Exception {
        TaskRecord task = loadTask(taskId);
        task.setStatus("SUCCESS");
        task.setProgress(100);
        task.setMessage(message);
        task.setResultJson(result == null ? null : mapper.writeValueAsString(result));
        task.setResultFilePath(resultFilePath);
        task.setResultFileName(resultFileName);
        task.setResultContentType(contentType);
        task.setFinishedAt(LocalDateTime.now());
        taskRepository.save(task);
    }

    private void markFailed(Long taskId, Exception e) {
        TaskRecord task = loadTask(taskId);
        task.setStatus("FAILED");
        task.setProgress(100);
        task.setMessage(e.getMessage() == null ? "任务执行失败" : e.getMessage());
        task.setFinishedAt(LocalDateTime.now());
        taskRepository.save(task);
    }

    private TaskRecord loadTask(Long taskId) {
        return taskRepository.findById(taskId)
                .orElseThrow(() -> new IllegalArgumentException("任务不存在"));
    }

    private Path writeResultFile(Long taskId, String extension, byte[] bytes) throws Exception {
        Path dir = Paths.get(taskOutputDir);
        Files.createDirectories(dir);
        Path path = dir.resolve("task-" + taskId + "." + extension);
        Files.write(path, bytes);
        return path.toAbsolutePath();
    }

    private static class ExportResult {
        private final byte[] bytes;
        private final String fileName;
        private final String contentType;
        private final String extension;

        private ExportResult(byte[] bytes, String fileName, String contentType, String extension) {
            this.bytes = bytes;
            this.fileName = fileName;
            this.contentType = contentType;
            this.extension = extension;
        }
    }
}
