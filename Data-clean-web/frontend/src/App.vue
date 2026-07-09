<template>
  <div v-if="!isLoggedIn" class="auth-page">
    <div class="auth-panel">
      <div class="auth-brand">
        <div class="brand-icon"><DataAnalysis /></div>
        <div>
          <h1>通用数据文件处理与可视化分析平台</h1>
          <p>Data Clean Web</p>
        </div>
      </div>
      <el-tabs v-model="authMode" stretch>
        <el-tab-pane label="登录" name="login">
          <el-form label-position="top" class="auth-form">
            <el-form-item label="账号">
              <el-input v-model="authForm.username" placeholder="请输入账号" />
            </el-form-item>
            <el-form-item label="密码">
              <el-input v-model="authForm.password" type="password" show-password placeholder="请输入密码" @keyup.enter="submitLogin" />
            </el-form-item>
            <el-button type="primary" :loading="authLoading" class="auth-submit" @click="submitLogin">登录系统</el-button>
          </el-form>
        </el-tab-pane>
        <el-tab-pane label="注册" name="register">
          <el-form label-position="top" class="auth-form">
            <el-form-item label="账号">
              <el-input v-model="authForm.username" placeholder="请输入账号" />
            </el-form-item>
            <el-form-item label="显示名称">
              <el-input v-model="authForm.nickname" placeholder="请输入显示名称" />
            </el-form-item>
            <el-form-item label="密码">
              <el-input v-model="authForm.password" type="password" show-password placeholder="至少 6 位" />
            </el-form-item>
            <el-form-item label="确认密码">
              <el-input v-model="authForm.confirmPassword" type="password" show-password placeholder="请再次输入密码" @keyup.enter="submitRegister" />
            </el-form-item>
            <el-button type="primary" :loading="authLoading" class="auth-submit" @click="submitRegister">注册并登录</el-button>
          </el-form>
        </el-tab-pane>
      </el-tabs>
    </div>
  </div>

  <div v-else class="app-shell">
    <aside class="sidebar">
      <div class="brand">
        <div class="brand-icon"><DataAnalysis /></div>
        <div>
          <h1>数据分析平台</h1>
          <p>Data Clean Web</p>
        </div>
      </div>
      <nav class="nav">
        <button v-for="item in menus" :key="item.key" :class="{ active: active === item.key }" @click="switchPage(item.key)">
          <el-icon><component :is="item.icon" /></el-icon>
          <span>{{ item.label }}</span>
        </button>
      </nav>
    </aside>

    <main class="main">
      <header class="topbar">
        <div>
          <h2>{{ pageTitle }}</h2>
          <p>{{ pageSubtitle }}</p>
        </div>
        <div class="top-actions">
          <el-input v-model="keyword" placeholder="搜索文件/字段" clearable class="search">
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
          <el-badge :value="8" class="badge"><el-button circle :icon="Bell" /></el-badge>
          <el-avatar :size="40" class="avatar">{{ accountInitial }}</el-avatar>
          <span class="user">{{ accountForm.nickname || accountForm.username }}</span>
          <el-button plain size="small" @click="logout">退出</el-button>
        </div>
      </header>

      <section class="content">
        <template v-if="active === 'dashboard'">
          <div class="stats-grid">
            <MetricCard title="文件总数" :value="dashboard.fileTotal || 0" desc="当前已入库文件" type="blue" icon="FolderOpened" />
            <MetricCard title="今日上传" :value="dashboard.todayUpload || 0" desc="今日新增文件" type="green" icon="UploadFilled" />
            <MetricCard title="数据总行数" :value="formatRows(dashboard.rowTotal || 0)" desc="累计解析行数" type="orange" icon="Coin" />
            <MetricCard title="异常数据" :value="dashboard.abnormalTotal || 0" desc="缺失或待处理数据" type="red" icon="WarningFilled" />
          </div>

          <div class="chart-grid dashboard-chart-grid">
            <Panel title="文件类型占比"><div ref="fileTypeChart" class="chart"></div></Panel>
            <Panel title="数据质量概览"><div ref="qualityChart" class="chart"></div></Panel>
            <Panel title="数据量趋势"><div ref="trendChart" class="chart"></div></Panel>
            <Panel title="数据表现雷达"><div ref="fieldChart" class="chart"></div></Panel>
          </div>

          <Panel title="最近上传文件" class="wide-panel">
            <div class="batch-toolbar">
              <span>已选择 {{ selectedFileRows.length }} 个文件</span>
              <div>
                <el-button plain :disabled="!selectedFileRows.length" @click="batchExportFiles">批量导出</el-button>
                <el-button plain type="danger" :disabled="!selectedFileRows.length" @click="batchDeleteFiles">批量删除</el-button>
                <el-button plain :disabled="!selectedFileRows.length" @click="clearFileSelection">清空选择</el-button>
              </div>
            </div>
            <FileTable :files="filteredFiles" :clear-selection-token="clearSelectionToken" @selection-change="handleFileSelection" @preview="openPreview" @analysis="openAnalysis" @report="openReport" @export="exportFile" @export-excel="exportExcelFile" @delete="deleteFile" />
          </Panel>
        </template>

        <template v-if="active === 'upload'">
          <div class="two-column">
            <Panel title="上传数据文件">
              <el-upload ref="uploadRef" drag multiple :auto-upload="false" :on-change="handleFileChange" :on-remove="handleFileChange" :limit="20" class="upload-box">
                <el-icon class="upload-icon"><UploadFilled /></el-icon>
                <div class="el-upload__text">拖拽一个或多个 Excel / CSV / TXT 到这里，或 <em>点击选择文件</em></div>
                <template #tip>
                  <div class="el-upload__tip">支持 .xlsx、.xls、.csv、.txt，单次最多 20 个文件，建议单文件不超过 50MB，单批总量不超过 60MB。</div>
                </template>
              </el-upload>
              <div class="upload-meta-grid">
                <el-input v-model="uploadMeta.businessCategory" clearable maxlength="80" placeholder="业务分类，如：销售、财务、库存" />
                <el-input v-model="uploadMeta.businessSource" clearable maxlength="80" placeholder="业务来源，如：ERP、问卷、手工导入" />
                <el-input v-model="uploadMeta.tags" clearable maxlength="80" placeholder="标签，多个标签可用逗号分隔" />
              </div>
              <div class="form-row">
                <el-button type="primary" :loading="uploading" @click="submitUpload">开始上传并解析 {{ selectedUploads.length ? `(${selectedUploads.length})` : '' }}</el-button>
                <el-button :disabled="uploading || !selectedUploads.length" @click="clearUploadSelection">清空选择</el-button>
                <el-button @click="refreshAll">刷新文件列表</el-button>
              </div>
              <div v-if="uploadResults.length" class="upload-results">
                <div v-for="item in uploadResults" :key="item.name" :class="['upload-result-item', item.status]">
                  <b>{{ item.name }}</b>
                  <span>{{ item.message }}</span>
                </div>
              </div>
            </Panel>
            <Panel title="处理说明">
              <div class="steps">
                <div><b>1</b><span>上传文件并保存元数据</span></div>
                <div><b>2</b><span>解析字段、行数、空值和重复值</span></div>
                <div><b>3</b><span>分页预览数据，避免大文件卡顿</span></div>
                <div><b>4</b><span>执行清洗并生成图表分析</span></div>
              </div>
            </Panel>
          </div>
          <Panel title="文件管理">
            <div class="batch-toolbar">
              <span>已选择 {{ selectedFileRows.length }} 个文件</span>
              <div>
                <el-button type="primary" plain :disabled="!selectedFileRows.length" @click="batchExportFiles">批量导出</el-button>
                <el-button type="danger" plain :disabled="!selectedFileRows.length" @click="batchDeleteFiles">批量删除</el-button>
                <el-button plain :disabled="!selectedFileRows.length" @click="clearFileSelection">清空选择</el-button>
              </div>
            </div>
            <FileTable :files="filteredFiles" :clear-selection-token="clearSelectionToken" @selection-change="handleFileSelection" @preview="openPreview" @analysis="openAnalysis" @report="openReport" @export="exportFile" @export-excel="exportExcelFile" @delete="deleteFile" />
          </Panel>
        </template>

        <template v-if="active === 'preview'">
          <Panel title="数据预览">
            <div v-if="!files.length" class="empty-module">
              <b>暂无可预览文件</b>
              <span>请先上传 Excel 或 CSV 文件，系统解析后即可分页查看数据。</span>
              <el-button type="primary" @click="switchPage('upload')">去上传文件</el-button>
            </div>
            <template v-else>
            <div class="toolbar-line">
              <ToolbarFileSelect v-model="selectedFileId" :files="files" @change="handleAnalysisFileSelect" />
              <div class="toolbar-actions">
                <el-select v-model="pageSize" class="page-size-select" @change="loadPreview">
                  <el-option :value="10" label="10 条/页" />
                  <el-option :value="20" label="20 条/页" />
                  <el-option :value="50" label="50 条/页" />
                </el-select>
                <el-button plain @click="exportSelected">导出明细</el-button>
              </div>
            </div>
            <div class="file-summary" v-if="selectedFile">
              <div><span>文件类型</span><b>{{ selectedFile.fileType }}</b></div>
              <div><span>总行数</span><b>{{ selectedFile.rowCount }}</b></div>
              <div><span>字段数</span><b>{{ selectedFile.fieldCount }}</b></div>
              <div><span>缺失单元格</span><b>{{ selectedFile.missingCells }}</b></div>
            </div>
            <div class="preview-filter-bar">
              <el-select v-model="previewFilter.filterField" filterable clearable reserve-keyword placeholder="筛选字段">
                <el-option v-for="header in preview.headers" :key="header" :label="header" :value="header" />
              </el-select>
              <el-select v-model="previewFilter.filterOperator" placeholder="条件">
                <el-option label="包含" value="contains" />
                <el-option label="等于" value="equals" />
                <el-option label="不等于" value="notEquals" />
                <el-option label="开头为" value="startsWith" />
                <el-option label="结尾为" value="endsWith" />
                <el-option label="为空" value="blank" />
                <el-option label="非空" value="notBlank" />
                <el-option label="大于" value="gt" />
                <el-option label="大于等于" value="gte" />
                <el-option label="小于" value="lt" />
                <el-option label="小于等于" value="lte" />
                <el-option label="数值区间" value="between" />
              </el-select>
              <el-input v-if="!['blank', 'notBlank'].includes(previewFilter.filterOperator)" v-model="previewFilter.filterValue" clearable placeholder="筛选值" />
              <el-input v-if="previewFilter.filterOperator === 'between'" v-model="previewFilter.filterValue2" clearable placeholder="最大值" />
              <el-button type="primary" plain @click="applyPreviewFilter">应用筛选</el-button>
              <el-button plain @click="clearPreviewFilter">清空</el-button>
              <span v-if="preview.filtered" class="filter-result">匹配 {{ preview.total || 0 }} 行</span>
            </div>
            <el-table :data="preview.rows" border height="480" class="data-table">
              <el-table-column fixed="left" label="操作" width="150">
                <template #default="{ row }">
                  <div v-if="editingRowIndex === row.__rowIndex" class="row-edit-actions">
                    <el-button link type="primary" :loading="savingRow" @click="saveEditRow(row)">保存</el-button>
                    <el-button link :disabled="savingRow" @click="cancelEditRow">取消</el-button>
                  </div>
                  <el-button v-else link type="primary" @click="startEditRow(row)">编辑</el-button>
                </template>
              </el-table-column>
              <el-table-column v-for="header in preview.headers" :key="header" :prop="header" :label="header" min-width="150">
                <template #default="{ row }">
                  <el-input v-if="editingRowIndex === row.__rowIndex" v-model="editingRowData[header]" size="small" clearable />
                  <span v-else>{{ row[header] }}</span>
                </template>
              </el-table-column>
            </el-table>
            <div class="pager">
              <el-pagination background layout="prev, pager, next, total" :total="preview.total || 0" :page-size="pageSize" v-model:current-page="previewPage" @current-change="loadPreview" />
            </div>
            </template>
          </Panel>
          <Panel v-if="selectedFileId" title="字段质量画像" class="wide-panel">
            <div v-if="profile.sampled" class="profile-sample-tip">
              当前画像基于前 {{ profile.sampleRows }} / {{ profile.rowCount }} 行样本计算，适合大文件快速探查。
            </div>
            <el-table :data="profile.fields" border class="data-table">
              <el-table-column prop="name" label="字段名" min-width="140" />
              <el-table-column prop="type" label="推断类型" width="100" />
              <el-table-column prop="missing" label="缺失数" width="100" />
              <el-table-column prop="missingRate" label="缺失率(%)" width="120" />
              <el-table-column prop="unique" label="唯一值" width="100" />
              <el-table-column prop="min" label="最小值" width="120" />
              <el-table-column prop="max" label="最大值" width="120" />
              <el-table-column prop="avg" label="平均值" width="120" />
            </el-table>
          </Panel>
        </template>

        <template v-if="active === 'clean'">
          <div class="clean-layout">
            <Panel title="清洗规则配置" class="clean-config-panel">
              <div v-if="!selectedFileId" class="empty-module compact">
                <b>暂无可清洗文件</b>
                <span>请先上传并解析数据文件。</span>
                <el-button type="primary" @click="switchPage('upload')">去上传文件</el-button>
              </div>
              <template v-else>
              <ToolbarFileSelect v-model="selectedFileId" :files="files" @change="handleFileSelect" />
              <div class="clean-template-bar">
                <el-select v-model="selectedTemplateId" clearable placeholder="选择清洗模板" @change="applySelectedTemplate">
                  <el-option v-for="template in cleanTemplates" :key="template.id" :label="template.templateName" :value="template.id" />
                </el-select>
                <el-input v-model="templateForm.templateName" maxlength="40" placeholder="模板名称" />
                <el-button plain @click="saveCurrentTemplate">保存模板</el-button>
                <el-button plain type="danger" :disabled="!selectedTemplateId" @click="deleteSelectedTemplate">删除模板</el-button>
              </div>
              <div class="clean-flow-bar">
                <el-select v-model="selectedRuleFlowId" clearable placeholder="选择规则流程" @change="applySelectedRuleFlow">
                  <el-option v-for="flow in cleanRuleFlows" :key="flow.id" :label="flow.flowName" :value="flow.id" />
                </el-select>
                <el-input v-model="ruleFlowForm.flowName" maxlength="40" placeholder="流程名称" />
                <el-button plain @click="saveCurrentRuleFlow">保存流程</el-button>
                <el-button plain type="danger" :disabled="!selectedRuleFlowId" @click="deleteSelectedRuleFlow">删除流程</el-button>
              </div>
              <div class="rule-group">
                <h4>清洗范围</h4>
                <div class="field-scope-tools">
                  <span>已选 {{ cleanRules.targetFields.length }} / {{ preview.headers.length }} 个字段</span>
                  <div>
                    <el-button link type="primary" @click="selectAllCleanFields">全选字段</el-button>
                    <el-button link @click="clearCleanFields">清空选择</el-button>
                  </div>
                </div>
                <el-select
                  v-model="cleanRules.targetFields"
                  multiple
                  filterable
                  collapse-tags
                  collapse-tags-tooltip
                  clearable
                  reserve-keyword
                  :max-collapse-tags="3"
                  placeholder="输入字段名搜索，多选清洗字段；不选则清洗全部字段"
                >
                  <el-option v-for="header in preview.headers" :key="header" :label="header" :value="header" />
                </el-select>
                <el-select v-model="cleanRules.defaultFieldType" placeholder="清洗数据类型">
                  <el-option label="自动识别字段类型" value="auto" />
                  <el-option label="按文本字段处理" value="text" />
                  <el-option label="按数值字段处理" value="number" />
                  <el-option label="按日期字段处理" value="date" />
                </el-select>
              </div>
              <div class="rule-group">
                <h4>基础清理</h4>
                <el-checkbox v-model="cleanRules.trimSpaces">去除前后空格并合并多余空格</el-checkbox>
                <el-checkbox v-model="cleanRules.removeInvisibleChars">清除不可见字符</el-checkbox>
                <el-checkbox v-model="cleanRules.removeEmptyRows">删除全空行</el-checkbox>
                <el-checkbox v-model="cleanRules.removeDuplicates">删除完全重复行</el-checkbox>
              </div>
              <div class="rule-group">
                <h4>格式标准化</h4>
                <el-checkbox v-model="cleanRules.fullWidthToHalfWidth">全角字符转半角</el-checkbox>
                <el-checkbox v-model="cleanRules.normalizeDate">日期格式统一为 yyyy-MM-dd</el-checkbox>
                <el-checkbox v-model="cleanRules.normalizeNumber">金额/数字格式标准化</el-checkbox>
                <el-checkbox v-model="cleanRules.normalizeSeparators">多分隔符统一</el-checkbox>
                <el-checkbox v-model="cleanRules.maskSensitive">敏感数据脱敏</el-checkbox>
              </div>
              <div class="clean-option-grid">
                <label class="clean-option-field">
                  <span>英文大小写处理</span>
                  <el-select v-model="cleanRules.textCase" placeholder="选择英文大小写处理方式">
                    <el-option label="不调整英文大小写" value="none" />
                    <el-option label="统一转换为大写" value="upper" />
                    <el-option label="统一转换为小写" value="lower" />
                  </el-select>
                  <em>仅影响英文字母内容</em>
                </label>
                <label class="clean-option-field">
                  <span>多值分隔符统一</span>
                  <el-select v-model="cleanRules.targetSeparator" placeholder="选择统一后的分隔符">
                    <el-option label="统一为英文逗号（,）" value="," />
                    <el-option label="统一为斜杠（/）" value="/" />
                    <el-option label="统一为空格" value=" " />
                  </el-select>
                  <em>把 | / ; 等多种分隔符统一为指定符号</em>
                </label>
              </div>
              <div class="rule-group">
                <h4>缺失值处理</h4>
                <el-checkbox v-model="cleanRules.fillBlank">启用缺失值填充</el-checkbox>
                <el-input v-model="cleanRules.fillValue" :disabled="!cleanRules.fillBlank" placeholder="缺失值填充值，例如：未知 / 0 / 无" />
              </div>
              <div class="rule-group">
                <h4>字段批量操作</h4>
                <el-select v-model="fieldOperations.deleteFields" multiple filterable collapse-tags collapse-tags-tooltip clearable reserve-keyword :max-collapse-tags="3" placeholder="选择要删除的字段">
                  <el-option v-for="header in preview.headers" :key="header" :label="header" :value="header" />
                </el-select>
                <div class="rename-rule-list">
                  <div v-for="(rule, index) in fieldOperations.renameRules" :key="index" class="rename-rule-row">
                    <el-select v-model="rule.source" filterable clearable reserve-keyword placeholder="原字段">
                      <el-option v-for="header in preview.headers" :key="header" :label="header" :value="header" />
                    </el-select>
                    <el-input v-model="rule.target" placeholder="新字段名" />
                    <el-button link type="danger" @click="removeRenameRule(index)">删除</el-button>
                  </div>
                </div>
                <div class="field-operation-actions">
                  <el-button plain @click="addRenameRule">添加重命名</el-button>
                  <el-button plain type="primary" @click="runFieldOperations">执行字段操作</el-button>
                </div>
              </div>
              <div class="rule-group replacement-group">
                <div class="rule-group-title">
                  <div>
                    <h4>字段字符拼接</h4>
                    <span>给指定字段批量添加前缀/后缀，适合业务编码、括号包裹、固定分隔符等格式</span>
                  </div>
                  <div class="rule-group-title-actions">
                    <el-button plain type="primary" @click="addConcatRule">添加拼接规则</el-button>
                  </div>
                </div>
                <div class="concat-helper">示例：前缀填写 SKU-，后缀填写 -OK，可把 A001 处理为 SKU-A001-OK</div>
                <div class="replacement-rule-list">
                  <div v-if="!cleanRules.concatRules.length" class="empty-rule-tip">
                    暂未配置拼接规则
                  </div>
                  <div v-for="(rule, index) in cleanRules.concatRules" :key="index" class="replacement-rule-card">
                    <div class="replacement-rule-header">
                      <b>拼接规则 {{ index + 1 }}</b>
                      <div>
                        <el-switch v-model="rule.enabled" active-text="启用" inactive-text="停用" />
                        <el-button link type="danger" @click="removeConcatRule(index)">删除</el-button>
                      </div>
                    </div>
                    <div class="concat-rule-fields">
                      <label>
                        <span>作用字段</span>
                        <el-select v-model="rule.fieldName" filterable clearable reserve-keyword placeholder="不选则作用于全部字段">
                          <el-option v-for="header in preview.headers" :key="header" :label="header" :value="header" />
                        </el-select>
                      </label>
                      <label>
                        <span>前缀</span>
                        <el-input v-model="rule.prefix" placeholder="例如：' 或 (" />
                      </label>
                      <label>
                        <span>后缀</span>
                        <el-input v-model="rule.suffix" placeholder="例如：', 或 )" />
                      </label>
                      <label class="concat-switch-field">
                        <span>空值处理</span>
                        <el-checkbox v-model="rule.skipBlank">跳过空值</el-checkbox>
                      </label>
                    </div>
                  </div>
                </div>
              </div>
              <div class="rule-group replacement-group">
                <div class="rule-group-title">
                  <div>
                    <h4>自定义替换</h4>
                    <span>按字段配置正则替换，适合批量清理固定格式问题</span>
                  </div>
                  <el-button plain type="primary" @click="addReplacementRule">添加替换规则</el-button>
                </div>
                <div class="replacement-rule-list">
                  <div v-if="!cleanRules.replacementRules.length" class="empty-rule-tip">
                    暂未配置替换规则
                  </div>
                  <div v-for="(rule, index) in cleanRules.replacementRules" :key="index" class="replacement-rule-card">
                    <div class="replacement-rule-header">
                      <b>替换规则 {{ index + 1 }}</b>
                      <div>
                        <el-switch v-model="rule.enabled" active-text="启用" inactive-text="停用" />
                        <el-button link type="danger" @click="removeReplacementRule(index)">删除</el-button>
                      </div>
                    </div>
                    <div class="replacement-rule-fields">
                      <label>
                        <span>作用字段</span>
                        <el-select v-model="rule.fieldName" filterable clearable reserve-keyword placeholder="不选则作用于全部字段">
                          <el-option v-for="header in preview.headers" :key="header" :label="header" :value="header" />
                        </el-select>
                      </label>
                      <label>
                        <span>匹配正则</span>
                        <el-input v-model="rule.pattern" placeholder="例如：\\s+ 表示连续空格" />
                      </label>
                      <label>
                        <span>替换内容</span>
                        <el-input v-model="rule.replacement" placeholder="留空表示替换为空" />
                      </label>
                    </div>
                  </div>
                </div>
              </div>
              <div class="form-row clean-actions">
                <el-button plain :loading="cleanPreviewing" @click="previewCleanRules">预览规则效果</el-button>
                <el-button type="primary" :loading="cleaning" @click="runClean">执行清洗</el-button>
                <el-button @click="resetCleanRules">重置规则</el-button>
                <el-button plain :disabled="!selectedFileId || !cleanResult.issueCount" @click="exportCleanIssues">导出问题记录</el-button>
              </div>
              </template>
            </Panel>

            <Panel title="清洗结果">
              <div class="clean-result">
                <div class="clean-result-overview">
                  <div class="clean-result-primary">
                    <span>当前行数</span>
                    <b>{{ selectedFile?.rowCount || 0 }}</b>
                    <em>文件当前数据规模</em>
                  </div>
                  <div class="clean-result-primary issue">
                    <span>问题记录</span>
                    <b>{{ cleanResult.issueCount ?? 0 }}</b>
                    <em>可导出复核明细</em>
                  </div>
                </div>
                <div class="clean-result-metrics">
                  <div><span>缺失单元格</span><b>{{ selectedFile?.missingCells || 0 }}</b></div>
                  <div><span>删除空行</span><b>{{ cleanResult.removedEmptyRows ?? 0 }}</b></div>
                  <div><span>删除重复</span><b>{{ cleanResult.removedDuplicates ?? selectedFile?.duplicateRows ?? 0 }}</b></div>
                  <div><span>填充空值</span><b>{{ cleanResult.filledBlanks ?? 0 }}</b></div>
                  <div><span>日期标准化</span><b>{{ cleanResult.normalizedDates ?? 0 }}</b></div>
                  <div><span>数字标准化</span><b>{{ cleanResult.normalizedNumbers ?? 0 }}</b></div>
                  <div><span>自定义替换</span><b>{{ cleanResult.customReplacements ?? 0 }}</b></div>
                  <div><span>字符拼接</span><b>{{ cleanResult.concatTransforms ?? 0 }}</b></div>
                  <div><span>脱敏单元格</span><b>{{ cleanResult.maskedCells ?? 0 }}</b></div>
                </div>
              </div>
            </Panel>
          </div>

          <Panel v-if="cleanPreviewResult.afterRows?.length" title="规则样本预览" class="wide-panel">
            <div class="clean-preview-summary">
              <span>样本 {{ cleanPreviewResult.sampleRows || 0 }} 行</span>
              <span>变更 {{ cleanPreviewResult.changedRows || 0 }} 行</span>
              <span>移除 {{ cleanPreviewResult.removedRows || 0 }} 行</span>
            </div>
            <el-table :data="cleanPreviewResult.afterRows" border height="320" class="data-table">
              <el-table-column v-for="header in cleanPreviewResult.headers" :key="header" :prop="header" :label="header" min-width="130" />
            </el-table>
          </Panel>

          <Panel v-if="selectedFileId" title="清洗后数据预览">
            <el-table :data="preview.rows" border height="360" class="data-table">
              <el-table-column v-for="header in preview.headers" :key="header" :prop="header" :label="header" min-width="130" />
            </el-table>
          </Panel>
          <Panel v-if="selectedFileId" title="字段质量变化" class="wide-panel">
            <div v-if="profile.sampled" class="profile-sample-tip">
              当前画像基于前 {{ profile.sampleRows }} / {{ profile.rowCount }} 行样本计算，适合大文件快速探查。
            </div>
            <el-table :data="profile.fields" border class="data-table">
              <el-table-column prop="name" label="字段名" min-width="140" />
              <el-table-column prop="type" label="推断类型" width="100" />
              <el-table-column prop="missing" label="缺失数" width="100" />
              <el-table-column prop="missingRate" label="缺失率(%)" width="120" />
              <el-table-column prop="unique" label="唯一值" width="100" />
            </el-table>
          </Panel>
        </template>

        <template v-if="active === 'smart'">
          <div class="smart-page">
            <Panel title="智能分析中心" class="wide-panel">
              <div v-if="!files.length" class="empty-module">
                <b>暂无可分析文件</b>
                <span>请先上传结构化数据文件，系统会自动识别字段类型、计算质量评分并推荐清洗策略。</span>
                <el-button type="primary" @click="switchPage('upload')">去上传文件</el-button>
              </div>
              <template v-else>
                <div class="smart-toolbar">
                  <ToolbarFileSelect v-model="selectedFileId" :files="files" @change="handleSmartFileSelect" />
                  <el-button type="primary" :loading="smartLoading" @click="loadSmartAnalysis">运行智能分析</el-button>
                </div>
                <div class="smart-chain" v-if="smartAlgorithmChain.length">
                  <el-tag v-for="item in smartAlgorithmChain" :key="item" type="info" effect="plain">{{ item }}</el-tag>
                </div>
              </template>
            </Panel>

            <div v-if="selectedFileId" class="smart-summary-grid">
              <Panel title="综合质量评分">
                <div class="smart-score-card">
                  <b>{{ smartQuality.score ?? '-' }}</b>
                  <span>{{ smartQuality.level || '等待分析' }}</span>
                  <p>{{ smartQuality.description || '基于完整性、一致性、唯一性、异常率和重复率综合计算' }}</p>
                </div>
              </Panel>
              <Panel title="质量指标">
                <div class="smart-metrics">
                  <div><span>缺失率</span><b>{{ smartQuality.missingRate ?? 0 }}%</b></div>
                  <div><span>重复率</span><b>{{ smartQuality.duplicateRate ?? 0 }}%</b></div>
                  <div><span>异常率</span><b>{{ smartQuality.outlierRate ?? 0 }}%</b></div>
                  <div><span>字段均分</span><b>{{ smartQuality.avgFieldScore ?? 0 }}</b></div>
                </div>
              </Panel>
              <Panel title="样本规模">
                <div class="smart-metrics">
                  <div><span>总行数</span><b>{{ smartAnalysis.rowCount || 0 }}</b></div>
                  <div><span>抽样行数</span><b>{{ smartAnalysis.sampleRows || 0 }}</b></div>
                  <div><span>字段数</span><b>{{ smartAnalysis.fieldCount || 0 }}</b></div>
                  <div><span>异常样本</span><b>{{ smartOutliers.length }}</b></div>
                </div>
              </Panel>
            </div>

            <Panel v-if="selectedFileId && smartApplicability.length" title="算法适配概览" class="wide-panel">
              <div class="algorithm-fit-grid">
                <div v-for="item in smartApplicability" :key="item.name" :class="['algorithm-fit-card', item.status === '已执行' ? 'done' : item.status === '条件不足' ? 'blocked' : 'muted']">
                  <div class="algorithm-fit-head">
                    <b>{{ item.name }}</b>
                    <el-tag :type="item.status === '已执行' ? 'success' : item.status === '条件不足' ? 'warning' : 'info'" effect="light">{{ item.status }}</el-tag>
                  </div>
                  <p>{{ item.reason }}</p>
                  <span>{{ item.suggestion }}</span>
                </div>
              </div>
            </Panel>
            <div v-if="selectedFileId" class="smart-two-column">
              <Panel title="字段识别与质量排行">
                <el-table :data="smartFields" border class="data-table" height="360">
                  <el-table-column prop="name" label="字段名" min-width="160" />
                  <el-table-column prop="type" label="识别类型" width="100" />
                  <el-table-column prop="confidence" label="置信度" width="100">
                    <template #default="scope">{{ scope.row.confidence }}%</template>
                  </el-table-column>
                  <el-table-column prop="qualityScore" label="质量分" width="100" />
                  <el-table-column prop="missingRate" label="缺失率" width="100">
                    <template #default="scope">{{ scope.row.missingRate }}%</template>
                  </el-table-column>
                  <el-table-column prop="outlierCount" label="异常数" width="90" />
                </el-table>
              </Panel>
              <Panel title="智能清洗推荐">
                <div class="smart-list">
                  <div v-for="item in smartRecommendations" :key="`${item.title}-${item.field}-${item.reason}`" :class="['smart-item', item.level?.toLowerCase()]">
                    <div>
                      <b>{{ item.title }}</b>
                      <span>{{ item.field }} · {{ item.algorithm }}</span>
                    </div>
                    <p>{{ item.reason }}</p>
                    <em>{{ item.action }}</em>
                  </div>
                </div>
              </Panel>
            </div>

            <Panel v-if="selectedFileId && smartApplicability.length" title="算法适配概览" class="wide-panel">
              <div class="algorithm-fit-grid">
                <div v-for="item in smartApplicability" :key="item.name" :class="['algorithm-fit-card', item.status === '已执行' ? 'done' : item.status === '条件不足' ? 'blocked' : 'muted']">
                  <div class="algorithm-fit-head">
                    <b>{{ item.name }}</b>
                    <el-tag :type="item.status === '已执行' ? 'success' : item.status === '条件不足' ? 'warning' : 'info'" effect="light">{{ item.status }}</el-tag>
                  </div>
                  <p>{{ item.reason }}</p>
                  <span>{{ item.suggestion }}</span>
                </div>
              </div>
            </Panel>
            <div v-if="selectedFileId" class="smart-two-column">
              <Panel title="图表智能推荐">
                <div class="smart-list compact-list">
                  <div v-for="item in smartChartRecommendations" :key="`${item.chartType}-${item.scene}`" class="smart-item">
                    <div>
                      <b>{{ item.chartType }}</b>
                      <span>{{ item.scene }}</span>
                    </div>
                    <p>{{ item.reason }}</p>
                    <em>维度：{{ item.dimension }}；指标：{{ item.measure }}</em>
                  </div>
                </div>
              </Panel>
              <Panel title="相关性分析">
                <el-table :data="smartCorrelations" border class="data-table" height="300">
                  <el-table-column prop="fieldA" label="字段 A" min-width="130" />
                  <el-table-column prop="fieldB" label="字段 B" min-width="130" />
                  <el-table-column prop="correlation" label="相关系数" width="100" />
                  <el-table-column prop="direction" label="方向" width="90" />
                  <el-table-column prop="level" label="强度" width="100" />
                  <el-table-column prop="sampleCount" label="样本数" width="90" />
                </el-table>
              </Panel>
            </div>

            <Panel v-if="selectedFileId" title="K-Means 聚类分析" class="wide-panel">
              <div v-if="!smartClusters.length" class="empty-module compact">
                <b>暂无可聚类数据</b>
                <span>至少需要 2 个可编码字段和 4 行有效样本；数值不足时会自动使用日期、类别、文本长度等特征。</span>
              </div>
              <el-table v-else :data="smartClusters" border class="data-table" height="300">
                <el-table-column prop="cluster" label="分群" width="100" />
                <el-table-column prop="size" label="样本数" width="100" />
                <el-table-column prop="ratio" label="占比" width="100">
                  <template #default="scope">{{ scope.row.ratio }}%</template>
                </el-table-column>
                <el-table-column label="中心特征" min-width="320">
                  <template #default="scope">
                    <div class="cluster-center-tags">
                      <el-tag v-for="(value, key) in scope.row.center" :key="key" effect="plain">{{ key }}：{{ value }}</el-tag>
                    </div>
                  </template>
                </el-table-column>
                <el-table-column prop="feature" label="智能解释" min-width="240" />
                <el-table-column label="样本行" width="180">
                  <template #default="scope">{{ (scope.row.sampleRows || []).join('、') }}</template>
                </el-table-column>
              </el-table>
            </Panel>
            <Panel v-if="selectedFileId && smartAssociations.length" title="关联规则挖掘" class="wide-panel">
              <el-table :data="smartAssociations" border class="data-table" height="300">
                <el-table-column prop="antecedent" label="前置条件" min-width="220" />
                <el-table-column prop="consequent" label="关联结果" min-width="220" />
                <el-table-column prop="support" label="支持度" width="100">
                  <template #default="scope">{{ scope.row.support }}%</template>
                </el-table-column>
                <el-table-column prop="confidence" label="置信度" width="100">
                  <template #default="scope">{{ scope.row.confidence }}%</template>
                </el-table-column>
                <el-table-column prop="lift" label="提升度" width="100" />
                <el-table-column prop="sampleCount" label="样本数" width="90" />
                <el-table-column prop="explanation" label="智能解释" min-width="300" />
              </el-table>
            </Panel>
            <Panel v-if="selectedFileId && smartForecasts.length" title="线性回归趋势预测" class="wide-panel">
              <div v-if="!smartForecasts.length" class="empty-module compact">
                <b>暂无可预测趋势</b>
                <span>需要同时存在日期字段和数值/金额字段，且至少有 3 个有效日期点。</span>
              </div>
              <el-table v-else :data="smartForecasts" border class="data-table" height="300">
                <el-table-column prop="measureField" label="预测指标" min-width="150" />
                <el-table-column prop="dateField" label="时间字段" min-width="140" />
                <el-table-column prop="direction" label="趋势" width="90" />
                <el-table-column prop="confidence" label="可信度" width="90" />
                <el-table-column prop="r2" label="R²" width="90" />
                <el-table-column prop="samplePoints" label="日期点" width="90" />
                <el-table-column label="未来预测" min-width="320">
                  <template #default="scope">
                    <div class="forecast-point-tags">
                      <el-tag v-for="point in scope.row.predictions" :key="`${scope.row.measureField}-${point.date}`" effect="plain">
                        {{ point.date }}：{{ point.value }}
                      </el-tag>
                    </div>
                  </template>
                </el-table-column>
                <el-table-column prop="description" label="智能解释" min-width="260" />
              </el-table>
            </Panel>
            <Panel v-if="selectedFileId" title="IQR 异常值检测" class="wide-panel">
              <el-table :data="smartOutliers" border class="data-table" height="300">
                <el-table-column prop="rowIndex" label="行号" width="80" />
                <el-table-column prop="field" label="字段" min-width="140" />
                <el-table-column prop="value" label="异常值" min-width="120" />
                <el-table-column prop="lower" label="下界" width="100" />
                <el-table-column prop="upper" label="上界" width="100" />
                <el-table-column prop="reason" label="原因" min-width="150" />
              </el-table>
            </Panel>
          </div>
        </template>
        <template v-if="active === 'analysis'">
          <div class="analysis-layout">
            <Panel title="分析设置">
              <div v-if="!selectedFileId" class="empty-module compact">
                <b>暂无可分析文件</b>
                <span>上传数据后可按字段生成柱状图、折线图或饼图。</span>
                <el-button type="primary" @click="switchPage('upload')">去上传文件</el-button>
              </div>
              <template v-else>
              <ToolbarFileSelect v-model="selectedFileId" :files="files" @change="handleFileSelect" />
              <el-form label-position="top">
                <el-form-item label="按哪个字段分组">
                  <el-select v-model="analysisForm.dimension" filterable clearable reserve-keyword placeholder="选择分类/日期字段">
                    <el-option
                      v-for="field in dimensionFields"
                      :key="field.name"
                      :label="`${field.name}（${field.unique}类）`"
                      :value="field.name"
                    />
                  </el-select>
                </el-form-item>
                <div class="analysis-hint" v-if="analysisHint">{{ analysisHint }}</div>
                <el-form-item label="统计哪个数值">
                  <el-select v-model="analysisForm.measure" filterable clearable reserve-keyword :disabled="analysisForm.aggregate === 'count'" placeholder="选择数值字段">
                    <el-option
                      v-for="field in measureFields"
                      :key="field.name"
                      :label="field.name"
                      :value="field.name"
                    />
                  </el-select>
                </el-form-item>
                <el-form-item label="统计方式">
                  <el-radio-group v-model="analysisForm.aggregate" @change="handleAggregateChange">
                    <el-radio-button value="count">计数</el-radio-button>
                    <el-radio-button value="sum">求和</el-radio-button>
                    <el-radio-button value="avg">平均值</el-radio-button>
                  </el-radio-group>
                </el-form-item>
                <el-form-item label="图表展示">
                  <el-radio-group v-model="chartType">
                    <el-radio-button value="auto">智能推荐</el-radio-button>
                    <el-radio-button value="bar">柱状图</el-radio-button>
                    <el-radio-button value="horizontalBar">横向条形</el-radio-button>
                    <el-radio-button value="line">折线图</el-radio-button>
                    <el-radio-button value="pie">饼图</el-radio-button>
                  </el-radio-group>
                </el-form-item>
                <div class="analysis-option-grid">
                  <el-form-item label="展示数量">
                    <el-select v-model="analysisForm.limit">
                      <el-option :value="10" label="Top 10" />
                      <el-option :value="15" label="Top 15" />
                      <el-option :value="20" label="Top 20" />
                      <el-option :value="30" label="Top 30" />
                    </el-select>
                  </el-form-item>
                  <el-form-item label="排序方式">
                    <el-select v-model="analysisForm.sortOrder">
                      <el-option value="desc" label="按数值降序" />
                      <el-option value="asc" label="按数值升序" />
                      <el-option value="name" label="按分类名称" />
                    </el-select>
                  </el-form-item>
                </div>
                <el-checkbox v-model="analysisForm.showLabel" class="analysis-label-switch">显示数值标签</el-checkbox>
                <div class="analysis-actions">
                  <el-button type="primary" @click="loadAnalysis">查看结果</el-button>
                  <el-button plain @click="resetAnalysisConfig">重置</el-button>
                  <el-button plain :disabled="!analysisRows.length" @click="downloadAnalysisChart">下载图片</el-button>
                </div>
              </el-form>
              </template>
            </Panel>
            <Panel v-if="selectedFileId" title="分析结果" class="analysis-chart-panel">
              <div v-if="analysisRows.length" class="analysis-kpis">
                <div><span>总量</span><b>{{ analysisStats.total }}</b></div>
                <div><span>最多的是</span><b>{{ analysisStats.maxLabel }}</b></div>
                <div><span>最大值</span><b>{{ analysisStats.maxValue }}</b></div>
                <div><span>展示项</span><b>{{ analysisRows.length }}</b></div>
              </div>
              <div v-if="analysisRows.length" class="analysis-insight">{{ analysisInsightText }}</div>
              <div class="analysis-summary">
                <span>维度：{{ analysisResult.dimension || analysisForm.dimension || '-' }}</span>
                <span>统计：{{ analysisForm.aggregate === 'count' ? '记录数' : (analysisResult.measure || analysisForm.measure || '-') }}</span>
                <span>展示：{{ analysisResult.displayGroups || 0 }}/{{ analysisResult.totalGroups || 0 }}</span>
                <span>排序：{{ sortOrderLabel }}</span>
                <span>图表：{{ resolvedAnalysisChartTypeLabel }}</span>
              </div>
              <div v-if="!analysisRows.length" class="empty-module compact">
                <b>暂无分析结果</b>
                <span>选择一个分组字段后点击“查看结果”，系统会自动汇总并选择合适图表。</span>
              </div>
              <div v-else ref="analysisChart" class="big-chart"></div>
            </Panel>
            <Panel v-if="selectedFileId && analysisRows.length" title="排行榜明细" class="wide-panel">
              <el-table :data="analysisRows" border class="data-table" height="360">
                <el-table-column prop="rank" label="排名" width="80" />
                <el-table-column prop="label" label="分类" min-width="180" />
                <el-table-column prop="value" :label="aggregateLabel" min-width="140" />
              </el-table>
            </Panel>
          </div>
        </template>

        <template v-if="active === 'report'">
          <Panel title="分析报告">
            <div v-if="!files.length" class="empty-module">
              <b>暂无可生成报告的文件</b>
              <span>上传并完成预览或清洗后，可生成数据质量报告。</span>
              <el-button type="primary" @click="switchPage('upload')">去上传文件</el-button>
            </div>
            <template v-else>
            <ToolbarFileSelect v-model="selectedFileId" :files="files" @change="handleReportFileChange" />
            <div class="form-row report-actions">
              <el-button type="primary" @click="generateReport">生成报告</el-button>
              <el-button plain :disabled="!reportReady" @click="exportReport">导出 Word 报告</el-button>
              <el-button plain @click="exportSelected">导出 CSV 明细</el-button>
            </div>
            <div v-if="!reportReady" class="empty-module compact">
              <b>报告尚未生成</b>
              <span>点击“生成报告”后，系统会根据当前文件的字段质量、缺失值、重复值和样例数据生成报告。</span>
            </div>
            <div v-else class="report-card">
              <h3>{{ report.title || '数据分析报告' }}</h3>
              <p>{{ report.summary }}</p>
              <p>{{ report.quality }}</p>
              <p>{{ report.suggestion }}</p>
            </div>
            </template>
          </Panel>
          <Panel v-if="selectedFileId && reportReady" title="报告字段明细" class="wide-panel">
            <el-table :data="report.fields || []" border class="data-table">
              <el-table-column prop="name" label="字段名" min-width="140" />
              <el-table-column prop="type" label="推断类型" width="100" />
              <el-table-column prop="missing" label="缺失数" width="100" />
              <el-table-column prop="missingRate" label="缺失率(%)" width="120" />
              <el-table-column prop="unique" label="唯一值" width="100" />
              <el-table-column prop="avg" label="平均值" width="120" />
            </el-table>
          </Panel>
          <Panel v-if="selectedFileId && reportReady" title="报告数据样例" class="wide-panel">
            <el-table :data="report.preview || []" border class="data-table">
              <el-table-column v-for="header in preview.headers" :key="header" :prop="header" :label="header" min-width="130" />
            </el-table>
          </Panel>
        </template>

        <template v-if="active === 'tasks'">
          <Panel title="任务中心">
            <div class="batch-toolbar">
              <span>最近 {{ tasks.length }} 条后台任务</span>
              <div>
                <el-button plain :loading="taskLoading" @click="loadTasks">刷新任务</el-button>
              </div>
            </div>
            <el-table :data="tasks" border class="data-table">
              <el-table-column prop="title" label="任务名称" min-width="180" />
              <el-table-column prop="taskType" label="类型" width="150" />
              <el-table-column label="状态" width="120">
                <template #default="{ row }">
                  <el-tag :type="taskStatusType(row.status)" effect="light">{{ taskStatusText(row.status) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="进度" min-width="180">
                <template #default="{ row }">
                  <el-progress :percentage="row.progress || 0" :status="row.status === 'FAILED' ? 'exception' : (row.status === 'SUCCESS' ? 'success' : undefined)" />
                </template>
              </el-table-column>
              <el-table-column prop="message" label="消息" min-width="220" show-overflow-tooltip />
              <el-table-column label="创建时间" width="160">
                <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
              </el-table-column>
              <el-table-column label="完成时间" width="160">
                <template #default="{ row }">{{ formatDateTime(row.finishedAt) }}</template>
              </el-table-column>
              <el-table-column fixed="right" label="操作" width="130">
                <template #default="{ row }">
                  <el-tooltip :content="row.downloadHint || taskActionText(row)" placement="top" :disabled="row.downloadable">
                    <el-button
                      link
                      :type="row.downloadable ? 'primary' : 'info'"
                      :disabled="!row.downloadable"
                      @click="downloadTask(row)"
                    >
                      {{ taskActionText(row) }}
                    </el-button>
                  </el-tooltip>
                </template>
              </el-table-column>
            </el-table>
          </Panel>
        </template>

        <template v-if="active === 'system'">
          <div class="system-layout">
          <Panel title="系统概览">
            <div class="system-grid">
              <div><b>当前用户</b><span>admin / 管理员</span></div>
              <div><b>后端服务</b><span>SpringBoot 8088</span></div>
              <div><b>数据库</b><span>MySQL data_clean_web</span></div>
              <div><b>上传目录</b><span>backend/uploads</span></div>
              <div><b>文件数量</b><span>{{ dashboard.fileTotal || 0 }} 个</span></div>
              <div><b>数据行数</b><span>{{ dashboard.rowTotal || 0 }} 行</span></div>
              <div><b>异常数据</b><span>{{ dashboard.abnormalTotal || 0 }} 个</span></div>
              <div><b>运行状态</b><span :class="health.service === 'UP' ? 'ok' : 'bad'">{{ health.service || '待检查' }}</span></div>
            </div>
          </Panel>
          <div class="system-two-column">
            <Panel title="健康检查">
              <div class="health-grid">
                <div><b>服务状态</b><span :class="health.service === 'UP' ? 'ok' : 'bad'">{{ health.service || '-' }}</span></div>
                <div><b>数据库状态</b><span :class="health.database === 'UP' ? 'ok' : 'bad'">{{ health.database || '-' }}</span></div>
                <div><b>文件记录</b><span>{{ health.fileCount ?? 0 }} 个</span></div>
                <div><b>数据行记录</b><span>{{ health.rowCount ?? 0 }} 行</span></div>
                <div><b>上传目录状态</b><span :class="health.uploadDirExists && health.uploadDirWritable ? 'ok' : 'bad'">{{ health.uploadDirExists ? (health.uploadDirWritable ? '可写' : '不可写') : '不存在' }}</span></div>
                <div><b>检查时间</b><span>{{ health.checkedAt || '-' }}</span></div>
                <div class="wide" v-if="health.uploadDir"><b>上传目录</b><span>{{ health.uploadDir }}</span></div>
                <div class="wide" v-if="health.databaseError"><b>数据库异常</b><span class="bad">{{ health.databaseError }}</span></div>
              </div>
            </Panel>
            <Panel title="运行资源">
              <div class="resource-grid compact">
                <div class="resource-card">
                  <div><b>JVM 内存</b><span>{{ health.memoryUsedMb || 0 }} / {{ health.memoryMaxMb || 0 }} MB</span></div>
                  <el-progress :percentage="memoryRate" :status="memoryRate > 85 ? 'exception' : 'success'" />
                </div>
                <div class="resource-card">
                  <div><b>磁盘空间</b><span>可用 {{ health.diskUsableMb || 0 }} / {{ health.diskTotalMb || 0 }} MB</span></div>
                  <el-progress :percentage="diskRate" :status="diskRate > 85 ? 'exception' : 'success'" />
                </div>
                <div class="resource-card">
                  <div><b>运行时长</b><span>{{ uptimeText }}</span></div>
                  <em>{{ health.osName || '-' }} / Java {{ health.javaVersion || '-' }}</em>
                </div>
                <div class="resource-card">
                  <div><b>处理能力</b><span>{{ health.availableProcessors || 0 }} 核心</span></div>
                  <em>最大上传 {{ health.maxUploadSize || '50MB' }}</em>
                </div>
              </div>
            </Panel>
          </div>
          <Panel title="系统配置">
            <el-table :data="systemConfig" border class="data-table config-table">
              <el-table-column prop="name" label="配置项" width="180" />
              <el-table-column prop="value" label="当前值" min-width="240" />
              <el-table-column prop="desc" label="说明" min-width="260" />
            </el-table>
          </Panel>
          <div class="system-two-column">
            <Panel title="功能模块状态">
              <div class="module-status compact">
                <div v-for="item in moduleStatus" :key="item.name">
                  <span class="status-dot"></span>
                  <b>{{ item.name }}</b>
                  <em>{{ item.desc }}</em>
                </div>
              </div>
            </Panel>
            <Panel title="系统操作">
              <div class="maintenance-grid compact">
                <button @click="refreshSystem">
                  <b>立即自检</b>
                  <span>刷新服务、数据库、目录和资源状态</span>
                </button>
                <button @click="exportAllFiles">
                  <b>导出全量数据</b>
                  <span>将当前文件库打包为 ZIP，便于备份</span>
                </button>
                <button @click="recalculateStats">
                  <b>重算统计</b>
                  <span>重新计算行数、字段数、缺失值和重复值</span>
                </button>
                <button @click="switchPage('upload')">
                  <b>数据接入</b>
                  <span>进入文件上传模块接入业务数据</span>
                </button>
                <button @click="switchPage('account')">
                  <b>账号设置</b>
                  <span>维护管理员资料和基础安全信息</span>
                </button>
              </div>
              <div v-if="maintenanceResult" class="maintenance-result">
                已更新 {{ maintenanceResult.updatedFiles }} 个文件，校验 {{ maintenanceResult.checkedRows }} 行数据。
              </div>
            </Panel>
          </div>
          </div>
        </template>

        <template v-if="active === 'account'">
          <div class="account-layout simple-account">
            <Panel title="账号资料">
              <div class="account-head compact">
                <el-avatar :size="56" class="avatar">{{ accountInitial }}</el-avatar>
                <div>
                  <h3>{{ accountForm.nickname || 'admin' }}</h3>
                  <p>{{ accountForm.username }}</p>
                </div>
              </div>
              <div class="account-meta">
                <div><b>创建时间</b><span>{{ formatDateTime(accountForm.createdAt) || '-' }}</span></div>
                <div><b>最近登录</b><span>{{ formatDateTime(accountForm.lastLoginAt) || '-' }}</span></div>
              </div>
              <el-form label-position="top" class="account-form">
                <el-form-item label="登录账号">
                  <el-input v-model="accountForm.username" disabled />
                </el-form-item>
                <el-form-item label="显示名称">
                  <el-input v-model="accountForm.nickname" placeholder="请输入显示名称" />
                </el-form-item>
                <div class="account-actions">
                  <el-button type="primary" :loading="accountSaving" @click="saveAccount">保存资料</el-button>
                  <el-button plain :disabled="accountSaving" @click="resetAccountForm">恢复账号名</el-button>
                </div>
              </el-form>
            </Panel>

            <Panel title="修改密码">
              <el-form label-position="top" class="account-form">
                <el-form-item label="当前密码">
                  <el-input v-model="passwordForm.oldPassword" type="password" show-password placeholder="请输入当前密码" />
                </el-form-item>
                <el-form-item label="新密码">
                  <el-input v-model="passwordForm.newPassword" type="password" show-password placeholder="请输入新密码" />
                </el-form-item>
                <el-form-item label="确认新密码">
                  <el-input v-model="passwordForm.confirmPassword" type="password" show-password placeholder="请再次输入新密码" />
                </el-form-item>
                <el-button type="primary" plain :loading="passwordSaving" @click="changePassword">修改密码</el-button>
              </el-form>
              <p class="account-tip">修改成功后会重新签发登录令牌，当前页面会自动保持登录。</p>
            </Panel>
          </div>
        </template>
      </section>
    </main>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import * as echarts from 'echarts'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Bell, DataAnalysis, Document, FolderOpened, HomeFilled, MagicStick,
  Search, Upload, UploadFilled, View
} from '@element-plus/icons-vue'
import { api } from './api'
import FileTable from './components/FileTable.vue'
import MetricCard from './components/MetricCard.vue'
import Panel from './components/Panel.vue'
import ToolbarFileSelect from './components/ToolbarFileSelect.vue'

const menus = [
  { key: 'dashboard', label: '首页概览', icon: HomeFilled },
  { key: 'upload', label: '文件上传', icon: Upload },
  { key: 'preview', label: '数据预览', icon: View },
  { key: 'clean', label: '数据清洗', icon: MagicStick },
  { key: 'smart', label: '智能分析', icon: DataAnalysis },
  { key: 'report', label: '分析报告', icon: Document },
  { key: 'tasks', label: '任务中心', icon: Document },
]

const active = ref('dashboard')
const isLoggedIn = ref(Boolean(localStorage.getItem('authToken')))
const authMode = ref('login')
const authLoading = ref(false)
const keyword = ref('')
let searchTimer = null
let taskTimer = null
const dashboard = ref({})
const files = ref([])
const selectedFileRows = ref([])
const clearSelectionToken = ref(0)
const selectedFileId = ref(null)
const preview = ref({ headers: [], rows: [], total: 0 })
const previewPage = ref(1)
const pageSize = ref(10)
const previewFilter = reactive({
  filterField: '',
  filterOperator: 'contains',
  filterValue: '',
  filterValue2: ''
})
const editingRowIndex = ref(null)
const editingRowData = reactive({})
const savingRow = ref(false)
const uploadRef = ref(null)
const selectedUploads = ref([])
const uploadResults = ref([])
const uploading = ref(false)
const uploadMeta = reactive({
  businessCategory: '',
  businessSource: '',
  tags: ''
})
const cleaning = ref(false)
const cleanPreviewing = ref(false)
const cleanResult = ref({})
const cleanPreviewResult = ref({ headers: [], beforeRows: [], afterRows: [] })
const cleanTemplates = ref([])
const selectedTemplateId = ref(null)
const cleanRuleFlows = ref([])
const selectedRuleFlowId = ref(null)
const fileVersions = ref([])
const selectedVersionId = ref(null)
const report = ref({})
const reportReady = ref(false)
const tasks = ref([])
const taskLoading = ref(false)
const profile = ref({ fields: [] })
const smartAnalysis = ref({ quality: {}, fields: [], recommendations: [], chartRecommendations: [], outliers: [], correlations: [], clusters: [], forecasts: [], associations: [], applicability: [], algorithmChain: [] })
const smartLoading = ref(false)
const health = ref({})
const maintenanceResult = ref(null)
const chartType = ref('auto')
const analysisResult = ref({})
const authForm = reactive({
  username: localStorage.getItem('lastUsername') || 'admin',
  nickname: '',
  password: '',
  confirmPassword: ''
})
const accountForm = reactive({
  username: localStorage.getItem('lastUsername') || 'admin',
  nickname: localStorage.getItem('accountNickname') || 'admin',
  createdAt: '',
  lastLoginAt: '',
  apiTokenIssuedAt: ''
})
const passwordForm = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: ''
})
const accountSaving = ref(false)
const passwordSaving = ref(false)
const cleanRules = reactive({
  trimSpaces: true,
  removeEmptyRows: true,
  removeDuplicates: true,
  fillBlank: true,
  normalizeSeparators: true,
  removeInvisibleChars: true,
  fullWidthToHalfWidth: true,
  normalizeDate: true,
  normalizeNumber: true,
  maskSensitive: false,
  fillValue: '未知',
  targetSeparator: ',',
  textCase: 'none',
  defaultFieldType: 'auto',
  targetFields: [],
  concatRules: [],
  replacementRules: []
})
const templateForm = reactive({
  templateName: '',
  description: ''
})
const ruleFlowForm = reactive({
  flowName: '',
  description: ''
})
const fieldOperations = reactive({
  deleteFields: [],
  renameRules: []
})
const analysisForm = reactive({
  dimension: '',
  measure: '',
  aggregate: 'count',
  limit: 15,
  sortOrder: 'desc',
  showLabel: true
})

