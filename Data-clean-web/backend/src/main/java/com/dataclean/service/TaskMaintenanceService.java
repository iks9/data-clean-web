package com.dataclean.service;

import com.dataclean.entity.TaskRecord;
import com.dataclean.repository.TaskRecordRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class TaskMaintenanceService {
    private static final Logger log = LoggerFactory.getLogger(TaskMaintenanceService.class);

    private final TaskRecordRepository taskRepository;

    @Value("${app.task-result-retention-days:7}")
    private int taskResultRetentionDays;

    public TaskMaintenanceService(TaskRecordRepository taskRepository) {
        this.taskRepository = taskRepository;
    }

    @Scheduled(cron = "${app.task-cleanup-cron:0 30 2 * * ?}")
    @Transactional
    public void cleanupExpiredTaskResults() {
        LocalDateTime expiredBefore = LocalDateTime.now().minusDays(Math.max(taskResultRetentionDays, 1));
        List<TaskRecord> tasks = taskRepository.findByStatusAndFinishedAtBeforeAndResultFilePathIsNotNull("SUCCESS", expiredBefore);
        int deletedFiles = 0;
        int clearedRecords = 0;
        for (TaskRecord task : tasks) {
            String resultFilePath = task.getResultFilePath();
            if (isBlank(resultFilePath)) {
                continue;
            }
            try {
                Path path = Paths.get(resultFilePath);
                if (Files.deleteIfExists(path)) {
                    deletedFiles++;
                }
                task.setResultFilePath(null);
                task.setMessage("任务已完成，结果文件超过保留期已自动清理");
                clearedRecords++;
            } catch (Exception e) {
                log.warn("Failed to cleanup task result file, taskId={}, path={}", task.getId(), resultFilePath, e);
            }
        }
        if (clearedRecords > 0) {
            taskRepository.saveAll(tasks);
            log.info("Task result cleanup completed, clearedRecords={}, deletedFiles={}", clearedRecords, deletedFiles);
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
