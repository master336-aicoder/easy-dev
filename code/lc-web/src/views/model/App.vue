<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">应用管理</h2>
        <p class="page-desc">应用是建模的最高组织单元，应用下再建模块、实体、表单与流程</p>
      </div>
      <div class="page-actions">
        <el-input
          v-model="keyword"
          placeholder="搜索编码或名称"
          clearable
          style="width: 220px"
          @keyup.enter="load"
          @clear="load"
        />
        <el-button @click="load">查询</el-button>
        <el-button type="primary" @click="openCreate">
          <el-icon><Plus /></el-icon> 新增应用
        </el-button>
      </div>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column label="应用" min-width="240">
        <template #default="{ row }">
          <div class="app-cell">
            <span class="app-badge">{{ (row.name || '?').slice(0, 1) }}</span>
            <div class="app-meta">
              <span class="app-name">{{ row.name }}</span>
              <span class="app-code">{{ row.code }}</span>
            </div>
          </div>
        </template>
      </el-table-column>
      <el-table-column prop="remark" label="说明" min-width="180" show-overflow-tooltip />
      <el-table-column prop="moduleCount" label="模块" width="80" align="center" />
      <el-table-column prop="entityCount" label="实体" width="80" align="center" />
      <el-table-column prop="sort" label="排序" width="80" align="center" />
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <el-switch
            :model-value="row.status === 1"
            :loading="row._busy"
            @change="(v: boolean) => toggleStatus(row, v)"
          />
        </template>
      </el-table-column>
      <el-table-column label="创建时间" width="170">
        <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="primary" @click="gotoModule(row)">模块</el-button>
          <el-button link type="primary" @click="gotoEntity(row)">实体</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
      <template #empty>
        <el-empty description="还没有应用，先建一个吧" />
      </template>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑应用' : '新增应用'" width="520px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="92px">
        <el-form-item label="应用编码" prop="code">
          <el-input v-model="form.code" placeholder="小写字母开头，如 crm" :disabled="!!form.id" />
        </el-form-item>
        <el-form-item label="应用名称" prop="name">
          <el-input v-model="form.name" placeholder="如 客户管理" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sort" :min="0" :max="9999" />
        </el-form-item>
        <el-form-item label="说明">
          <el-input v-model="form.remark" type="textarea" :rows="3" placeholder="选填" />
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
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox, type FormInstance } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { createApp, deleteApp, fetchApps, updateApp, updateAppStatus, type AppRow } from '@/api/app'

const router = useRouter()
const loading = ref(false)
const saving = ref(false)
const keyword = ref('')
const rows = ref<(AppRow & { _busy?: boolean })[]>([])
const dialogVisible = ref(false)
const formRef = ref<FormInstance>()

const form = reactive({
  id: 0,
  code: '',
  name: '',
  remark: '',
  sort: 0
})

const rules = {
  code: [
    { required: true, message: '请输入应用编码', trigger: 'blur' },
    { pattern: /^[a-z][a-z0-9_]{1,40}$/, message: '小写字母开头，可含小写字母、数字、下划线', trigger: 'blur' }
  ],
  name: [{ required: true, message: '请输入应用名称', trigger: 'blur' }]
}

async function load() {
  loading.value = true
  try {
    rows.value = await fetchApps(keyword.value.trim() || undefined)
  } finally {
    loading.value = false
  }
}

function reset() {
  form.id = 0
  form.code = ''
  form.name = ''
  form.remark = ''
  form.sort = 0
  formRef.value?.clearValidate()
}

function openCreate() {
  reset()
  dialogVisible.value = true
}

function openEdit(row: AppRow) {
  reset()
  form.id = row.id
  form.code = row.code
  form.name = row.name
  form.remark = row.remark || ''
  form.sort = row.sort || 0
  dialogVisible.value = true
}

async function submit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    const payload = { code: form.code, name: form.name, remark: form.remark, sort: form.sort }
    if (form.id) {
      await updateApp(form.id, payload)
      ElMessage.success('已保存')
    } else {
      await createApp(payload)
      ElMessage.success('已新增')
    }
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: AppRow & { _busy?: boolean }, value: boolean) {
  row._busy = true
  try {
    await updateAppStatus(row.id, value ? 1 : 0)
    row.status = value ? 1 : 0
    ElMessage.success(value ? '已启用' : '已停用')
  } finally {
    row._busy = false
  }
}

async function remove(row: AppRow) {
  await ElMessageBox.confirm(`确认删除应用「${row.name}」？`, '提示', { type: 'warning' })
  await deleteApp(row.id)
  ElMessage.success('已删除')
  await load()
}

function gotoModule(row: AppRow) {
  router.push({ path: '/design/module', query: { appId: String(row.id) } })
}

function gotoEntity(row: AppRow) {
  router.push({ path: '/design/entity', query: { appId: String(row.id) } })
}

function formatTime(value: string | null) {
  if (!value) return '—'
  return value.replace('T', ' ').slice(0, 19)
}

onMounted(load)
</script>

<style scoped>
.app-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.app-badge {
  width: 30px;
  height: 30px;
  border-radius: 8px;
  background: linear-gradient(135deg, #409eff, #6f5cf1);
  color: #fff;
  font-size: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex: none;
}

.app-meta {
  display: flex;
  flex-direction: column;
  line-height: 1.35;
}

.app-name {
  font-size: 14px;
  color: #1f2937;
}

.app-code {
  font-size: 12px;
  color: #909399;
}
</style>