const fileTypeChart = ref(null)
const qualityChart = ref(null)
const trendChart = ref(null)
const fieldChart = ref(null)
const analysisChart = ref(null)

const pageTitle = computed(() => menus.find(m => m.key === active.value)?.label || '首页概览')
const moduleStatus = computed(() => [
  { name: '文件上传', desc: '支持 CSV / TXT / Excel 文件解析' },
  { name: '数据预览', desc: `${dashboard.value.rowTotal || 0} 行数据可分页查看` },
  { name: '数据清洗', desc: '支持空值、重复、日期、数值和文本清洗' },
  { name: '统计分析', desc: '支持维度、指标和智能图表推荐' },
  { name: '报告导出', desc: '支持 Word 报告、CSV/Excel 和 ZIP 导出' },
  { name: '运维自动化', desc: `任务附件保留 ${health.value.taskResultRetentionDays || 7} 天，过期自动清理` }
])
const pageSubtitle = computed(() => {
  const map = {
    dashboard: '查看文件处理、数据质量与核心分析指标',
    upload: '上传 Excel / CSV / TXT 文件并自动解析入库',
    preview: '分页查看字段和原始数据内容',
    clean: '配置清洗规则，处理空值、重复值和格式不统一问题',
    smart: '自动识别字段类型、计算质量评分、检测异常值并推荐清洗与图表方案',
    analysis: '选择字段和聚合方式，生成动态可视化图表',
    report: '汇总数据质量、清洗结果与分析建议',
    tasks: '查看后台清洗和导出任务进度，下载已完成结果',
    system: '查看系统运行信息和基础配置',
    account: '维护账号资料、安全设置和权限信息'
  }
  return map[active.value]
})
const filteredFiles = computed(() => {
  return files.value
})
const selectedFile = computed(() => files.value.find(f => f.id === selectedFileId.value))
const smartQuality = computed(() => smartAnalysis.value.quality || {})
const smartFields = computed(() => smartAnalysis.value.fields || [])
const smartRecommendations = computed(() => smartAnalysis.value.recommendations || [])
const smartChartRecommendations = computed(() => smartAnalysis.value.chartRecommendations || [])
const smartOutliers = computed(() => smartAnalysis.value.outliers || [])
const smartCorrelations = computed(() => smartAnalysis.value.correlations || [])
const smartClusters = computed(() => smartAnalysis.value.clusters || [])
const smartForecasts = computed(() => smartAnalysis.value.forecasts || [])
const smartAssociations = computed(() => smartAnalysis.value.associations || [])
const smartApplicability = computed(() => smartAnalysis.value.applicability || [])
const smartAlgorithmChain = computed(() => smartAnalysis.value.algorithmChain || [])
const dimensionFields = computed(() => {
  const fields = profile.value.fields || []
  const candidates = fields.filter(field => field.unique > 1 && field.unique <= 30)
  return candidates.length ? candidates : fields
})
const measureFields = computed(() => (profile.value.fields || []).filter(field => field.numeric > 0 || field.type === '数值型'))
const analysisHint = computed(() => {
  const dimensions = dimensionFields.value.slice(0, 3).map(field => field.name)
  const measures = measureFields.value.slice(0, 3).map(field => field.name)
  if (!dimensions.length) return ''
  const measureText = measures.length ? `；可统计指标：${measures.join('、')}` : ''
  return `推荐维度：${dimensions.join('、')}${measureText}`
})
const analysisRows = computed(() => {
  const labels = analysisResult.value.labels || []
  const values = analysisResult.value.values || []
  return labels.map((label, index) => ({
    rank: index + 1,
    label,
    value: values[index] ?? 0
  }))
})
const analysisStats = computed(() => {
  if (!analysisRows.value.length) {
    return { total: 0, maxLabel: '-', maxValue: 0 }
  }
  const total = analysisRows.value.reduce((sum, row) => sum + Number(row.value || 0), 0)
  const max = analysisRows.value.reduce((best, row) => Number(row.value || 0) > Number(best.value || 0) ? row : best, analysisRows.value[0])
  return {
    total: Number(total.toFixed(2)),
    maxLabel: max.label,
    maxValue: max.value
  }
})
const analysisInsightText = computed(() => {
  if (!analysisRows.value.length) return ''
  const total = Number(analysisStats.value.total || 0)
  const maxValue = Number(analysisStats.value.maxValue || 0)
  const rate = total > 0 ? Math.round((maxValue / total) * 100) : 0
  const dimension = analysisResult.value.dimension || analysisForm.dimension || '当前字段'
  const other = analysisRows.value.find(row => String(row.label) === '其他')
  const otherText = other && total > 0 && Number(other.value || 0) / total > 0.3
    ? ' “其他”占比较高，说明未展开的分类较多，可以增加展示数量继续查看。'
    : ''
  return `按${dimension}分组后，${analysisStats.value.maxLabel}最高，占比约${rate}%。${otherText}`
})
const aggregateLabel = computed(() => {
  if (analysisForm.aggregate === 'sum') return '求和值'
  if (analysisForm.aggregate === 'avg') return '平均值'
  return '记录数'
})
const sortOrderLabel = computed(() => {
  if (analysisForm.sortOrder === 'asc') return '数值升序'
  if (analysisForm.sortOrder === 'name') return '分类名称'
  return '数值降序'
})
const resolvedAnalysisChartTypeLabel = computed(() => {
  if (!analysisRows.value.length) return chartTypeLabel(chartType.value)
  const resolved = resolveAnalysisChartType(analysisResult.value.labels || [], analysisResult.value.values || [])
  return chartType.value === 'auto' ? `智能推荐：${chartTypeLabel(resolved)}` : chartTypeLabel(resolved)
})
const memoryRate = computed(() => clampPercent(health.value.memoryUsedRate))
const diskRate = computed(() => clampPercent(health.value.diskUsedRate))
const uptimeText = computed(() => formatDuration(health.value.uptimeSeconds || 0))
const accountInitial = computed(() => (accountForm.nickname || accountForm.username || 'A').slice(0, 1).toUpperCase())
const systemConfig = computed(() => [
  { name: '前端框架', value: 'Vue 3 + Element Plus + ECharts', desc: '负责页面交互、表格预览和图表渲染' },
  { name: '后端服务', value: `SpringBoot / 端口 ${health.value.serverPort || 8088}`, desc: '提供文件解析、清洗、分析和导出接口' },
  { name: '数据库', value: 'MySQL data_clean_web', desc: '保存文件元数据、解析行数据和清洗结果' },
  { name: '上传限制', value: health.value.maxUploadSize || '50MB', desc: '单个 Excel / CSV / TXT 文件建议不超过该大小' },
  { name: '任务结果保留', value: `${health.value.taskResultRetentionDays || 7} 天`, desc: '后台每天自动清理过期导出附件，保留任务记录和状态' },
  { name: '上传目录', value: health.value.uploadDir || 'backend/uploads', desc: '保存原始上传文件，系统会检查目录是否可写' },
  { name: '批量导出', value: 'ZIP 压缩包', desc: '支持多文件一次性导出，便于备份和归档' }
])

