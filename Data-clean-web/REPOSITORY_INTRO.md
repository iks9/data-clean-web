# Data Clean Web

通用数据文件处理与可视化分析平台，面向 Excel、CSV 等结构化文件，提供文件上传解析、分页预览、数据清洗、字段画像、统计分析、可视化图表、分析报告、批量导出和系统运行状态检查等能力。

## 项目定位

本项目适合作为轻量级数据处理平台、毕业设计演示项目或企业内部数据整理原型。用户可以上传常见业务表格文件，系统会自动解析字段、行数、缺失值、重复值等基础质量信息，并支持通过可视化面板查看数据概览和分析结果。

## 核心功能

- 文件上传：支持 `.csv`、`.xlsx`、`.xls` 数据文件上传与解析。
- 数据预览：支持分页查看大文件内容，避免一次性加载造成卡顿。
- 数据清洗：支持空格处理、不可见字符清理、全角转半角、日期标准化、数字/金额标准化、分隔符统一、缺失值填充和重复行删除。
- 字段画像：统计字段类型、缺失值、唯一值、最小值、最大值和平均值等信息。
- 统计分析：支持按维度字段和指标字段进行计数、求和、平均值聚合。
- 可视化图表：基于 ECharts 展示文件类型占比、数据质量、数据趋势、字段统计和自定义分析图表。
- 报告导出：支持生成数据质量报告，并导出 CSV 明细或 Word 报告。
- 批量操作：支持多文件批量导出 ZIP、批量删除和文件库维护。
- 系统管理：展示服务健康、数据库状态、上传目录、JVM 内存、磁盘空间和运行时长等信息。
- 账号入口：提供轻量级登录/注册演示逻辑，便于本地开发和答辩展示。

## 技术栈

后端：

- Java 8
- Spring Boot 2.7.18
- Spring Web
- Spring Data JPA
- MySQL 8
- Apache POI
- Apache Commons CSV

前端：

- Vue 3
- Vite 6
- Element Plus
- ECharts
- Axios

## 项目结构

```text
Data-clean-web/
├── backend/    # Spring Boot 后端服务
├── frontend/   # Vue 3 前端应用
├── scripts/    # 测试数据生成脚本
└── uploads/    # 本地运行时上传目录，已在 .gitignore 中排除
```

## 快速启动

### 启动后端

后端默认端口为 `8088`，数据库默认连接本机 MySQL：

```text
jdbc:mysql://localhost:3306/data_clean_web
```

数据库账号通过环境变量配置：

```text
DB_USERNAME=你的数据库账号
DB_PASSWORD=你的数据库密码
```

使用 IDEA 打开 `backend` 目录，运行：

```text
com.dataclean.DataCleanApplication
```

### 启动前端

进入 `frontend` 目录后执行：

```bash
npm install
npm run dev
```

前端默认访问地址：

```text
http://localhost:5173
```

后端接口默认地址：

```text
http://localhost:8088
```

## 常用接口

```text
GET    /api/dashboard
GET    /api/files
POST   /api/files/upload
GET    /api/files/{id}/preview
GET    /api/files/{id}/profile
POST   /api/files/{id}/clean
GET    /api/files/{id}/analysis
GET    /api/files/{id}/report
GET    /api/files/{id}/export
GET    /api/files/export/batch
GET    /api/files/{id}/report/export
DELETE /api/files/{id}
DELETE /api/files/batch
GET    /api/system/health
POST   /api/system/recalculate
POST   /api/auth/login
POST   /api/auth/register
```

## 适用场景

- Excel/CSV 文件清洗与质量检查
- 数据分析课程或毕业设计演示
- 业务表格快速预览和统计
- 数据可视化原型验证
- 轻量级数据处理平台二次开发
