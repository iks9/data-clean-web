# 通用数据文件处理与可视化分析平台

基于 Spring Boot + Vue 3 的轻量级数据文件处理平台，面向 Excel/CSV/TXT 结构化文件，支持上传解析、分页预览、数据清洗、统计分析、首页数据驾驶舱、分析报告、批量操作和系统管理。

## 项目结构

```text
Data-clean-web        项目代码目录，只放后端、前端、脚本和必要文档
├─ backend           Spring Boot 后端项目，建议用 IDEA 打开
├─ frontend          Vue 3 前端项目，建议用 VSCode 打开
└─ scripts           项目辅助脚本，不存放测试上传文件

Data-clean-test-data  测试数据目录，CSV/XLS/XLSX/TXT 样例统一放这里
```

说明：`Data-clean-web/uploads`、`Data-clean-web/backend/uploads`、`Data-clean-web/runtime` 均为本地运行产物目录，已加入忽略规则；测试文件请从 `Data-clean-test-data` 手动上传到前台，不夹带在代码目录中。

## 技术栈

- 后端：Spring Boot 2.7、Spring Data JPA、MySQL、Apache POI、Commons CSV
- 前端：Vue 3、Vite、Element Plus、ECharts、Axios
- 数据库：MySQL 8，账号和密码通过 `DB_USERNAME`、`DB_PASSWORD` 环境变量配置
- 文件处理：支持 `.csv`、`.txt`、`.xlsx`、`.xls`
- 文件元数据：上传时可填写业务分类、业务来源和标签，文件列表与顶部搜索均支持这些信息

## 核心功能

- 首页概览：文件总数、今日上传、数据总行数、异常数据、文件类型排行、数据质量评分、趋势图、数据表现雷达。
- 文件上传：支持 Excel/CSV/TXT 单文件与批量上传，自动解析字段、行数、缺失值、重复值，并可保存业务分类、业务来源和标签。
- 文件管理：支持单文件预览、分析、报告、导出、删除，列表中展示业务信息，搜索可按文件名、类型、分类、来源、标签匹配。
- 文件版本：清洗和恢复前自动保存版本快照，支持查看历史版本并恢复到指定版本。
- 批量操作：支持多选文件后批量导出 ZIP、批量删除、清空选择。
- 数据预览：支持分页查看，适合较大文件手动检查。
- 数据探查：字段质量画像对大文件自动采用前 5000 行样本计算，避免百万行文件全量画像卡顿。
- 数据清洗：支持空格处理、不可见字符清理、全角转半角、日期标准化、数字/金额标准化、多分隔符统一、缺失值填充、重复行删除、自定义正则替换、字段字符拼接、规则样本预览、批量字段重命名/删除，并可保存/复用清洗规则模板和无代码规则流程、导出清洗问题记录。
- 统计分析：支持自选维度、指标、聚合方式，按字段特征智能推荐柱状图、横向条形、折线图或饼图。
- 分析报告：手动生成数据质量报告，支持 Word 报告、CSV 明细导出和 Excel 明细导出。
- 系统管理：展示服务健康、数据库状态、上传目录、JVM 内存、磁盘空间、运行时长、系统配置和维护操作。
- 平台防护：上传、清洗、删除、导出、统计重算等高成本接口带基础限流，超限返回 `RATE_LIMITED`。
- 账号管理：支持资料维护、密码表单和权限展示。

## 启动方式

### 1. 启动后端

用 IDEA 打开 `backend` 文件夹，等待 Maven 依赖加载完成后运行：

```text
com.dataclean.DataCleanApplication
```

后端默认地址：

```text
http://localhost:8088
```

数据库会自动创建：

```text
data_clean_web
```

### 2. 启动前端

用 VSCode 打开 `frontend` 文件夹，执行：

```bash
npm install
npm run dev
```

前端访问地址：

```text
http://localhost:5173
```

## 默认账号

```text
用户名：admin
密码：请在本地演示环境中自行配置，勿将真实密码提交到公开仓库
```

当前系统用于毕业设计演示，登录注册为轻量演示逻辑，方便本地开发和答辩展示。