function formatRows(value) {
  if (value >= 10000) return `${(value / 10000).toFixed(1)}万`
  return value
}

function clampPercent(value) {
  const num = Number(value || 0)
  return Math.max(0, Math.min(100, Number(num.toFixed(1))))
}

function formatDuration(seconds) {
  const total = Number(seconds || 0)
  const days = Math.floor(total / 86400)
  const hours = Math.floor((total % 86400) / 3600)
  const minutes = Math.floor((total % 3600) / 60)
  if (days > 0) return `${days} 天 ${hours} 小时`
  if (hours > 0) return `${hours} 小时 ${minutes} 分钟`
  return `${minutes} 分钟`
}

function formatDateTime(value) {
  if (!value) return '-'
  return String(value).replace('T', ' ').slice(0, 16)
}

async function submitLogin() {
  if (!authForm.username || !authForm.password) {
    ElMessage.warning('请输入账号和密码')
    return
  }
  authLoading.value = true
  try {
    const user = await api.login({ username: authForm.username, password: authForm.password })
    await completeAuth(user)
    ElMessage.success('登录成功')
  } catch (e) {
    ElMessage.error(e.message || '登录失败')
  } finally {
    authLoading.value = false
  }
}

async function submitRegister() {
  if (!authForm.username || !authForm.password || !authForm.confirmPassword) {
    ElMessage.warning('请完整填写注册信息')
    return
  }
  if (authForm.password.length < 6) {
    ElMessage.warning('密码至少 6 位')
    return
  }
  if (authForm.password !== authForm.confirmPassword) {
    ElMessage.warning('两次输入的密码不一致')
    return
  }
  authLoading.value = true
  try {
    const user = await api.register({ username: authForm.username, password: authForm.password, nickname: authForm.nickname })
    await completeAuth(user, authForm.nickname)
    ElMessage.success('注册成功')
  } catch (e) {
    ElMessage.error(e.message || '注册失败')
  } finally {
    authLoading.value = false
  }
}

