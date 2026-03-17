# SOFABOOT OSS -> Elasticsearch 导入服务

## 方案说明
- 基于 **SOFABOOT + Spring Boot 2.3.12**。
- 从 OSS 拉取 `.dat`/`.txt` 文件，按可配置分隔符（默认 `|`）解析并写入 ES 7.10。
- 任务配置（文件路径、字段、分隔符、索引、cron）放在数据库中，支持动态新增导入任务。
- 动态 cron：启动后自动加载启用任务，并按 `app.schedule.refresh-ms` 刷新任务配置。

## 配置方式（properties）
主配置文件：`src/main/resources/application.properties`

关键配置：
- OSS 连接：`app.oss.*`
- ES 连接：`app.es.*`
- 动态刷新：`app.schedule.refresh-ms`

## 数据库任务配置字段
表：`import_task_config`
- `task_code`: 任务唯一编码
- `bucket_name`: OSS 桶
- `object_key`: OSS 文件对象（必须 `.dat` / `.txt`）
- `index_name`: ES 索引
- `field_names`: 字段列表（逗号分隔）
- `delimiter`: 行分隔符（例如 `|`）
- `cron_expression`: cron 表达式
- `enabled`: 是否启用

> 后续新增文件导入：只需要新增一条配置，不需要改代码。

## 接口
- `GET /api/import-tasks`：查看任务
- `POST /api/import-tasks`：新增任务
- `PUT /api/import-tasks/{id}`：更新任务
- `POST /api/import-tasks/{id}/run`：手动执行一次

## 日志
使用结构化前缀便于检索：
- `[IMPORT-START]`
- `[IMPORT-SKIP]`
- `[IMPORT-ES]`
- `[IMPORT-END]`
- `[IMPORT-FAIL]`
- `[SCHEDULE-ADD]`
- `[SCHEDULE-REMOVE]`
