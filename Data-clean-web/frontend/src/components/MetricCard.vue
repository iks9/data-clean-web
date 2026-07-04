<template>
  <div class="metric-card">
    <div :class="['metric-icon', type]">
      <el-icon><component :is="icons[icon]" /></el-icon>
    </div>
    <div>
      <p>{{ title }}</p>
      <h3>{{ value }}</h3>
      <span>{{ desc }}</span>
    </div>
  </div>
</template>

<script setup>
import { Coin, FolderOpened, UploadFilled, WarningFilled } from '@element-plus/icons-vue'

defineProps({
  title: String,
  value: [String, Number],
  desc: String,
  type: String,
  icon: String
})

const icons = {
  Coin,
  FolderOpened,
  UploadFilled,
  WarningFilled
}
</script>