async function completeAuth(user, nickname) {
  const username = user.username || authForm.username
  localStorage.setItem('authToken', user.token || `token-${Date.now()}`)
  localStorage.setItem('lastUsername', username)
  localStorage.setItem('accountNickname', nickname || user.nickname || username)
  applyAccountPayload({ ...user, username, nickname: nickname || user.nickname || username })
  isLoggedIn.value = true
  await loadCurrentAccount()
  await refreshAll()
  await loadHealth()
  await loadTasks()
  startTaskPolling()
}

function applyAccountPayload(user = {}) {
  const username = user.username || accountForm.username || authForm.username || 'admin'
  const nickname = user.nickname || username
  accountForm.username = username
  accountForm.nickname = nickname
  accountForm.createdAt = user.createdAt || accountForm.createdAt || ''
  accountForm.lastLoginAt = user.lastLoginAt || accountForm.lastLoginAt || ''
  accountForm.apiTokenIssuedAt = user.apiTokenIssuedAt || accountForm.apiTokenIssuedAt || ''
  localStorage.setItem('lastUsername', username)
  localStorage.setItem('accountNickname', nickname)
}

async function loadCurrentAccount() {
  if (!isLoggedIn.value) return
  try {
    const account = await api.currentAccount()
    applyAccountPayload(account)
  } catch (e) {
    ElMessage.error(e.message || '加载账号资料失败')
  }
}

