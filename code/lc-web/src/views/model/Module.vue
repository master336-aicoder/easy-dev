<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">
          <el-button link type="primary" class="back" @click="goBack">应用管理</el-button>
          <span class="sep">/</span>
          {{ appName || '模块管理' }}
        </h2>
        <p class="page-desc">模块是应用内的分组，支持多级；模块下再建实体与页面</p>
      </div>
      <div class="page-actions">
        <el-button @click="load">刷新</el-button>
        <el-button type="primary" @click="openCreate(null)">
          <el-icon><Plus /></el-icon> 新增根模块
        </el-button>
      </div>
    </div>

    <el-alert v-if="!appId" type="warning" :closable="false" show-icon
              title="请从「应用管理」选择一个应用后再进入模块管理" />

    <div v-else class="split">
      <el-card shadow="never" class="tree-card">
        <template #header>
          <div class="card-head">
            <span>模块树</span>
            <el-tag size="small" type="info">{{ total }} 个模块</el-tag>
          </div>
        </template>
        <el-tree
          v-loading="loading"
          :data="tree"
          node-key="id"
          default-expand-all
          highlight-current
          :expand-on-click-node="false"
          :props="{ label: 'name', children: 'children' }"
          @node-click="selectNode"
        >
          <template #default="{ data }">
            <span class="tree-row">
              <span class="tree-label">
                {{ data.name }}
                <em class="code">{{ data.code }}</em>
                <el-tag v-if="data.status === 0" size="small" type="info">停用</el-tag>
              </span>
              <span class="tree-ops">
                <el-button link size="small" @click.stop="openCreate(data)">子模块</el-button>
                <el-button link size="small" type="primary" @click.stop="openEdit(data)">编辑</el-button>
                <el-button link size="small" type="danger" @click.stop="remove(data)">删除</el-button>
              </span>
            </span>
          </template>
        </el-tree>
        <el-empty v-if="!loading && tree.length === 0" description="还没有模块" :image-size="70" />
      </el-card>

      <el-card shadow="never" class="detail-card">
        <template #header>
          <div class="card-head">
            <span>模块详情</span>
          </div>
        </template>
        <el-empty v-if="!current" description="在左侧选择一个模块查看详情" />
        <el-descriptions v-else :column="1" border>
          <el-descriptions-item label="模块名称">{{ current.name }}</el-descriptions-item>
          <el-descriptions-item label="模块编码">{{ current.code }}</el-descriptions-item>
          <el-descriptions-item label="上级模块">{{ parentName }}</el-descriptions-item>
          <el-descriptions-item label="实体数量">{{ current.entityCount }}</el-descriptions-item>
          <el-descriptions-item label="排序">{{ current.sort }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="current.status === 1 ? 'success' : 'info'" size="small">
              {{ current.status === 1 ? '启用' : '停用' }}
            </el-tag>
          </el-descriptions-item>
        </el-descriptions>
        <div v-if="current" class="hint">
          <p>实体建模在下一批接入，入口为左侧「实体」页面。</p>
          <el-button type="primary" plain @click="gotoEntity">查看该模块的实体</el-button>
        </div>
      </el-card>
    </div>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑模块' : '新增模块'" width="520px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="92px">
        <el-form-item label="上级模块">
          <el-tree-select
            v-model="form.parentId"
            :data="tree"
            :props="{ label: 'name', children: 'children' }"
            node-key="id"
            check-strictly
            clearable
            placeholder="不选则作为根模块"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="模块编码" prop="code">
          <el-input v-model="form.code" placeholder="小写字母开头，如 cust" :disabled="!!form.id" />
        </el-form-item>
        <el-form-item label="模块名称" prop="name">
          <el-input v-model="form.name" placeholder="如 客户档案" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sort" :min="0" :max="9999" />
        </el-form-item>
        <el-form-item v-if="form.id" label="状态">
          <el-switch v-model="form.enabled" active-text="启用" inactive-text="停用" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox, type FormInstance } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { fetchApps } from '@/api/app'
import {
  createModule,
  deleteModule,
  fetchModuleTree,
  updateModule,
  updateModuleStatus,
  type ModuleNode
} from '@/api/module'

const route = useRoute()
const router = useRouter()

