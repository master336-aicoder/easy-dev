<template>
  <div class="page">
    <el-card shadow="never" class="filter-card">
      <div class="toolbar">
        <el-select v-model="appId" placeholder="选择应用" style="width: 220px" @change="onAppChange">
          <el-option v-for="app in apps" :key="app.id" :label="app.name" :value="app.id" />
        </el-select>
        <el-select v-model="entityId" placeholder="选择实体" style="width: 260px" @change="load">
          <el-option
            v-for="ent in entities"
            :key="ent.id"
            :label="`${ent.name}（${ent.code}）`"
            :value="ent.id"
          />
        </el-select>
        <el-input v-model="keyword" placeholder="搜索表单编码/名称" style="width: 220px" clearable @keyup.enter="load" />
        <el-button type="primary" @click="load">查询</el-button>
        <div class="spacer" />
        <el-button type="primary" :disabled="!entityId" @click="openCreate">新建表单</el-button>
      </div>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="rows" border>
        <el-table-column label="表单" min-width="200">
          <template #default="{ row }">
            <div class="cell-main">
              <span class="name">{{ row.name }}</span>
              <span class="code">{{ row.code }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="模式" width="100" align="center">
          <template #default="{ row }">{{ modeLabel(row.mode) }}</template>
        </el-table-column>
        <el-table-column label="版本" width="80" align="center">
          <template #default="{ row }">v{{ row.version }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-switch
              :model-value="row.status === 1"
              :loading="row._busy"
              @change="(v: boolean) => toggleStatus(row, v)"
            />
          </template>
        </el-table-column>
        <el-table-column label="更新时间" width="170">
          <template #default="{ row }">{{ formatTime(row.updatedAt || row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="240" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">设计</el-button>
            <el-button link type="success" @click="openPreview(row)">预览</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <span class="empty">{{ entityId ? '还没有表单，点右上角新建' : '请先选择应用与实体' }}</span>
        </template>
      </el-table>
    </el-card>

    <el-drawer v-model="drawerVisible" :title="form.id ? '设计表单' : '新建表单'" size="1120px">
      <el-form :model="form" label-width="90px">
        <div class="form-row">
          <el-form-item label="表单编码" required>
            <el-input v-model="form.code" :disabled="!!form.id" placeholder="如 customer_form" />
          </el-form-item>
          <el-form-item label="表单名称" required>
            <el-input v-model="form.name" placeholder="如 客户档案表单" />
          </el-form-item>
          <el-form-item label="模式">
            <el-select v-model="form.mode" style="width: 100%">
              <el-option v-for="m in FORM_MODES" :key="m.value" :label="m.label" :value="m.value" />
            </el-select>
          </el-form-item>
        </div>
      </el-form>

      <el-tabs v-model="tab" class="designer">
        <el-tab-pane label="结构配置" name="json">
          <div class="json-bar">
            <span class="hint">FormSchema（JSON），字段必须是实体已有字段</span>
            <el-button size="small" @click="formatJson">格式化</el-button>
            <el-button size="small" @click="resetDefault">按实体字段重置</el-button>
          </div>
          <el-input v-model="schemaText" type="textarea" :rows="22" class="json-input" spellcheck="false" />
          <div v-if="jsonError" class="json-error">{{ jsonError }}</div>
        </el-tab-pane>
        <el-tab-pane label="实时预览" name="preview">
          <div class="preview-box">
            <form-renderer :schema="parsedSchema" :model="previewModel" />
          </div>
        </el-tab-pane>
      </el-tabs>

      <template #footer>
        <el-button @click="drawerVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-drawer>

    <el-drawer v-model="previewVisible" title="表单预览" size="820px">
      <form-renderer :schema="previewSchema" :model="previewModel2" />
      <template #footer>
        <el-button @click="previewVisible = false">关闭</el-button>
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import FormRenderer from '@/components/FormRenderer.vue'
import { fetchApps, type AppRow } from '@/api/app'
import { fetchEntities, type EntityRow } from '@/api/entity'
import {
  FORM_MODES,
  createForm,
  deleteForm,
  fetchForm,
  fetchFormSchema,
  fetchForms,
  updateForm,
  updateFormStatus,
  type FormRow
} from '@/api/form'

const apps = ref<AppRow[]>([])
const appId = ref<number | undefined>()
const entities = ref<EntityRow[]>([])
const entityId = ref<number | undefined>()
const keyword = ref('')
const rows = ref<(FormRow & { _busy?: boolean })[]>([])
const loading = ref(false)

const drawerVisible = ref(false)
const saving = ref(false)
const tab = ref('json')
const schemaText = ref('')
const jsonError = ref('')

const previewVisible = ref(false)
const previewSchema = ref<Record<string, unknown> | null>(null)
const previewModel = ref<Record<string, unknown>>({})
const previewModel2 = ref<Record<string, unknown>>({})

const form = reactive({
  id: 0,
  code: '',
  name: '',
  mode: 'CREATE'
})

const parsedSchema = computed<Record<string, unknown> | null>(() => {
  if (!schemaText.value.trim()) return null
  try {
    const obj = JSON.parse(schemaText.value)
    jsonError.value = ''
    return obj
  } catch (e) {
    jsonError.value = 'JSON 解析失败：' + (e as Error).message
    return null
  }
})

function modeLabel(mode: string) {
  return FORM_MODES.find(m => m.value === mode)?.label || mode
}

function formatTime(value: string | null) {
  if (!value) return '—'
  return String(value).replace('T', ' ').slice(0, 19)
}

async function loadApps() {
  apps.value = await fetchApps()
  if (!appId.value && apps.value.length) {
    appId.value = apps.value[0].id
    await onAppChange()
  }
}

async function onAppChange() {
  entityId.value = undefined
  rows.value = []
  entities.value = appId.value ? await fetchEntities(appId.value) : []
  if (entities.value.length) {
    entityId.value = entities.value[0].id
    await load()
  }
}

async function load() {
  if (!entityId.value) {
    rows.value = []
    return
  }
  loading.value = true
  try {
    rows.value = await fetchForms(entityId.value, keyword.value || undefined)
  } finally {
    loading.value = false
  }
}

async function openCreate() {
  const entity = entities.value.find(e => e.id === entityId.value)
  form.id = 0
  form.code = entity ? `${entity.code}_form` : ''
  form.name = entity ? `${entity.name}表单` : ''
  form.mode = 'CREATE'
  schemaText.value = ''
  jsonError.value = ''
  tab.value = 'json'
  drawerVisible.value = true
  // 让后端按实体字段生成默认 schema：先取一份临时预览
  try {
    const temp = await previewDefaultSchema()
    schemaText.value = temp
  } catch (e) {
    schemaText.value = ''
  }
}

async function previewDefaultSchema() {
  const res = await fetch(`/api/model/entity/${entityId.value}`, {
    headers: { Authorization: `Bearer ${localStorage.getItem('lc_token') || ''}` }
  })
  const json = await res.json()
  const detail = json.data
  const children = (detail.fields || []).map((f: Record<string, unknown>) => ({
    type: componentOf(String(f.dataType || 'STRING')),
    field: f.code,
    label: f.name,
    span: 12,
    props: { placeholder: `请输入${f.name}` },
    validate: [{ required: f.required === 1, message: `${f.name}${f.required === 1 ? '不能为空' : '格式不正确'}` }]
  }))
  return JSON.stringify(
    {
      schemaVersion: '1.0',
      formId: 0,
      code: detail.code,
      entityId: detail.id,
      layout: { type: 'grid', gutter: 16, labelWidth: 120, labelPosition: 'right' },
      children: [{ type: 'group', title: '基本信息', collapsed: false, children }],
      rules: []
    },
    null,
    2
  )
}

function componentOf(dataType: string) {
  switch (dataType.toUpperCase()) {
    case 'TEXT':
      return 'textarea'
    case 'INT':
    case 'BIGINT':
      return 'number'
    case 'DECIMAL':
      return 'amount'
    case 'BOOL':
      return 'switch'
    case 'DATE':
      return 'date'
    case 'DATETIME':
      return 'datetime'
    case 'DICT':
    case 'REF':
      return 'select'
    default:
      return 'input'
  }
}

async function openEdit(row: FormRow) {
  const detail = await fetchForm(row.id)
  form.id = row.id
  form.code = row.code
  form.name = row.name
  form.mode = row.mode
  schemaText.value = detail.schemaJson || ''
  jsonError.value = ''
  tab.value = 'json'
  drawerVisible.value = true
}

async function openPreview(row: FormRow) {
  const text = await fetchFormSchema(row.id)
  try {
    previewSchema.value = JSON.parse(text || '{}')
  } catch (e) {
    previewSchema.value = null
  }
  previewModel2.value = {}
  previewVisible.value = true
}

function formatJson() {
  if (!parsedSchema.value) return
  schemaText.value = JSON.stringify(parsedSchema.value, null, 2)
}

async function resetDefault() {
  await ElMessageBox.confirm('将按实体当前字段重建表单结构，未保存的修改会丢失', '提示', { type: 'warning' })
  schemaText.value = await previewDefaultSchema()
}

async function submit() {
  if (!form.code.trim()) {
    ElMessage.error('请填写表单编码')
    return
  }
  if (!form.name.trim()) {
    ElMessage.error('请填写表单名称')
    return
  }
  if (schemaText.value.trim() && !parsedSchema.value) {
    ElMessage.error('表单 JSON 有语法错误，请先修正')
    return
  }
  saving.value = true
  try {
    const payload = {
      code: form.code.trim(),
      name: form.name.trim(),
      mode: form.mode,
      schemaJson: schemaText.value
    }
    if (form.id) {
      await updateForm(form.id, payload)
      ElMessage.success('已保存')
    } else {
      await createForm(entityId.value as number, payload)
      ElMessage.success('已新建')
    }
    drawerVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: FormRow & { _busy?: boolean }, value: boolean) {
  row._busy = true
  try {
    await updateFormStatus(row.id, value ? 1 : 0)
    row.status = value ? 1 : 0
    ElMessage.success(value ? '已启用' : '已停用')
  } finally {
    row._busy = false
  }
}

async function remove(row: FormRow) {
  await ElMessageBox.confirm(`确认删除表单「${row.name}」？`, '提示', { type: 'warning' })
  await deleteForm(row.id)
  ElMessage.success('已删除')
  await load()
}

onMounted(loadApps)
</script>

<style scoped>
.page {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.filter-card :deep(.el-card__body) {
  padding: 14px 16px;
}

.toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.spacer {
  flex: 1;
}

.cell-main {
  display: flex;
  flex-direction: column;
  line-height: 1.35;
}

.cell-main .name {
  color: #1f2937;
}

.cell-main .code {
  font-size: 12px;
  color: #909399;
  font-family: Consolas, Monaco, monospace;
}

.empty {
  color: #b1b3b8;
  font-size: 13px;
}

.form-row {
  display: flex;
  gap: 16px;
}

.form-row :deep(.el-form-item) {
  flex: 1;
  min-width: 0;
}

.designer {
  margin-top: 4px;
}

.json-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 8px;
}

.json-bar .hint {
  flex: 1;
  font-size: 12px;
  color: #909399;
}

.json-input :deep(textarea) {
  font-family: Consolas, Monaco, monospace;
  font-size: 12px;
  line-height: 1.6;
}

.json-error {
  margin-top: 8px;
  padding: 8px 12px;
  background: #fef0f0;
  color: #f56c6c;
  border-radius: 4px;
  font-size: 12px;
}

.preview-box {
  padding: 16px 20px;
  border: 1px dashed #dcdfe6;
  border-radius: 6px;
  background: #fcfcfd;
}
</style>