function logout() {
  localStorage.removeItem('authToken')
  isLoggedIn.value = false
  if (taskTimer) clearInterval(taskTimer)
  taskTimer = null
  tasks.value = []
  authForm.password = ''
  authForm.confirmPassword = ''
}

function startTaskPolling() {
  if (taskTimer) clearInterval(taskTimer)
  taskTimer = setInterval(() => {
    if (isLoggedIn.value) loadTasks().catch(() => {})
  }, 5000)
}

async function refreshAll() {
  dashboard.value = await api.dashboard()
  await loadFiles()
  await nextTick()
  renderDashboardCharts()
}

async function loadFiles() {
  files.value = await api.files(keyword.value.trim())
  if (!selectedFileId.value && files.value.length) selectedFileId.value = files.value[0].id
  if (selectedFileId.value && !files.value.some(file => file.id === selectedFileId.value)) {
    selectedFileId.value = files.value.length ? files.value[0].id : null
  }
}

async function loadHealth() {
  try {
    health.value = await api.health()
  } catch (e) {
    health.value = {
      service: 'DOWN',
      database: 'UNKNOWN',
      databaseError: e.message || '无法获取系统健康状态'
    }
  }
}

async function loadTasks() {
  if (!isLoggedIn.value) return
  taskLoading.value = true
  try {
    tasks.value = await api.tasks()
  } catch (e) {
    ElMessage.error(e.message || '加载任务列表失败')
  } finally {
    taskLoading.value = false
  }
}

async function waitForTaskFinish(taskId, maxAttempts = 30, interval = 800) {
  for (let i = 0; i < maxAttempts; i++) {
    const task = await api.task(taskId)
    if (task?.status === 'SUCCESS' || task?.status === 'FAILED') {
      return task
    }
    await sleep(interval)
  }
  return null
}

function sleep(ms) {
  return new Promise(resolve => setTimeout(resolve, ms))
}

function taskStatusText(status) {
  if (status === 'SUCCESS') return '已完成'
  if (status === 'FAILED') return '失败'
  if (status === 'RUNNING') return '执行中'
  return '等待中'
}

function taskStatusType(status) {
  if (status === 'SUCCESS') return 'success'
  if (status === 'FAILED') return 'danger'
  if (status === 'RUNNING') return 'warning'
  return 'info'
}

function taskActionText(row) {
  if (row?.downloadable) return '下载结果'
  if (row?.status === 'FAILED') return '任务失败'
  if (row?.status === 'RUNNING' || row?.status === 'PENDING') return '等待完成'
  if (row?.downloadHint?.includes('清理') || row?.downloadHint?.includes('不存在')) return '文件已清理'
  if (row?.taskType === 'CLEAN') return '无需下载'
  return '无结果文件'
}

async function downloadTask(row) {
  if (!row?.id || !row.downloadable) return
  try {
    const blob = await api.taskDownload(row.id)
    saveBlobFile(blob, row.resultFileName || `task-${row.id}`)
  } catch (e) {
    ElMessage.error(e.message || '下载任务结果失败')
  }
}

function saveBlobFile(blob, fileName) {
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = fileName
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  URL.revokeObjectURL(url)
}

async function refreshSystem(showMessage = true) {
  await refreshAll()
  await loadHealth()
  if (showMessage) ElMessage.success('系统状态已刷新')
}

function switchPage(key) {
  active.value = key
  nextTick(async () => {
    if (key === 'dashboard') renderDashboardCharts()
    if (key === 'preview' || key === 'clean') await handleFileSelect()
    if (key === 'clean') await loadCleanTemplates()
    if (key === 'clean') await loadCleanRuleFlows()
    if (key === 'smart') {
      if (!selectedFileId.value && files.value.length) selectedFileId.value = files.value[0].id
      await handleFileSelect()
      if (selectedFileId.value) await loadSmartAnalysis()
    }
    if (key === 'report') reportReady.value = false
    if (key === 'tasks') await loadTasks()
  })
}

function handleFileChange(uploadFile, uploadFiles = []) {
  selectedUploads.value = uploadFiles.map(file => file.raw).filter(Boolean)
  uploadResults.value = []
}

function clearUploadSelection() {
  selectedUploads.value = []
  uploadResults.value = []
  uploadRef.value?.clearFiles()
}

async function submitUpload() {
  if (!selectedUploads.value.length) {
    ElMessage.warning('请先选择文件')
    return
  }
  const totalBytes = selectedUploads.value.reduce((sum, file) => sum + Number(file.size || 0), 0)
  if (totalBytes > 60 * 1024 * 1024) {
    ElMessage.warning('当前批次文件总量超过 60MB，请拆分后分批上传')
    return
  }
  uploading.value = true
  uploadResults.value = []
  let successCount = 0
  let lastUploadedFile = null
  try {
    if (selectedUploads.value.length === 1) {
      const uploadFile = selectedUploads.value[0]
      const form = new FormData()
      form.append('file', uploadFile)
      appendUploadMeta(form)
      try {
        const file = await api.upload(form)
        successCount += 1
        lastUploadedFile = file
        uploadResults.value.push({
          name: uploadFile.name,
          status: 'success',
          message: '已入库'
        })
      } catch (e) {
        uploadResults.value.push({
          name: uploadFile.name,
          status: 'error',
          message: e.message || '上传失败'
        })
      }
    } else {
      const form = new FormData()
      selectedUploads.value.forEach(file => form.append('files', file))
      appendUploadMeta(form)
      const results = await uploadBatchWithFriendlyError(form)
      results.forEach((item, index) => {
        if (item.success) {
          successCount += 1
          lastUploadedFile = item.file || lastUploadedFile
        }
        uploadResults.value.push({
          name: item.fileName || selectedUploads.value[index]?.name || `文件${index + 1}`,
          status: item.success ? 'success' : 'error',
          message: item.message || (item.success ? '已入库' : '上传失败')
        })
      })
    }
    await refreshAll()
    if (successCount > 0 && lastUploadedFile) {
      selectedFileId.value = lastUploadedFile.id
    }
    if (successCount === selectedUploads.value.length) {
      ElMessage.success(`成功上传 ${successCount} 个文件`)
      if (successCount === 1) {
        active.value = 'preview'
        await handleFileSelect()
      }
    } else if (successCount > 0) {
      ElMessage.warning(`成功 ${successCount} 个，失败 ${selectedUploads.value.length - successCount} 个`)
    } else {
      ElMessage.error('本次文件均上传失败')
    }
  } catch (e) {
    ElMessage.error(e.message || '上传失败')
  } finally {
    uploading.value = false
  }
}

async function uploadBatchWithFriendlyError(form) {
  try {
    return await api.uploadBatch(form)
  } catch (e) {
    if (e.statusCode === 404) {
      throw new Error('批量上传接口不可用，请重启后端服务后重试')
    }
    if (e.statusCode === 413) {
      throw new Error('当前批次文件总量过大，请拆分后分批上传')
    }
    if (e.statusCode >= 500) {
      throw new Error(e.message || '批量上传服务异常，请查看后端日志')
    }
    throw e
  }
}

function appendUploadMeta(form) {
  Object.entries(uploadMeta).forEach(([key, value]) => {
    const text = String(value || '').trim()
    if (text) form.append(key, text)
  })
}

