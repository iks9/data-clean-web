<template>
  <div class="panel">
    <div class="panel-title">
      <h3>{{ title }}</h3>
      <slot name="extra" />
    </div>
    <slot />
  </div>
</template>

<script setup>
defineProps({
  title: String
})
</script>
