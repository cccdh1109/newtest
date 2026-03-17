package com.example.osses.controller;

import com.example.osses.entity.ImportTaskConfig;
import com.example.osses.repository.ImportTaskConfigRepository;
import com.example.osses.service.OssToEsImportService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/import-tasks")
public class ImportTaskController {

    private final ImportTaskConfigRepository repository;
    private final OssToEsImportService importService;

    public ImportTaskController(ImportTaskConfigRepository repository, OssToEsImportService importService) {
        this.repository = repository;
        this.importService = importService;
    }

    @GetMapping
    public List<ImportTaskConfig> list() {
        return repository.findAll();
    }

    @PostMapping
    public ImportTaskConfig create(@RequestBody ImportTaskConfig config) {
        return repository.save(config);
    }

    @PutMapping("/{id}")
    public ResponseEntity<ImportTaskConfig> update(@PathVariable Long id, @RequestBody ImportTaskConfig request) {
        return repository.findById(id)
                .map(item -> {
                    item.setTaskCode(request.getTaskCode());
                    item.setBucketName(request.getBucketName());
                    item.setObjectKey(request.getObjectKey());
                    item.setIndexName(request.getIndexName());
                    item.setFieldNames(request.getFieldNames());
                    item.setDelimiter(request.getDelimiter());
                    item.setCronExpression(request.getCronExpression());
                    item.setEnabled(request.getEnabled());
                    return ResponseEntity.ok(repository.save(item));
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping("/{id}/run")
    public ResponseEntity<String> runNow(@PathVariable Long id) {
        return repository.findById(id)
                .map(task -> {
                    importService.executeImport(task);
                    return ResponseEntity.ok("started");
                }).orElseGet(() -> ResponseEntity.notFound().build());
    }
}