## 测试数据

已生成测试数据目录：

```text
C:\Users\MI\Desktop\ws\Data-clean-test-data
```

测试数据包含 12 个标准样例文件，覆盖销售、学生成绩、员工考勤、库存、物流、医疗预约、问卷、财务、设备传感器、电商评论、课程选课、餐饮订单等多类业务场景。

`extreme-tests` 目录提供极限测试样例，覆盖 5 万行大文件、10 万行窄表、200 列宽表、敏感信息脱敏、超长文本、TXT 制表符、数值边界、日期时区混合等压力场景。

| 文件                                 | 类型  | 主要测试点                           |
| ------------------------------------ | ----- | ------------------------------------ |
| `01_销售订单_1500行_混合分隔符.csv`  | CSV   | 大行数、金额格式、混合分隔符、重复行 |
| `02_学生成绩_520行_空值重复.xlsx`    | Excel | 成绩空值、重复行、日期格式           |
| `03_员工考勤_800行_时间格式.csv`     | CSV   | 打卡时间、状态分类、加班小时         |
| `04_仓储库存_1000行_低库存标签.xlsx` | Excel | 库存数量、安全库存、标签字段         |
| `05_物流配送_1200行_异常件.csv`      | CSV   | 异常原因、运费、重量字段             |
| `06_医疗预约_600行_症状标签.xlsx`    | Excel | 科室分类、费用、症状标签             |
| `07_问卷反馈_700行_评分文本.csv`     | CSV   | 满意度、推荐意愿、文本反馈           |
| `08_财务流水_1000行_金额格式.xlsx`   | Excel | 收支类型、金额格式、审核状态         |
| `09_设备传感器_2000行_大数据量.csv`  | CSV   | 较大数据量、温湿度、设备状态         |
| `10_电商评论_900行_文本分类.csv`     | CSV   | 文本内容、关键词、评分               |
| `11_课程选课_650行_学分成绩.xlsx`    | Excel | 学分、成绩、课程标签                 |
| `12_餐饮订单_850行_支付方式.csv`     | CSV   | 菜品多值、支付方式、订单状态         |

建议测试流程：

```text
上传文件 -> 数据预览 -> 数据清洗 -> 统计分析 -> 分析报告 -> 批量导出
```

## 常用接口

```text
GET    /api/dashboard
GET    /api/files?keyword=关键词
POST   /api/files/upload    multipart: file，可选 businessCategory/businessSource/tags
GET    /api/files/{id}/preview
GET    /api/files/{id}/preview?filterField=字段&filterOperator=contains&filterValue=关键字
PATCH  /api/files/{id}/rows/{rowIndex}
POST   /api/files/{id}/clean
POST   /api/files/{id}/clean/async
POST   /api/files/{id}/clean/preview
POST   /api/files/{id}/fields
GET    /api/files/{id}/versions
POST   /api/files/{id}/versions/{versionId}/restore
GET    /api/files/{id}/clean/issues
GET    /api/files/{id}/clean/issues/export
GET    /api/clean/templates
POST   /api/clean/templates
DELETE /api/clean/templates/{id}
GET    /api/clean/rule-flows
POST   /api/clean/rule-flows
DELETE /api/clean/rule-flows/{id}
GET    /api/files/{id}/analysis
GET    /api/files/{id}/analysis/snapshots
GET    /api/files/{id}/report
GET    /api/files/{id}/export
POST   /api/files/{id}/export/async?format=csv|excel|report
GET    /api/files/{id}/export/excel
GET    /api/files/export/batch
POST   /api/files/export/batch/async
GET    /api/tasks
GET    /api/tasks/{id}
GET    /api/tasks/{id}/download
DELETE /api/files/{id}
DELETE /api/files/batch
GET    /api/system/health
POST   /api/system/recalculate
```

## 数据库表说明

后端默认连接 MySQL 数据库 `data_clean_web`，启动时通过 JPA 自动建表或更新表结构。

