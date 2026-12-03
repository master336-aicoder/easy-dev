<template>
  <div>
    <div class="page-card welcome">
      <div class="text">
        <h2>你好，{{ store.user?.displayName }}</h2>
        <p class="text-sub">
          {{ today }} · {{ store.user?.deptName }} · 角色 {{ store.user?.roles?.join('、') }}
        </p>
      </div>
      <el-tag type="success" effect="plain">M0 骨架已就绪</el-tag>
    </div>

    <div class="row g-3 mt-1">
      <div class="col-12 col-md-6 col-xl-3" v-for="card in cards" :key="card.title">
        <div class="page-card stat">
          <div class="label">{{ card.title }}</div>
          <div class="value">{{ card.value }}</div>
          <div class="text-sub note">{{ card.note }}</div>
        </div>
      </div>
    </div>

    <div class="page-card mt-3">
      <h3>当前阶段</h3>
      <el-steps :active="1" align-center finish-status="success">
        <el-step title="M0 骨架" description="工程可构建、登录链路通" />
        <el-step title="M1 底座" description="组织、用户、权限、字典" />
        <el-step title="M2 建模" description="实体、字段、视图、动态渲染" />
        <el-step title="M3 流程" description="设计器、待办、会签退回" />
      </el-steps>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useUserStore } from '@/store/user'

const store = useUserStore()

const today = computed(() =>
  new Date().toLocaleDateString('zh-CN', { year: 'numeric', month: 'long', day: 'numeric', weekday: 'long' })
)

const cards = computed(() => [
  { title: '需求基线', value: '251', note: '18 个域，P0 91 条' },
  { title: '已上线服务', value: '2', note: '网关 8088 / 基础服务 9101' },
  { title: '当前里程碑', value: 'M0', note: '骨架完成，进入 M1' },
  { title: '可访问菜单', value: String(store.menus.length), note: '按角色动态下发' }
])
</script>

<style scoped lang="scss">
.welcome {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;

  h2 {
    margin: 0 0 6px;
    font-size: 20px;
  }

  p {
    margin: 0;
    font-size: 13px;
  }
}

.stat {
  .label {
    color: #646a73;
    font-size: 13px;
  }

  .value {
    font-size: 28px;
    font-weight: 600;
    margin: 8px 0 4px;
  }

  .note {
    font-size: 12px;
  }
}

h3 {
  font-size: 15px;
  margin: 0 0 20px;
}
</style>