const appId = ref(Number(route.query.appId || 0))
const appName = ref('')
const tree = ref<ModuleNode[]>([])
const loading = ref(false)
const saving = ref(false)
const current = ref<ModuleNode | null>(null)
const dialogVisible = ref(false)
const formRef = ref<FormInstance>()

const form = reactive({
  id: 0,
  parentId: 0 as number,
  code: '',
  name: '',
  sort: 0,
  enabled: true
})

const rules = {
  code: [
    { required: true, message: '请输入模块编码', trigger: 'blur' },
    { pattern: /^[a-z][a-z0-9_]{1,40}$/, message: '小写字母开头，可含小写字母、数字、下划线', trigger: 'blur' }
  ],
  name: [{ required: true, message: '请输入模块名称', trigger: 'blur' }]
}

const total = computed(() => {
  let n = 0
  const walk = (list: ModuleNode[]) => {
    list.forEach(item => {
      n++
      if (item.children?.length) walk(item.children)
    })
  }
  walk(tree.value)
  return n
})

const parentName = computed(() => {
  if (!current.value || !current.value.parentId) return '—'
  const found = findNode(tree.value, current.value.parentId)
  return found ? found.name : '—'
})

function findNode(list: ModuleNode[], id: number): ModuleNode | null {
  for (const item of list) {
    if (item.id === id) return item
    const hit = item.children?.length ? findNode(item.children, id) : null
    if (hit) return hit
  }
  return null
}

async function load() {
  if (!appId.value) return
  loading.value = true
  try {
    tree.value = await fetchModuleTree(appId.value)
    if (current.value) {
      current.value = findNode(tree.value, current.value.id)
    }
  } finally {
    loading.value = false
  }
}

async function loadAppName() {
  if (!appId.value) return
  const apps = await fetchApps()
  const app = apps.find(a => a.id === appId.value)
  appName.value = app ? app.name : ''
}

function selectNode(data: ModuleNode) {
  current.value = data
}

function reset() {
  form.id = 0
  form.parentId = 0
  form.code = ''
  form.name = ''
  form.sort = 0
  form.enabled = true
  formRef.value?.clearValidate()
}

function openCreate(parent: ModuleNode | null) {
  reset()
  form.parentId = parent ? parent.id : 0
  form.sort = parent ? (parent.children?.length || 0) : tree.value.length
  dialogVisible.value = true
}

function openEdit(node: ModuleNode) {
  reset()
  form.id = node.id
  form.parentId = node.parentId || 0
  form.code = node.code
  form.name = node.name
  form.sort = node.sort || 0
  form.enabled = node.status === 1
  dialogVisible.value = true
}

async function submit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    const payload = {
      appId: appId.value,
      parentId: form.parentId || 0,
      code: form.code,
      name: form.name,
      sort: form.sort
    }
    if (form.id) {
      await updateModule(form.id, payload)
      await updateModuleStatus(form.id, form.enabled ? 1 : 0)
      ElMessage.success('已保存')
    } else {
      await createModule(payload)
      ElMessage.success('已新增')
    }
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function remove(node: ModuleNode) {
  await ElMessageBox.confirm(`确认删除模块「${node.name}」？`, '提示', { type: 'warning' })
  await deleteModule(node.id)
  ElMessage.success('已删除')
  if (current.value?.id === node.id) current.value = null
  await load()
}

function gotoEntity() {
  router.push({ path: '/design/entity', query: { appId: String(appId.value), moduleId: String(current.value?.id || 0) } })
}

function goBack() {
  router.push('/design/app')
}

onMounted(async () => {
  if (appId.value) {
    await loadAppName()
    await load()
  }
})
</script>

<style scoped>
.back {
  font-size: 15px;
  font-weight: 500;
}

.sep {
  color: #c0c4cc;
  margin: 0 6px;
}

.split {
  display: flex;
  gap: 16px;
  align-items: flex-start;
}

.tree-card {
  width: 400px;
  flex: none;
}

.detail-card {
  flex: 1;
  min-width: 0;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.tree-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
  padding-right: 4px;
}

.tree-label {
  display: flex;
  align-items: center;
  gap: 6px;
  overflow: hidden;
}

.tree-label .code {
  font-style: normal;
  font-size: 12px;
  color: #a8abb2;
}

.tree-ops {
  display: none;
  flex: none;
}

.tree-row:hover .tree-ops {
  display: inline-flex;
}

.hint {
  margin-top: 16px;
  color: #606266;
  font-size: 13px;
}
</style>
