package com.example.osses.scheduler;

import com.example.osses.entity.ImportTaskConfig;
import com.example.osses.repository.ImportTaskConfigRepository;
import com.example.osses.service.OssToEsImportService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledFuture;

@Component
public class DynamicImportScheduler {

    private static final Logger log = LoggerFactory.getLogger(DynamicImportScheduler.class);

    private final ImportTaskConfigRepository repository;
    private final OssToEsImportService importService;
    private final ThreadPoolTaskScheduler taskScheduler;
    private final Map<Long, CronTaskHolder> futures = new HashMap<>();

    public DynamicImportScheduler(ImportTaskConfigRepository repository, OssToEsImportService importService) {
        this.repository = repository;
        this.importService = importService;
        this.taskScheduler = new ThreadPoolTaskScheduler();
        this.taskScheduler.setPoolSize(4);
        this.taskScheduler.setThreadNamePrefix("import-task-");
        this.taskScheduler.initialize();
    }

    @PostConstruct
    public void init() {
        refreshSchedules();
    }

    @Scheduled(fixedDelayString = "${app.schedule.refresh-ms:60000}")
    public synchronized void refreshSchedules() {
        List<ImportTaskConfig> activeTasks = repository.findAllByEnabledTrue();
        Map<Long, ImportTaskConfig> activeMap = new HashMap<>();
        for (ImportTaskConfig task : activeTasks) {
            activeMap.put(task.getId(), task);
            CronTaskHolder holder = futures.get(task.getId());
            if (holder == null || holder.future.isCancelled() || !task.getCronExpression().equals(holder.cron)) {
                if (holder != null) {
                    holder.future.cancel(false);
                }
                scheduleTask(task);
            }
        }
        futures.entrySet().removeIf(entry -> {
            if (!activeMap.containsKey(entry.getKey())) {
                entry.getValue().future.cancel(false);
                log.info("[SCHEDULE-REMOVE] taskId={} removed or disabled", entry.getKey());
                return true;
            }
            return false;
        });
    }

    private void scheduleTask(ImportTaskConfig task) {
        ScheduledFuture<?> future = taskScheduler.schedule(
                () -> importService.executeImport(task),
                new CronTrigger(task.getCronExpression()));
        futures.put(task.getId(), new CronTaskHolder(future, task.getCronExpression()));
        log.info("[SCHEDULE-ADD] taskCode={}, cron={}", task.getTaskCode(), task.getCronExpression());
    }

    private static class CronTaskHolder {
        private final ScheduledFuture<?> future;
        private final String cron;

        private CronTaskHolder(ScheduledFuture<?> future, String cron) {
            this.future = future;
            this.cron = cron;
        }
    }
}
