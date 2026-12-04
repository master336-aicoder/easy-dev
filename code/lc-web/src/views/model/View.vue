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
        <el-input v-model="keyword" placeholder="搜索视图编码/名称" style="width: 220px" clearable @keyup.enter="load" />
        <el-button type="primary" @click="load">查询</el-button>
        <div class="spacer" />
        <el-button type="primary" :disabled="!entityId" @click="openCreate">新建视图</el-button>
      </div>
    </el-card>

    <el-card shadow="never">
      <el-table v-loading="loading" :data="rows" border>
        <el-table-column label="视图" min-width="220">
          <template #default="{ row }">
            <div class="cell-main">
              <span class="name">{{ row.name }}</span>
              <span class="code">{{ row.code }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="90" align="center">
          <template #default="{ row }">{{ row.type }}</template>
        </el-table-column>
        <el-table-column label="默认" width="90" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.isDefault === 1" type="success" size="small">默认</el-tag>
            <el-button v-else link type="primary" @click="makeDefault(row)">设为默认</el-button>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-switch
              :model-value="row.status === 1"
              @change="(v: boolean) => toggleStatus(row, v)"
            />
          </template>
        </el-table-column>
        <el-table-column label="更新时间" width="170">
          <template #default="{ row }">{{ formatTime(row.updatedAt || row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="240" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">配置</el-button>
            <el-button link type="success" @click="openPreview(row)">预览</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <span class="empty">{{ entityId ? '还没有视图，点右上角新建' : '请先选择应用与实体' }}</span>
        </template>
      </el-table>
    </el-card>

    <el-drawer v-model="drawerVisible" :title="form.id ? '配置视图' : '新建视图'" size="960px">
      <el-form :model="form" label-width="90px">
        <div class="form-row">
          <el-form-item label="视图编码" required>
            <el-input v-model="form.code" :disabled="!!form.id" placeholder="如 customer_list" />
          </el-form-item>
          <el-form-item label="视图名称" required>
            <el-input v-model="form.name" placeholder="如 客户列表视图" />
          </el-form-item>
          <el-form-item label="设为默认">
            <el-switch v-model="form.isDefault" :active-value="1" :inactive-value="0" />
          </el-form-item>
        </div>
      </el-form>

      <el-tabs v-model="tab" class="designer">
        <el-tab-pane label="列配置" name="columns">
          <div class="json-bar">
            <span class="hint">勾选要显示的列，可调整顺序、列宽与排序</span>
            <el-button size="small" @click="resetColumns">按实体字段重置</el-button>
          </div>
          <el-table :data="columns" border size="small" max-height="360">
            <el-table-column label="显示" width="70" align="center">
              <template #default="{ row }">
                <el-checkbox v-model="row.visible" />
              </template>
            </el-table-column>
            <el-table-column label="字段" width="150">
              <template #default="{ row }"><span class="code-text">{{ row.field }}</span></template>
            </el-table-column>
            <el-table-column label="列名" min-width="140">
              <template #default="{ row }"><el-input v-model="row.label" size="small" /></template>
            </el-table-column>
            <el-table-column label="列宽" width="120">
              <template #default="{ row }">
                <el-input-number v-model="row.width" :min="60" :max="800" :step="20" size="small" controls-position="right" />
              </template>
            </el-table-column>
            <el-table-column label="可排序" width="90" align="center">
              <template #default="{ row }"><el-checkbox v-model="row.sortable" /></template>
            </el-table-column>
            <el-table-column label="顺序" width="120" align="center">
              <template #default="{ $index }">
                <el-button link :disabled="$index === 0" @click="move($index, -1)">上移</el-button>
                <el-button link :disabled="$index === columns.length - 1" @click="move($index, 1)">下移</el-button>
              </template>
            </el-table-column>
          </el-table>

          <div class="form-row" style="margin-top: 16px">
            <el-form-item label="默认排序">
              <el-select v-model="sortField" style="width: 200px" clearable placeholder="不排序">
                <el-option label="主键 id" value="id" />
                <el-option v-for="col in columns" :key="col.field" :label="col.label || col.field" :value="col.field" />
              </el-select>
              <el-select v-model="sortOrder" style="width: 120px; margin-left: 8px">
                <el-option label="升序" value="asc" />
                <el-option label="降序" value="desc" />
              </el-select>
            </el-form-item>
            <el-form-item label="每页条数">
              <el-select v-model="pageSize" style="width: 140px">
                <el-option v-for="n in [10, 20, 50, 100]" :key="n" :label="`${n} 条`" :value="n" />
              </el-select>
            </el-form-item>
          </div>

          <el-divider content-position="left">筛选条件（保存后运行时生效）</el-divider>
          <div v-for="(f, i) in filters" :key="i" class="filter-row">
            <el-select v-model="f.field" placeholder="字段" style="width: 190px" filterable>
              <el-option label="主键 id" value="id" />
              <el-option v-for="col in columns" :key="col.field" :label="col.label || col.field" :value="col.field" />
            </el-select>
            <el-select v-model="f.op" style="width: 140px">
              <el-option v-for="o in FILTER_OPS" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
            <el-input
              v-if="f.op !== 'isnull' && f.op !== 'notnull'"
              v-model="f.value"
              :placeholder="f.op === 'in' ? '多个值用逗号分隔' : '值'"
              style="width: 240px"
            />
            <el-button link type="danger" @click="removeFilter(i)">删除</el-button>
          </div>
          <el-button link type="primary" :disabled="filters.length >= 10" @click="addFilter">
            + 添加筛选条件（最多 10 条）
          </el-button>
        </el-tab-pane>

        <el-tab-pane label="实时预览" name="preview">
          <el-table v-loading="previewLoading" :data="previewRows" border size="small" class="preview-table">
            <el-table-column
              v-for="col in visibleColumns"
              :key="col.field"
              :label="col.label || col.field"
              :width="col.width"
            >
              <template #default="{ row }">{{ row[col.field] ?? '—' }}</template>
            </el-table-column>
            <template #empty>
              <span class="empty">该实体还没有业务数据，列结构如上</span>
            </template>
          </el-table>
          <div class="preview-hint">
            预览取自运行时数据接口（最多 {{ Math.min(pageSize, 10) }} 条真实数据）
          </div>
        </el-tab-pane>
      </el-tabs>

      <template #footer>
        <el-button @click="drawerVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { fetchApps, type AppRow } from '@/api/app'
import { fetchEntities, fetchEntity, type EntityRow, type FieldItem } from '@/api/entity'
import { fetchDataList } from '@/api/runtime'
import {
  createView,
  deleteView,
  fetchView,
  fetchViews,
  setDefaultView,
  updateView,
  updateViewStatus,
  type ViewColumn,
  type ViewConfig,
  type ViewFilter,
  type ViewRow
} from '@/api/view'

const apps = ref<AppRow[]>([])
const entities = ref<EntityRow[]>([])
const appId = ref<number | null>(null)
const entityId = ref<number | null>(null)
const keyword = ref('')
const rows = ref<ViewRow[]>([])
const loading = ref(false)

const drawerVisible = ref(false)
const saving = ref(false)
const tab = ref<'columns' | 'preview'>('columns')
const form = reactive<{ id: number | null; code: string; name: string; isDefault: number }>({
  id: null,
  code: '',
  name: '',
  isDefault: 0
})
const columns = ref<(ViewColumn & { sortable: boolean })[]>([])
const sortField = ref('id')
const sortOrder = ref('desc')
const pageSize = ref(20)

const FILTER_OPS = [
  { label: '等于', value: 'eq' },
  { label: '不等于', value: 'ne' },
  { label: '包含', value: 'like' },
  { label: '大于', value: 'gt' },
  { label: '大于等于', value: 'ge' },
  { label: '小于', value: 'lt' },
  { label: '小于等于', value: 'le' },
  { label: '在列表中', value: 'in' },
  { label: '为空', value: 'isnull' },
  { label: '不为空', value: 'notnull' }
]

const filters = ref<ViewFilter[]>([])

function addFilter() {
  if (filters.value.length >= 10) return
  filters.value.push({ field: columns.value[0]?.field || 'id', op: 'eq', value: '' })
}

function removeFilter(index: number) {
  filters.value.splice(index, 1)
}

const previewRows = ref<Record<string, unknown>[]>([])
const previewLoading = ref(false)
const visibleColumns = computed(() => columns.value.filter(c => c.visible))

function formatTime(v?: string | null) {
  return v ? String(v).replace('T', ' ').slice(0, 19) : '—'
}

async function loadApps() {
  apps.value = await fetchApps()
  if (!appId.value && apps.value.length) {
    appId.value = apps.value[0].id
    await onAppChange()
  }
}

async function onAppChange() {
  entityId.value = null
  rows.value = []
  entityId.value = null
  entities.value = appId.value ? await fetchEntities(appId.value) : []
  if (entities.value.length) {
    entityId.value = entities.value[0].id
    await load()
  }
}

async function load() {
  if (!entityId.value) return
  loading.value = true
  try {
    rows.value = await fetchViews(entityId.value, keyword.value || undefined)
  } finally {
    loading.value = false
  }
}

async function resetColumns() {
  if (!entityId.value) return
  const detail = await fetchEntity(entityId.value)
  columns.value = (detail.fields || []).map((f, i) => ({
    field: f.code,
    label: f.name,
    visible: i < 6,
    width: 160,
    sortable: true
  }))
}

async function openCreate() {
  if (!entityId.value) return
  form.id = null
  form.code = ''
  form.name = ''
  form.isDefault = 0
  sortField.value = 'id'
  sortOrder.value = 'desc'
  pageSize.value = 20
  filters.value = []
  tab.value = 'columns'
  await resetColumns()
  previewRows.value = []
  drawerVisible.value = true
}

async function openEdit(row: ViewRow) {
  const detail = await fetchView(row.id)
  form.id = row.id
  form.code = detail.view.code
  form.name = detail.view.name
  form.isDefault = detail.view.isDefault
  tab.value = 'columns'
  columns.value = []
  sortField.value = 'id'
  sortOrder.value = 'desc'
  pageSize.value = 20
  filters.value = []
  let cfg: ViewConfig | null = null
  try {
    cfg = detail.configJson ? (JSON.parse(detail.configJson) as ViewConfig) : null
  } catch (e) {
    cfg = null
  }
  if (cfg && Array.isArray(cfg.columns)) {
    columns.value = cfg.columns.map(c => ({
      field: c.field,
      label: c.label,
      visible: c.visible !== false,
      width: c.width || 160,
      sortable: c.sortable !== false
    }))
    sortField.value = cfg.sort?.field || 'id'
    sortOrder.value = cfg.sort?.order || 'desc'
    pageSize.value = cfg.pageSize || 20
    filters.value = Array.isArray(cfg.filters)
      ? cfg.filters.map(f => ({ field: f.field, op: f.op || 'eq', value: f.value ?? '' }))
      : []
  } else {
    await resetColumns()
  }
  previewRows.value = []
  drawerVisible.value = true
}

function move(index: number, delta: number) {
  const target = index + delta
  if (target < 0 || target >= columns.value.length) return
  const list = columns.value.slice()
  const [item] = list.splice(index, 1)
  list.splice(target, 0, item)
  columns.value = list
}

async function openPreview(row: ViewRow) {
  await openEdit(row)
  tab.value = 'preview'
  await loadPreviewData()
}

async function loadPreviewData() {
  if (!entityId.value) return
  previewLoading.value = true
  try {
    const page = await fetchDataList(entityId.value, {
      page: 1,
      size: Math.min(pageSize.value, 10),
      viewId: form.id || undefined
    })
    previewRows.value = page.rows || []
  } catch (e) {
    previewRows.value = []
  } finally {
    previewLoading.value = false
  }
}

// 只要切到预览页签就拿一页真实数据，不依赖是从哪个入口进来的。
watch(tab, value => {
  if (value === 'preview' && drawerVisible.value) loadPreviewData()
})

function buildConfig(): string {
  const cfg: ViewConfig = {
    viewVersion: '1.0',
    columns: columns.value.map(c => ({
      field: c.field,
      label: c.label,
      visible: c.visible,
      width: c.width,
      sortable: c.sortable
    })),
    pageSize: pageSize.value,
    filters: filters.value.map(f => ({ field: f.field, op: f.op, value: f.value ?? '' }))
  }
  if (sortField.value) {
    cfg.sort = { field: sortField.value, order: sortOrder.value }
  }
  return JSON.stringify(cfg)
}

async function submit() {
  if (!entityId.value) return
  if (!form.code.trim() || !form.name.trim()) {
    ElMessage.warning('视图编码与名称不能为空')
    return
  }
  if (!columns.value.length) {
    ElMessage.warning('列配置不能为空')
    return
  }
  const badFilter = filters.value.find(
    f => !f.field || !f.op || (!['isnull', 'notnull'].includes(f.op) && !String(f.value ?? '').trim())
  )
  if (badFilter) {
    ElMessage.warning('请补全筛选条件的字段、操作符与值')
    return
  }
  saving.value = true
  try {
    const payload = {
      code: form.code.trim(),
      name: form.name.trim(),
      type: 'LIST',
      configJson: buildConfig(),
      isDefault: form.isDefault
    }
    if (form.id) {
      await updateView(form.id, payload)
      ElMessage.success('已保存')
    } else {
      await createView(entityId.value, payload)
      ElMessage.success('已新建')
    }
    drawerVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function makeDefault(row: ViewRow) {
  await setDefaultView(row.id)
  ElMessage.success('已设为默认视图')
  await load()
}

async function toggleStatus(row: ViewRow, value: boolean) {
  await updateViewStatus(row.id, value ? 1 : 0)
  row.status = value ? 1 : 0
  ElMessage.success(value ? '已启用' : '已停用')
}

async function remove(row: ViewRow) {
  await ElMessageBox.confirm(`确认删除视图「${row.name}」？`, '删除确认', { type: 'warning' })
  await deleteView(row.id)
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
  padding: 12px 16px;
}
.toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.spacer {
  flex: 1;
}
.cell-main {
  display: flex;
  flex-direction: column;
  line-height: 1.4;
}
.cell-main .name {
  font-weight: 600;
}
.cell-main .code,
.code-text {
  font-family: Consolas, Monaco, monospace;
  font-size: 12px;
  color: #8c939d;
}
.form-row {
  display: flex;
  gap: 16px;
  flex-wrap: wrap;
}
.form-row :deep(.el-form-item) {
  margin-bottom: 8px;
}
.filter-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}
.designer {
  margin-top: 8px;
}
.json-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}
.hint {
  color: #8c939d;
  font-size: 12px;
  flex: 1;
}
.preview-table {
  margin-top: 8px;
}
.preview-hint {
  margin-top: 8px;
  color: #8c939d;
  font-size: 12px;
}
.empty {
  color: #8c939d;
}
</style>