async function loadPreview() {
  if (!selectedFileId.value) {
    preview.value = { headers: [], rows: [], total: 0 }
    cancelEditRow()
    return
  }
  cancelEditRow()
  preview.value = await api.preview(selectedFileId.value, previewPage.value, pageSize.value, previewFilterParams())
  if (!analysisForm.dimension && preview.value.headers?.length) analysisForm.dimension = preview.value.headers[0]
  if (!analysisForm.measure && preview.value.headers?.length) analysisForm.measure = preview.value.headers[0]
}

function previewFilterParams() {
  const params = {}
  if (previewFilter.filterField) params.filterField = previewFilter.filterField
  if (previewFilter.filterOperator) params.filterOperator = previewFilter.filterOperator
  if (previewFilter.filterValue) params.filterValue = previewFilter.filterValue
  if (previewFilter.filterValue2) params.filterValue2 = previewFilter.filterValue2
  return params
}

async function applyPreviewFilter() {
  if (!previewFilter.filterField) {
    ElMessage.warning('请选择筛选字段')
    return
  }
  if (!['blank', 'notBlank'].includes(previewFilter.filterOperator) && !String(previewFilter.filterValue || '').trim()) {
    ElMessage.warning('请输入筛选值')
    return
  }
  previewPage.value = 1
  await loadPreview()
}

async function clearPreviewFilter() {
  previewFilter.filterField = ''
  previewFilter.filterOperator = 'contains'
  previewFilter.filterValue = ''
  previewFilter.filterValue2 = ''
  previewPage.value = 1
  await loadPreview()
}

function startEditRow(row) {
  cancelEditRow()
  editingRowIndex.value = row.__rowIndex
  for (const header of preview.value.headers || []) {
    editingRowData[header] = row[header] ?? ''
  }
}

function cancelEditRow() {
  editingRowIndex.value = null
  Object.keys(editingRowData).forEach(key => delete editingRowData[key])
}

async function saveEditRow(row) {
  if (!selectedFileId.value || !row?.__rowIndex) return
  savingRow.value = true
  try {
    const values = {}
    for (const header of preview.value.headers || []) {
      values[header] = editingRowData[header] ?? ''
    }
    const result = await api.updateRow(selectedFileId.value, row.__rowIndex, { values })
    ElMessage.success(result.changedFields ? `已保存 ${result.changedFields} 个字段变更` : '数据未发生变化')
    cancelEditRow()
    await loadPreview()
    await loadProfile()
      await refreshAll()
  } catch (e) {
    ElMessage.error(e.message || '保存行数据失败')
  } finally {
    savingRow.value = false
  }
}

async function loadProfile() {
  if (!selectedFileId.value) {
    profile.value = { fields: [] }
    return
  }
  profile.value = await api.profile(selectedFileId.value)
}

async function handleFileSelect() {
  if (!selectedFileId.value) {
    preview.value = { headers: [], rows: [], total: 0 }
    profile.value = { fields: [] }
    return
  }
  previewPage.value = 1
  await loadPreview()
  await loadProfile()
  applyAnalysisDefaults()
}

async function handleAnalysisFileSelect() {
  await handleFileSelect()
}

async function handleSmartFileSelect() {
  await handleFileSelect()
  await loadSmartAnalysis()
}

async function loadSmartAnalysis() {
  if (!selectedFileId.value) {
    smartAnalysis.value = { quality: {}, fields: [], recommendations: [], chartRecommendations: [], outliers: [], correlations: [], clusters: [], forecasts: [], associations: [], applicability: [], algorithmChain: [] }
    return
  }
  smartLoading.value = true
  try {
    smartAnalysis.value = await api.smartAnalysis(selectedFileId.value)
  } catch (e) {
    ElMessage.error(e.message || '智能分析失败')
  } finally {
    smartLoading.value = false
  }
}
function selectAllCleanFields() {
  cleanRules.targetFields = [...(preview.value.headers || [])]
}

function clearCleanFields() {
  cleanRules.targetFields = []
}

async function runClean() {
  if (!selectedFileId.value) {
    ElMessage.warning('请先选择需要清洗的文件')
    return
  }
  cleaning.value = true
  try {
    const task = await api.cleanAsync(selectedFileId.value, cleanRules)
    cleanResult.value = {}
    ElMessage.success(`清洗任务已提交：#${task.id}，正在等待后台完成`)
    const finishedTask = await waitForTaskFinish(task.id, 30, 800)
    await loadTasks()
    if (!finishedTask) {
      ElMessage.info('清洗任务仍在后台执行，可在任务中心查看进度')
      active.value = 'tasks'
      return
    }
    if (finishedTask.status === 'FAILED') {
      ElMessage.error(finishedTask.message || '清洗任务失败')
      active.value = 'tasks'
      return
    }
    cleanResult.value = finishedTask.result || {}
    await loadPreview()
    await loadProfile()
      await refreshAll()
    ElMessage.success('清洗完成，当前文件数据已刷新')
  } catch (e) {
    ElMessage.error(e.message || '提交清洗任务失败')
  } finally {
    cleaning.value = false
  }
}

async function previewCleanRules() {
  if (!selectedFileId.value) {
    ElMessage.warning('请先选择需要预览的文件')
    return
  }
  cleanPreviewing.value = true
  try {
    cleanPreviewResult.value = await api.cleanPreview(selectedFileId.value, cleanRules, 20)
    ElMessage.success('规则样本预览已生成')
  } catch (e) {
    ElMessage.error(e.message || '规则样本预览失败')
  } finally {
    cleanPreviewing.value = false
  }
}

async function loadFileVersions() {
  if (!selectedFileId.value) {
    fileVersions.value = []
    selectedVersionId.value = null
    return
  }
  try {
    fileVersions.value = await api.fileVersions(selectedFileId.value)
    if (selectedVersionId.value && !fileVersions.value.some(version => version.id === selectedVersionId.value)) {
      selectedVersionId.value = null
    }
  } catch (e) {
    fileVersions.value = []
  }
}

async function restoreSelectedVersion() {
  if (!selectedFileId.value || !selectedVersionId.value) return
  try {
    await api.restoreFileVersion(selectedFileId.value, selectedVersionId.value)
    ElMessage.success('文件版本已恢复')
    cleanResult.value = {}
    selectedVersionId.value = null
    await refreshAll()
    await handleFileSelect()
  } catch (e) {
    ElMessage.error(e.message || '文件版本恢复失败')
  }
}

function addRenameRule() {
  fieldOperations.renameRules.push({ source: '', target: '' })
}

function removeRenameRule(index) {
  fieldOperations.renameRules.splice(index, 1)
}

async function runFieldOperations() {
  if (!selectedFileId.value) {
    ElMessage.warning('请先选择文件')
    return
  }
  const renameFields = {}
  fieldOperations.renameRules.forEach((rule) => {
    const source = String(rule.source || '').trim()
    const target = String(rule.target || '').trim()
    if (source && target && source !== target) {
      renameFields[source] = target
    }
  })
  const payload = {
    renameFields,
    deleteFields: [...fieldOperations.deleteFields]
  }
  if (!Object.keys(renameFields).length && !payload.deleteFields.length) {
    ElMessage.warning('请先配置重命名或删除字段')
    return
  }
  try {
    const result = await api.applyFieldOperations(selectedFileId.value, payload)
    ElMessage.success(`字段操作完成：重命名 ${result.renamedFields} 个，删除 ${result.deletedFields} 个`)
    fieldOperations.deleteFields = []
    fieldOperations.renameRules = []
    await refreshAll()
    await handleFileSelect()
  } catch (e) {
    ElMessage.error(e.message || '字段操作失败')
  }
}

async function exportCleanIssues() {
  if (!selectedFileId.value) {
    ElMessage.warning('请先选择文件')
    return
  }
  try {
    const blob = await api.cleanIssuesExport(selectedFileId.value)
    const fileName = `${selectedFile.value?.fileName || 'data'}_clean_issues.csv`
    saveBlobFile(blob, fileName)
  } catch (e) {
    ElMessage.error(e.message || '导出问题记录失败')
  }
}

async function loadCleanTemplates() {
  try {
    cleanTemplates.value = await api.cleanTemplates()
  } catch (e) {
    ElMessage.error(e.message || '清洗模板加载失败')
  }
}

async function loadCleanRuleFlows() {
  try {
    cleanRuleFlows.value = await api.cleanRuleFlows()
  } catch (e) {
    ElMessage.error(e.message || '规则流程加载失败')
  }
}

function applySelectedTemplate() {
  const template = cleanTemplates.value.find(item => item.id === selectedTemplateId.value)
  if (!template?.rules) return
  applyCleanRules(template.rules)
  templateForm.templateName = template.templateName || ''
  templateForm.description = template.description || ''
  ElMessage.success('清洗模板已应用')
}

function applyCleanRules(rules) {
  cleanRules.concatRules = []
  cleanRules.replacementRules = []
  Object.keys(cleanRules).forEach((key) => {
    if (Object.prototype.hasOwnProperty.call(rules, key)) {
      cleanRules[key] = Array.isArray(rules[key]) ? [...rules[key]] : rules[key]
    }
  })
}

async function saveCurrentTemplate() {
  if (!templateForm.templateName.trim()) {
    ElMessage.warning('请填写模板名称')
    return
  }
  const payload = {
    templateName: templateForm.templateName.trim(),
    description: templateForm.description.trim(),
    rules: cloneCleanRules()
  }
  try {
    const saved = await api.saveCleanTemplate(payload)
    ElMessage.success('清洗模板已保存')
    await loadCleanTemplates()
    selectedTemplateId.value = saved.id
  } catch (e) {
    ElMessage.error(e.message || '清洗模板保存失败')
  }
}

async function deleteSelectedTemplate() {
  if (!selectedTemplateId.value) return
  try {
    await api.deleteCleanTemplate(selectedTemplateId.value)
    ElMessage.success('清洗模板已删除')
    selectedTemplateId.value = null
    templateForm.templateName = ''
    templateForm.description = ''
    await loadCleanTemplates()
  } catch (e) {
    ElMessage.error(e.message || '清洗模板删除失败')
  }
}

function applySelectedRuleFlow() {
  const flow = cleanRuleFlows.value.find(item => item.id === selectedRuleFlowId.value)
  if (!flow?.flow) return
  if (flow.flow.rules) {
    applyCleanRules(flow.flow.rules)
  }
  ruleFlowForm.flowName = flow.flowName || ''
  ruleFlowForm.description = flow.description || ''
  ElMessage.success('规则流程已加载')
}

async function saveCurrentRuleFlow() {
  if (!ruleFlowForm.flowName.trim()) {
    ElMessage.warning('请填写流程名称')
    return
  }
  const payload = {
    flowName: ruleFlowForm.flowName.trim(),
    description: ruleFlowForm.description.trim(),
    enabled: true,
    flow: buildCleanRuleFlow()
  }
  try {
    const saved = await api.saveCleanRuleFlow(payload)
    ElMessage.success('规则流程已保存')
    await loadCleanRuleFlows()
    selectedRuleFlowId.value = saved.id
  } catch (e) {
    ElMessage.error(e.message || '规则流程保存失败')
  }
}

async function deleteSelectedRuleFlow() {
  if (!selectedRuleFlowId.value) return
  try {
    await api.deleteCleanRuleFlow(selectedRuleFlowId.value)
    ElMessage.success('规则流程已删除')
    selectedRuleFlowId.value = null
    ruleFlowForm.flowName = ''
    ruleFlowForm.description = ''
    await loadCleanRuleFlows()
  } catch (e) {
    ElMessage.error(e.message || '规则流程删除失败')
  }
}

function buildCleanRuleFlow() {
  const rules = cloneCleanRules()
  return {
    version: 1,
    type: 'visual-clean-flow',
    rules,
    nodes: [
      { id: 'scope', type: 'scope', enabled: true, config: { targetFields: rules.targetFields || [] } },
      { id: 'basic', type: 'basic-clean', enabled: true, config: {
        trimSpaces: rules.trimSpaces,
        removeInvisibleChars: rules.removeInvisibleChars,
        removeEmptyRows: rules.removeEmptyRows,
        removeDuplicates: rules.removeDuplicates
      } },
      { id: 'format', type: 'format-normalize', enabled: true, config: {
        fullWidthToHalfWidth: rules.fullWidthToHalfWidth,
        normalizeDate: rules.normalizeDate,
        normalizeNumber: rules.normalizeNumber,
        maskSensitive: rules.maskSensitive,
        normalizeSeparators: rules.normalizeSeparators,
        targetSeparator: rules.targetSeparator,
        textCase: rules.textCase,
        defaultFieldType: rules.defaultFieldType
      } },
      { id: 'fill', type: 'fill-blank', enabled: rules.fillBlank, config: { fillValue: rules.fillValue } },
      ...(rules.concatRules || []).map((rule, index) => ({
        id: `concat-${index + 1}`,
        type: 'field-concat',
        enabled: rule.enabled,
        config: { fieldName: rule.fieldName, prefix: rule.prefix, suffix: rule.suffix, skipBlank: rule.skipBlank }
      })),
      ...(rules.replacementRules || []).map((rule, index) => ({
        id: `replace-${index + 1}`,
        type: 'regex-replace',
        enabled: rule.enabled,
        config: { fieldName: rule.fieldName, pattern: rule.pattern, replacement: rule.replacement }
      }))
    ]
  }
}

function cloneCleanRules() {
  return JSON.parse(JSON.stringify(cleanRules))
}

async function loadAnalysis() {
  if (!selectedFileId.value) return
  if (!analysisForm.dimension) {
    ElMessage.warning('请选择维度字段')
    return
  }
  if (analysisForm.aggregate !== 'count' && !measureFields.value.some(field => field.name === analysisForm.measure)) {
    ElMessage.warning('求和或平均值需要选择数值型指标字段')
    return
  }
  const data = await api.analysis(selectedFileId.value, { ...analysisForm, limit: analysisForm.limit })
  if (data.warning) {
    analysisResult.value = { ...data, labels: [], values: [] }
    ElMessage.warning(data.warning)
    await nextTick()
    renderAnalysisChart([], [])
    return
  }
  analysisResult.value = normalizeAnalysisData(data)
  await nextTick()
  renderAnalysisChart(analysisResult.value.labels || [], analysisResult.value.values || [])
}

function normalizeAnalysisData(data) {
  const pairs = (data.labels || []).map((label, index) => ({
    label,
    value: data.values?.[index] ?? 0
  }))
  if (analysisForm.sortOrder === 'asc') {
    pairs.sort((a, b) => Number(a.value || 0) - Number(b.value || 0))
  } else if (analysisForm.sortOrder === 'name') {
    pairs.sort((a, b) => String(a.label).localeCompare(String(b.label), 'zh-CN'))
  } else {
    pairs.sort((a, b) => Number(b.value || 0) - Number(a.value || 0))
  }
  return {
    ...data,
    labels: pairs.map(item => item.label),
    values: pairs.map(item => item.value)
  }
}

async function loadReport() {
  if (!selectedFileId.value) {
    report.value = {}
    reportReady.value = false
    return
  }
  if (!preview.headers?.length) {
    await loadPreview()
  }
  report.value = await api.report(selectedFileId.value)
  reportReady.value = true
}

