<template>
  <div class="page-card">
    <div class="head">
      <h2>{{ title }}</h2>
      <el-tag size="small" effect="plain" type="info">未开发</el-tag>
    </div>
    <p class="text-sub">
      该页面属于后续里程碑，路由与菜单已就绪，等待对应服务上线后接入。
    </p>
    <el-empty description="功能开发中" />
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const title = computed(() => (route.meta.title as string) || '功能页面')
</script>

<style scoped lang="scss">
.head {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 8px;

  h2 {
    margin: 0;
    font-size: 18px;
  }
}

p {
  margin: 0 0 12px;
  font-size: 13px;
}
</style>