package com.dataclean.service;

import com.dataclean.dto.CleanRequest;
import com.dataclean.dto.CleanRuleFlowRequest;
import com.dataclean.dto.CleanTemplateRequest;
import com.dataclean.dto.ConcatRule;
import com.dataclean.dto.AccountUpdateRequest;
import com.dataclean.dto.FieldOperationRequest;
import com.dataclean.dto.LoginRequest;
import com.dataclean.dto.PasswordChangeRequest;
import com.dataclean.dto.ReplacementRule;
import com.dataclean.dto.RowUpdateRequest;
import com.dataclean.config.RequestUserContext;
import com.dataclean.entity.AnalysisSnapshot;
import com.dataclean.entity.CleanRuleFlow;
import com.dataclean.entity.CleanRuleTemplate;
import com.dataclean.entity.CleanIssueRecord;
import com.dataclean.entity.DataFile;
import com.dataclean.entity.DataFileVersion;
import com.dataclean.entity.DataRow;
import com.dataclean.entity.OperationLog;
import com.dataclean.entity.UserAccount;
import com.dataclean.repository.AnalysisSnapshotRepository;
import com.dataclean.repository.CleanRuleFlowRepository;
import com.dataclean.repository.CleanRuleTemplateRepository;
import com.dataclean.repository.CleanIssueRecordRepository;
import com.dataclean.repository.DataFileRepository;
import com.dataclean.repository.DataFileVersionRepository;
import com.dataclean.repository.DataRowRepository;
import com.dataclean.repository.OperationLogRepository;
import com.dataclean.repository.UserAccountRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.PostConstruct;
import java.io.*;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.spec.KeySpec;
import java.text.DecimalFormat;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

@Service
public class DataService {
    private static final Logger log = LoggerFactory.getLogger(DataService.class);
    private static final int PROFILE_SAMPLE_LIMIT = 5000;
    private static final int CLEAN_BATCH_SIZE = 1000;
    private static final int ISSUE_BATCH_SIZE = 500;
    private final DataFileRepository fileRepository;
    private final DataFileVersionRepository versionRepository;
    private final DataRowRepository rowRepository;
    private final AnalysisSnapshotRepository analysisSnapshotRepository;
    private final UserAccountRepository userRepository;
    private final OperationLogRepository operationLogRepository;
    private final CleanRuleTemplateRepository templateRepository;
    private final CleanRuleFlowRepository ruleFlowRepository;
    private final CleanIssueRecordRepository issueRepository;
    private final AuthTokenService tokenService;
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
    private final SecureRandom secureRandom = new SecureRandom();
    private final LocalDateTime startedAt = LocalDateTime.now();

    @Value("${app.upload-dir:uploads}")
    private String uploadDir;

    @Value("${app.init-demo:false}")
    private boolean initDemo;

    @Value("${server.port:8088}")
    private String serverPort;

    @Value("${spring.servlet.multipart.max-file-size:50MB}")
    private String maxFileSize;

    @Value("${app.task-result-retention-days:7}")
    private int taskResultRetentionDays;

    public DataService(DataFileRepository fileRepository, DataFileVersionRepository versionRepository, DataRowRepository rowRepository, AnalysisSnapshotRepository analysisSnapshotRepository, UserAccountRepository userRepository, OperationLogRepository operationLogRepository, CleanRuleTemplateRepository templateRepository, CleanRuleFlowRepository ruleFlowRepository, CleanIssueRecordRepository issueRepository, AuthTokenService tokenService) {
        this.fileRepository = fileRepository;
        this.versionRepository = versionRepository;
        this.rowRepository = rowRepository;
        this.analysisSnapshotRepository = analysisSnapshotRepository;
        this.userRepository = userRepository;
        this.operationLogRepository = operationLogRepository;
        this.templateRepository = templateRepository;
        this.ruleFlowRepository = ruleFlowRepository;
        this.issueRepository = issueRepository;
        this.tokenService = tokenService;
    }

    @PostConstruct
    public void initDemoData() throws Exception {
        if (!initDemo) {
            return;
        }
        if (fileRepository.count() > 0 && rowRepository.count() > 0) {
            return;
        }
        createDemoFile("sales_2026.csv", "CSV", demoSalesRows());
        createDemoFile("student_score.xlsx", "Excel", demoScoreRows());
        createDemoFile("order_data.csv", "CSV", demoOrderRows());
    }

    @Transactional
    public Map<String, Object> login(String username, String password) throws Exception {
        String normalizedUsername = normalizeUsername(username);
        UserAccount user = userRepository.findByUsername(normalizedUsername)
                .orElseThrow(() -> new IllegalArgumentException("账号或密码错误"));
        if (!passwordMatches(password, user)) {
            throw new IllegalArgumentException("账号或密码错误");
        }
        user.setLastLoginAt(LocalDateTime.now());
        String token = issueToken(user);
        userRepository.save(user);
        recordAudit(user.getUsername(), "LOGIN", "USER", user.getId(), "登录成功", true);
        return authPayload(user, token);
    }

    @Transactional
    public Map<String, Object> register(LoginRequest request) throws Exception {
        String username = normalizeUsername(request == null ? null : request.getUsername());
        String password = request == null ? null : request.getPassword();
        validatePassword(password);
        if (userRepository.existsByUsername(username)) {
            throw new IllegalArgumentException("账号已存在，请直接登录");
        }
        String salt = newSalt();
        UserAccount user = new UserAccount();
        user.setUsername(username);
        user.setPasswordSalt(salt);
        user.setPasswordHash(hashPassword(password, salt));
        user.setNickname(normalizeNickname(request == null ? null : request.getNickname(), username));
        user.setRole("USER");
        user.setCreatedAt(LocalDateTime.now());
        user.setLastLoginAt(LocalDateTime.now());
        String token = issueToken(user);
        userRepository.save(user);
        recordAudit(user.getUsername(), "REGISTER", "USER", user.getId(), "注册账号", true);
        return authPayload(user, token);
    }

    private String issueToken(UserAccount user) throws Exception {
        String token = tokenService.generateToken();
        user.setApiTokenHash(tokenService.hashToken(token));
        user.setApiTokenIssuedAt(LocalDateTime.now());
        return token;
    }

    private Map<String, Object> authPayload(UserAccount user, String token) {
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("token", token);
        data.putAll(accountPayload(user));
        return data;
    }

    public Map<String, Object> currentAccount() {
        return accountPayload(currentUser());
    }

    @Transactional
    public Map<String, Object> updateAccount(AccountUpdateRequest request) {
        UserAccount user = currentUser();
        user.setNickname(normalizeNickname(request == null ? null : request.getNickname(), user.getUsername()));
        UserAccount saved = userRepository.save(user);
        recordAudit("UPDATE_ACCOUNT", "USER", saved.getId(), "更新账号资料");
        return accountPayload(saved);
    }

    @Transactional
    public Map<String, Object> changePassword(PasswordChangeRequest request) throws Exception {
        UserAccount user = currentUser();
        String oldPassword = request == null ? null : request.getOldPassword();
        String newPassword = request == null ? null : request.getNewPassword();
        if (!passwordMatches(oldPassword, user)) {
            throw new IllegalArgumentException("当前密码不正确");
        }
        validatePassword(newPassword);
        if (passwordMatches(newPassword, user)) {
            throw new IllegalArgumentException("新密码不能与当前密码相同");
        }
        String salt = newSalt();
        user.setPasswordSalt(salt);
        user.setPasswordHash(hashPassword(newPassword, salt));
        String token = issueToken(user);
        UserAccount saved = userRepository.save(user);
        recordAudit("CHANGE_PASSWORD", "USER", saved.getId(), "修改登录密码");
        return authPayload(saved, token);
    }