async function generateReport() {
  if (!selectedFileId.value) {
    ElMessage.warning('请先选择需要生成报告的文件')
    return
  }
  await loadReport()
  ElMessage.success('报告已生成')
}

async function handleReportFileChange() {
  report.value = {}
  reportReady.value = false
  await loadPreview()
}

function resetCleanRules() {
  cleanRules.trimSpaces = true
  cleanRules.removeEmptyRows = true
  cleanRules.removeDuplicates = true
  cleanRules.fillBlank = true
  cleanRules.normalizeSeparators = true
  cleanRules.removeInvisibleChars = true
  cleanRules.fullWidthToHalfWidth = true
  cleanRules.normalizeDate = true
  cleanRules.normalizeNumber = true
  cleanRules.maskSensitive = false
  cleanRules.fillValue = '未知'
  cleanRules.targetSeparator = ','
  cleanRules.textCase = 'none'
  cleanRules.defaultFieldType = 'auto'
  cleanRules.targetFields = []
  cleanRules.concatRules = []
  cleanRules.replacementRules = []
  cleanPreviewResult.value = { headers: [], beforeRows: [], afterRows: [] }
  ElMessage.success('清洗规则已重置')
}

function addConcatRule() {
  cleanRules.concatRules.push({
    enabled: true,
    fieldName: '',
    prefix: '',
    suffix: '',
    skipBlank: true
  })
}

function removeConcatRule(index) {
  cleanRules.concatRules.splice(index, 1)
}

function addReplacementRule() {
  cleanRules.replacementRules.push({
    enabled: true,
    fieldName: '',
    pattern: '',
    replacement: ''
  })
}

function removeReplacementRule(index) {
  cleanRules.replacementRules.splice(index, 1)
}

function openPreview(file) {
  selectedFileId.value = file.id
  active.value = 'preview'
  nextTick(handleFileSelect)
}

function openAnalysis(file) {
  selectedFileId.value = file.id
  active.value = 'smart'
  nextTick(async () => {
    await handleFileSelect()
    await loadSmartAnalysis()
  })
}

function applyAnalysisDefaults() {
  const dimensions = dimensionFields.value
  const measures = measureFields.value
  const preferredDimension = dimensions.find(field => !/编号|id|名称|电话|手机|备注/i.test(field.name)) || dimensions[0]
  if (preferredDimension) {
    analysisForm.dimension = preferredDimension.name
  }
  if (measures.length) {
    analysisForm.measure = measures[0].name
  } else {
    analysisForm.measure = ''
    if (analysisForm.aggregate !== 'count') {
      analysisForm.aggregate = 'count'
    }
  }
}

function handleAggregateChange(value) {
  if (value !== 'count' && !analysisForm.measure && measureFields.value.length) {
    analysisForm.measure = measureFields.value[0].name
  }
  if (value !== 'count' && !measureFields.value.length) {
    analysisForm.aggregate = 'count'
    ElMessage.warning('当前文件没有可用于求和或平均值的数值字段')
  }
}

function resetAnalysisConfig() {
  analysisForm.aggregate = 'count'
  analysisForm.limit = 15
  analysisForm.sortOrder = 'desc'
  analysisForm.showLabel = true
  chartType.value = 'auto'
  analysisResult.value = {}
  applyAnalysisDefaults()
  nextTick(() => renderAnalysisChart([], []))
  ElMessage.success('分析配置已重置')
}

function downloadAnalysisChart() {
  if (!analysisChart.value) {
    ElMessage.warning('请先生成图表')
    return
  }
  const chart = echarts.getInstanceByDom(analysisChart.value)
  if (!chart) {
    ElMessage.warning('请先生成图表')
    return
  }
  const url = chart.getDataURL({ type: 'png', pixelRatio: 2, backgroundColor: '#ffffff' })
  const link = document.createElement('a')
  link.href = url
  link.download = `analysis-chart-${Date.now()}.png`
  link.click()
}

async function saveAccount() {
  if (!accountForm.nickname?.trim()) {
    ElMessage.warning('显示名称不能为空')
    return
  }
  accountSaving.value = true
  try {
    const account = await api.updateAccount({ nickname: accountForm.nickname.trim() })
    applyAccountPayload(account)
    ElMessage.success('账号资料已保存')
  } catch (e) {
    ElMessage.error(e.message || '保存账号资料失败')
  } finally {
    accountSaving.value = false
  }
}

function resetAccountForm() {
  accountForm.nickname = accountForm.username
  saveAccount()
}

async function changePassword() {
  if (!passwordForm.oldPassword || !passwordForm.newPassword || !passwordForm.confirmPassword) {
    ElMessage.warning('请完整填写密码信息')
    return
  }
  if (passwordForm.newPassword.length < 6) {
    ElMessage.warning('新密码至少 6 位')
    return
  }
  if (passwordForm.newPassword !== passwordForm.confirmPassword) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }
  passwordSaving.value = true
  try {
    const account = await api.changePassword({
      oldPassword: passwordForm.oldPassword,
      newPassword: passwordForm.newPassword
    })
    if (account.token) {
      localStorage.setItem('authToken', account.token)
    }
    applyAccountPayload(account)
    passwordForm.oldPassword = ''
    passwordForm.newPassword = ''
    passwordForm.confirmPassword = ''
    ElMessage.success('密码已更新，请记住新密码')
  } catch (e) {
    ElMessage.error(e.message || '修改密码失败')
  } finally {
    passwordSaving.value = false
  }
}

function openReport(file) {
  selectedFileId.value = file.id
  active.value = 'report'
  report.value = {}
  reportReady.value = false
}

async function exportFile(file) {
  try {
    const task = await api.exportAsync(file.id, 'csv')
    ElMessage.success(`CSV 导出任务已提交：#${task.id}`)
    active.value = 'tasks'
    await loadTasks()
  } catch (e) {
    ElMessage.error(e.message || '提交导出任务失败')
  }
}

async function exportExcelFile(file) {
  try {
    const task = await api.exportAsync(file.id, 'excel')
    ElMessage.success(`Excel 导出任务已提交：#${task.id}`)
    active.value = 'tasks'
    await loadTasks()
  } catch (e) {
    ElMessage.error(e.message || '提交 Excel 导出任务失败')
  }
}

async function exportSelected() {
  if (!selectedFileId.value) {
    ElMessage.warning('请先选择文件')
    return
  }
  try {
    const task = await api.exportAsync(selectedFileId.value, 'csv')
    ElMessage.success(`明细导出任务已提交：#${task.id}`)
    active.value = 'tasks'
    await loadTasks()
  } catch (e) {
    ElMessage.error(e.message || '提交导出任务失败')
  }
}

function handleFileSelection(rows) {
  selectedFileRows.value = rows || []
}

function clearFileSelection() {
  selectedFileRows.value = []
  clearSelectionToken.value += 1
}

function selectedBatchIds() {
  return selectedFileRows.value.map(file => file.id).filter(Boolean)
}

async function batchExportFiles() {
  const ids = selectedBatchIds()
  if (!ids.length) {
    ElMessage.warning('请先勾选需要导出的文件')
    return
  }
  try {
    const task = await api.batchExportAsync(ids)
    ElMessage.success(`批量导出任务已提交：#${task.id}`)
    active.value = 'tasks'
    await loadTasks()
  } catch (e) {
    ElMessage.error(e.message || '提交批量导出任务失败')
  }
}

async function exportAllFiles() {
  const ids = files.value.map(file => file.id).filter(Boolean)
  if (!ids.length) {
    ElMessage.warning('当前没有可导出的文件')
    return
  }
  try {
    const task = await api.batchExportAsync(ids)
    ElMessage.success(`全量导出任务已提交：#${task.id}`)
    active.value = 'tasks'
    await loadTasks()
  } catch (e) {
    ElMessage.error(e.message || '提交全量导出任务失败')
  }
}

async function recalculateStats() {
  try {
    await ElMessageBox.confirm('确定重新计算全部文件统计信息吗？该操作不会删除数据。', '重算统计确认', {
      confirmButtonText: '开始重算',
      cancelButtonText: '取消',
      type: 'warning'
    })
    maintenanceResult.value = await api.recalculateStats()
    await refreshAll()
    await loadHealth()
    ElMessage.success('统计信息已重新计算')
  } catch (e) {
    if (e === 'cancel' || e === 'close') {
      ElMessage.info('已取消重算')
    } else {
      ElMessage.error(e.message || '重算统计失败')
    }
  }
}

async function exportReport() {
  if (!selectedFileId.value) {
    ElMessage.warning('请先选择文件')
    return
  }
  if (!reportReady.value) {
    ElMessage.warning('请先生成报告')
    return
  }
  try {
    const task = await api.exportAsync(selectedFileId.value, 'report')
    ElMessage.success(`报告导出任务已提交：#${task.id}`)
    active.value = 'tasks'
    await loadTasks()
  } catch (e) {
    ElMessage.error(e.message || '提交报告导出任务失败')
  }
}

