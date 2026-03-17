package com.example.osses.service;

import com.aliyun.oss.OSS;
import com.aliyun.oss.model.OSSObject;
import com.example.osses.entity.ImportTaskConfig;
import com.example.osses.repository.ImportTaskConfigRepository;
import org.elasticsearch.action.bulk.BulkRequest;
import org.elasticsearch.action.bulk.BulkResponse;
import org.elasticsearch.action.index.IndexRequest;
import org.elasticsearch.client.RequestOptions;
import org.elasticsearch.client.RestHighLevelClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class OssToEsImportService {

    private static final Logger log = LoggerFactory.getLogger(OssToEsImportService.class);

    private final OSS ossClient;
    private final RestHighLevelClient esClient;
    private final ImportTaskConfigRepository repository;

    public OssToEsImportService(OSS ossClient, RestHighLevelClient esClient, ImportTaskConfigRepository repository) {
        this.ossClient = ossClient;
        this.esClient = esClient;
        this.repository = repository;
    }

    public void executeImport(ImportTaskConfig config) {
        LocalDateTime start = LocalDateTime.now();
        log.info("[IMPORT-START] taskCode={}, bucket={}, objectKey={}, index={}, startAt={}",
                config.getTaskCode(), config.getBucketName(), config.getObjectKey(), config.getIndexName(), start);
        try {
            validateConfig(config);
            int totalLines = 0;
            int successRows = 0;
            BulkRequest bulkRequest = new BulkRequest();
            OSSObject ossObject = ossClient.getObject(config.getBucketName(), config.getObjectKey());
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(ossObject.getObjectContent(), StandardCharsets.UTF_8))) {
                String line;
                String[] fields = parseFields(config.getFieldNames());
                while ((line = reader.readLine()) != null) {
                    totalLines++;
                    if (!StringUtils.hasText(line)) {
                        continue;
                    }
                    String[] values = line.split(java.util.regex.Pattern.quote(config.getDelimiter()), -1);
                    if (values.length != fields.length) {
                        log.warn("[IMPORT-SKIP] taskCode={}, lineNo={}, reason=field_count_mismatch, expected={}, actual={}, line={}",
                                config.getTaskCode(), totalLines, fields.length, values.length, line);
                        continue;
                    }
                    Map<String, Object> source = new HashMap<>();
                    for (int i = 0; i < fields.length; i++) {
                        source.put(fields[i], values[i]);
                    }
                    bulkRequest.add(new IndexRequest(config.getIndexName()).source(source));
                    successRows++;
                }
            }
            if (bulkRequest.numberOfActions() > 0) {
                BulkResponse response = esClient.bulk(bulkRequest, RequestOptions.DEFAULT);
                if (response.hasFailures()) {
                    log.warn("[IMPORT-ES] taskCode={}, es_bulk_failure={}", config.getTaskCode(), response.buildFailureMessage());
                }
            }
            updateResult(config, "SUCCESS", null);
            log.info("[IMPORT-END] taskCode={}, totalLines={}, indexedRows={}, costMs={}",
                    config.getTaskCode(), totalLines, successRows,
                    java.time.Duration.between(start, LocalDateTime.now()).toMillis());
        } catch (Exception ex) {
            updateResult(config, "FAILED", ex.getMessage());
            log.error("[IMPORT-FAIL] taskCode={}, message={}", config.getTaskCode(), ex.getMessage(), ex);
        }
    }

    private void validateConfig(ImportTaskConfig config) {
        String key = config.getObjectKey().toLowerCase();
        if (!(key.endsWith(".dat") || key.endsWith(".txt"))) {
            throw new IllegalArgumentException("objectKey must end with .dat or .txt");
        }
    }

    private String[] parseFields(String fieldNames) {
        List<String> fields = Arrays.asList(fieldNames.split(","));
        return fields.stream().map(String::trim).toArray(String[]::new);
    }

    private void updateResult(ImportTaskConfig config, String status, String error) {
        config.setLastRunTime(LocalDateTime.now());
        config.setLastRunStatus(status);
        config.setLastError(error);
        repository.save(config);
    }
}