| 表名 | 说明 |
| --- | --- |
| `user_account` | 用户账号、密码哈希、角色、Token 哈希和登录时间 |
| `data_file` | 文件元数据、文件归属、业务分类、来源、标签和统计信息 |
| `data_row` | 文件解析后的行数据，按文件 ID 和行号保存 |
| `data_file_version` | 文件版本快照，用于清洗前备份和版本恢复 |
| `clean_rule_template` | 清洗规则模板，保存可复用的清洗参数 |
| `clean_rule_flow` | 无代码清洗规则流程，保存结构化流程 JSON |
| `clean_issue_record` | 清洗问题记录，保存空行、重复行、字段变更等明细 |
| `analysis_snapshot` | 统计分析快照预留表，后续可用于手动保存分析配置和图表数据 |
| `operation_log` | 操作审计日志，记录上传、清洗、导出、删除等关键动作 |
| `task_record` | 后台任务记录，保存清洗、导出任务状态、进度、结果文件和执行时间 |

## 最近迭代说明

- 在线手动编辑：数据预览表支持按行编辑单元格，保存后调用 `PATCH /api/files/{id}/rows/{rowIndex}` 更新当前行。
- 版本与追溯：手动编辑前自动保存 `BEFORE_MANUAL_ROW_EDIT` 文件版本，变更字段写入 `clean_issue_record`，便于回滚和审计。
- 统计同步：保存单行修改后自动重算行数、字段数、缺失单元格、重复行等文件质量指标。
- 异步任务中心：清洗、CSV/Excel/Word 报告导出和批量 ZIP 导出支持后台任务执行，任务中心可查看进度并下载结果。
- 分批清洗：清洗流程按 `DataRow` 分页读取、批量写入临时行并最终替换正式行，降低大文件清洗时的内存占用。
- 数据内容筛选：数据预览支持按字段条件筛选，包含文本匹配、空值判断、数值比较和数值区间。
- 敏感数据脱敏：清洗规则支持手机号、身份证、银行卡、姓名、地址等敏感字段自动掩码，规则预览可提前查看效果。
- 鉴权下载修复：清洗问题记录导出改为 Axios Blob 下载，自动携带登录 Token，避免浏览器直连下载被接口鉴权拦截。
- 异步任务时间序列化修复：自定义 ObjectMapper 已注册 Java 8 时间模块，避免任务结果保存 `LocalDateTime` 时报错。
- 首页数据驾驶舱优化：移除独立“可视化图表”模块，首页四块图表横向展示；文件类型改为格式分布排行，数据质量改为评分与质量结构看板，数据表现使用雷达图展示文件规模、数据体量、完整度、今日活跃和类型覆盖。
- 文件状态语义修复：上传解析完成的文件默认显示“已入库”，历史“处理完成”状态在前端兼容映射为“已入库”，避免误解为已经执行清洗处理。
- 任务下载提示修复：任务中心仅对真实存在结果文件的任务开放下载；清洗任务、失败任务、进行中任务和已清理结果文件会显示明确不可下载原因。
- 生产化文案调整：系统管理页“上传测试文件”改为“数据接入”，批量导出说明改为“备份和归档”，避免生产环境出现测试语气。
- 批量上传增强：文件上传页支持一次选择最多 20 个文件，多文件通过批量上传接口统一提交并返回逐文件成功/失败结果；单文件接口限流为每分钟 30 次，批量接口限流为每分钟 6 次。
- 批量上传提示优化：上传页提示单批总量不超过 60MB，并对后端未重启、批次过大和服务异常给出明确错误原因。
- 清洗页交互优化：格式标准化下拉增加明确标签，自定义替换改为规则卡片布局，避免输入框、开关和添加按钮拥挤及卡片越界。
- 清洗结果布局优化：清洗结果移到规则配置下方，使用重点指标 + 紧凑指标网格，释放右侧空白并提升数据密度。
- 字段字符拼接：清洗规则新增按字段批量添加前缀/后缀，适合将 Excel/CSV 字段加工成业务编码、括号包裹、固定分隔符等格式。
- 清洗执行反馈：清洗任务提交后会自动等待短时间并刷新当前文件预览、字段画像和清洗结果，小文件无需手动跳转任务中心确认是否生效。
- 字段选择检索：清洗范围、预览筛选、字段删除/重命名、自定义拼接/替换、统计分析维度/指标等字段选择器均支持字段名搜索，宽表场景下更容易定位字段。
- 统计分析体验：分析页移除自动历史快照入口，默认智能推荐图表类型，并增加结果解读与全宽明细表，减少页面空白和专业术语负担。
- 版本恢复稳定性：`data_row`、清洗问题记录、版本快照和分析快照按文件删除改为 JPQL 批量删除，避免恢复版本时出现 Hibernate stale row count 异常。