    private UserAccount currentUser() {
        String username = currentUsername();
        if (username == null || username.trim().isEmpty()) {
            throw new IllegalArgumentException("请先登录后再操作账号资料");
        }
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("账号不存在或登录已失效"));
    }

    private Map<String, Object> accountPayload(UserAccount user) {
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("id", user.getId());
        data.put("username", user.getUsername());
        data.put("nickname", user.getNickname());
        data.put("createdAt", user.getCreatedAt());
        data.put("lastLoginAt", user.getLastLoginAt());
        data.put("apiTokenIssuedAt", user.getApiTokenIssuedAt());
        return data;
    }

    private void recordAudit(String action, String targetType, Long targetId, String detail) {
        recordAudit(RequestUserContext.getUsername(), action, targetType, targetId, detail, true);
    }

    private void recordAudit(String username, String action, String targetType, Long targetId, String detail, boolean success) {
        try {
            OperationLog logItem = new OperationLog();
            logItem.setUsername(username == null || username.trim().isEmpty() ? "anonymous" : username.trim());
            logItem.setAction(action);
            logItem.setTargetType(targetType);
            logItem.setTargetId(targetId);
            logItem.setDetail(detail);
            logItem.setSuccess(success);
            logItem.setCreatedAt(LocalDateTime.now());
            operationLogRepository.save(logItem);
        } catch (Exception e) {
            log.warn("操作日志记录失败", e);
        }
    }

    private String currentUsername() {
        return RequestUserContext.getUsername();
    }

    private DataFile ownedFile(Long fileId) {
        DataFile file = fileRepository.findById(fileId)
                .orElseThrow(() -> new IllegalArgumentException("文件不存在"));
        String owner = file.getOwnerUsername();
        String current = currentUsername();
        if (owner == null || owner.trim().isEmpty()) {
            file.setOwnerUsername(current);
            return fileRepository.save(file);
        }
        if (!owner.equals(current)) {
            throw new IllegalArgumentException("无权访问该文件");
        }
        return file;
    }

    private String normalizeUsername(String username) {
        String value = username == null ? "" : username.trim();
        if (value.length() < 3 || value.length() > 32) {
            throw new IllegalArgumentException("账号长度需为 3 到 32 位");
        }
        if (!value.matches("^[A-Za-z0-9_\\-]+$")) {
            throw new IllegalArgumentException("账号仅支持字母、数字、下划线和短横线");
        }
        return value;
    }

    private String normalizeNickname(String nickname, String username) {
        String value = nickname == null ? "" : nickname.trim();
        if (value.isEmpty()) {
            return username;
        }
        if (value.length() > 32) {
            throw new IllegalArgumentException("显示名称不能超过 32 位");
        }
        return value;
    }

    private void validatePassword(String password) {
        if (password == null || password.length() < 6) {
            throw new IllegalArgumentException("密码至少 6 位");
        }
        if (password.length() > 64) {
            throw new IllegalArgumentException("密码不能超过 64 位");
        }
    }

    private String newSalt() {
        byte[] salt = new byte[16];
        secureRandom.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    private String hashPassword(String password, String saltText) throws Exception {
        byte[] salt = Base64.getDecoder().decode(saltText);
        KeySpec spec = new PBEKeySpec(password.toCharArray(), salt, 120000, 256);
        byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        return Base64.getEncoder().encodeToString(hash);
    }

    private boolean passwordMatches(String password, UserAccount user) throws Exception {
        if (password == null || user.getPasswordHash() == null || user.getPasswordSalt() == null) {
            return false;
        }
        byte[] expected = Base64.getDecoder().decode(user.getPasswordHash());
        byte[] actual = Base64.getDecoder().decode(hashPassword(password, user.getPasswordSalt()));
        return MessageDigest.isEqual(expected, actual);
    }

    public Map<String, Object> dashboard() {
        String username = currentUsername();
        List<DataFile> files = fileRepository.findByOwnerUsername(username);
        long rows = files.stream().mapToLong(f -> safeLong(f.getRowCount())).sum();
        int abnormal = files.stream().mapToInt(f -> safeInt(f.getMissingCells())).sum();
        int fields = files.stream().mapToInt(f -> safeInt(f.getFieldCount())).sum();
        double completeRate = rows == 0 || fields == 0 ? 100 : Math.max(0, 100 - (abnormal * 100.0 / Math.max(rows * fields, 1)));
        long todayUpload = files.stream()
                .filter(f -> f.getUploadTime() != null && LocalDate.now().equals(f.getUploadTime().toLocalDate()))
                .count();
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("fileTotal", files.size());
        data.put("todayUpload", todayUpload);
        data.put("rowTotal", rows);
        data.put("abnormalTotal", abnormal);
        data.put("recentFiles", fileRepository.findTop6ByOwnerUsernameOrderByUploadTimeDesc(username));
        data.put("fileTypeChart", countFileType(files));
        data.put("qualityChart", files.isEmpty() ? Collections.emptyList() : Arrays.asList(
                item("完整数据", round(completeRate)),
                item("缺失数据", round(Math.max(0, 100 - completeRate))),
                item("重复数据", files.stream().mapToInt(f -> safeInt(f.getDuplicateRows())).sum())
        ));
        data.put("trendChart", buildRowTrend(files));
        data.put("fieldChart", buildFieldChart(files));
        return data;
    }

    public List<DataFile> listFiles(String keyword) {
        String value = keyword == null ? "" : keyword.trim();
        return fileRepository.findByOwnerUsername(currentUsername()).stream()
                .filter(file -> value.isEmpty() || fileMatchesKeyword(file, value))
                .sorted(Comparator.comparing(DataFile::getUploadTime).reversed())
                .collect(Collectors.toList());
    }

    private boolean fileMatchesKeyword(DataFile file, String keyword) {
        return containsIgnoreCase(file.getFileName(), keyword)
                || containsIgnoreCase(file.getFileType(), keyword)
                || containsIgnoreCase(file.getBusinessCategory(), keyword)
                || containsIgnoreCase(file.getBusinessSource(), keyword)
                || containsIgnoreCase(file.getTags(), keyword);
    }

    private boolean containsIgnoreCase(String text, String keyword) {
        if (text == null || keyword == null) {
            return false;
        }
        return text.toLowerCase(Locale.ROOT).contains(keyword.toLowerCase(Locale.ROOT));
    }

    private String normalizeMeta(String value) {
        String text = value == null ? "" : value.trim();
        if (text.length() > 80) {
            throw new IllegalArgumentException("业务分类、来源和标签长度不能超过 80 个字符");
        }
        return text.isEmpty() ? null : text;
    }

    public Map<String, Object> health() {
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        LocalDateTime checkedAt = LocalDateTime.now();
        Runtime runtime = Runtime.getRuntime();
        long maxMemory = runtime.maxMemory();
        long totalMemory = runtime.totalMemory();
        long freeMemory = runtime.freeMemory();
        long usedMemory = totalMemory - freeMemory;
        data.put("service", "UP");
        data.put("startedAt", startedAt.toString());
        data.put("checkedAt", checkedAt.toString());
        data.put("uptimeSeconds", Duration.between(startedAt, checkedAt).getSeconds());
        data.put("serverPort", serverPort);
        data.put("maxUploadSize", maxFileSize);
        data.put("taskResultRetentionDays", taskResultRetentionDays);
        data.put("javaVersion", System.getProperty("java.version"));
        data.put("osName", System.getProperty("os.name"));
        data.put("availableProcessors", runtime.availableProcessors());
        data.put("memoryUsedMb", bytesToMb(usedMemory));
        data.put("memoryTotalMb", bytesToMb(totalMemory));
        data.put("memoryMaxMb", bytesToMb(maxMemory));
        data.put("memoryUsedRate", maxMemory == 0 ? 0 : round(usedMemory * 100.0 / maxMemory));
        try {
            long fileCount = fileRepository.count();
            long rowCount = rowRepository.count();
            data.put("database", "UP");
            data.put("fileCount", fileCount);
            data.put("rowCount", rowCount);
        } catch (Exception e) {
            data.put("database", "DOWN");
            data.put("databaseError", e.getMessage());
            data.put("fileCount", 0);
            data.put("rowCount", 0);
        }
        Path uploadPath = Paths.get(uploadDir).toAbsolutePath().normalize();
        data.put("uploadDir", uploadPath.toString());
        data.put("uploadDirExists", Files.exists(uploadPath));
        data.put("uploadDirWritable", Files.exists(uploadPath) && Files.isWritable(uploadPath));
        try {
            Path storePath = Files.exists(uploadPath) ? uploadPath : uploadPath.getParent();
            if (storePath != null && Files.exists(storePath)) {
                long total = Files.getFileStore(storePath).getTotalSpace();
                long usable = Files.getFileStore(storePath).getUsableSpace();
                long used = Math.max(total - usable, 0);
                data.put("diskTotalMb", bytesToMb(total));
                data.put("diskUsableMb", bytesToMb(usable));
                data.put("diskUsedRate", total == 0 ? 0 : round(used * 100.0 / total));
            }
        } catch (Exception e) {
            data.put("diskError", e.getMessage());
        }
        return data;
    }

    public List<OperationLog> listOperationLogs() {
        return operationLogRepository.findTop100ByOrderByCreatedAtDesc();
    }

    public List<Map<String, Object>> listCleanTemplates() throws Exception {
        List<CleanRuleTemplate> templates = templateRepository.findByOwnerUsernameOrderByUpdatedAtDesc(currentUsername());
        List<Map<String, Object>> result = new ArrayList<Map<String, Object>>();
        for (CleanRuleTemplate template : templates) {
            Map<String, Object> item = new LinkedHashMap<String, Object>();
            item.put("id", template.getId());
            item.put("templateName", template.getTemplateName());
            item.put("description", template.getDescription());
            item.put("rules", mapper.readValue(template.getRulesJson(), CleanRequest.class));
            item.put("createdAt", template.getCreatedAt());
            item.put("updatedAt", template.getUpdatedAt());
            result.add(item);
        }
        return result;
    }

    @Transactional
    public Map<String, Object> saveCleanTemplate(CleanTemplateRequest request) throws Exception {
        if (request == null || request.getRules() == null) {
            throw new IllegalArgumentException("清洗模板规则不能为空");
        }
        String name = normalizeTemplateName(request.getTemplateName());
        String description = normalizeDescription(request.getDescription());
        String owner = currentUsername();
        CleanRuleTemplate template = templateRepository.findFirstByOwnerUsernameAndTemplateName(owner, name)
                .orElseGet(CleanRuleTemplate::new);
        if (template.getId() == null) {
            template.setOwnerUsername(owner);
            template.setCreatedAt(LocalDateTime.now());
        }
        template.setTemplateName(name);
        template.setDescription(description);
        template.setRulesJson(mapper.writeValueAsString(request.getRules()));
        template.setUpdatedAt(LocalDateTime.now());
        CleanRuleTemplate saved = templateRepository.save(template);
        recordAudit("SAVE_CLEAN_TEMPLATE", "CLEAN_TEMPLATE", saved.getId(), "保存清洗模板：" + saved.getTemplateName());
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("id", saved.getId());
        result.put("templateName", saved.getTemplateName());
        result.put("description", saved.getDescription());
        result.put("rules", request.getRules());
        result.put("createdAt", saved.getCreatedAt());
        result.put("updatedAt", saved.getUpdatedAt());
        return result;
    }

    @Transactional
    public void deleteCleanTemplate(Long id) {
        CleanRuleTemplate template = templateRepository.findByIdAndOwnerUsername(id, currentUsername())
                .orElseThrow(() -> new IllegalArgumentException("清洗模板不存在或无权访问"));
        templateRepository.delete(template);
        recordAudit("DELETE_CLEAN_TEMPLATE", "CLEAN_TEMPLATE", id, "删除清洗模板：" + template.getTemplateName());
    }

    public List<Map<String, Object>> listCleanRuleFlows() throws Exception {
        List<CleanRuleFlow> flows = ruleFlowRepository.findByOwnerUsernameOrderByUpdatedAtDesc(currentUsername());
        List<Map<String, Object>> result = new ArrayList<Map<String, Object>>();
        for (CleanRuleFlow flow : flows) {
            result.add(cleanRuleFlowPayload(flow));
        }
        return result;
    }

    @Transactional
    public Map<String, Object> saveCleanRuleFlow(CleanRuleFlowRequest request) throws Exception {
        if (request == null || request.getFlow() == null || request.getFlow().isEmpty()) {
            throw new IllegalArgumentException("规则流程内容不能为空");
        }
        String name = normalizeRuleFlowName(request.getFlowName());
        String description = normalizeDescription(request.getDescription());
        String owner = currentUsername();
        CleanRuleFlow flow = ruleFlowRepository.findFirstByOwnerUsernameAndFlowName(owner, name)
                .orElseGet(CleanRuleFlow::new);
        if (flow.getId() == null) {
            flow.setOwnerUsername(owner);
            flow.setCreatedAt(LocalDateTime.now());
        }
        flow.setFlowName(name);
        flow.setDescription(description);
        flow.setEnabled(request.getEnabled() == null || request.getEnabled());
        flow.setFlowJson(mapper.writeValueAsString(request.getFlow()));
        flow.setUpdatedAt(LocalDateTime.now());
        CleanRuleFlow saved = ruleFlowRepository.save(flow);
        recordAudit("SAVE_CLEAN_RULE_FLOW", "CLEAN_RULE_FLOW", saved.getId(), "保存清洗规则流程：" + saved.getFlowName());
        return cleanRuleFlowPayload(saved);
    }

    @Transactional
    public void deleteCleanRuleFlow(Long id) {
        CleanRuleFlow flow = ruleFlowRepository.findByIdAndOwnerUsername(id, currentUsername())
                .orElseThrow(() -> new IllegalArgumentException("规则流程不存在或无权访问"));
        ruleFlowRepository.delete(flow);
        recordAudit("DELETE_CLEAN_RULE_FLOW", "CLEAN_RULE_FLOW", id, "删除清洗规则流程：" + flow.getFlowName());
    }

    private Map<String, Object> cleanRuleFlowPayload(CleanRuleFlow flow) throws IOException {
        Map<String, Object> item = new LinkedHashMap<String, Object>();
        item.put("id", flow.getId());
        item.put("flowName", flow.getFlowName());
        item.put("description", flow.getDescription());
        item.put("enabled", flow.getEnabled());
        item.put("flow", mapper.readValue(flow.getFlowJson(), new TypeReference<LinkedHashMap<String, Object>>() {}));
        item.put("createdAt", flow.getCreatedAt());
        item.put("updatedAt", flow.getUpdatedAt());
        return item;
    }

    private String normalizeTemplateName(String name) {
        String value = name == null ? "" : name.trim();
        if (value.isEmpty()) {
            throw new IllegalArgumentException("清洗模板名称不能为空");
        }
        if (value.length() > 40) {
            throw new IllegalArgumentException("清洗模板名称不能超过 40 个字符");
        }
        return value;
    }

    private String normalizeRuleFlowName(String name) {
        String value = name == null ? "" : name.trim();
        if (value.isEmpty()) {
            throw new IllegalArgumentException("规则流程名称不能为空");
        }
        if (value.length() > 40) {
            throw new IllegalArgumentException("规则流程名称不能超过 40 个字符");
        }
        return value;
    }

    private String normalizeDescription(String description) {
        String value = description == null ? "" : description.trim();
        if (value.length() > 120) {
            throw new IllegalArgumentException("清洗模板说明不能超过 120 个字符");
        }
        return value;
    }

    @Transactional
    public Map<String, Object> recalculateStats() throws Exception {
        List<DataFile> files = fileRepository.findByOwnerUsername(currentUsername());
        long totalRows = 0;
        int updated = 0;
        for (DataFile file : files) {
            List<Map<String, String>> rows = rowsOf(file.getId());
            file.setRowCount((long) rows.size());
            file.setFieldCount(rows.isEmpty() ? 0 : rows.get(0).keySet().size());
            file.setMissingCells(countMissing(rows));
            file.setDuplicateRows(countDuplicates(rows));
            file.setCleanedRows(rows.size());
            fileRepository.save(file);
            totalRows += rows.size();
            updated++;
        }
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("updatedFiles", updated);
        result.put("checkedRows", totalRows);
        result.put("checkedAt", LocalDateTime.now().toString());
        recordAudit("RECALCULATE_STATS", "SYSTEM", null, "重算文件统计，更新文件数：" + updated);
        return result;
    }

    @Transactional
    public void deleteFile(Long fileId) throws IOException {
        DataFile file = ownedFile(fileId);
        issueRepository.deleteByFileId(fileId);
        versionRepository.deleteByFileId(fileId);
        analysisSnapshotRepository.deleteByFileId(fileId);
        rowRepository.deleteByFileId(fileId);
        fileRepository.deleteById(fileId);
        if (file.getStoragePath() != null && !file.getStoragePath().startsWith("demo/")) {
            Files.deleteIfExists(Paths.get(file.getStoragePath()));
        }
        recordAudit("DELETE_FILE", "FILE", fileId, "删除文件：" + file.getFileName());
    }

    @Transactional
    public int deleteFiles(List<Long> fileIds) throws IOException {
        List<Long> ids = normalizeIds(fileIds);
        for (Long id : ids) {
            deleteFile(id);
        }
        return ids.size();
    }

    @Transactional
    public DataFile upload(MultipartFile file, String businessCategory, String businessSource, String tags) throws Exception {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("上传文件不能为空");
        }
        Path uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(uploadRoot);
        String original = file.getOriginalFilename() == null ? "data.csv" : Paths.get(file.getOriginalFilename()).getFileName().toString();
        String ext = extension(original);
        if (!isSupportedUploadExtension(ext)) {
            throw new IllegalArgumentException("仅支持 CSV、TXT、XLS、XLSX 文件");
        }
        Path target = uploadRoot.resolve(System.currentTimeMillis() + "_" + original).normalize();
        if (!target.startsWith(uploadRoot)) {
            throw new IllegalArgumentException("文件名不合法");
        }
        String fileHash;
        try {
            fileHash = copyWithMd5(file, target);
        } catch (Exception e) {
            Files.deleteIfExists(target);
            throw e;
        }
        String ownerUsername = currentUsername();
        Optional<DataFile> duplicate = fileRepository.findFirstByOwnerUsernameAndFileHashAndFileSize(ownerUsername, fileHash, file.getSize());
        if (duplicate.isPresent()) {
            Files.deleteIfExists(target);
            throw new IllegalArgumentException("检测到重复文件，已存在：" + duplicate.get().getFileName());
        }

        List<Map<String, String>> rows;
        if ("csv".equalsIgnoreCase(ext) || "txt".equalsIgnoreCase(ext)) {
            rows = parseTextTable(target, ext);
        } else {
            rows = parseExcel(target);
        }

        DataFile df = new DataFile();
        df.setFileName(original);
        df.setFileType(fileTypeFor(ext));
        df.setFileSize(file.getSize());
        df.setFileHash(fileHash);
        df.setOwnerUsername(ownerUsername);
        df.setBusinessCategory(normalizeMeta(businessCategory));
        df.setBusinessSource(normalizeMeta(businessSource));
        df.setTags(normalizeMeta(tags));
        df.setStoragePath(target.toString());
        saveRowsAndStats(df, rows, "已入库");
        recordAudit("UPLOAD_FILE", "FILE", df.getId(), "上传文件：" + df.getFileName());
        return df;
    }

    public Map<String, Object> preview(Long fileId, int page, int size) throws Exception {
        return preview(fileId, page, size, null, null, null, null);
    }

    public Map<String, Object> preview(Long fileId, int page, int size, String filterField, String filterOperator, String filterValue, String filterValue2) throws Exception {
        DataFile file = ownedFile(fileId);
        if (hasPreviewFilter(filterField, filterOperator, filterValue, filterValue2)) {
            return filteredPreview(file, page, size, filterField, filterOperator, filterValue, filterValue2);
        }
        Page<DataRow> rowPage = rowRepository.findByFileIdOrderByRowIndexAsc(fileId, PageRequest.of(Math.max(page - 1, 0), size));
        List<Map<String, String>> rows = new ArrayList<Map<String, String>>();
        List<Integer> rowIndexes = new ArrayList<Integer>();
        for (DataRow row : rowPage.getContent()) {
            rows.add(jsonToMap(row.getRowJson()));
            rowIndexes.add(row.getRowIndex());
        }
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("file", file);
        data.put("headers", headersFor(fileId, rows));
        for (int i = 0; i < rows.size(); i++) {
            rows.get(i).put("__rowIndex", String.valueOf(rowIndexes.get(i)));
        }
        data.put("rows", rows);
        data.put("total", rowPage.getTotalElements());
        data.put("page", page);
        data.put("size", size);
        recordAudit("PREVIEW_FILE", "FILE", fileId, "预览文件：" + file.getFileName());
        return data;
    }

    private Map<String, Object> filteredPreview(DataFile file, int page, int size, String filterField, String filterOperator, String filterValue, String filterValue2) throws Exception {
        int currentPage = Math.max(page, 1);
        int pageSize = Math.max(1, Math.min(size <= 0 ? 10 : size, 200));
        int from = (currentPage - 1) * pageSize;
        int to = from + pageSize;
        List<Map<String, String>> rows = new ArrayList<Map<String, String>>();
        int matched = 0;
        int scanPage = 0;
        while (true) {
            Page<DataRow> rowPage = rowRepository.findByFileIdOrderByRowIndexAsc(file.getId(), PageRequest.of(scanPage, CLEAN_BATCH_SIZE));
            if (rowPage.getContent().isEmpty()) {
                break;
            }
            for (DataRow dbRow : rowPage.getContent()) {
                Map<String, String> row = jsonToMap(dbRow.getRowJson());
                if (!matchesPreviewFilter(row, filterField, filterOperator, filterValue, filterValue2)) {
                    continue;
                }
                if (matched >= from && matched < to) {
                    row.put("__rowIndex", String.valueOf(dbRow.getRowIndex()));
                    rows.add(row);
                }
                matched++;
            }
            scanPage++;
        }
        Map<String, Object> data = new LinkedHashMap<String, Object>();
        data.put("file", file);
        data.put("headers", headersFor(file.getId(), rows));
        data.put("rows", rows);
        data.put("total", matched);
        data.put("page", currentPage);
        data.put("size", pageSize);
        data.put("filtered", true);
        data.put("filterField", safeTrim(filterField));
        data.put("filterOperator", safeTrim(filterOperator));
        data.put("filterValue", filterValue);
        data.put("filterValue2", filterValue2);
        recordAudit("PREVIEW_FILTER_FILE", "FILE", file.getId(), "筛选预览文件：" + file.getFileName() + "，匹配行数：" + matched);
        return data;
    }

    @Transactional
    public Map<String, Object> updateRow(Long fileId, Integer rowIndex, RowUpdateRequest request) throws Exception {
        DataFile file = ownedFile(fileId);
        if (rowIndex == null || rowIndex <= 0) {
            throw new IllegalArgumentException("行号不合法");
        }
        DataRow entity = rowRepository.findByFileIdAndRowIndex(fileId, rowIndex)
                .orElseThrow(() -> new IllegalArgumentException("数据行不存在"));
        Map<String, String> current = jsonToMap(entity.getRowJson());
        Map<String, String> incoming = sanitizeRowValues(request == null ? null : request.getValues());
        if (incoming.isEmpty()) {
            throw new IllegalArgumentException("请至少提交一个字段值");
        }
        Map<String, String> next = new LinkedHashMap<String, String>();
        for (String header : current.keySet()) {
            next.put(header, incoming.containsKey(header) ? incoming.get(header) : current.get(header));
        }
        for (Map.Entry<String, String> entry : incoming.entrySet()) {
            if (!next.containsKey(entry.getKey())) {
                next.put(entry.getKey(), entry.getValue());
            }
        }
        if (Objects.equals(current, next)) {
            Map<String, Object> unchanged = new LinkedHashMap<String, Object>();
            unchanged.put("file", file);
            unchanged.put("rowIndex", rowIndex);
            unchanged.put("changedFields", 0);
            unchanged.put("row", next);
            return unchanged;
        }

        saveCurrentVersion(file, rowsOf(fileId), "BEFORE_MANUAL_ROW_EDIT");
        List<CleanIssueRecord> issues = new ArrayList<CleanIssueRecord>();
        for (String field : next.keySet()) {
            String before = current.get(field);
            String after = next.get(field);
            if (!Objects.equals(before, after)) {
                issues.add(cleanIssue(fileId, file.getOwnerUsername(), rowIndex, "MANUAL_EDIT", field, before, after, next, "在线手动修正单元格"));
            }
        }
        entity.setRowJson(mapper.writeValueAsString(next));
        rowRepository.save(entity);

        List<Map<String, String>> allRows = rowsOf(fileId);
        file.setRowCount((long) allRows.size());
        file.setFieldCount(allRows.isEmpty() ? 0 : allRows.get(0).keySet().size());
        file.setMissingCells(countMissing(allRows));
        file.setDuplicateRows(countDuplicates(allRows));
        file.setCleanedRows(allRows.size());
        file.setStatus("人工修正完成");
        fileRepository.save(file);
        issueRepository.saveAll(issues);
        recordAudit("MANUAL_EDIT_ROW", "FILE", fileId, "在线修正第 " + rowIndex + " 行，变更字段数：" + issues.size());

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("file", file);
        result.put("rowIndex", rowIndex);
        result.put("changedFields", issues.size());
        result.put("row", next);
        return result;
    }

    @Transactional
    public Map<String, Object> clean(Long fileId, CleanRequest request) throws Exception {
        DataFile file = ownedFile(fileId);
        saveCurrentVersionForFile(file, "BEFORE_CLEAN");
        Set<String> seen = new HashSet<String>();
        List<DataRow> cleanedBatch = new ArrayList<DataRow>();
        List<CleanIssueRecord> issueBatch = new ArrayList<CleanIssueRecord>();
        Long tempFileId = -Math.abs(System.nanoTime());
        int duplicates = 0;
        int filled = 0;
        int emptyRows = 0;
        int normalizedDates = 0;
        int normalizedNumbers = 0;
        int customReplacements = 0;
        int concatTransforms = 0;
        int maskedCells = 0;
        int cleanRows = 0;
        int missingCells = 0;
        int fieldCount = 0;
        int issueCount = 0;
        issueRepository.deleteByFileId(fileId);
        int page = 0;
        while (true) {
            Page<DataRow> rowPage = rowRepository.findByFileIdOrderByRowIndexAsc(fileId, PageRequest.of(page, CLEAN_BATCH_SIZE));
            if (rowPage.getContent().isEmpty()) {
                break;
            }
            for (DataRow dbRow : rowPage.getContent()) {
                Map<String, String> row = jsonToMap(dbRow.getRowJson());
                if (request.isRemoveEmptyRows() && isEmptyRow(row)) {
                    emptyRows++;
                    issueBatch.add(cleanIssue(fileId, file.getOwnerUsername(), dbRow.getRowIndex(), "EMPTY_ROW", null, null, null, row, "删除全空行"));
                    issueCount++;
                    saveIssueBatchIfNeeded(issueBatch);
                    continue;
                }
                Map<String, String> next = new LinkedHashMap<String, String>();
                for (Map.Entry<String, String> entry : row.entrySet()) {
                    if (!shouldCleanField(request, entry.getKey())) {
                        next.put(entry.getKey(), entry.getValue());
                        continue;
                    }
                    String fieldType = cleanFieldType(request.getDefaultFieldType());
                    String originalValue = entry.getValue();
                    String value = originalValue;
                    if (request.isRemoveInvisibleChars() && value != null) {
                        value = removeInvisibleChars(value);
                    }
                    if (request.isFullWidthToHalfWidth() && value != null) {
                        value = toHalfWidth(value);
                    }
                    if (request.isTrimSpaces() && value != null) {
                        value = value.trim().replaceAll("\\s+", " ");
                    }
                    boolean structuredValue = false;
                    boolean dateColumn = isDateField(entry.getKey());
                    boolean numberColumn = isNumberField(entry.getKey());
                    boolean identifierColumn = isIdentifierField(entry.getKey());
                    if (request.isNormalizeDate() && value != null && ("auto".equals(fieldType) || "date".equals(fieldType) || dateColumn)) {
                        String normalizedDate = normalizeDateValue(value);
                        if (!normalizedDate.equals(value)) {
                            value = normalizedDate;
                            normalizedDates++;
                            structuredValue = true;
                        }
                    }
                    if (request.isNormalizeNumber() && value != null && !dateColumn && !identifierColumn && ("auto".equals(fieldType) || "number".equals(fieldType) || numberColumn)) {
                        String normalizedNumber = normalizeNumberValue(value, entry.getKey());
                        if (!normalizedNumber.equals(value)) {
                            value = normalizedNumber;
                            normalizedNumbers++;
                            structuredValue = true;
                        }
                    }
                    if (request.isNormalizeSeparators() && value != null && !structuredValue && ("auto".equals(fieldType) || "text".equals(fieldType))) {
                        value = normalizeSeparators(value, request.getTargetSeparator());
                    }
                    ReplacementResult replacementResult = applyReplacementRules(entry.getKey(), value, request.getReplacementRules());
                    value = replacementResult.value;
                    customReplacements += replacementResult.changed ? 1 : 0;
                    MaskResult maskResult = applySensitiveMask(entry.getKey(), value, request.isMaskSensitive());
                    value = maskResult.value;
                    if (maskResult.changed) {
                        maskedCells++;
                    }
                    if (value != null && ("auto".equals(fieldType) || "text".equals(fieldType))) {
                        value = applyTextCase(value, request.getTextCase());
                    }
                    if (request.isFillBlank() && (value == null || value.trim().isEmpty())) {
                        value = request.getFillValue();
                        filled++;
                    }
                    ReplacementResult concatResult = applyConcatRules(entry.getKey(), value, request.getConcatRules());
                    value = concatResult.value;
                    concatTransforms += concatResult.changed ? 1 : 0;
                    next.put(entry.getKey(), value);
                    if (!Objects.equals(originalValue, value)) {
                        issueBatch.add(cleanIssue(fileId, file.getOwnerUsername(), dbRow.getRowIndex(), "FIELD_CHANGED", entry.getKey(), originalValue, value, row, "字段清洗变更"));
                        issueCount++;
                        saveIssueBatchIfNeeded(issueBatch);
                    }
                }
                String sign = mapper.writeValueAsString(next);
                if (request.isRemoveDuplicates() && seen.contains(sign)) {
                    duplicates++;
                    issueBatch.add(cleanIssue(fileId, file.getOwnerUsername(), dbRow.getRowIndex(), "DUPLICATE_ROW", null, null, null, row, "删除重复行"));
                    issueCount++;
                    saveIssueBatchIfNeeded(issueBatch);
                    continue;
                }
                seen.add(sign);
                cleanRows++;
                missingCells += countMissingCells(next);
                if (fieldCount == 0) {
                    fieldCount = next.keySet().size();
                }
                DataRow entity = new DataRow();
                entity.setFileId(tempFileId);
                entity.setRowIndex(cleanRows);
                entity.setRowJson(mapper.writeValueAsString(next));
                cleanedBatch.add(entity);
                saveCleanedBatchIfNeeded(cleanedBatch);
            }
            page++;
        }
        saveCleanedBatch(cleanedBatch);
        saveIssueBatch(issueBatch);
        rowRepository.flush();
        rowRepository.deleteByFileId(fileId);
        rowRepository.updateFileId(tempFileId, fileId);
        file.setRowCount((long) cleanRows);
        file.setFieldCount(fieldCount);
        file.setCleanedRows(cleanRows);
        file.setDuplicateRows(duplicates);
        file.setMissingCells(missingCells);
        file.setStatus("清洗完成");
        fileRepository.save(file);

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("file", file);
        result.put("removedDuplicates", duplicates);
        result.put("removedEmptyRows", emptyRows);
        result.put("filledBlanks", filled);
        result.put("normalizedDates", normalizedDates);
        result.put("normalizedNumbers", normalizedNumbers);
        result.put("customReplacements", customReplacements);
        result.put("concatTransforms", concatTransforms);
        result.put("maskedCells", maskedCells);
        result.put("issueCount", issueCount);
        result.put("cleanRows", cleanRows);
        result.put("batchSize", CLEAN_BATCH_SIZE);
        result.put("rules", request);
        recordAudit("CLEAN_FILE", "FILE", fileId, "清洗文件：" + file.getFileName());
        return result;
    }

    public Map<String, Object> previewClean(Long fileId, CleanRequest request, int size) throws Exception {
        ownedFile(fileId);
        int sampleSize = Math.max(5, Math.min(size <= 0 ? 20 : size, 100));
        Page<DataRow> rowPage = rowRepository.findByFileIdOrderByRowIndexAsc(fileId, PageRequest.of(0, sampleSize));
        List<Map<String, String>> beforeRows = new ArrayList<Map<String, String>>();
        List<Map<String, String>> afterRows = new ArrayList<Map<String, String>>();
        Set<String> seen = new HashSet<String>();
        int changedRows = 0;
        int removedRows = 0;
        for (DataRow dbRow : rowPage.getContent()) {
            Map<String, String> row = jsonToMap(dbRow.getRowJson());
            beforeRows.add(row);
            if (request.isRemoveEmptyRows() && isEmptyRow(row)) {
                removedRows++;
                continue;
            }
            Map<String, String> next = previewCleanRow(row, request);
            String sign = mapper.writeValueAsString(next);
            if (request.isRemoveDuplicates() && seen.contains(sign)) {
                removedRows++;
                continue;
            }
            seen.add(sign);
            if (!Objects.equals(row, next)) {
                changedRows++;
            }
            afterRows.add(next);
        }
        List<String> headers = headersFor(fileId, beforeRows);
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("headers", headers);
        result.put("beforeRows", beforeRows);
        result.put("afterRows", afterRows);
        result.put("sampleRows", beforeRows.size());
        result.put("changedRows", changedRows);
        result.put("removedRows", removedRows);
        result.put("previewedAt", LocalDateTime.now().toString());
        recordAudit("PREVIEW_CLEAN_RULES", "FILE", fileId, "预览清洗规则样本：" + beforeRows.size());
        return result;
    }

    private Map<String, String> previewCleanRow(Map<String, String> row, CleanRequest request) {
        Map<String, String> next = new LinkedHashMap<String, String>();
        for (Map.Entry<String, String> entry : row.entrySet()) {
            if (!shouldCleanField(request, entry.getKey())) {
                next.put(entry.getKey(), entry.getValue());
                continue;
            }
            String fieldType = cleanFieldType(request.getDefaultFieldType());
            String value = entry.getValue();
            if (request.isRemoveInvisibleChars() && value != null) {
                value = removeInvisibleChars(value);
            }
            if (request.isFullWidthToHalfWidth() && value != null) {
                value = toHalfWidth(value);
            }
            if (request.isTrimSpaces() && value != null) {
                value = value.trim().replaceAll("\\s+", " ");
            }
            boolean structuredValue = false;
            boolean dateColumn = isDateField(entry.getKey());
            boolean numberColumn = isNumberField(entry.getKey());
            boolean identifierColumn = isIdentifierField(entry.getKey());
            if (request.isNormalizeDate() && value != null && ("auto".equals(fieldType) || "date".equals(fieldType) || dateColumn)) {
                String normalizedDate = normalizeDateValue(value);
                if (!normalizedDate.equals(value)) {
                    value = normalizedDate;
                    structuredValue = true;
                }
            }
            if (request.isNormalizeNumber() && value != null && !dateColumn && !identifierColumn && ("auto".equals(fieldType) || "number".equals(fieldType) || numberColumn)) {
                String normalizedNumber = normalizeNumberValue(value, entry.getKey());
                if (!normalizedNumber.equals(value)) {
                    value = normalizedNumber;
                    structuredValue = true;
                }
            }
            if (request.isNormalizeSeparators() && value != null && !structuredValue && ("auto".equals(fieldType) || "text".equals(fieldType))) {
                value = normalizeSeparators(value, request.getTargetSeparator());
            }
            value = applyReplacementRules(entry.getKey(), value, request.getReplacementRules()).value;
            value = applySensitiveMask(entry.getKey(), value, request.isMaskSensitive()).value;
            if (value != null && ("auto".equals(fieldType) || "text".equals(fieldType))) {
                value = applyTextCase(value, request.getTextCase());
            }
            if (request.isFillBlank() && (value == null || value.trim().isEmpty())) {
                value = request.getFillValue();
            }
            value = applyConcatRules(entry.getKey(), value, request.getConcatRules()).value;
            next.put(entry.getKey(), value);
        }
        return next;
    }

    public List<Map<String, Object>> listFileVersions(Long fileId) {
        DataFile file = ownedFile(fileId);
        List<DataFileVersion> versions = versionRepository.findByFileIdAndOwnerUsernameOrderByVersionNoDesc(fileId, file.getOwnerUsername());
        List<Map<String, Object>> result = new ArrayList<Map<String, Object>>();
        for (DataFileVersion version : versions) {
            Map<String, Object> item = new LinkedHashMap<String, Object>();
            item.put("id", version.getId());
            item.put("versionNo", version.getVersionNo());
            item.put("actionType", version.getActionType());
            item.put("rowCount", version.getRowCount());
            item.put("fieldCount", version.getFieldCount());
            item.put("missingCells", version.getMissingCells());
            item.put("duplicateRows", version.getDuplicateRows());
            item.put("cleanedRows", version.getCleanedRows());
            item.put("status", version.getStatus());
            item.put("createdAt", version.getCreatedAt());
            result.add(item);
        }
        return result;
    }

    @Transactional
    public Map<String, Object> applyFieldOperations(Long fileId, FieldOperationRequest request) throws Exception {
        DataFile file = ownedFile(fileId);
        Map<String, String> renameMap = normalizeRenameMap(request == null ? null : request.getRenameFields());
        Set<String> deleteSet = normalizeFieldSet(request == null ? null : request.getDeleteFields());
        if (renameMap.isEmpty() && deleteSet.isEmpty()) {
            throw new IllegalArgumentException("请至少配置一个字段重命名或删除操作");
        }
        List<Map<String, String>> rows = rowsOf(fileId);
        saveCurrentVersion(file, rows, "BEFORE_FIELD_OPERATION");
        List<Map<String, String>> updated = new ArrayList<Map<String, String>>();
        int affectedRows = 0;
        for (Map<String, String> row : rows) {
            Map<String, String> next = new LinkedHashMap<String, String>();
            for (Map.Entry<String, String> entry : row.entrySet()) {
                if (deleteSet.contains(entry.getKey())) {
                    continue;
                }
                String targetName = renameMap.getOrDefault(entry.getKey(), entry.getKey());
                targetName = uniqueFieldName(next, targetName);
                next.put(targetName, entry.getValue());
            }
            if (!Objects.equals(row, next)) {
                affectedRows++;
            }
            updated.add(next);
        }
        rowRepository.deleteByFileId(fileId);
        issueRepository.deleteByFileId(fileId);
        saveRows(fileId, updated);
        file.setRowCount((long) updated.size());
        file.setFieldCount(updated.isEmpty() ? 0 : updated.get(0).keySet().size());
        file.setMissingCells(countMissing(updated));
        file.setDuplicateRows(countDuplicates(updated));
        file.setCleanedRows(updated.size());
        file.setStatus("字段操作完成");
        fileRepository.save(file);
        recordAudit("APPLY_FIELD_OPERATIONS", "FILE", fileId, "字段操作：重命名 " + renameMap.size() + " 个，删除 " + deleteSet.size() + " 个");
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("file", file);
        result.put("renamedFields", renameMap.size());
        result.put("deletedFields", deleteSet.size());
        result.put("affectedRows", affectedRows);
        return result;
    }

    @Transactional
    public Map<String, Object> restoreFileVersion(Long fileId, Long versionId) throws Exception {
        DataFile file = ownedFile(fileId);
        DataFileVersion version = versionRepository.findByIdAndFileIdAndOwnerUsername(versionId, fileId, file.getOwnerUsername())
                .orElseThrow(() -> new IllegalArgumentException("文件版本不存在或无权访问"));
        saveCurrentVersion(file, rowsOf(fileId), "BEFORE_RESTORE");
        List<LinkedHashMap<String, String>> rawRows = mapper.readValue(version.getRowsJson(), new TypeReference<List<LinkedHashMap<String, String>>>() {});
        List<Map<String, String>> rows = new ArrayList<Map<String, String>>(rawRows);
        rowRepository.deleteByFileId(fileId);
        issueRepository.deleteByFileId(fileId);
        saveRows(fileId, rows);
        file.setRowCount((long) rows.size());
        file.setFieldCount(rows.isEmpty() ? 0 : rows.get(0).keySet().size());
        file.setMissingCells(countMissing(rows));
        file.setDuplicateRows(countDuplicates(rows));
        file.setCleanedRows(rows.size());
        file.setStatus("已恢复到版本 " + version.getVersionNo());
        fileRepository.save(file);
        recordAudit("RESTORE_FILE_VERSION", "FILE", fileId, "恢复文件版本：" + version.getVersionNo());
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("file", file);
        result.put("version", version.getVersionNo());
        result.put("rowCount", rows.size());
        return result;
    }

    public List<CleanIssueRecord> cleanIssues(Long fileId) {
        DataFile file = ownedFile(fileId);
        return issueRepository.findTop500ByFileIdAndOwnerUsernameOrderByCreatedAtDesc(fileId, file.getOwnerUsername());
    }

    public byte[] exportCleanIssues(Long fileId) throws Exception {
        DataFile file = ownedFile(fileId);
        List<CleanIssueRecord> issues = issueRepository.findByFileIdAndOwnerUsernameOrderByRowIndexAscIdAsc(fileId, file.getOwnerUsername());
        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF');
        appendCsvLine(sb, Arrays.asList("rowIndex", "issueType", "fieldName", "originalValue", "cleanedValue", "detail", "rowJson"));
        for (CleanIssueRecord issue : issues) {
            appendCsvLine(sb, Arrays.asList(
                    String.valueOf(issue.getRowIndex()),
                    issue.getIssueType(),
                    issue.getFieldName(),
                    issue.getOriginalValue(),
                    issue.getCleanedValue(),
                    issue.getDetail(),
                    issue.getRowJson()
            ));
        }
        recordAudit("EXPORT_CLEAN_ISSUES", "FILE", fileId, "导出清洗问题记录：" + issues.size());
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public String exportCleanIssuesFileName(Long fileId) {
        DataFile file = ownedFile(fileId);
        return safeZipName(file.getFileName()) + "_clean_issues.csv";
    }

    private CleanIssueRecord cleanIssue(Long fileId, String ownerUsername, Integer rowIndex, String issueType, String fieldName, String originalValue, String cleanedValue, Map<String, String> row, String detail) throws Exception {
        CleanIssueRecord issue = new CleanIssueRecord();
        issue.setFileId(fileId);
        issue.setOwnerUsername(ownerUsername);
        issue.setRowIndex(rowIndex);
        issue.setIssueType(issueType);
        issue.setFieldName(fieldName);
        issue.setOriginalValue(originalValue);
        issue.setCleanedValue(cleanedValue);
        issue.setRowJson(mapper.writeValueAsString(row));
        issue.setDetail(detail);
        issue.setCreatedAt(LocalDateTime.now());
        return issue;
    }

    private ReplacementResult applyReplacementRules(String fieldName, String value, List<ReplacementRule> rules) {
        if (value == null || rules == null || rules.isEmpty()) {
            return new ReplacementResult(value, false);
        }
        String current = value;
        boolean changed = false;
        for (ReplacementRule rule : rules) {
            if (rule == null || !rule.isEnabled()) {
                continue;
            }
            if (!replacementFieldMatches(fieldName, rule.getFieldName())) {
                continue;
            }
            String pattern = rule.getPattern() == null ? "" : rule.getPattern().trim();
            if (pattern.isEmpty()) {
                continue;
            }
            try {
                String next = Pattern.compile(pattern).matcher(current).replaceAll(rule.getReplacement() == null ? "" : rule.getReplacement());
                if (!Objects.equals(current, next)) {
                    current = next;
                    changed = true;
                }
            } catch (PatternSyntaxException e) {
                throw new IllegalArgumentException("自定义替换正则不合法：" + pattern);
            }
        }
        return new ReplacementResult(current, changed);
    }

    private ReplacementResult applyConcatRules(String fieldName, String value, List<ConcatRule> rules) {
        if (rules == null || rules.isEmpty()) {
            return new ReplacementResult(value, false);
        }
        String current = value;
        boolean changed = false;
        for (ConcatRule rule : rules) {
            if (rule == null || !rule.isEnabled()) {
                continue;
            }
            if (!replacementFieldMatches(fieldName, rule.getFieldName())) {
                continue;
            }
            if (rule.isSkipBlank() && (current == null || current.trim().isEmpty())) {
                continue;
            }
            String prefix = rule.getPrefix() == null ? "" : rule.getPrefix();
            String suffix = rule.getSuffix() == null ? "" : rule.getSuffix();
            if (prefix.isEmpty() && suffix.isEmpty()) {
                continue;
            }
            String next = prefix + (current == null ? "" : current) + suffix;
            if (!Objects.equals(current, next)) {
                current = next;
                changed = true;
            }
        }
        return new ReplacementResult(current, changed);
    }

    private boolean replacementFieldMatches(String fieldName, String targetField) {
        String target = targetField == null ? "" : targetField.trim();
        return target.isEmpty() || "*".equals(target) || Objects.equals(fieldName, target);
    }

    private MaskResult applySensitiveMask(String fieldName, String value, boolean enabled) {
        if (!enabled || value == null || value.trim().isEmpty()) {
            return new MaskResult(value, false);
        }
        String field = fieldName == null ? "" : fieldName.toLowerCase(Locale.ROOT);
        String text = value.trim();
        String masked = null;
        if (isPhoneField(field) || text.matches("1\\d{10}")) {
            masked = maskKeep(text, 3, 4);
        } else if (isIdCardField(field) || text.matches("\\d{15}|\\d{17}[0-9Xx]")) {
            masked = maskKeep(text, 4, 4);
        } else if (isBankCardField(field) && text.replaceAll("\\D", "").length() >= 10) {
            masked = maskKeep(text, 4, 4);
        } else if (isAddressField(field) && text.length() > 8) {
            masked = text.substring(0, Math.min(6, text.length())) + repeatMask(Math.min(8, Math.max(3, text.length() - 6)));
        } else if (isNameField(field) && text.length() >= 2 && text.length() <= 8) {
            masked = text.substring(0, 1) + repeatMask(text.length() - 1);
        }
        if (masked == null || Objects.equals(masked, value)) {
            return new MaskResult(value, false);
        }
        return new MaskResult(masked, true);
    }

    private boolean isPhoneField(String field) {
        return field.contains("手机号") || field.contains("手机") || field.contains("电话") || field.contains("mobile") || field.contains("phone") || field.contains("tel");
    }

    private boolean isIdCardField(String field) {
        return field.contains("身份证") || field.contains("证件") || field.contains("idcard") || field.contains("identity");
    }

    private boolean isBankCardField(String field) {
        return field.contains("银行卡") || field.contains("卡号") || field.contains("bankcard") || field.contains("card_no") || field.contains("cardno");
    }

    private boolean isAddressField(String field) {
        return field.contains("地址") || field.contains("address");
    }

    private boolean isNameField(String field) {
        return field.equals("姓名") || field.endsWith("姓名") || field.equals("name") || field.endsWith("_name");
    }

    private String maskKeep(String text, int prefix, int suffix) {
        if (text.length() <= prefix + suffix) {
            return repeatMask(text.length());
        }
        return text.substring(0, prefix) + repeatMask(text.length() - prefix - suffix) + text.substring(text.length() - suffix);
    }

    private String repeatMask(int count) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.max(count, 1); i++) {
            sb.append('*');
        }
        return sb.toString();
    }

    public Map<String, Object> analysis(Long fileId, String dimension, String measure, String aggregate, int limit) throws Exception {
        ownedFile(fileId);
        List<Map<String, String>> rows = rowsOf(fileId);
        if (rows.isEmpty()) {
            return chartData(Collections.<String>emptyList(), Collections.<Number>emptyList());
        }
        if (dimension == null || dimension.trim().isEmpty()) {
            dimension = rows.get(0).keySet().iterator().next();
        }
        final String groupField = dimension;
        final String valueField = measure;
        String agg = aggregate == null ? "count" : aggregate.toLowerCase();
        int maxSize = Math.max(5, Math.min(limit <= 0 ? 20 : limit, 50));
        Map<String, AggregateBucket> grouped = new LinkedHashMap<String, AggregateBucket>();
        int numericTotal = 0;
        for (Map<String, String> row : rows) {
            String label = valueOrUnknown(row.get(groupField));
            AggregateBucket bucket = grouped.get(label);
            if (bucket == null) {
                bucket = new AggregateBucket(label);
                grouped.put(label, bucket);
            }
            bucket.count++;
            BigDecimal number = toNumber(row.get(valueField));
            if (number != null) {
                bucket.sum = bucket.sum.add(number);
                bucket.numericCount++;
                numericTotal++;
            }
        }

        List<AggregateBucket> buckets = new ArrayList<AggregateBucket>(grouped.values());
        final String finalAgg = agg;
        Collections.sort(buckets, (a, b) -> bucketValue(b, finalAgg).compareTo(bucketValue(a, finalAgg)));

        List<AggregateBucket> display = new ArrayList<AggregateBucket>();
        AggregateBucket other = new AggregateBucket("其他");
        for (int i = 0; i < buckets.size(); i++) {
            if (i < maxSize) {
                display.add(buckets.get(i));
            } else {
                other.count += buckets.get(i).count;
                other.sum = other.sum.add(buckets.get(i).sum);
                other.numericCount += buckets.get(i).numericCount;
            }
        }
        if (other.count > 0) {
            display.add(other);
        }

        List<String> labels = new ArrayList<String>();
        List<Number> values = new ArrayList<Number>();
        for (AggregateBucket bucket : display) {
            labels.add(bucket.label);
            values.add(bucketValue(bucket, agg));
        }
        Map<String, Object> result = chartData(labels, values);
        result.put("dimension", dimension);
        result.put("measure", measure);
        result.put("aggregate", agg);
        result.put("totalGroups", grouped.size());
        result.put("displayGroups", labels.size());
        result.put("numericMeasure", numericTotal > 0);
        if (("sum".equals(agg) || "avg".equals(agg)) && numericTotal == 0) {
            result.put("warning", "当前指标字段不是数值型字段，不能进行求和或平均值统计。");
        }
        recordAudit("ANALYZE_FILE", "FILE", fileId, "分析文件维度：" + dimension + "，聚合：" + agg);
        return result;
    }

    public List<Map<String, Object>> listAnalysisSnapshots(Long fileId) throws Exception {
        DataFile file = ownedFile(fileId);
        List<AnalysisSnapshot> snapshots = analysisSnapshotRepository.findTop20ByFileIdAndOwnerUsernameOrderByCreatedAtDesc(fileId, file.getOwnerUsername());
        List<Map<String, Object>> result = new ArrayList<Map<String, Object>>();
        for (AnalysisSnapshot snapshot : snapshots) {
            Map<String, Object> item = new LinkedHashMap<String, Object>();
            item.put("id", snapshot.getId());
            item.put("dimension", snapshot.getDimensionField());
            item.put("measure", snapshot.getMeasureField());
            item.put("aggregate", snapshot.getAggregateType());
            item.put("labels", mapper.readValue(snapshot.getLabelsJson(), new TypeReference<List<String>>() {}));
            item.put("values", mapper.readValue(snapshot.getValuesJson(), new TypeReference<List<Number>>() {}));
            item.put("totalGroups", snapshot.getTotalGroups());
            item.put("displayGroups", snapshot.getDisplayGroups());
            item.put("numericMeasure", snapshot.getNumericMeasure());
            item.put("createdAt", snapshot.getCreatedAt());
            result.add(item);
        }
        return result;
    }

    private AnalysisSnapshot saveAnalysisSnapshot(DataFile file, String dimension, String measure, String aggregate, List<String> labels, List<Number> values, int totalGroups, int displayGroups, boolean numericMeasure) throws Exception {
        AnalysisSnapshot snapshot = new AnalysisSnapshot();
        snapshot.setFileId(file.getId());
        snapshot.setOwnerUsername(file.getOwnerUsername());
        snapshot.setDimensionField(dimension);
        snapshot.setMeasureField(measure);
        snapshot.setAggregateType(aggregate);
        snapshot.setLabelsJson(mapper.writeValueAsString(labels));
        snapshot.setValuesJson(mapper.writeValueAsString(values));
        snapshot.setTotalGroups(totalGroups);
        snapshot.setDisplayGroups(displayGroups);
        snapshot.setNumericMeasure(numericMeasure);
        snapshot.setCreatedAt(LocalDateTime.now());
        return analysisSnapshotRepository.save(snapshot);
    }

    public Map<String, Object> report(Long fileId) throws Exception {
        DataFile file = ownedFile(fileId);
        Map<String, Object> preview = preview(fileId, 1, 5);
        Map<String, Object> profile = profile(fileId);
        Map<String, Object> report = new LinkedHashMap<String, Object>();
        report.put("title", file.getFileName() + " 数据质量报告");
        report.put("summary", "该文件共 " + file.getRowCount() + " 行，" + file.getFieldCount() + " 个字段，当前状态为：" + file.getStatus() + "。");
        report.put("quality", "缺失单元格：" + file.getMissingCells() + "，重复行：" + file.getDuplicateRows() + "，清洗后行数：" + file.getCleanedRows() + "。");
        report.put("preview", preview.get("rows"));
        report.put("fields", profile.get("fields"));
        report.put("suggestion", "该报告基于当前文件元数据和字段质量生成。若需要业务趋势、分类汇总或图表结论，请在统计分析模块选择维度和指标后生成图表。");
        recordAudit("GENERATE_REPORT", "FILE", fileId, "生成分析报告：" + file.getFileName());
        return report;
    }

    public Map<String, Object> profile(Long fileId) throws Exception {
        DataFile file = ownedFile(fileId);
        long totalRows = Math.max(safeLong(file.getRowCount()), rowRepository.countByFileId(fileId));
        List<Map<String, String>> rows = rowsOfSample(fileId, PROFILE_SAMPLE_LIMIT);
        List<String> headers = headersFor(fileId, rows);
        List<Map<String, Object>> fields = new ArrayList<Map<String, Object>>();
        for (String header : headers) {
            int missing = 0;
            int numeric = 0;
            BigDecimal sum = BigDecimal.ZERO;
            BigDecimal min = null;
            BigDecimal max = null;
            Set<String> unique = new LinkedHashSet<String>();
            for (Map<String, String> row : rows) {
                String value = row.get(header);
                if (value == null || value.trim().isEmpty()) {
                    missing++;
                    continue;
                }
                unique.add(value.trim());
                BigDecimal number = toNumber(value);
                if (number != null) {
                    numeric++;
                    sum = sum.add(number);
                    min = min == null || number.compareTo(min) < 0 ? number : min;
                    max = max == null || number.compareTo(max) > 0 ? number : max;
                }
            }
            Map<String, Object> item = new LinkedHashMap<String, Object>();
            item.put("name", header);
            item.put("missing", missing);
            item.put("unique", unique.size());
            item.put("numeric", numeric);
            item.put("missingRate", rows.isEmpty() ? 0 : round(missing * 100.0 / rows.size()));
            item.put("type", numeric > rows.size() * 0.6 ? "数值型" : "文本型");
            item.put("min", min);
            item.put("max", max);
            item.put("avg", numeric == 0 ? null : sum.divide(new BigDecimal(numeric), 2, BigDecimal.ROUND_HALF_UP));
            fields.add(item);
        }
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("file", file);
        result.put("fields", fields);
        result.put("rowCount", totalRows);
        result.put("sampleRows", rows.size());
        result.put("sampleLimit", PROFILE_SAMPLE_LIMIT);
        result.put("sampled", totalRows > rows.size());
        result.put("fieldCount", headers.size());
        result.put("missingCells", countMissing(rows));
        result.put("duplicateRows", countDuplicates(rows));
        return result;
    }

    public Map<String, Object> smartAnalysis(Long fileId) throws Exception {
        DataFile file = ownedFile(fileId);
        long totalRows = Math.max(safeLong(file.getRowCount()), rowRepository.countByFileId(fileId));
        List<Map<String, String>> rows = rowsOfSample(fileId, PROFILE_SAMPLE_LIMIT);
        List<String> headers = headersFor(fileId, rows);
        List<Map<String, Object>> fields = buildSmartFieldProfiles(headers, rows);
        List<Map<String, Object>> outliers = detectSmartOutliers(headers, rows, fields, 50);
        Map<String, Object> quality = buildSmartQuality(file, rows, headers, fields, outliers);
        List<Map<String, Object>> recommendations = buildSmartRecommendations(rows, fields, outliers);
        List<Map<String, Object>> chartRecommendations = buildSmartChartRecommendations(fields);
        List<Map<String, Object>> correlations = buildSmartCorrelations(rows, fields);
        List<Map<String, Object>> clusters = buildSmartClusters(rows, fields);
        List<Map<String, Object>> forecasts = buildSmartForecasts(rows, fields);
        List<Map<String, Object>> associations = buildSmartAssociations(rows, fields);
        List<Map<String, Object>> applicability = buildSmartApplicability(fields, outliers, correlations, clusters, forecasts, associations);

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("file", file);
        result.put("rowCount", totalRows);
        result.put("sampleRows", rows.size());
        result.put("sampleLimit", PROFILE_SAMPLE_LIMIT);
        result.put("sampled", totalRows > rows.size());
        result.put("fieldCount", headers.size());
        result.put("quality", quality);
        result.put("fields", fields);
        result.put("outliers", outliers);
        result.put("recommendations", recommendations);
        result.put("chartRecommendations", chartRecommendations);
        result.put("correlations", correlations);
        result.put("clusters", clusters);
        result.put("forecasts", forecasts);
        result.put("associations", associations);
        result.put("applicability", applicability);
        result.put("algorithmChain", Arrays.asList("字段类型识别", "数据质量评分", "IQR异常值检测", "Pearson相关性分析", "K-Means聚类分析", "线性回归趋势预测", "关联规则挖掘", "智能清洗推荐", "图表智能推荐"));
        recordAudit("SMART_ANALYSIS", "FILE", fileId, "执行智能数据分析：" + file.getFileName());
        return result;
    }
    public byte[] exportCsv(Long fileId) throws Exception {
        ownedFile(fileId);
        List<Map<String, String>> rows = rowsOf(fileId);
        List<String> headers = headersFor(fileId, rows);
        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF');
        appendCsvLine(sb, headers);
        for (Map<String, String> row : rows) {
            List<String> values = new ArrayList<String>();
            for (String header : headers) {
                values.add(row.get(header));
            }
            appendCsvLine(sb, values);
        }
        recordAudit("EXPORT_CSV", "FILE", fileId, "导出 CSV 明细");
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public byte[] exportExcel(Long fileId) throws Exception {
        ownedFile(fileId);
        List<Map<String, String>> rows = rowsOf(fileId);
        List<String> headers = headersFor(fileId, rows);
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("data");
            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < headers.size(); i++) {
                headerRow.createCell(i).setCellValue(headers.get(i));
            }
            for (int r = 0; r < rows.size(); r++) {
                Row excelRow = sheet.createRow(r + 1);
                Map<String, String> row = rows.get(r);
                for (int c = 0; c < headers.size(); c++) {
                    excelRow.createCell(c).setCellValue(valueOrEmpty(row.get(headers.get(c))));
                }
            }
            int autoSizeLimit = Math.min(headers.size(), 30);
            for (int i = 0; i < autoSizeLimit; i++) {
                sheet.autoSizeColumn(i);
            }
            workbook.write(out);
            recordAudit("EXPORT_EXCEL", "FILE", fileId, "导出 Excel 明细");
            return out.toByteArray();
        }
    }

    public String exportCsvFileName(Long fileId) {
        DataFile file = ownedFile(fileId);
        return safeZipName(file.getFileName()) + ".csv";
    }

    public String exportExcelFileName(Long fileId) {
        DataFile file = ownedFile(fileId);
        return safeZipName(file.getFileName()) + ".xlsx";
    }

    public byte[] exportBatchZip(List<Long> fileIds) throws Exception {
        List<Long> ids = normalizeIds(fileIds);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Map<String, Integer> usedNames = new HashMap<String, Integer>();
        try (ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            for (Long id : ids) {
                DataFile file = ownedFile(id);
                String fileName = uniqueCsvName(safeZipName(file.getFileName()), usedNames);
                zip.putNextEntry(new ZipEntry(fileName));
                zip.write(exportCsv(id));
                zip.closeEntry();
            }
        }
        recordAudit("EXPORT_BATCH_ZIP", "FILE", null, "批量导出文件数：" + ids.size());
        return out.toByteArray();
    }

    public byte[] exportReportDoc(Long fileId) throws Exception {
        Map<String, Object> report = report(fileId);
        StringBuilder html = new StringBuilder();
        html.append("<html><head><meta charset='UTF-8'><style>");
        html.append("body{font-family:Microsoft YaHei,Arial;line-height:1.7;color:#111827;}h1{font-size:22px;}table{border-collapse:collapse;width:100%;margin-top:12px;}td,th{border:1px solid #d9e2ef;padding:8px;text-align:left;}th{background:#f3f6fb;}");
        html.append("</style></head><body>");
        html.append("<h1>").append(escapeHtml(String.valueOf(report.get("title")))).append("</h1>");
        html.append("<p>").append(escapeHtml(String.valueOf(report.get("summary")))).append("</p>");
        html.append("<p>").append(escapeHtml(String.valueOf(report.get("quality")))).append("</p>");
        html.append("<p>").append(escapeHtml(String.valueOf(report.get("suggestion")))).append("</p>");
        html.append("<h2>字段质量画像</h2><table><tr><th>字段名</th><th>类型</th><th>缺失数</th><th>缺失率</th><th>唯一值</th><th>平均值</th></tr>");
        Object fields = report.get("fields");
        if (fields instanceof List) {
            for (Object obj : (List<?>) fields) {
                Map<?, ?> field = (Map<?, ?>) obj;
                html.append("<tr><td>").append(escapeHtml(String.valueOf(field.get("name")))).append("</td>")
                        .append("<td>").append(escapeHtml(String.valueOf(field.get("type")))).append("</td>")
                        .append("<td>").append(field.get("missing")).append("</td>")
                        .append("<td>").append(field.get("missingRate")).append("%</td>")
                        .append("<td>").append(field.get("unique")).append("</td>")
                        .append("<td>").append(field.get("avg") == null ? "-" : field.get("avg")).append("</td></tr>");
            }
        }
        html.append("</table></body></html>");
        recordAudit("EXPORT_REPORT", "FILE", fileId, "导出 Word 分析报告");
        return html.toString().getBytes(StandardCharsets.UTF_8);
    }

    private void createDemoFile(String name, String type, List<Map<String, String>> rows) throws Exception {
        DataFile file = new DataFile();
        file.setFileName(name);
        file.setFileType(type);
        file.setFileSize((long) rows.size() * 128);
        file.setStoragePath("demo/" + name);
        saveRowsAndStats(file, rows, "已入库");
    }

    private void saveRowsAndStats(DataFile file, List<Map<String, String>> rows, String status) throws Exception {
        file.setRowCount((long) rows.size());
        file.setFieldCount(rows.isEmpty() ? 0 : rows.get(0).keySet().size());
        file.setStatus(status);
        file.setUploadTime(LocalDateTime.now().minusMinutes(new Random().nextInt(220)));
        file.setMissingCells(countMissing(rows));
        file.setDuplicateRows(countDuplicates(rows));
        file.setCleanedRows(rows.size());
        fileRepository.save(file);
        saveRows(file.getId(), rows);
    }

    private void saveRows(Long fileId, List<Map<String, String>> rows) throws Exception {
        List<DataRow> entities = new ArrayList<DataRow>();
        int i = 1;
        for (Map<String, String> row : rows) {
            DataRow entity = new DataRow();
            entity.setFileId(fileId);
            entity.setRowIndex(i++);
            entity.setRowJson(mapper.writeValueAsString(row));
            entities.add(entity);
        }
        rowRepository.saveAll(entities);
    }

    private DataFileVersion saveCurrentVersion(DataFile file, List<Map<String, String>> rows, String actionType) throws Exception {
        // 历史快照不再保存整份行数据，避免大文件清洗时单条 SQL 超过 MySQL max_allowed_packet。
        log.info("Skip inline file version snapshot, fileId={}, actionType={}, rows={}", file.getId(), actionType, rows == null ? 0 : rows.size());
        return null;
    }

    private DataFileVersion saveCurrentVersionForFile(DataFile file, String actionType) throws Exception {
        // 二次开发后弱化历史快照能力，聚焦智能分析与清洗算法，避免拼接超大 JSON。
        log.info("Skip inline file version snapshot, fileId={}, actionType={}", file.getId(), actionType);
        return null;
    }

    private void saveCleanedBatchIfNeeded(List<DataRow> rows) {
        if (rows.size() >= CLEAN_BATCH_SIZE) {
            saveCleanedBatch(rows);
        }
    }

    private void saveCleanedBatch(List<DataRow> rows) {
        if (!rows.isEmpty()) {
            rowRepository.saveAll(rows);
            rows.clear();
        }
    }

    private void saveIssueBatchIfNeeded(List<CleanIssueRecord> issues) {
        if (issues.size() >= ISSUE_BATCH_SIZE) {
            saveIssueBatch(issues);
        }
    }

    private void saveIssueBatch(List<CleanIssueRecord> issues) {
        if (!issues.isEmpty()) {
            issueRepository.saveAll(issues);
            issues.clear();
        }
    }

    private Map<String, String> normalizeRenameMap(Map<String, String> renameFields) {
        Map<String, String> result = new LinkedHashMap<String, String>();
        if (renameFields == null) {
            return result;
        }
        for (Map.Entry<String, String> entry : renameFields.entrySet()) {
            String source = entry.getKey() == null ? "" : entry.getKey().trim();
            String target = entry.getValue() == null ? "" : entry.getValue().trim();
            if (source.isEmpty() || target.isEmpty() || source.equals(target)) {
                continue;
            }
            if (target.length() > 80) {
                throw new IllegalArgumentException("字段名称不能超过 80 个字符");
            }
            result.put(source, cleanHeader(target));
        }
        return result;
    }

    private Set<String> normalizeFieldSet(List<String> fields) {
        Set<String> result = new LinkedHashSet<String>();
        if (fields == null) {
            return result;
        }
        for (String field : fields) {
            if (field != null && !field.trim().isEmpty()) {
                result.add(field.trim());
            }
        }
        return result;
    }

    private Map<String, String> sanitizeRowValues(Map<String, String> values) {
        Map<String, String> result = new LinkedHashMap<String, String>();
        if (values == null) {
            return result;
        }
        for (Map.Entry<String, String> entry : values.entrySet()) {
            String field = entry.getKey() == null ? "" : cleanHeader(entry.getKey());
            if (field.isEmpty() || field.startsWith("__")) {
                continue;
            }
            if (field.length() > 80) {
                throw new IllegalArgumentException("字段名称不能超过 80 个字符");
            }
            result.put(field, entry.getValue() == null ? "" : entry.getValue());
        }
        return result;
    }

    private String uniqueFieldName(Map<String, String> row, String fieldName) {
        if (!row.containsKey(fieldName)) {
            return fieldName;
        }
        int index = 2;
        String candidate = fieldName + "_" + index;
        while (row.containsKey(candidate)) {
            index++;
            candidate = fieldName + "_" + index;
        }
        return candidate;
    }

    private boolean hasPreviewFilter(String field, String operator, String value, String value2) {
        String op = safeTrim(operator);
        if (safeTrim(field).isEmpty() || op.isEmpty()) {
            return false;
        }
        if ("blank".equals(op) || "notBlank".equals(op)) {
            return true;
        }
        if ("between".equals(op)) {
            return !safeTrim(value).isEmpty() || !safeTrim(value2).isEmpty();
        }
        return !safeTrim(value).isEmpty();
    }

    private boolean matchesPreviewFilter(Map<String, String> row, String field, String operator, String value, String value2) {
        String fieldName = safeTrim(field);
        String op = safeTrim(operator);
        String actual = row.get(fieldName);
        String actualText = actual == null ? "" : actual.trim();
        String expected = safeTrim(value);
        String expected2 = safeTrim(value2);
        if ("blank".equals(op)) {
            return actualText.isEmpty();
        }
        if ("notBlank".equals(op)) {
            return !actualText.isEmpty();
        }
        if ("equals".equals(op)) {
            return actualText.equals(expected);
        }
        if ("notEquals".equals(op)) {
            return !actualText.equals(expected);
        }
        if ("startsWith".equals(op)) {
            return actualText.startsWith(expected);
        }
        if ("endsWith".equals(op)) {
            return actualText.endsWith(expected);
        }
        if ("gt".equals(op) || "gte".equals(op) || "lt".equals(op) || "lte".equals(op) || "between".equals(op)) {
            return matchesNumberFilter(actualText, op, expected, expected2);
        }
        return actualText.toLowerCase(Locale.ROOT).contains(expected.toLowerCase(Locale.ROOT));
    }

    private boolean matchesNumberFilter(String actual, String operator, String value, String value2) {
        try {
            BigDecimal actualNumber = new BigDecimal(actual.replace(",", ""));
            if ("between".equals(operator)) {
                boolean lowerOk = value == null || value.trim().isEmpty() || actualNumber.compareTo(new BigDecimal(value.replace(",", ""))) >= 0;
                boolean upperOk = value2 == null || value2.trim().isEmpty() || actualNumber.compareTo(new BigDecimal(value2.replace(",", ""))) <= 0;
                return lowerOk && upperOk;
            }
            BigDecimal expected = new BigDecimal(value.replace(",", ""));
            if ("gt".equals(operator)) {
                return actualNumber.compareTo(expected) > 0;
            }
            if ("gte".equals(operator)) {
                return actualNumber.compareTo(expected) >= 0;
            }
            if ("lt".equals(operator)) {
                return actualNumber.compareTo(expected) < 0;
            }
            if ("lte".equals(operator)) {
                return actualNumber.compareTo(expected) <= 0;
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    private String safeTrim(String value) {
        return value == null ? "" : value.trim();
    }

    private List<Long> normalizeIds(List<Long> fileIds) {
        if (fileIds == null || fileIds.isEmpty()) {
            throw new IllegalArgumentException("请选择需要批量操作的文件");
        }
        return fileIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.collectingAndThen(Collectors.toList(), ids -> {
                    if (ids.isEmpty()) {
                        throw new IllegalArgumentException("请选择需要批量操作的文件");
                    }
                    return ids;
                }));
    }

    private String safeZipName(String fileName) {
        String name = fileName == null || fileName.trim().isEmpty() ? "data" : fileName.trim();
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            name = name.substring(0, dot);
        }
        return name.replaceAll("[\\\\/:*?\"<>|]", "_");
    }

    private String uniqueCsvName(String baseName, Map<String, Integer> usedNames) {
        String normalized = baseName == null || baseName.trim().isEmpty() ? "data" : baseName.trim();
        int count = usedNames.getOrDefault(normalized, 0) + 1;
        usedNames.put(normalized, count);
        return count == 1 ? normalized + ".csv" : normalized + "(" + count + ").csv";
    }

    private List<String> headersFor(Long fileId, List<Map<String, String>> loadedRows) throws Exception {
        if (loadedRows != null && !loadedRows.isEmpty()) {
            List<String> headers = new ArrayList<String>();
            for (String header : loadedRows.get(0).keySet()) {
                if (header != null && !header.startsWith("__")) {
                    headers.add(header);
                }
            }
            return headers;
        }
        Page<DataRow> firstPage = rowRepository.findByFileIdOrderByRowIndexAsc(fileId, PageRequest.of(0, 1));
        if (!firstPage.getContent().isEmpty()) {
            return new ArrayList<String>(jsonToMap(firstPage.getContent().get(0).getRowJson()).keySet());
        }
        return Collections.emptyList();
    }

    private List<Map<String, String>> parseTextTable(Path path, String ext) throws IOException {
        String text = decodeCsvText(Files.readAllBytes(path));
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        char delimiter = delimiterFor(text, ext);
        try (CSVParser parser = CSVParser.parse(text, CSVFormat.DEFAULT.withDelimiter(delimiter).withFirstRecordAsHeader().withTrim())) {
            List<Map<String, String>> rows = new ArrayList<Map<String, String>>();
            for (CSVRecord record : parser) {
                Map<String, String> row = new LinkedHashMap<String, String>();
                for (String header : parser.getHeaderMap().keySet()) {
                    row.put(cleanHeader(header), record.get(header));
                }
                rows.add(row);
            }
            return rows;
        }
    }

    private String decodeCsvText(byte[] bytes) throws IOException {
        try {
            CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT);
            return decoder.decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            return new String(bytes, Charset.forName("GB18030"));
        }
    }

    private List<Map<String, String>> parseExcel(Path path) throws IOException {
        try (InputStream in = Files.newInputStream(path); Workbook workbook = WorkbookFactory.create(in)) {
            Sheet sheet = workbook.getSheetAt(0);
            Row headerRow = sheet.getRow(0);
        if (headerRow == null) {
            return Collections.emptyList();
        }
        List<String> headers = new ArrayList<String>();
        for (Cell cell : headerRow) {
            headers.add(cleanHeader(cellValue(cell)));
        }
            List<Map<String, String>> rows = new ArrayList<Map<String, String>>();
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row excelRow = sheet.getRow(i);
                if (excelRow == null) {
                    continue;
                }
                Map<String, String> row = new LinkedHashMap<String, String>();
                for (int c = 0; c < headers.size(); c++) {
                    row.put(headers.get(c), cellValue(excelRow.getCell(c)));
                }
                rows.add(row);
            }
            return rows;
        }
    }

    private String cellValue(Cell cell) {
        if (cell == null) return "";
        if (cell.getCellType() == CellType.NUMERIC) {
            if (DateUtil.isCellDateFormatted(cell)) {
                return cell.getLocalDateTimeCellValue().toLocalDate().toString();
            }
            return BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros().toPlainString();
        }
        if (cell.getCellType() == CellType.BOOLEAN) return String.valueOf(cell.getBooleanCellValue());
        if (cell.getCellType() == CellType.FORMULA) return cell.getCellFormula();
        return cell.getStringCellValue();
    }

    private Map<String, String> jsonToMap(String json) throws IOException {
        Map<String, String> raw = mapper.readValue(json, new TypeReference<LinkedHashMap<String, String>>() {});
        Map<String, String> cleaned = new LinkedHashMap<String, String>();
        for (Map.Entry<String, String> entry : raw.entrySet()) {
            cleaned.put(cleanHeader(entry.getKey()), entry.getValue());
        }
        return cleaned;
    }

    private List<Map<String, String>> rowsOf(Long fileId) throws Exception {
        List<Map<String, String>> rows = new ArrayList<Map<String, String>>();
        for (DataRow row : rowRepository.findByFileIdOrderByRowIndexAsc(fileId)) {
            rows.add(jsonToMap(row.getRowJson()));
        }
        return rows;
    }

    private List<Map<String, String>> rowsOfSample(Long fileId, int limit) throws Exception {
        List<Map<String, String>> rows = new ArrayList<Map<String, String>>();
        Page<DataRow> page = rowRepository.findByFileIdOrderByRowIndexAsc(fileId, PageRequest.of(0, Math.max(1, limit)));
        for (DataRow row : page.getContent()) {
            rows.add(jsonToMap(row.getRowJson()));
        }
        return rows;
    }

    private int countMissing(List<Map<String, String>> rows) {
        int count = 0;
        for (Map<String, String> row : rows) {
            count += countMissingCells(row);
        }
        return count;
    }

    private int countMissingCells(Map<String, String> row) {
        int count = 0;
        for (String value : row.values()) {
            if (value == null || value.trim().isEmpty()) {
                count++;
            }
        }
        return count;
    }

    private int countDuplicates(List<Map<String, String>> rows) throws Exception {
        Set<String> seen = new HashSet<String>();
        int count = 0;
        for (Map<String, String> row : rows) {
            String sign = mapper.writeValueAsString(row);
            if (!seen.add(sign)) {
                count++;
            }
        }
        return count;
    }

    private String normalizeSeparators(String value, String separator) {
        if (value == null) return null;
        String sep = separator == null || separator.isEmpty() ? "," : separator;
        String normalized = value.replace("，", sep)
                .replace("、", sep)
                .replace("/", sep)
                .replace("；", sep)
                .replace(";", sep)
                .replaceAll("\\s+", sep)
                .replaceAll(java.util.regex.Pattern.quote(sep) + "+", sep);
        if (normalized.startsWith(sep)) normalized = normalized.substring(sep.length());
        if (normalized.endsWith(sep)) normalized = normalized.substring(0, normalized.length() - sep.length());
        return normalized;
    }

    private boolean isEmptyRow(Map<String, String> row) {
        for (String value : row.values()) {
            if (value != null && !value.trim().isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private boolean shouldCleanField(CleanRequest request, String fieldName) {
        if (request.getTargetFields() == null || request.getTargetFields().isEmpty()) {
            return true;
        }
        return request.getTargetFields().contains(fieldName);
    }

    private String cleanFieldType(String fieldType) {
        if ("text".equalsIgnoreCase(fieldType)) return "text";
        if ("number".equalsIgnoreCase(fieldType)) return "number";
        if ("date".equalsIgnoreCase(fieldType)) return "date";
        return "auto";
    }

    private String removeInvisibleChars(String value) {
        return value.replace("\u00A0", " ")
                .replaceAll("[\\p{Cntrl}&&[^\r\n\t]]", "")
                .replaceAll("[\\u200B-\\u200D\\uFEFF]", "");
    }

    private String toHalfWidth(String value) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == 12288) {
                builder.append(' ');
            } else if (c >= 65281 && c <= 65374) {
                builder.append((char) (c - 65248));
            } else {
                builder.append(c);
            }
        }
        return builder.toString();
    }

    private String normalizeDateValue(String value) {
        String text = value.trim()
                .replace('年', '-')
                .replace('月', '-')
                .replace("日", "")
                .replace('.', '-');
        text = text.replaceAll("\\s+", " ");

        String normalized = normalizeYearFirstDate(text);
        if (normalized != null) {
            return normalized;
        }

        normalized = normalizeSlashDate(text);
        if (normalized != null) {
            return normalized;
        }

        if (text.matches("^\\d{8}$")) {
            normalized = buildDate(text.substring(0, 4), text.substring(4, 6), text.substring(6, 8), null);
            if (normalized != null) {
                return normalized;
            }
        }
        return value;
    }

    private String normalizeYearFirstDate(String text) {
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("^(\\d{4})[-/](\\d{1,2})[-/](\\d{1,2})(?:\\s+(\\d{1,2}:\\d{1,2}(?::\\d{1,2})?))?$")
                .matcher(text);
        if (!matcher.matches()) {
            return null;
        }
        return buildDate(matcher.group(1), matcher.group(2), matcher.group(3), matcher.group(4));
    }

    private String normalizeSlashDate(String text) {
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("^(\\d{1,2})/(\\d{1,2})/(\\d{4})(?:\\s+(\\d{1,2}:\\d{1,2}(?::\\d{1,2})?))?$")
                .matcher(text);
        if (!matcher.matches()) {
            return null;
        }
        int first = Integer.parseInt(matcher.group(1));
        int second = Integer.parseInt(matcher.group(2));
        int month = first;
        int day = second;
        if (first > 12 && second <= 12) {
            month = second;
            day = first;
        }
        return buildDate(matcher.group(3), String.valueOf(month), String.valueOf(day), matcher.group(4));
    }

    private String buildDate(String yearText, String monthText, String dayText, String timeText) {
        try {
            int year = Integer.parseInt(yearText);
            int month = Integer.parseInt(monthText);
            int day = Integer.parseInt(dayText);
            LocalDate.of(year, month, day);
            String date = String.format("%04d-%02d-%02d", year, month, day);
            String time = normalizeTime(timeText);
            return time == null ? date : date + " " + time;
        } catch (Exception ignored) {
            return null;
        }
    }

    private String normalizeTime(String timeText) {
        if (timeText == null || timeText.trim().isEmpty()) {
            return null;
        }
        String[] parts = timeText.trim().split(":");
        int hour = Integer.parseInt(parts[0]);
        int minute = Integer.parseInt(parts[1]);
        int second = parts.length > 2 ? Integer.parseInt(parts[2]) : 0;
        if (hour < 0 || hour > 23 || minute < 0 || minute > 59 || second < 0 || second > 59) {
            throw new IllegalArgumentException("Invalid time");
        }
        return String.format("%02d:%02d:%02d", hour, minute, second);
    }

    private String normalizeNumberValue(String value, String fieldName) {
        String text = value.trim();
        if (isAgeRangeField(fieldName)) {
            return normalizeAgeRangeValue(text);
        }
        if (text.matches(".*\\d{4}[-/]\\d{1,2}[-/]\\d{1,2}.*") || text.matches("^\\d{1,2}/\\d{1,2}/\\d{4}.*")) {
            return value;
        }
        if (text.matches("^-?\\d+(?:\\.\\d+)?\\s*[-~–—至]\\s*-?\\d+(?:\\.\\d+)?$")) {
            return value;
        }
        String candidate = text.replace("￥", "")
                .replace("¥", "")
                .replace("$", "")
                .replace(",", "")
                .replace("，", "")
                .replace("元", "")
                .replace("周岁", "")
                .replace("岁", "")
                .replace("%", "")
                .trim();
        if (!candidate.matches("-?\\d+(\\.\\d+)?")) {
            return value;
        }
        return new BigDecimal(candidate).stripTrailingZeros().toPlainString();
    }

    private String normalizeAgeRangeValue(String value) {
        String text = value.replaceAll("\\s+", "")
                .replace('－', '-')
                .replace('–', '-')
                .replace('—', '-')
                .replace('～', '-')
                .replace('~', '-')
                .replace("至", "-")
                .replace("岁", "");
        java.util.regex.Matcher range = java.util.regex.Pattern.compile("^(\\d{1,3})-(\\d{1,3})$").matcher(text);
        if (range.matches()) {
            return range.group(1) + "-" + range.group(2);
        }
        java.util.regex.Matcher above = java.util.regex.Pattern.compile("^(\\d{1,3})(?:\\+|以上)$").matcher(text);
        if (above.matches()) {
            return above.group(1) + "以上";
        }
        return value;
    }

    private boolean isDateField(String fieldName) {
        String name = fieldName == null ? "" : fieldName.trim().toLowerCase(Locale.ROOT);
        return containsAny(name, "日期", "时间", "提交时间", "下单时间", "date", "time");
    }

    private boolean isNumberField(String fieldName) {
        String name = fieldName == null ? "" : fieldName.trim().toLowerCase(Locale.ROOT);
        return containsAny(name, "年龄", "满意度", "推荐意愿", "金额", "价格", "费用", "数量",
                "评分", "分数", "成绩", "库存", "age", "amount", "price", "qty", "quantity",
                "score", "count", "number");
    }

    private boolean isAgeRangeField(String fieldName) {
        String name = fieldName == null ? "" : fieldName.trim().toLowerCase(Locale.ROOT);
        return containsAny(name, "年龄段", "年龄区间", "age_range", "age group", "age_group");
    }

    private boolean isIdentifierField(String fieldName) {
        String name = fieldName == null ? "" : fieldName.trim().toLowerCase(Locale.ROOT);
        return containsAny(name, "编号", "单号", "学号", "工号", "身份证", "电话", "手机号",
                "id", "no", "code", "number");
    }

    private boolean containsAny(String text, String... words) {
        for (String word : words) {
            if (text.contains(word)) {
                return true;
            }
        }
        return false;
    }

    private String applyTextCase(String value, String textCase) {
        if ("upper".equalsIgnoreCase(textCase)) {
            return value.toUpperCase();
        }
        if ("lower".equalsIgnoreCase(textCase)) {
            return value.toLowerCase();
        }
        return value;
    }

    private Map<String, Object> countFileType(List<DataFile> files) {
        Map<String, Long> counts = files.stream().collect(Collectors.groupingBy(DataFile::getFileType, Collectors.counting()));
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("labels", new ArrayList<String>(counts.keySet()));
        result.put("values", new ArrayList<Long>(counts.values()));
        return result;
    }

    private List<Map<String, Object>> buildRowTrend(List<DataFile> files) {
        return files.stream()
                .filter(file -> file.getUploadTime() != null)
                .sorted(Comparator.comparing(DataFile::getUploadTime))
                .limit(12)
                .map(file -> point(file.getUploadTime().toLocalDate().toString().substring(5), safeLong(file.getRowCount())))
                .collect(Collectors.toList());
    }

    private List<Map<String, Object>> buildFieldChart(List<DataFile> files) {
        return files.stream()
                .sorted(Comparator.comparing(DataFile::getUploadTime).reversed())
                .limit(8)
                .map(file -> item(shortName(file.getFileName()), safeInt(file.getFieldCount())))
                .collect(Collectors.toList());
    }

    private Map<String, Object> chartData(List<String> labels, List<Number> values) {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        map.put("labels", labels);
        map.put("values", values);
        return map;
    }

    private BigDecimal bucketValue(AggregateBucket bucket, String aggregate) {
        if ("sum".equalsIgnoreCase(aggregate)) {
            return bucket.sum;
        }
        if ("avg".equalsIgnoreCase(aggregate)) {
            return bucket.numericCount == 0 ? BigDecimal.ZERO : bucket.sum.divide(new BigDecimal(bucket.numericCount), 2, BigDecimal.ROUND_HALF_UP);
        }
        return new BigDecimal(bucket.count);
    }

    private Map<String, Object> item(String name, Object value) {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        map.put("name", name);
        map.put("value", value);
        return map;
    }

    private Map<String, Object> point(String date, Object value) {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        map.put("date", date);
        map.put("value", value);
        return map;
    }

    private long safeLong(Long value) { return value == null ? 0 : value; }
    private int safeInt(Integer value) { return value == null ? 0 : value; }
    private String valueOrUnknown(String value) { return value == null || value.trim().isEmpty() ? "未知" : value; }

    private String valueOrEmpty(String value) { return value == null ? "" : value; }
    private long bytesToMb(long value) { return value / 1024 / 1024; }
    private double round(double value) { return Double.parseDouble(new DecimalFormat("0.##").format(value)); }

    private BigDecimal toNumber(String value) {
        if (value == null) return null;
        try {
            return new BigDecimal(value.replace(",", "").trim());
        } catch (Exception e) {
            return null;
        }
    }

    private List<Map<String, Object>> buildSmartFieldProfiles(List<String> headers, List<Map<String, String>> rows) {
        List<Map<String, Object>> fields = new ArrayList<Map<String, Object>>();
        for (String header : headers) {
            int missing = 0;
            int nonEmpty = 0;
            int numeric = 0;
            int date = 0;
            int phone = 0;
            int idCard = 0;
            int money = 0;
            int separator = 0;
            Set<String> unique = new LinkedHashSet<String>();
            List<BigDecimal> numbers = new ArrayList<BigDecimal>();
            for (Map<String, String> row : rows) {
                String value = row.get(header);
                if (value == null || value.trim().isEmpty()) {
                    missing++;
                    continue;
                }
                String text = value.trim();
                nonEmpty++;
                unique.add(text);
                BigDecimal number = toNumber(text);
                if (number != null) {
                    numeric++;
                    numbers.add(number);
                }
                if (looksLikeDate(text)) date++;
                if (looksLikePhone(text)) phone++;
                if (looksLikeIdCard(text)) idCard++;
                if (looksLikeMoney(header, text)) money++;
                if (hasMixedSeparators(text)) separator++;
            }
            double uniqueRate = nonEmpty == 0 ? 0 : unique.size() * 100.0 / nonEmpty;
            String type = inferSmartType(header, nonEmpty, numeric, date, phone, idCard, money, unique.size());
            double confidence = inferSmartConfidence(type, nonEmpty, numeric, date, phone, idCard, money, unique.size());
            int outlierCount = countFieldOutliers(numbers);
            double missingRate = rows.isEmpty() ? 0 : missing * 100.0 / rows.size();
            double outlierRate = numbers.isEmpty() ? 0 : outlierCount * 100.0 / numbers.size();
            double consistencyRate = confidence;
            double fieldScore = clampScore(100 - missingRate * 0.35 - (100 - consistencyRate) * 0.35 - outlierRate * 0.30);

            Map<String, Object> item = new LinkedHashMap<String, Object>();
            item.put("name", header);
            item.put("type", type);
            item.put("confidence", round(confidence));
            item.put("qualityScore", round(fieldScore));
            item.put("missing", missing);
            item.put("missingRate", round(missingRate));
            item.put("unique", unique.size());
            item.put("uniqueRate", round(uniqueRate));
            item.put("numericCount", numeric);
            item.put("dateCount", date);
            item.put("separatorCount", separator);
            item.put("outlierCount", outlierCount);
            item.put("sampleValues", sampleValues(unique, 5));
            fields.add(item);
        }
        fields.sort(new Comparator<Map<String, Object>>() {
            @Override
            public int compare(Map<String, Object> a, Map<String, Object> b) {
                return Double.compare(asDouble(a.get("qualityScore")), asDouble(b.get("qualityScore")));
            }
        });
        return fields;
    }

    private Map<String, Object> buildSmartQuality(DataFile file, List<Map<String, String>> rows, List<String> headers, List<Map<String, Object>> fields, List<Map<String, Object>> outliers) throws Exception {
        int cells = Math.max(rows.size() * Math.max(headers.size(), 1), 1);
        double missingRate = countMissing(rows) * 100.0 / cells;
        double duplicateRate = rows.isEmpty() ? 0 : countDuplicates(rows) * 100.0 / rows.size();
        double avgFieldScore = 100;
        if (!fields.isEmpty()) {
            double sum = 0;
            for (Map<String, Object> field : fields) {
                sum += asDouble(field.get("qualityScore"));
            }
            avgFieldScore = sum / fields.size();
        }
        double outlierRate = rows.isEmpty() ? 0 : outliers.size() * 100.0 / rows.size();
        double score = clampScore(avgFieldScore * 0.45 + (100 - missingRate) * 0.25 + (100 - duplicateRate) * 0.15 + (100 - outlierRate) * 0.15);
        Map<String, Object> quality = new LinkedHashMap<String, Object>();
        quality.put("score", round(score));
        quality.put("level", score >= 90 ? "优秀" : score >= 75 ? "良好" : score >= 60 ? "一般" : "风险较高");
        quality.put("missingRate", round(missingRate));
        quality.put("duplicateRate", round(duplicateRate));
        quality.put("outlierRate", round(outlierRate));
        quality.put("avgFieldScore", round(avgFieldScore));
        quality.put("missingCells", countMissing(rows));
        quality.put("duplicateRows", countDuplicates(rows));
        quality.put("outlierRows", outliers.size());
        quality.put("description", "基于完整性、一致性、唯一性、异常率和重复率综合计算");
        return quality;
    }

    private List<Map<String, Object>> buildSmartRecommendations(List<Map<String, String>> rows, List<Map<String, Object>> fields, List<Map<String, Object>> outliers) throws Exception {
        List<Map<String, Object>> list = new ArrayList<Map<String, Object>>();
        int duplicates = countDuplicates(rows);
        if (duplicates > 0) {
            list.add(recommendation("删除重复记录", "检测到 " + duplicates + " 条重复样本行", "启用删除完全重复行", "HIGH", "全表", "重复行识别"));
        }
        for (Map<String, Object> field : fields) {
            String name = String.valueOf(field.get("name"));
            String type = String.valueOf(field.get("type"));
            double missingRate = asDouble(field.get("missingRate"));
            int separatorCount = asInt(field.get("separatorCount"));
            int outlierCount = asInt(field.get("outlierCount"));
            double confidence = asDouble(field.get("confidence"));
            if (missingRate >= 10) {
                list.add(recommendation("缺失值处理", name + " 缺失率 " + round(missingRate) + "%", "按业务默认值、均值或众数填充", "HIGH", name, "完整性评估"));
            }
            if (("日期".equals(type) || "数值".equals(type) || "金额".equals(type)) && confidence < 95) {
                list.add(recommendation("字段格式标准化", name + " 类型置信度 " + round(confidence) + "%", "启用日期/数字格式统一", "MEDIUM", name, "字段类型识别"));
            }
            if (separatorCount > 0) {
                list.add(recommendation("多分隔符统一", name + " 存在 " + separatorCount + " 个混合分隔符样本", "统一为空格、英文逗号或业务指定符号", "MEDIUM", name, "文本格式检测"));
            }
            if ("手机号".equals(type) || "身份证".equals(type)) {
                list.add(recommendation("敏感数据脱敏", name + " 被识别为" + type, "展示或导出时进行掩码处理", "HIGH", name, "敏感字段识别"));
            }
            if (outlierCount > 0) {
                list.add(recommendation("异常值复核", name + " 检测到 " + outlierCount + " 个 IQR 异常值", "标记异常值并人工确认是否剔除", "MEDIUM", name, "IQR异常检测"));
            }
        }
        if (list.isEmpty()) {
            list.add(recommendation("保持当前数据", "未发现明显高风险质量问题", "可直接进入统计分析或报告导出", "LOW", "全表", "质量评分"));
        }
        return list;
    }

    private List<Map<String, Object>> buildSmartChartRecommendations(List<Map<String, Object>> fields) {
        List<Map<String, Object>> list = new ArrayList<Map<String, Object>>();
        List<String> dates = fieldsByType(fields, "日期");
        List<String> numbers = fieldsByTypes(fields, Arrays.asList("数值", "金额"));
        List<String> categories = fieldsByType(fields, "类别");
        if (!dates.isEmpty() && !numbers.isEmpty()) {
            list.add(chartRecommendation("折线图", "日期字段 + 数值字段适合观察趋势", dates.get(0), numbers.get(0), "趋势分析"));
        }
        if (!categories.isEmpty()) {
            list.add(chartRecommendation("横向条形图", "类别字段适合展示 TopN 分布", categories.get(0), "记录数", "分类分布"));
            list.add(chartRecommendation("饼图", "类别数量较少时适合展示占比", categories.get(0), "记录数", "占比分析"));
        }
        if (numbers.size() >= 2) {
            list.add(chartRecommendation("散点图", "两个数值字段可观察相关关系", numbers.get(0), numbers.get(1), "相关性分析"));
            list.add(chartRecommendation("相关性热力图", "多个数值字段可计算相关系数矩阵", String.join("、", numbers.subList(0, Math.min(numbers.size(), 4))), "Pearson", "多指标关系"));
        }
        list.add(chartRecommendation("雷达图", "字段质量评分适合展示数据整体表现", "质量指标", "评分", "数据质量画像"));
        return list;
    }

    private List<Map<String, Object>> buildSmartApplicability(List<Map<String, Object>> fields,
                                                             List<Map<String, Object>> outliers,
                                                             List<Map<String, Object>> correlations,
                                                             List<Map<String, Object>> clusters,
                                                             List<Map<String, Object>> forecasts,
                                                             List<Map<String, Object>> associations) {
        List<Map<String, Object>> list = new ArrayList<Map<String, Object>>();
        List<String> numericFields = fieldsByTypes(fields, Arrays.asList("数值", "金额"));
        List<String> dateFields = fieldsByType(fields, "日期");
        int lowCardinalityFields = 0;
        for (Map<String, Object> field : fields) {
            int unique = asInt(field.get("unique"));
            if (unique > 1 && unique <= 80) {
                lowCardinalityFields++;
            }
        }
        addAlgorithmStatus(list, "字段类型识别", "已执行", fields.size(), "已识别 " + fields.size() + " 个字段类型", "可在字段质量排行中查看类型和置信度");
        addAlgorithmStatus(list, "数据质量评分", "已执行", 1, "已计算完整性、重复率、异常率和字段均分", "优先处理高风险字段和缺失值");
        addAlgorithmStatus(list, "IQR异常值检测", numericFields.isEmpty() ? "条件不足" : "已执行", outliers.size(),
                numericFields.isEmpty() ? "缺少数值/金额字段" : "已检查 " + numericFields.size() + " 个数值类字段，发现 " + outliers.size() + " 个异常样本",
                numericFields.isEmpty() ? "上传包含金额、数量、评分等数值列的数据可启用异常检测" : "异常样本可结合业务规则复核");
        addAlgorithmStatus(list, "Pearson相关性分析", numericFields.size() < 2 ? "条件不足" : correlations.isEmpty() ? "无明显结果" : "已执行", correlations.size(),
                numericFields.size() < 2 ? "至少需要 2 个数值/金额字段" : correlations.isEmpty() ? "数值字段之间未发现明显线性相关" : "发现 " + correlations.size() + " 组字段相关关系",
                numericFields.size() < 2 ? "增加多个数值指标后可分析指标关系" : "可用于解释指标联动关系");
        addAlgorithmStatus(list, "K-Means聚类分析", clusters.isEmpty() ? "无明显结果" : "已执行", clusters.size(),
                clusters.isEmpty() ? "当前样本不足或可编码字段不足" : "已基于数值/日期/类别/文本特征完成分群",
                clusters.isEmpty() ? "至少保留 2 个字段和 4 行有效样本" : "可把分群中心特征作为用户/订单/样本画像依据");
        addAlgorithmStatus(list, "线性回归趋势预测", forecasts.isEmpty() ? (dateFields.isEmpty() || numericFields.isEmpty() ? "条件不足" : "无明显结果") : "已执行", forecasts.size(),
                forecasts.isEmpty() ? "需要日期字段和数值/金额字段，且至少 3 个有效日期点" : "已生成 " + forecasts.size() + " 个指标的趋势预测",
                forecasts.isEmpty() ? "上传带时间列和连续数值指标的数据可启用预测" : "预测值适合作为趋势参考，不直接替代业务决策");
        addAlgorithmStatus(list, "关联规则挖掘", lowCardinalityFields < 2 ? "条件不足" : associations.isEmpty() ? "无明显结果" : "已执行", associations.size(),
                lowCardinalityFields < 2 ? "至少需要 2 个低基数字段" : associations.isEmpty() ? "未发现高置信度共现规则" : "发现 " + associations.size() + " 条字段取值关联规则",
                lowCardinalityFields < 2 ? "状态、类别、标签、地区等字段更适合做关联规则" : "可用于解释标签、状态、类别之间的共现关系");
        return list;
    }

    private void addAlgorithmStatus(List<Map<String, Object>> list, String name, String status, int resultCount, String reason, String suggestion) {
        Map<String, Object> item = new LinkedHashMap<String, Object>();
        item.put("name", name);
        item.put("status", status);
        item.put("resultCount", resultCount);
        item.put("reason", reason);
        item.put("suggestion", suggestion);
        list.add(item);
    }
    private List<Map<String, Object>> buildSmartClusters(List<Map<String, String>> rows, List<Map<String, Object>> fields) {
        if (rows.size() < 4 || fields.size() < 2) {
            return Collections.emptyList();
        }
        Map<String, String> fieldTypes = new LinkedHashMap<String, String>();
        List<String> numericFields = fieldsByTypes(fields, Arrays.asList("数值", "金额"));
        List<String> dimensions = new ArrayList<String>();
        for (String field : numericFields) {
            if (!dimensions.contains(field)) {
                dimensions.add(field);
            }
        }
        for (Map<String, Object> field : fields) {
            String name = String.valueOf(field.get("name"));
            String type = String.valueOf(field.get("type"));
            fieldTypes.put(name, type);
            if (dimensions.size() >= 4) {
                continue;
            }
            if (!dimensions.contains(name)) {
                dimensions.add(name);
            }
        }
        if (dimensions.size() < 2) {
            return Collections.emptyList();
        }
        int dimensionCount = Math.min(dimensions.size(), 4);
        dimensions = new ArrayList<String>(dimensions.subList(0, dimensionCount));
        String mode = numericFields.size() >= 2 ? "数值字段聚类" : "通用字段编码聚类";

        List<double[]> rawVectors = new ArrayList<double[]>();
        List<Integer> rowIndexes = new ArrayList<Integer>();
        double[] min = new double[dimensionCount];
        double[] max = new double[dimensionCount];
        Arrays.fill(min, Double.POSITIVE_INFINITY);
        Arrays.fill(max, Double.NEGATIVE_INFINITY);

        for (int i = 0; i < rows.size(); i++) {
            Map<String, String> row = rows.get(i);
            double[] vector = new double[dimensionCount];
            boolean complete = true;
            for (int j = 0; j < dimensionCount; j++) {
                String dimension = dimensions.get(j);
                Double value = smartClusterFeature(row.get(dimension), fieldTypes.get(dimension));
                if (value == null || Double.isNaN(value) || Double.isInfinite(value)) {
                    complete = false;
                    break;
                }
                vector[j] = value;
                min[j] = Math.min(min[j], vector[j]);
                max[j] = Math.max(max[j], vector[j]);
            }
            if (complete) {
                rawVectors.add(vector);
                rowIndexes.add(i + 1);
            }
        }
        int n = rawVectors.size();
        if (n < 4) {
            return Collections.emptyList();
        }

        List<double[]> vectors = new ArrayList<double[]>();
        for (double[] raw : rawVectors) {
            double[] normalized = new double[dimensionCount];
            for (int j = 0; j < dimensionCount; j++) {
                double range = max[j] - min[j];
                normalized[j] = range == 0 ? 0 : (raw[j] - min[j]) / range;
            }
            vectors.add(normalized);
        }

        int k = n >= 12 ? 3 : 2;
        double[][] centroids = new double[k][dimensionCount];
        for (int c = 0; c < k; c++) {
            int index = Math.min(n - 1, (int) Math.round(c * (n - 1D) / Math.max(1, k - 1)));
            centroids[c] = copyVector(vectors.get(index));
        }
        int[] assignments = new int[n];
        Arrays.fill(assignments, -1);
        for (int round = 0; round < 20; round++) {
            boolean changed = false;
            for (int i = 0; i < n; i++) {
                int cluster = nearestCluster(vectors.get(i), centroids);
                if (assignments[i] != cluster) {
                    assignments[i] = cluster;
                    changed = true;
                }
            }
            double[][] sums = new double[k][dimensionCount];
            int[] counts = new int[k];
            for (int i = 0; i < n; i++) {
                int cluster = assignments[i];
                counts[cluster]++;
                double[] vector = vectors.get(i);
                for (int j = 0; j < dimensionCount; j++) {
                    sums[cluster][j] += vector[j];
                }
            }
            for (int c = 0; c < k; c++) {
                if (counts[c] == 0) continue;
                for (int j = 0; j < dimensionCount; j++) {
                    centroids[c][j] = sums[c][j] / counts[c];
                }
            }
            if (!changed) break;
        }

        List<Map<String, Object>> result = new ArrayList<Map<String, Object>>();
        for (int c = 0; c < k; c++) {
            int count = 0;
            double[] center = new double[dimensionCount];
            List<Integer> samples = new ArrayList<Integer>();
            for (int i = 0; i < n; i++) {
                if (assignments[i] != c) continue;
                count++;
                double[] raw = rawVectors.get(i);
                for (int j = 0; j < dimensionCount; j++) {
                    center[j] += raw[j];
                }
                if (samples.size() < 5) {
                    samples.add(rowIndexes.get(i));
                }
            }
            if (count == 0) continue;
            Map<String, Object> centerMap = new LinkedHashMap<String, Object>();
            String strongestField = dimensions.get(0);
            double strongestValue = Double.NEGATIVE_INFINITY;
            for (int j = 0; j < dimensionCount; j++) {
                double avg = center[j] / count;
                String dimension = dimensions.get(j);
                centerMap.put(dimension, round(avg));
                double normalized = max[j] == min[j] ? 0 : (avg - min[j]) / (max[j] - min[j]);
                if (normalized > strongestValue) {
                    strongestValue = normalized;
                    strongestField = dimension;
                }
            }
            Map<String, Object> item = new LinkedHashMap<String, Object>();
            item.put("cluster", "第" + (result.size() + 1) + "类");
            item.put("mode", mode);
            item.put("size", count);
            item.put("ratio", round(count * 100D / n));
            item.put("dimensions", dimensions);
            item.put("center", centerMap);
            item.put("sampleRows", samples);
            item.put("feature", strongestField + " 特征差异较明显，可作为分群解释变量");
            result.add(item);
        }
        result.sort(new Comparator<Map<String, Object>>() {
            @Override
            public int compare(Map<String, Object> a, Map<String, Object> b) {
                return Integer.compare(asInt(b.get("size")), asInt(a.get("size")));
            }
        });
        for (int i = 0; i < result.size(); i++) {
            result.get(i).put("cluster", "第" + (i + 1) + "类");
        }
        return result;
    }

    private Double smartClusterFeature(String value, String type) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        BigDecimal number = toNumber(value);
        if (number != null) {
            return number.doubleValue();
        }
        LocalDate date = parseSmartDate(value);
        if (date != null) {
            return (double) Duration.between(LocalDate.of(1970, 1, 1).atStartOfDay(), date.atStartOfDay()).toDays();
        }
        String text = value.trim();
        double lengthFeature = Math.min(200, text.length());
        double hashFeature = Math.abs(text.hashCode() % 10000) / 10000D;
        if ("类别".equals(type) || text.length() <= 40) {
            return hashFeature * 100;
        }
        return lengthFeature + hashFeature;
    }

    private int nearestCluster(double[] vector, double[][] centroids) {
        int best = 0;
        double bestDistance = Double.MAX_VALUE;
        for (int i = 0; i < centroids.length; i++) {
            double distance = distance(vector, centroids[i]);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = i;
            }
        }
        return best;
    }

    private double distance(double[] left, double[] right) {
        double sum = 0;
        for (int i = 0; i < left.length; i++) {
            double delta = left[i] - right[i];
            sum += delta * delta;
        }
        return Math.sqrt(sum);
    }

    private double[] copyVector(double[] source) {
        double[] target = new double[source.length];
        System.arraycopy(source, 0, target, 0, source.length);
        return target;
    }
    private List<Map<String, Object>> buildSmartAssociations(List<Map<String, String>> rows, List<Map<String, Object>> fields) {
        if (rows.size() < 4 || fields.size() < 2) {
            return Collections.emptyList();
        }
        List<String> candidateFields = new ArrayList<String>();
        for (Map<String, Object> field : fields) {
            String name = String.valueOf(field.get("name"));
            String type = String.valueOf(field.get("type"));
            int unique = asInt(field.get("unique"));
            if (("数值".equals(type) || "金额".equals(type)) && unique > 20) {
                continue;
            }
            if (unique > 1 && unique <= 80 && !candidateFields.contains(name)) {
                candidateFields.add(name);
            }
            if (candidateFields.size() >= 8) {
                break;
            }
        }
        if (candidateFields.size() < 2) {
            for (Map<String, Object> field : fields) {
                String name = String.valueOf(field.get("name"));
                if (!candidateFields.contains(name)) {
                    candidateFields.add(name);
                }
                if (candidateFields.size() >= 4) {
                    break;
                }
            }
        }
        if (candidateFields.size() < 2) {
            return Collections.emptyList();
        }

        Map<String, Integer> itemCounts = new LinkedHashMap<String, Integer>();
        Map<String, Integer> pairCounts = new LinkedHashMap<String, Integer>();
        int transactionCount = 0;
        for (Map<String, String> row : rows) {
            List<String> items = new ArrayList<String>();
            for (String field : candidateFields) {
                String value = row.get(field);
                String normalized = normalizeAssociationValue(value);
                if (normalized != null) {
                    items.add(field + "=" + normalized);
                }
            }
            if (items.size() < 2) {
                continue;
            }
            transactionCount++;
            Collections.sort(items);
            for (String item : items) {
                itemCounts.put(item, itemCounts.containsKey(item) ? itemCounts.get(item) + 1 : 1);
            }
            for (int i = 0; i < items.size(); i++) {
                for (int j = i + 1; j < items.size(); j++) {
                    String pairKey = items.get(i) + "\u0001" + items.get(j);
                    pairCounts.put(pairKey, pairCounts.containsKey(pairKey) ? pairCounts.get(pairKey) + 1 : 1);
                }
            }
        }
        if (transactionCount < 4) {
            return Collections.emptyList();
        }
        int minSupport = Math.max(2, (int) Math.ceil(transactionCount * 0.03));
        List<Map<String, Object>> rules = new ArrayList<Map<String, Object>>();
        for (Map.Entry<String, Integer> entry : pairCounts.entrySet()) {
            int pairCount = entry.getValue();
            if (pairCount < minSupport) {
                continue;
            }
            String[] pair = entry.getKey().split("\\u0001", 2);
            if (pair.length != 2) {
                continue;
            }
            addAssociationRule(rules, pair[0], pair[1], pairCount, itemCounts, transactionCount);
            addAssociationRule(rules, pair[1], pair[0], pairCount, itemCounts, transactionCount);
        }
        rules.sort(new Comparator<Map<String, Object>>() {
            @Override
            public int compare(Map<String, Object> a, Map<String, Object> b) {
                int liftCompare = Double.compare(asDouble(b.get("lift")), asDouble(a.get("lift")));
                if (liftCompare != 0) return liftCompare;
                return Double.compare(asDouble(b.get("confidence")), asDouble(a.get("confidence")));
            }
        });
        return rules.size() > 20 ? new ArrayList<Map<String, Object>>(rules.subList(0, 20)) : rules;
    }

    private void addAssociationRule(List<Map<String, Object>> rules, String antecedent, String consequent, int pairCount, Map<String, Integer> itemCounts, int transactionCount) {
        int leftCount = itemCounts.containsKey(antecedent) ? itemCounts.get(antecedent) : 0;
        int rightCount = itemCounts.containsKey(consequent) ? itemCounts.get(consequent) : 0;
        if (leftCount == 0 || rightCount == 0) {
            return;
        }
        double support = pairCount * 100D / transactionCount;
        double confidence = pairCount * 100D / leftCount;
        double lift = (pairCount * 1D / leftCount) / (rightCount * 1D / transactionCount);
        if (confidence < 45 || lift < 1.05) {
            return;
        }
        Map<String, Object> rule = new LinkedHashMap<String, Object>();
        rule.put("antecedent", antecedent);
        rule.put("consequent", consequent);
        rule.put("support", round(support));
        rule.put("confidence", round(confidence));
        rule.put("lift", round(lift));
        rule.put("sampleCount", pairCount);
        rule.put("explanation", "当 " + antecedent + " 出现时，" + consequent + " 出现概率更高");
        rules.add(rule);
    }

    private String normalizeAssociationValue(String value) {
        if (value == null) {
            return null;
        }
        String text = value.trim();
        if (text.isEmpty()) {
            return null;
        }
        text = text.replaceAll("\\s+", " ");
        if (text.length() > 30) {
            text = text.substring(0, 30);
        }
        return text;
    }
    private List<Map<String, Object>> buildSmartForecasts(List<Map<String, String>> rows, List<Map<String, Object>> fields) {
        List<String> dateFields = fieldsByType(fields, "日期");
        List<String> numericFields = fieldsByTypes(fields, Arrays.asList("数值", "金额"));
        if (dateFields.isEmpty() || numericFields.isEmpty()) {
            return Collections.emptyList();
        }
        String dateField = dateFields.get(0);
        List<Map<String, Object>> result = new ArrayList<Map<String, Object>>();
        int maxMeasures = Math.min(numericFields.size(), 3);
        for (int m = 0; m < maxMeasures; m++) {
            String measure = numericFields.get(m);
            TreeMap<LocalDate, double[]> daily = new TreeMap<LocalDate, double[]>();
            for (Map<String, String> row : rows) {
                LocalDate date = parseSmartDate(row.get(dateField));
                BigDecimal number = toNumber(row.get(measure));
                if (date == null || number == null) {
                    continue;
                }
                double[] bucket = daily.get(date);
                if (bucket == null) {
                    bucket = new double[] {0, 0};
                    daily.put(date, bucket);
                }
                bucket[0] += number.doubleValue();
                bucket[1] += 1;
            }
            if (daily.size() < 3) {
                continue;
            }
            List<LocalDate> dates = new ArrayList<LocalDate>(daily.keySet());
            List<Double> x = new ArrayList<Double>();
            List<Double> y = new ArrayList<Double>();
            LocalDate firstDate = dates.get(0);
            for (LocalDate date : dates) {
                double[] bucket = daily.get(date);
                x.add((double) Duration.between(firstDate.atStartOfDay(), date.atStartOfDay()).toDays());
                y.add(bucket[0] / Math.max(1D, bucket[1]));
            }
            Map<String, Object> model = linearRegression(x, y);
            double slope = asDouble(model.get("slope"));
            double intercept = asDouble(model.get("intercept"));
            double r2 = asDouble(model.get("r2"));
            int stepDays = averageDateStep(dates);
            LocalDate lastDate = dates.get(dates.size() - 1);
            List<Map<String, Object>> history = new ArrayList<Map<String, Object>>();
            int historyStart = Math.max(0, dates.size() - 8);
            for (int i = historyStart; i < dates.size(); i++) {
                Map<String, Object> point = new LinkedHashMap<String, Object>();
                point.put("date", dates.get(i).toString());
                point.put("value", round(y.get(i)));
                history.add(point);
            }
            List<Map<String, Object>> predictions = new ArrayList<Map<String, Object>>();
            for (int i = 1; i <= 3; i++) {
                LocalDate forecastDate = lastDate.plusDays((long) stepDays * i);
                double forecastX = Duration.between(firstDate.atStartOfDay(), forecastDate.atStartOfDay()).toDays();
                double predicted = intercept + slope * forecastX;
                Map<String, Object> point = new LinkedHashMap<String, Object>();
                point.put("date", forecastDate.toString());
                point.put("value", round(predicted));
                predictions.add(point);
            }
            Map<String, Object> item = new LinkedHashMap<String, Object>();
            item.put("dateField", dateField);
            item.put("measureField", measure);
            item.put("samplePoints", dates.size());
            item.put("slope", round(slope));
            item.put("r2", round(r2));
            item.put("direction", slope > 0 ? "上升" : slope < 0 ? "下降" : "平稳");
            item.put("confidence", r2 >= 0.7 ? "较高" : r2 >= 0.4 ? "中等" : "偏低");
            item.put("history", history);
            item.put("predictions", predictions);
            item.put("description", measure + " 随 " + dateField + " 呈" + String.valueOf(item.get("direction")) + "趋势，R²=" + round(r2));
            result.add(item);
        }
        return result;
    }

    private LocalDate parseSmartDate(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String normalized = normalizeDateValue(value.trim());
        if (normalized == null || normalized.length() < 10) {
            return null;
        }
        try {
            return LocalDate.parse(normalized.substring(0, 10));
        } catch (Exception ignored) {
            return null;
        }
    }

    private Map<String, Object> linearRegression(List<Double> x, List<Double> y) {
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        int n = Math.min(x.size(), y.size());
        if (n < 2) {
            result.put("slope", 0D);
            result.put("intercept", 0D);
            result.put("r2", 0D);
            return result;
        }
        double sumX = 0;
        double sumY = 0;
        for (int i = 0; i < n; i++) {
            sumX += x.get(i);
            sumY += y.get(i);
        }
        double avgX = sumX / n;
        double avgY = sumY / n;
        double numerator = 0;
        double denominator = 0;
        for (int i = 0; i < n; i++) {
            double dx = x.get(i) - avgX;
            numerator += dx * (y.get(i) - avgY);
            denominator += dx * dx;
        }
        double slope = denominator == 0 ? 0 : numerator / denominator;
        double intercept = avgY - slope * avgX;
        double ssTotal = 0;
        double ssResidual = 0;
        for (int i = 0; i < n; i++) {
            double predicted = intercept + slope * x.get(i);
            ssTotal += Math.pow(y.get(i) - avgY, 2);
            ssResidual += Math.pow(y.get(i) - predicted, 2);
        }
        double r2 = ssTotal == 0 ? 0 : Math.max(0, 1 - ssResidual / ssTotal);
        result.put("slope", slope);
        result.put("intercept", intercept);
        result.put("r2", r2);
        return result;
    }

    private int averageDateStep(List<LocalDate> dates) {
        if (dates.size() < 2) {
            return 1;
        }
        long total = 0;
        int count = 0;
        for (int i = 1; i < dates.size(); i++) {
            long diff = Duration.between(dates.get(i - 1).atStartOfDay(), dates.get(i).atStartOfDay()).toDays();
            if (diff > 0) {
                total += diff;
                count++;
            }
        }
        return count == 0 ? 1 : Math.max(1, (int) Math.round(total * 1D / count));
    }
    private List<Map<String, Object>> buildSmartCorrelations(List<Map<String, String>> rows, List<Map<String, Object>> fields) {
        List<String> numericFields = fieldsByTypes(fields, Arrays.asList("数值", "金额"));
        if (numericFields.size() < 2) {
            return Collections.emptyList();
        }
        int maxFields = Math.min(numericFields.size(), 8);
        List<Map<String, Object>> result = new ArrayList<Map<String, Object>>();
        for (int i = 0; i < maxFields; i++) {
            for (int j = i + 1; j < maxFields; j++) {
                String left = numericFields.get(i);
                String right = numericFields.get(j);
                List<Double> x = new ArrayList<Double>();
                List<Double> y = new ArrayList<Double>();
                for (Map<String, String> row : rows) {
                    BigDecimal a = toNumber(row.get(left));
                    BigDecimal b = toNumber(row.get(right));
                    if (a != null && b != null) {
                        x.add(a.doubleValue());
                        y.add(b.doubleValue());
                    }
                }
                if (x.size() < 3) {
                    continue;
                }
                double r = pearson(x, y);
                if (Double.isNaN(r)) {
                    continue;
                }
                Map<String, Object> item = new LinkedHashMap<String, Object>();
                item.put("fieldA", left);
                item.put("fieldB", right);
                item.put("correlation", round(r));
                item.put("absCorrelation", round(Math.abs(r)));
                item.put("sampleCount", x.size());
                item.put("level", Math.abs(r) >= 0.7 ? "强相关" : Math.abs(r) >= 0.4 ? "中等相关" : "弱相关");
                item.put("direction", r >= 0 ? "正相关" : "负相关");
                result.add(item);
            }
        }
        result.sort(new Comparator<Map<String, Object>>() {
            @Override
            public int compare(Map<String, Object> a, Map<String, Object> b) {
                return Double.compare(asDouble(b.get("absCorrelation")), asDouble(a.get("absCorrelation")));
            }
        });
        return result.size() > 20 ? new ArrayList<Map<String, Object>>(result.subList(0, 20)) : result;
    }

    private double pearson(List<Double> x, List<Double> y) {
        int n = Math.min(x.size(), y.size());
        if (n < 3) return Double.NaN;
        double sumX = 0;
        double sumY = 0;
        for (int i = 0; i < n; i++) {
            sumX += x.get(i);
            sumY += y.get(i);
        }
        double avgX = sumX / n;
        double avgY = sumY / n;
        double numerator = 0;
        double sx = 0;
        double sy = 0;
        for (int i = 0; i < n; i++) {
            double dx = x.get(i) - avgX;
            double dy = y.get(i) - avgY;
            numerator += dx * dy;
            sx += dx * dx;
            sy += dy * dy;
        }
        if (sx == 0 || sy == 0) return Double.NaN;
        return numerator / Math.sqrt(sx * sy);
    }
    private List<Map<String, Object>> detectSmartOutliers(List<String> headers, List<Map<String, String>> rows, List<Map<String, Object>> fields, int limit) {
        Set<String> numericFields = new LinkedHashSet<String>();
        for (Map<String, Object> field : fields) {
            String type = String.valueOf(field.get("type"));
            if ("数值".equals(type) || "金额".equals(type)) {
                numericFields.add(String.valueOf(field.get("name")));
            }
        }
        List<Map<String, Object>> outliers = new ArrayList<Map<String, Object>>();
        for (String header : headers) {
            if (!numericFields.contains(header)) continue;
            List<BigDecimal> values = new ArrayList<BigDecimal>();
            for (Map<String, String> row : rows) {
                BigDecimal number = toNumber(row.get(header));
                if (number != null) values.add(number);
            }
            if (values.size() < 4) continue;
            Collections.sort(values);
            BigDecimal q1 = percentile(values, 0.25);
            BigDecimal q3 = percentile(values, 0.75);
            BigDecimal iqr = q3.subtract(q1);
            BigDecimal lower = q1.subtract(iqr.multiply(new BigDecimal("1.5")));
            BigDecimal upper = q3.add(iqr.multiply(new BigDecimal("1.5")));
            for (int i = 0; i < rows.size() && outliers.size() < limit; i++) {
                BigDecimal number = toNumber(rows.get(i).get(header));
                if (number == null) continue;
                if (number.compareTo(lower) < 0 || number.compareTo(upper) > 0) {
                    Map<String, Object> item = new LinkedHashMap<String, Object>();
                    item.put("rowIndex", i + 1);
                    item.put("field", header);
                    item.put("value", number.stripTrailingZeros().toPlainString());
                    item.put("lower", lower.setScale(2, BigDecimal.ROUND_HALF_UP));
                    item.put("upper", upper.setScale(2, BigDecimal.ROUND_HALF_UP));
                    item.put("reason", "超出 IQR 正常范围");
                    outliers.add(item);
                }
            }
        }
        return outliers;
    }

    private int countFieldOutliers(List<BigDecimal> values) {
        if (values.size() < 4) return 0;
        List<BigDecimal> sorted = new ArrayList<BigDecimal>(values);
        Collections.sort(sorted);
        BigDecimal q1 = percentile(sorted, 0.25);
        BigDecimal q3 = percentile(sorted, 0.75);
        BigDecimal iqr = q3.subtract(q1);
        BigDecimal lower = q1.subtract(iqr.multiply(new BigDecimal("1.5")));
        BigDecimal upper = q3.add(iqr.multiply(new BigDecimal("1.5")));
        int count = 0;
        for (BigDecimal value : sorted) {
            if (value.compareTo(lower) < 0 || value.compareTo(upper) > 0) count++;
        }
        return count;
    }

    private BigDecimal percentile(List<BigDecimal> sorted, double p) {
        if (sorted.isEmpty()) return BigDecimal.ZERO;
        int index = (int) Math.floor((sorted.size() - 1) * p);
        return sorted.get(Math.max(0, Math.min(index, sorted.size() - 1)));
    }

    private String inferSmartType(String header, int nonEmpty, int numeric, int date, int phone, int idCard, int money, int unique) {
        if (nonEmpty == 0) return "空字段";
        if (phone * 1.0 / nonEmpty >= 0.8) return "手机号";
        if (idCard * 1.0 / nonEmpty >= 0.8) return "身份证";
        if (date * 1.0 / nonEmpty >= 0.7 || isDateField(header)) return "日期";
        if (money * 1.0 / nonEmpty >= 0.7) return "金额";
        if (numeric * 1.0 / nonEmpty >= 0.7 || isNumberField(header)) return "数值";
        if (unique <= Math.max(20, nonEmpty * 0.3)) return "类别";
        return "文本";
    }

    private double inferSmartConfidence(String type, int nonEmpty, int numeric, int date, int phone, int idCard, int money, int unique) {
        if (nonEmpty == 0) return 0;
        if ("手机号".equals(type)) return phone * 100.0 / nonEmpty;
        if ("身份证".equals(type)) return idCard * 100.0 / nonEmpty;
        if ("日期".equals(type)) return Math.max(date * 100.0 / nonEmpty, 70);
        if ("金额".equals(type)) return money * 100.0 / nonEmpty;
        if ("数值".equals(type)) return Math.max(numeric * 100.0 / nonEmpty, 70);
        if ("类别".equals(type)) return Math.max(60, 100 - unique * 100.0 / nonEmpty);
        return 60;
    }

    private boolean looksLikeDate(String value) {
        String text = value == null ? "" : value.trim();
        return text.matches("^\\d{4}[-/.]\\d{1,2}[-/.]\\d{1,2}.*")
                || text.matches("^\\d{8}$")
                || text.matches("^\\d{1,2}/\\d{1,2}/\\d{4}.*");
    }

    private boolean looksLikePhone(String value) {
        String digits = value == null ? "" : value.replaceAll("\\D", "");
        return digits.matches("1\\d{10}");
    }

    private boolean looksLikeIdCard(String value) {
        String text = value == null ? "" : value.trim();
        return text.matches("\\d{15}|\\d{17}[0-9Xx]");
    }

    private boolean looksLikeMoney(String header, String value) {
        String text = value == null ? "" : value.trim();
        String name = header == null ? "" : header.toLowerCase(Locale.ROOT);
        return text.matches(".*[￥¥$元].*") || containsAny(name, "金额", "价格", "费用", "amount", "price", "money");
    }

    private boolean hasMixedSeparators(String value) {
        if (value == null) return false;
        return value.matches(".*[，、/；;].*") || value.matches(".*\\S\\s{2,}\\S.*");
    }

    private double clampScore(double value) {
        return Math.max(0, Math.min(100, value));
    }

    private double asDouble(Object value) {
        if (value instanceof Number) return ((Number) value).doubleValue();
        try { return Double.parseDouble(String.valueOf(value)); } catch (Exception e) { return 0; }
    }

    private int asInt(Object value) {
        if (value instanceof Number) return ((Number) value).intValue();
        try { return Integer.parseInt(String.valueOf(value)); } catch (Exception e) { return 0; }
    }

    private List<String> sampleValues(Set<String> unique, int limit) {
        List<String> samples = new ArrayList<String>();
        for (String value : unique) {
            if (samples.size() >= limit) break;
            samples.add(value);
        }
        return samples;
    }

    private Map<String, Object> recommendation(String title, String reason, String action, String level, String field, String algorithm) {
        Map<String, Object> item = new LinkedHashMap<String, Object>();
        item.put("title", title);
        item.put("reason", reason);
        item.put("action", action);
        item.put("level", level);
        item.put("field", field);
        item.put("algorithm", algorithm);
        return item;
    }

    private Map<String, Object> chartRecommendation(String chartType, String reason, String dimension, String measure, String scene) {
        Map<String, Object> item = new LinkedHashMap<String, Object>();
        item.put("chartType", chartType);
        item.put("reason", reason);
        item.put("dimension", dimension);
        item.put("measure", measure);
        item.put("scene", scene);
        return item;
    }

    private List<String> fieldsByType(List<Map<String, Object>> fields, String type) {
        List<String> result = new ArrayList<String>();
        for (Map<String, Object> field : fields) {
            if (type.equals(String.valueOf(field.get("type")))) result.add(String.valueOf(field.get("name")));
        }
        return result;
    }

    private List<String> fieldsByTypes(List<Map<String, Object>> fields, List<String> types) {
        List<String> result = new ArrayList<String>();
        for (Map<String, Object> field : fields) {
            if (types.contains(String.valueOf(field.get("type")))) result.add(String.valueOf(field.get("name")));
        }
        return result;
    }
    private String extension(String filename) {
        int index = filename.lastIndexOf('.');
        return index < 0 ? "" : filename.substring(index + 1);
    }

    private boolean isSupportedUploadExtension(String ext) {
        return "csv".equalsIgnoreCase(ext) || "txt".equalsIgnoreCase(ext) || "xlsx".equalsIgnoreCase(ext) || "xls".equalsIgnoreCase(ext);
    }

    private String fileTypeFor(String ext) {
        if ("csv".equalsIgnoreCase(ext)) {
            return "CSV";
        }
        if ("txt".equalsIgnoreCase(ext)) {
            return "TXT";
        }
        return "Excel";
    }

    private char delimiterFor(String text, String ext) {
        if ("txt".equalsIgnoreCase(ext)) {
            String firstLine = text == null ? "" : text.split("\\r?\\n", 2)[0];
            return firstLine.indexOf('\t') >= 0 ? '\t' : ',';
        }
        return ',';
    }

    private String copyWithMd5(MultipartFile file, Path target) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("MD5");
        try (InputStream input = new BufferedInputStream(file.getInputStream());
             DigestInputStream digestInput = new DigestInputStream(input, digest)) {
            Files.copy(digestInput, target, StandardCopyOption.REPLACE_EXISTING);
        }
        return toHex(digest.digest());
    }

    private String toHex(byte[] bytes) {
        StringBuilder builder = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            builder.append(String.format("%02x", value & 0xff));
        }
        return builder.toString();
    }

    private String cleanHeader(String header) {
        if (header == null) {
            return "";
        }
        String value = header.replace("\uFEFF", "").trim();
        if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            value = value.substring(1, value.length() - 1).trim();
        }
        return value;
    }

    private String shortName(String filename) {
        if (filename == null || filename.trim().isEmpty()) {
            return "未命名";
        }
        String name = filename;
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            name = name.substring(0, dot);
        }
        return name.length() > 8 ? name.substring(0, 8) + "..." : name;
    }

    private void appendCsvLine(StringBuilder sb, List<String> values) {
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(quoteCsv(values.get(i)));
        }
        sb.append('\n');
    }

    private String quoteCsv(String value) {
        String text = value == null ? "" : value;
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }

    private String escapeHtml(String value) {
        return value == null ? "" : value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    private List<Map<String, String>> demoSalesRows() {
        List<Map<String, String>> rows = new ArrayList<Map<String, String>>();
        String[] cities = {"北京", "上海", "广州", "武汉", "成都", "杭州"};
        String[] categories = {"电子产品", "家用电器", "服装鞋帽", "办公用品", "食品饮料"};
        for (int i = 1; i <= 120; i++) {
            Map<String, String> row = new LinkedHashMap<String, String>();
            row.put("订单编号", "S2026" + String.format("%04d", i));
            row.put("商品类别", categories[i % categories.length]);
            row.put("销售金额", String.valueOf(120 + (i * 37) % 2800));
            row.put("城市", cities[i % cities.length]);
            row.put("下单日期", "2026-05-" + String.format("%02d", 1 + i % 20));
            row.put("技能标签", i % 3 == 0 ? "Java Python MySQL" : "Vue，SpringBoot，ECharts");
            rows.add(row);
        }
        return rows;
    }

    private List<Map<String, String>> demoScoreRows() {
        List<Map<String, String>> rows = new ArrayList<Map<String, String>>();
        for (int i = 1; i <= 56; i++) {
            Map<String, String> row = new LinkedHashMap<String, String>();
            row.put("学号", "2026" + String.format("%04d", i));
            row.put("姓名", "学生" + i);
            row.put("班级", i % 2 == 0 ? "大数据1班" : "大数据2班");
            row.put("课程", i % 3 == 0 ? "数据库" : "Java开发");
            row.put("成绩", String.valueOf(60 + (i * 7) % 40));
            row.put("考试日期", "2026-06-01");
            rows.add(row);
        }
        return rows;
    }

    private List<Map<String, String>> demoOrderRows() {
        List<Map<String, String>> rows = new ArrayList<Map<String, String>>();
        for (int i = 1; i <= 90; i++) {
            Map<String, String> row = new LinkedHashMap<String, String>();
            row.put("订单编号", "ORD" + String.format("%05d", i));
            row.put("客户类型", i % 4 == 0 ? "" : (i % 2 == 0 ? "企业客户" : "个人客户"));
            row.put("订单状态", i % 5 == 0 ? "待支付" : "已完成");
            row.put("订单金额", String.valueOf(80 + i * 18));
            row.put("地区", i % 3 == 0 ? "华东" : (i % 3 == 1 ? "华中" : "华南"));
            row.put("来源渠道", i % 2 == 0 ? "网站 / 小程序" : "网站，门店");
            rows.add(row);
        }
        rows.add(new LinkedHashMap<String, String>(rows.get(10)));
        rows.add(new LinkedHashMap<String, String>(rows.get(20)));
        return rows;
    }

    private static class AggregateBucket {
        private final String label;
        private int count;
        private int numericCount;
        private BigDecimal sum = BigDecimal.ZERO;

        private AggregateBucket(String label) {
            this.label = label;
        }
    }

    private static class ReplacementResult {
        private final String value;
        private final boolean changed;

        private ReplacementResult(String value, boolean changed) {
            this.value = value;
            this.changed = changed;
        }
    }

    private static class MaskResult {
        private final String value;
        private final boolean changed;

        private MaskResult(String value, boolean changed) {
            this.value = value;
            this.changed = changed;
        }
    }
}
