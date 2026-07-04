<template>
  <div class="toolbar-select">
    <span>选择文件</span>
    <el-select :model-value="modelValue" placeholder="请选择文件" @update:model-value="handleChange">
      <el-option v-for="file in files" :key="file.id" :label="file.fileName" :value="file.id" />
    </el-select>
  </div>
</template>

<script setup>
const props = defineProps({
  modelValue: [Number, String],
  files: {
    type: Array,
    default: () => []
  }
})

const emit = defineEmits(['update:modelValue', 'change'])

function handleChange(value) {
  emit('update:modelValue', value)
  emit('change', value)
}
</script>