async function batchDeleteFiles() {
  const ids = selectedBatchIds()
  if (!ids.length) {
    ElMessage.warning('请先勾选需要删除的文件')
    return
  }
  try {
    await ElMessageBox.confirm(`确定批量删除已选择的 ${ids.length} 个文件吗？相关数据也会一起移除。`, '批量删除确认', {
      confirmButtonText: '批量删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await api.batchDeleteFiles(ids)
    ElMessage.success(`已删除 ${ids.length} 个文件`)
    if (selectedFileId.value && ids.includes(selectedFileId.value)) {
      selectedFileId.value = null
      preview.value = { headers: [], rows: [], total: 0 }
      profile.value = { fields: [] }
      report.value = {}
      reportReady.value = false
      analysisResult.value = {}
    }
    clearFileSelection()
    await refreshAll()
  } catch (e) {
    if (e === 'cancel' || e === 'close') {
      ElMessage.info('已取消批量删除')
    } else {
      ElMessage.error(e.message || '批量删除失败')
    }
  }
}

async function deleteFile(file) {
  try {
    await ElMessageBox.confirm(`确定删除「${file.fileName}」吗？删除后相关数据也会移除。`, '删除确认', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await api.deleteFile(file.id)
    ElMessage.success('删除成功')
    if (selectedFileId.value === file.id) {
      selectedFileId.value = null
      preview.value = { headers: [], rows: [], total: 0 }
      profile.value = { fields: [] }
      report.value = {}
      reportReady.value = false
      analysisResult.value = {}
    }
    await refreshAll()
  } catch (e) {
    if (e === 'cancel' || e === 'close') {
      ElMessage.info('已取消删除')
    } else {
      ElMessage.error(e.message || '删除失败')
    }
  }
}

function renderDashboardCharts() {
  if (!dashboard.value) return
  renderFileTypePortfolio(fileTypeChart.value)
  renderQualityScorePanel(qualityChart.value)
  renderLine(trendChart.value, dashboard.value.trendChart || [])
  renderDataPerformanceRadar(fieldChart.value)
}

function renderFileTypePortfolio(el) {
  if (!el) return
  const chart = getChart(el)
  const labels = dashboard.value.fileTypeChart?.labels || []
  const values = dashboard.value.fileTypeChart?.values || []
  const total = values.reduce((sum, value) => sum + Number(value || 0), 0)
  if (!values.length || total === 0) {
    chart.setOption(emptyChartOption(), true)
    return
  }
  const rows = labels
    .map((name, index) => ({ name, value: Number(values[index] || 0) }))
    .filter(item => item.value > 0)
    .sort((a, b) => b.value - a.value)
    .slice(0, 6)
  const maxValue = Math.max(...rows.map(item => item.value), 1)
  const colors = [
    ['#1677ff', '#69a7ff'],
    ['#12b76a', '#6ce9a6'],
    ['#f79009', '#ffd27a'],
    ['#7c3aed', '#b79cff'],
    ['#f04438', '#ff9a92'],
    ['#06aed4', '#7bdff2']
  ]
  chart.setOption({
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      formatter: params => {
        const item = params?.[0]
        if (!item) return ''
        const percent = Math.round(Number(item.value || 0) * 100 / total)
        return `${item.name}<br/>${item.value} 个文件 · ${percent}%`
      }
    },
    graphic: [
      {
        type: 'text',
        left: 2,
        top: 0,
        style: {
          text: `${total}`,
          fill: '#0f172a',
          fontSize: 28,
          fontWeight: 800
        }
      },
      {
        type: 'text',
        left: 2,
        top: 36,
        style: {
          text: '当前入库文件',
          fill: '#667085',
          fontSize: 12
        }
      }
    ],
    grid: { left: 72, right: 76, top: 72, bottom: 18 },
    xAxis: {
      type: 'value',
      max: maxValue,
      show: false
    },
    yAxis: {
      type: 'category',
      inverse: true,
      data: rows.map(item => item.name),
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: {
        color: '#475467',
        fontSize: 12,
        width: 64,
        overflow: 'truncate'
      }
    },
    series: [{
      name: '文件格式',
      type: 'bar',
      barWidth: 14,
      showBackground: true,
      backgroundStyle: { color: '#eef3fb', borderRadius: 8 },
      itemStyle: {
        borderRadius: 8,
        color: params => {
          const [start, end] = colors[params.dataIndex % colors.length]
          return {
            type: 'linear',
            x: 0,
            y: 0,
            x2: 1,
            y2: 0,
            colorStops: [
              { offset: 0, color: start },
              { offset: 1, color: end }
            ]
          }
        }
      },
      label: {
        show: true,
        position: 'right',
        color: '#344054',
        fontSize: 12,
        formatter: params => {
          const percent = Math.round(Number(params.value || 0) * 100 / total)
          return `${params.value} · ${percent}%`
        }
      },
      data: rows.map(item => item.value)
    }]
  }, true)
}

function renderQualityScorePanel(el) {
  if (!el) return
  const chart = getChart(el)
  const items = dashboard.value.qualityChart || []
  const pick = keyword => Number(items.find(item => item.name?.includes(keyword))?.value || 0)
  const complete = pick('完整')
  const missing = pick('缺失')
  const duplicate = pick('重复')
  const total = complete + missing + duplicate
  const score = total ? clampPercent((complete * 100 - duplicate * 8) / total) : 100
  const completeRate = total ? Math.round(complete * 100 / total) : 100
  const missingRate = total ? Math.round(missing * 100 / total) : 0
  const duplicateRate = total ? Math.round(duplicate * 100 / total) : 0
  const statusText = score >= 85 ? '质量良好' : score >= 65 ? '需要关注' : '风险较高'
  const statusColor = score >= 85 ? '#12b76a' : score >= 65 ? '#f79009' : '#f04438'
  const rows = [
    { name: '完整', value: complete, rate: completeRate, color: '#1677ff' },
    { name: '缺失', value: missing, rate: missingRate, color: '#f79009' },
    { name: '重复', value: duplicate, rate: duplicateRate, color: '#f04438' }
  ]
  chart.setOption({
    color: rows.map(item => item.color),
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      formatter: () => rows.map(item => `${item.name}数据：${item.value}（${item.rate}%）`).join('<br/>')
    },
    graphic: [
      {
        type: 'text',
        left: 2,
        top: 0,
        style: {
          text: `${Math.round(score)}分`,
          fill: '#0f172a',
          fontSize: 30,
          fontWeight: 800
        }
      },
      {
        type: 'text',
        left: 2,
        top: 38,
        style: {
          text: statusText,
          fill: statusColor,
          fontSize: 13,
          fontWeight: 700
        }
      },
      {
        type: 'text',
        right: 2,
        top: 7,
        style: {
          text: `完整率 ${completeRate}%`,
          fill: '#344054',
          fontSize: 13,
          fontWeight: 700
        }
      },
      {
        type: 'text',
        right: 2,
        top: 37,
        style: {
          text: `缺失 ${missingRate}% · 重复 ${duplicateRate}%`,
          fill: '#667085',
          fontSize: 12
        }
      }
    ],
    legend: {
      bottom: 6,
      left: 'center',
      itemWidth: 10,
      itemHeight: 10,
      itemGap: 18,
      textStyle: { color: '#4b5563', fontSize: 12 }
    },
    grid: { left: 18, right: 18, top: 104, bottom: 56 },
    xAxis: { type: 'value', max: total || 1, show: false },
    yAxis: {
      type: 'category',
      data: ['质量结构'],
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { show: false }
    },
    series: rows.map((item, index) => ({
      name: `${item.name}数据`,
      type: 'bar',
      stack: 'quality',
      barWidth: 24,
      itemStyle: {
        color: item.color,
        borderRadius: index === 0
          ? [12, 0, 0, 12]
          : index === rows.length - 1
            ? [0, 12, 12, 0]
            : 0
      },
      label: {
        show: item.rate >= 8,
        position: 'inside',
        color: '#fff',
        fontWeight: 700,
        formatter: `${item.rate}%`
      },
      data: [item.value]
    }))
  }, true)
}

function renderDataPerformanceRadar(el) {
  if (!el) return
  const chart = getChart(el)
  const fileTotal = Number(dashboard.value.fileTotal || 0)
  const rowTotal = Number(dashboard.value.rowTotal || 0)
  const abnormalTotal = Number(dashboard.value.abnormalTotal || 0)
  const todayUpload = Number(dashboard.value.todayUpload || 0)
  const typeCount = Number((dashboard.value.fileTypeChart?.labels || []).length)
  const completeRate = rowTotal > 0 ? Math.max(0, 100 - abnormalTotal * 100 / rowTotal) : 100
  const values = [
    clampPercent(fileTotal * 12),
    clampPercent(rowTotal / 250),
    clampPercent(completeRate),
    clampPercent(todayUpload * 25),
    clampPercent(typeCount * 28)
  ]
  chart.setOption({
    color: ['#1677ff'],
    tooltip: { trigger: 'item' },
    radar: {
      center: ['50%', '52%'],
      radius: '68%',
      splitNumber: 4,
      axisName: { color: '#475467', fontSize: 12 },
      splitLine: { lineStyle: { color: '#e4eaf3' } },
      splitArea: { areaStyle: { color: ['#f8fbff', '#ffffff'] } },
      axisLine: { lineStyle: { color: '#d9e2ef' } },
      indicator: [
        { name: '文件规模', max: 100 },
        { name: '数据体量', max: 100 },
        { name: '完整度', max: 100 },
        { name: '今日活跃', max: 100 },
        { name: '类型覆盖', max: 100 }
      ]
    },
    series: [{
      name: '数据表现',
      type: 'radar',
      symbolSize: 5,
      areaStyle: { color: 'rgba(22,119,255,.18)' },
      lineStyle: { width: 3 },
      data: [{ value: values, name: '平台表现' }]
    }]
  })
}

function renderAnalysisChart(labels, values) {
  if (!analysisChart.value) return
  const chart = getChart(analysisChart.value)
  if (!values?.length) {
    chart.setOption(emptyChartOption(), true)
    return
  }
  const resolvedChartType = resolveAnalysisChartType(labels, values)
  const common = {
    color: ['#1677ff', '#34c759', '#f7b500', '#8b5cf6', '#ff6b6b'],
    tooltip: { trigger: resolvedChartType === 'pie' ? 'item' : 'axis' }
  }
  if (resolvedChartType === 'pie') {
    chart.setOption({
      ...common,
      legend: { bottom: 0, left: 'center', itemWidth: 10, itemHeight: 10, textStyle: { color: '#4b5563' } },
      series: [{
        name: '分析结果',
        type: 'pie',
        radius: ['38%', '65%'],
        center: ['50%', '43%'],
        label: { show: analysisForm.showLabel, formatter: '{b}: {d}%', color: '#334155' },
        data: labels.map((name, index) => ({ name, value: values[index] || 0 }))
      }]
    }, true)
    return
  }
  if (resolvedChartType === 'horizontalBar') {
    chart.setOption({
      ...common,
      grid: { left: 92, right: 42, top: 36, bottom: labels.length > 12 ? 56 : 30 },
      dataZoom: labels.length > 12 ? [
        { type: 'inside', yAxisIndex: 0, start: 0, end: Math.max(35, Math.floor(1200 / labels.length)) },
        { type: 'slider', yAxisIndex: 0, width: 16, right: 10, start: 0, end: Math.max(35, Math.floor(1200 / labels.length)) }
      ] : [],
      xAxis: { type: 'value' },
      yAxis: {
        type: 'category',
        data: labels,
        axisLabel: { width: 82, overflow: 'truncate', formatter: formatAxisLabel }
      },
      series: [{
        name: '分析结果',
        type: 'bar',
        data: values,
        label: { show: analysisForm.showLabel, position: 'right' },
        barWidth: 18,
        itemStyle: { color: '#1677ff', borderRadius: [0, 6, 6, 0] }
      }]
    }, true)
    return
  }
  chart.setOption({
    ...common,
    grid: { left: 58, right: 28, top: 42, bottom: 72 },
    dataZoom: labels.length > 10 ? [
      { type: 'inside', start: 0, end: Math.max(35, Math.floor(1000 / labels.length)) },
      { type: 'slider', height: 18, bottom: 12, start: 0, end: Math.max(35, Math.floor(1000 / labels.length)) }
    ] : [],
    xAxis: {
      type: 'category',
      data: labels,
      axisLabel: {
        interval: 0,
        rotate: labels.length > 8 ? 32 : 0,
        width: 90,
        overflow: 'truncate',
        formatter: formatAxisLabel
      }
    },
    yAxis: {
      type: 'value',
      axisLabel: {
        color: '#5b667a',
        formatter: value => Number(value).toLocaleString()
      }
    },
    series: [{
      name: '分析结果',
      type: resolvedChartType,
      smooth: resolvedChartType === 'line',
      data: values,
      label: { show: analysisForm.showLabel, position: 'top' },
      barWidth: 34,
      areaStyle: resolvedChartType === 'line' ? { color: 'rgba(22,119,255,.12)' } : undefined,
      itemStyle: { color: '#1677ff', borderRadius: resolvedChartType === 'bar' ? [6, 6, 0, 0] : 0 }
    }]
  }, true)
}

function resolveAnalysisChartType(labels, values) {
  if (chartType.value !== 'auto') {
    return chartType.value
  }
  return recommendAnalysisChartType(labels, values)
}

function chartTypeLabel(type) {
  if (type === 'horizontalBar') return '横向条形'
  if (type === 'line') return '折线图'
  if (type === 'pie') return '饼图'
  if (type === 'auto') return '智能推荐'
  return '柱状图'
}

function recommendAnalysisChartType(labels, values) {
  const safeLabels = labels || []
  const count = safeLabels.length
  if (count <= 0) return 'bar'
  const maxLabelLength = Math.max(...safeLabels.map(label => String(label || '').length))
  const hasOtherGroup = safeLabels.some(label => String(label || '') === '其他')
  const dateLikeLabels = safeLabels.filter(label => isDateLikeLabel(label)).length
  const dimensionName = String(analysisForm.dimension || '').toLowerCase()
  const dateDimension = /日期|时间|月份|年份|date|time|month|year/.test(dimensionName)
  if (hasOtherGroup && count > 8) return 'horizontalBar'
  if ((dateDimension || dateLikeLabels >= Math.max(2, Math.ceil(count * 0.55))) && count >= 3) return 'line'
  if (count <= 6 && !hasDominantValue(values)) return 'pie'
  if (count > 10 || maxLabelLength > 8) return 'horizontalBar'
  return 'bar'
}

function isDateLikeLabel(label) {
  const value = String(label || '').trim()
  return /^\d{4}[-/.年]\d{1,2}([-/月.]\d{1,2})?/.test(value) || /^\d{1,2}[-/]\d{1,2}$/.test(value)
}

function hasDominantValue(values) {
  const numbers = (values || []).map(value => Number(value || 0)).filter(value => value > 0)
  if (!numbers.length) return false
  const total = numbers.reduce((sum, value) => sum + value, 0)
  const max = Math.max(...numbers)
  return total > 0 && max / total > 0.72
}

function renderPie(el, labels, values, colors) {
  if (!el) return
  const chart = getChart(el)
  if (!values?.length) {
    chart.setOption(emptyChartOption(), true)
    return
  }
  chart.setOption({
    color: colors,
    tooltip: { trigger: 'item' },
    legend: {
      bottom: 0,
      left: 'center',
      itemWidth: 10,
      itemHeight: 10,
      itemGap: 16,
      textStyle: { color: '#4b5563', fontSize: 12 }
    },
    series: [{
      type: 'pie',
      radius: ['48%', '72%'],
      center: ['50%', '45%'],
      label: { show: false },
      labelLine: { show: false },
      data: labels.map((name, i) => ({ name, value: values[i] || 0 }))
    }]
  })
}

function renderDonut(el, data) {
  if (!el) return
  const chart = getChart(el)
  if (!data?.length) {
    chart.setOption(emptyChartOption(), true)
    return
  }
  chart.setOption({
    color: ['#1677ff', '#34c759', '#ff6b6b'],
    tooltip: { trigger: 'item' },
    legend: {
      bottom: 0,
      left: 'center',
      itemWidth: 10,
      itemHeight: 10,
      itemGap: 12,
      textStyle: { color: '#4b5563', fontSize: 12 }
    },
    series: [{
      type: 'pie',
      radius: ['50%', '72%'],
      center: ['50%', '45%'],
      label: { show: false },
      labelLine: { show: false },
      data
    }]
  })
}

function renderLine(el, rows) {
  if (!el) return
  const chart = getChart(el)
  if (!rows?.length) {
    chart.setOption(emptyChartOption(), true)
    return
  }
  chart.setOption({
    grid: { left: 10, right: 18, top: 32, bottom: 36, containLabel: true },
    tooltip: { trigger: 'axis' },
    xAxis: { type: 'category', data: rows.map(i => i.date), boundaryGap: false },
    yAxis: {
      type: 'value',
      axisLabel: {
        color: '#5b667a',
        formatter: value => Number(value).toLocaleString()
      }
    },
    series: [{ name: '数据行数', type: 'line', smooth: true, data: rows.map(i => i.value), areaStyle: { color: 'rgba(22,119,255,.12)' }, lineStyle: { width: 3 }, itemStyle: { color: '#1677ff' } }]
  })
}

function renderBar(el, labels, values, name) {
  if (!el) return
  const chart = getChart(el)
  if (!values?.length) {
    chart.setOption(emptyChartOption(), true)
    return
  }
  chart.setOption({
    grid: { left: 42, right: 18, top: 32, bottom: 46 },
    tooltip: { trigger: 'axis' },
    xAxis: {
      type: 'category',
      data: labels,
      axisLabel: {
        interval: 0,
        hideOverlap: true,
        color: '#5b667a',
        fontSize: 11,
        width: 58,
        overflow: 'truncate',
        formatter: formatAxisLabel
      }
    },
    yAxis: {
      type: 'value',
      axisLabel: {
        color: '#5b667a',
        formatter: value => Number(value).toLocaleString()
      }
    },
    series: [{ name, type: 'bar', data: values, barWidth: 34, itemStyle: { color: '#1677ff', borderRadius: [6, 6, 0, 0] } }]
  })
}

function renderHorizontalBar(el, labels, values, name) {
  if (!el) return
  const chart = getChart(el)
  if (!values?.length) {
    chart.setOption(emptyChartOption(), true)
    return
  }
  const pairs = labels.map((label, index) => ({ label, value: values[index] ?? 0 }))
  pairs.sort((a, b) => Number(a.value || 0) - Number(b.value || 0))
  chart.setOption({
    grid: { left: 92, right: 28, top: 28, bottom: 28 },
    tooltip: { trigger: 'axis' },
    xAxis: { type: 'value' },
    yAxis: {
      type: 'category',
      data: pairs.map(item => item.label),
      axisLabel: {
        color: '#5b667a',
        fontSize: 11,
        width: 76,
        overflow: 'truncate',
        formatter: formatAxisLabel
      }
    },
    series: [{
      name,
      type: 'bar',
      data: pairs.map(item => item.value),
      barMaxWidth: 20,
      itemStyle: { color: '#1677ff', borderRadius: [0, 6, 6, 0] },
      label: { show: true, position: 'right', color: '#475467', fontSize: 11 }
    }]
  })
}

function getChart(el) {
  return echarts.getInstanceByDom(el) || echarts.init(el)
}

function chartElements() {
  return [
    fileTypeChart.value,
    qualityChart.value,
    trendChart.value,
    fieldChart.value,
    analysisChart.value,
  ].filter(Boolean)
}

function resizeCharts() {
  chartElements().forEach(el => echarts.getInstanceByDom(el)?.resize())
}

function disposeCharts() {
  chartElements().forEach(el => echarts.getInstanceByDom(el)?.dispose())
}

function emptyChartOption() {
  return {
    title: {
      text: '暂无数据',
      left: 'center',
      top: 'middle',
      textStyle: { color: '#98a2b3', fontSize: 14, fontWeight: 400 }
    },
    xAxis: { show: false },
    yAxis: { show: false },
    series: []
  }
}

function formatAxisLabel(value) {
  const text = String(value)
  if (/^[\u4e00-\u9fa5]+数据$/.test(text) && text.length <= 5) {
    return text.replace('数据', '')
  }
  return text.length > 8 ? `${text.slice(0, 8)}...` : text
}

watch(keyword, () => {
  if (!isLoggedIn.value) return
  if (searchTimer) clearTimeout(searchTimer)
  searchTimer = setTimeout(() => {
    loadFiles().catch(e => ElMessage.error(e.message || '搜索文件失败'))
  }, 300)
})

onMounted(async () => {
  if (isLoggedIn.value) {
    await loadCurrentAccount()
    await refreshAll()
    await loadHealth()
    await loadTasks()
    startTaskPolling()
  }
  window.addEventListener('resize', resizeCharts)
})

onUnmounted(() => {
  if (searchTimer) clearTimeout(searchTimer)
  if (taskTimer) clearInterval(taskTimer)
  window.removeEventListener('resize', resizeCharts)
  disposeCharts()
})
</script>