## 项目亮点

- 轻量化 Web 数据处理平台，无需安装专业 BI 软件。
- 面向通用 Excel/CSV/TXT 文件，而不是固定业务表。
- 清洗规则覆盖空值、重复、日期、数字、金额、分隔符和文本格式。
- 支持较大 CSV 文件分页预览和批量文件导出。
- 系统管理页提供运行健康、资源状态和维护入口，适合答辩演示。

## 2026-07-06：系统运维轻量稳定性加固

- 定时任务：后端启用 Spring 定时调度，新增任务结果维护服务，每天按配置清理超过保留期的导出附件。
- 任务保留策略：新增 `app.task-result-retention-days`、`app.task-cleanup-cron`、`app.task-output-dir` 配置，默认结果附件保留 7 天，任务记录和状态继续保留。
- 限流加固：上传限流调整为单文件每分钟 20 次、批量上传每分钟 4 次，并定时清理内存计数器，减少长时间运行时的计数器堆积。
- 错误码体验：全局异常、限流和任务中心提示恢复为可读中文，继续返回 `BAD_REQUEST`、`UPLOAD_TOO_LARGE`、`FILE_IO_ERROR`、`SYSTEM_ERROR`、`RATE_LIMITED` 等业务错误码。
- 前端展示：系统管理页的“功能模块状态”和“系统配置”补充运维自动化与任务结果保留策略，避免后端能力不可见。
- 影响边界：本次优先处理简单高收益稳定性问题，不引入外部消息队列和 Redis；多实例部署时限流与清理仍建议迁移到网关/Redis/统一任务调度。

## 2026-07-06：账号管理真实落库与安全优化

- 后端接口：新增 `GET /api/account/me`、`PUT /api/account/me`、`PUT /api/account/password`，账号资料和密码修改从本地模拟改为真实数据库操作。
- 资料更新：显示名称保存到 `user_account.nickname`，接口按当前登录 token 定位用户，不允许前端传用户 ID 越权更新。
- 密码修改：修改密码必须校验当前密码，新密码不能与旧密码一致；修改成功后重新签发 token，让旧 token 失效。
- 前端体验：账号管理页展示角色、创建时间、最近登录时间；保存资料和改密按钮增加加载态，页面进入时自动刷新当前账号资料。
- 安全加固：账号资料保存和改密接口纳入限流；鉴权拦截器在请求结束后清理当前用户上下文，避免线程复用带来的用户串联风险。

## 2026-07-06：完整账号字段与基础 RBAC 权限体系

- 用户字段：`user_account` 扩展手机号、邮箱、头像地址和部门字段，账号资料页可维护这些生产环境常用信息。
- 角色体系：平台内置超级管理员、数据分析师、只读用户、普通访客四类角色，历史 `ADMIN` 会兼容为超级管理员，历史 `USER` 会兼容为数据分析师。
- 接口权限：新增 `RbacInterceptor`，在鉴权之后按角色拦截菜单对应的高风险接口；只读/访客禁止上传、清洗、删除、导出和系统写操作。
- 菜单权限：前端菜单按当前角色过滤，避免用户看到自己不能使用的功能入口。
- 角色管理：超级管理员可在账号管理页查看用户列表，维护用户头像地址、部门和角色；普通用户只能维护自己的显示名称、手机号和邮箱。
- 布局适配：账号页改为桌面端左侧资料大面板、右侧密码和角色说明，窄屏自动单列，避免字段增加后页面拥挤或留白。
