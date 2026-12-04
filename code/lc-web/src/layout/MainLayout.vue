<template>
  <div class="layout">
    <aside class="sidebar" :class="{ collapsed }">
      <div class="logo">
        <span class="mark">LC</span>
        <span v-show="!collapsed" class="name">低代码平台</span>
      </div>

      <el-scrollbar class="menu-scroll">
        <el-menu
          :default-active="activePath"
          :collapse="collapsed"
          :collapse-transition="false"
          background-color="#1d2129"
          text-color="#c9cdd4"
          active-text-color="#ffffff"
          router
        >
          <template v-for="dir in menus" :key="dir.id">
            <el-sub-menu v-if="dir.children && dir.children.length" :index="dir.path || String(dir.id)">
              <template #title>
                <el-icon><component :is="iconOf(dir.icon)" /></el-icon>
                <span>{{ dir.name }}</span>
              </template>
              <el-menu-item v-for="item in dir.children" :key="item.id" :index="item.path">
                {{ item.name }}
              </el-menu-item>
            </el-sub-menu>
            <el-menu-item v-else :index="dir.path">
              <el-icon><component :is="iconOf(dir.icon)" /></el-icon>
              <span>{{ dir.name }}</span>
            </el-menu-item>
          </template>
        </el-menu>
      </el-scrollbar>
    </aside>

    <div class="main">
      <header class="topbar">
        <div class="left">
          <el-icon class="collapse-btn" @click="collapsed = !collapsed">
            <Fold v-if="!collapsed" />
            <Expand v-else />
          </el-icon>
          <span class="crumb">{{ currentTitle }}</span>
        </div>
        <div class="right">
          <span class="dept">{{ store.user?.deptName }}</span>
          <el-dropdown @command="onCommand">
            <span class="user">
              <el-avatar :size="28">{{ store.user?.displayName?.slice(0, 1) }}</el-avatar>
              <span class="uname">{{ store.user?.displayName }}</span>
              <el-icon><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main class="content">
        <router-view />
      </main>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { Fold, Expand, ArrowDown } from '@element-plus/icons-vue'
import { useUserStore } from '@/store/user'

const route = useRoute()
const router = useRouter()
const store = useUserStore()
const collapsed = ref(false)

const menus = computed(() => store.menus)
const activePath = computed(() => route.path)
const currentTitle = computed(() => (route.meta.title && route.meta.title !== '页面' ? (route.meta.title as string) : store.pageTitle) || (route.meta.title as string) || '工作台')

function iconOf(name?: string): string {
  const fallback = 'Menu'
  return name && name.length > 0 ? name : fallback
}

async function onCommand(command: string) {
  if (command !== 'logout') return
  await ElMessageBox.confirm('确认退出登录？', '提示', { type: 'warning' })
  await store.logout()
  router.replace('/login')
}

onMounted(async () => {
  if (!store.user) {
    await store.loadProfile()
  }
  if (!store.menus.length) {
    await store.loadMenus()
  }
})
</script>

<style scoped lang="scss">
.layout {
  display: flex;
  height: 100%;
}

.sidebar {
  width: 220px;
  background: #1d2129;
  display: flex;
  flex-direction: column;
  transition: width 0.2s;

  &.collapsed {
    width: 64px;
  }

  .logo {
    height: 56px;
    display: flex;
    align-items: center;
    gap: 10px;
    padding: 0 16px;
    color: #fff;
    border-bottom: 1px solid rgba(255, 255, 255, 0.06);

    .mark {
      width: 30px;
      height: 30px;
      border-radius: 8px;
      background: #2563eb;
      display: flex;
      align-items: center;
      justify-content: center;
      font-size: 13px;
      font-weight: 700;
    }

    .name {
      font-size: 15px;
      font-weight: 600;
      white-space: nowrap;
    }
  }

  .menu-scroll {
    flex: 1;
  }

  :deep(.el-menu) {
    border-right: none;
  }
}

.main {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.topbar {
  height: 56px;
  background: #fff;
  border-bottom: 1px solid #e5e7eb;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 20px;

  .left {
    display: flex;
    align-items: center;
    gap: 14px;

    .collapse-btn {
      cursor: pointer;
      font-size: 18px;
      color: #646a73;
    }

    .crumb {
      font-size: 15px;
      font-weight: 500;
    }
  }

  .right {
    display: flex;
    align-items: center;
    gap: 18px;

    .dept {
      color: #8f959e;
      font-size: 13px;
    }

    .user {
      display: flex;
      align-items: center;
      gap: 8px;
      cursor: pointer;
      outline: none;

      .uname {
        font-size: 14px;
      }
    }
  }
}

.content {
  flex: 1;
  overflow: auto;
  padding: 20px;
}
</style>