<template>
  <el-table ref="tableRef" :data="files" row-key="id" border class="file-table" @selection-change="$emit('selection-change', $event)">
    <el-table-column type="selection" width="48" reserve-selection />
    <el-table-column prop="fileName" label="文件名" min-width="220" />
    <el-table-column prop="fileType" label="类型" width="100">
      <template #default="{ row }">
        <span :class="['type-badge', row.fileType === 'Excel' ? 'excel' : 'csv']">{{ row.fileType }}</span>
      </template>
    </el-table-column>
    <el-table-column prop="rowCount" label="行数" width="120" />
    <el-table-column prop="fieldCount" label="字段" width="90" />
    <el-table-column prop="missingCells" label="缺失" width="90" />
    <el-table-column label="业务信息" min-width="220">
      <template #default="{ row }">
        <div class="file-meta-cell">
          <b>{{ row.businessCategory || '未分类' }}</b>
          <span>{{ row.businessSource || '未标来源' }}</span>
          <em v-if="row.tags">{{ row.tags }}</em>
        </div>
      </template>
    </el-table-column>
    <el-table-column prop="status" label="状态" width="120">
      <template #default="{ row }"><span class="status-dot"></span>{{ displayFileStatus(row.status) }}</template>
    </el-table-column>
    <el-table-column prop="uploadTime" label="上传时间" min-width="190" />
    <el-table-column label="操作" width="320" fixed="right">
      <template #default="{ row }">
        <el-button link type="primary" @click="$emit('preview', row)">预览</el-button>
        <el-button link type="primary" @click="$emit('analysis', row)">分析</el-button>
        <el-button link type="primary" @click="$emit('report', row)">报告</el-button>
        <el-button link type="primary" @click="$emit('export', row)">导出</el-button>
        <el-button link type="primary" @click="$emit('export-excel', row)">Excel</el-button>
        <el-button link type="danger" @click="$emit('delete', row)">删除</el-button>
      </template>
    </el-table-column>
  </el-table>
</template>

<script setup>
import { ref, watch } from 'vue'

const props = defineProps({
  files: {
    type: Array,
    default: () => []
  },
  clearSelectionToken: {
    type: Number,
    default: 0
  }
})

const tableRef = ref(null)

function displayFileStatus(status) {
  if (status === '处理完成') return '已入库'
  return status || '已入库'
}

watch(() => props.clearSelectionToken, () => {
  tableRef.value?.clearSelection()
})

defineEmits(['preview', 'analysis', 'report', 'export', 'export-excel', 'delete', 'selection-change'])
</script>
