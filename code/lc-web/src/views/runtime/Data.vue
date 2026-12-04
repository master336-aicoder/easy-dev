<template>
  <div class="page">
    <el-card shadow="never" class="filter-card">
      <div class="filter-row">
        <el-select v-model="appId" placeholder="选择应用" style="width: 220px" @change="onAppChange">
          <el-option v-for="a in apps" :key="a.id" :label="a.name" :value="a.id" />
        </el-select>
        <el-select v-model="entityId" placeholder="选择实体" style="width: 240px" :disabled="!appId" @change="onEntityChange">
          <el-option v-for="e in entities" :key="e.id" :label="`${e.name}（${e.code}）`" :value="e.id" />
        </el-select>
        <el-select v-model="viewId" placeholder="选择视图" style="width: 200px" :disabled="!entityId" @change="onViewChange">
          <el-option label="默认（按实体字段）" :value="0" />
          <el-option v-for="v in views" :key="v.id" :label="v.isDefault === 1 ? `${v.name}（默认）` : v.name" :value="v.id" />
        </el-select>
        <el-input v-model="keyword" placeholder="按文本字段搜索" clearable style="width: 220px" @keyup.enter="loadData(1)" />
        <el-button type="primary" @click="loadData(1)">查询</el-button>
        <div class="flex-1" />
        <el-button type="primary" :disabled="!entityId || !createSchema" @click="openCreate">新增数据</el-button>
      </div>
      <div v-if="entity && !createSchema" class="hint">
        该实体还没有「新增」模式的表单，先到「表单设计」里建一张，数据录入界面就会自动套用它。
      </div>
    </el-card>

    <el-card shadow="never" class="table-card">
      <el-table v-loading="loading" :data="rows" border stripe size="default">
        <el-table-column prop="id" label="主键" width="190" show-overflow-tooltip />
        <el-table-column
          v-for="f in displayColumns"
          :key="f.field"
          :prop="f.field"
          :label="f.label"
          :width="f.width"
          :min-width="f.width ? undefined : 140"
          show-overflow-tooltip
        >
          <template #default="{ row }">{{ display(f, row[f.field]) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="removeRow(row)">删除</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <span class="empty-text">还没有数据</span>
        </template>
      </el-table>

      <div class="pager">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="size"
          :total="total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next"
          @current-change="loadData()"
          @size-change="loadData(1)"
        />
      </div>
    </el-card>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑数据' : '新增数据'" width="760px" destroy-on-close>
      <FormRenderer v-if="dialogSchema" ref="rendererRef" :schema="dialogSchema" :model="formModel" />
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import FormRenderer from '@/components/FormRenderer.vue'
import { fetchApps } from '@/api/app'
import { fetchEntities, fetchRuntimeEntity, type EntityRow, type FieldItem } from '@/api/entity'
import { fetchDictItems } from '@/api/dict'
import { fetchForms, fetchFormSchema, type FormRow } from '@/api/form'
import { fetchView, fetchViews, type ViewConfig, type ViewRow } from '@/api/view'
import { createData, deleteData, fetchDataDetail, fetchDataList, updateData } from '@/api/runtime'

interface AppRow { id: number; name: string }

const apps = ref<AppRow[]>([])
const entities = ref<EntityRow[]>([])
const appId = ref<number | null>(null)
const entityId = ref<number | null>(null)
const entity = ref<{ name: string; tableName: string; fields: FieldItem[] } | null>(null)
const dictLabels = ref<Record<string, Record<string, string>>>({})

const rows = ref<Record<string, unknown>[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const keyword = ref('')
const loading = ref(false)

const views = ref<ViewRow[]>([])
const viewId = ref<number>(0)
const viewConfig = ref<ViewConfig | null>(null)

const createSchema = ref<unknown>(null)
const editSchema = ref<unknown>(null)
const dialogSchema = ref<unknown>(null)
const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref<string | number | null>(null)
const formModel = ref<Record<string, unknown>>({})
const rendererRef = ref<InstanceType<typeof FormRenderer> | null>(null)

interface DisplayColumn {
  field: string
  label: string
  width?: number
  dataType?: string
  dictCode?: string
}

/** 有视图配置时按视图列渲染，否则回退到实体前 6 个字段。 */
const displayColumns = computed<DisplayColumn[]>(() => {
  const fields = entity.value?.fields ?? []
  const byCode = new Map(fields.map(f => [f.code, f]))
  const cfg = viewConfig.value
  if (cfg && Array.isArray(cfg.columns) && cfg.columns.length) {
    return cfg.columns
      .filter(c => c.visible !== false && c.field !== 'id')
      .map(c => {
        const meta = byCode.get(c.field)
        return {
          field: c.field,
          label: c.label || meta?.name || c.field,
          width: c.width,
          dataType: meta?.dataType,
          dictCode: meta?.dictCode
        }
      })
  }
  return fields.filter(f => f.code !== 'id').slice(0, 6).map(f => ({
    field: f.code,
    label: f.name,
    dataType: f.dataType,
    dictCode: f.dictCode
  }))
})

function display(field: DisplayColumn, value: unknown): string {
  if (value === null || value === undefined || value === '') return '—'
  if (field.dataType === 'BOOL') return value === 1 || value === true ? '是' : '否'
  if (field.dataType === 'DICT' && field.dictCode) {
    const label = dictLabels.value[field.dictCode]?.[String(value)]
    if (label) return label
  }
  return String(value)
}

async function loadApps() {
  apps.value = (await fetchApps()) as unknown as AppRow[]
  if (apps.value.length) {
    appId.value = apps.value[0].id
    await onAppChange()
  }
}

async function onAppChange() {
  entityId.value = null
  entity.value = null
  rows.value = []
  total.value = 0
  createSchema.value = null
  views.value = []
  viewId.value = 0
  viewConfig.value = null
  if (!appId.value) return
  entities.value = await fetchEntities(appId.value)
  if (entities.value.length) {
    entityId.value = entities.value[0].id
    await onEntityChange()
  }
}

async function onEntityChange() {
  viewId.value = 0
  viewConfig.value = null
  await loadEntity()
  await loadSchemas()
  await loadViews()
  await loadData(1)
}

/** 加载实体视图，自动选中默认视图（有默认视图时用它的列配置）。 */
async function loadViews() {
  views.value = []
  if (!entityId.value) return
  try {
    views.value = await fetchViews(entityId.value)
  } catch (e) {
    views.value = []
  }
  const def = views.value.find(v => v.isDefault === 1 && v.status === 1)
  if (def) {
    viewId.value = def.id
    await applyViewConfig(def.id)
  }
}

async function applyViewConfig(id: number) {
  if (!id) {
    viewConfig.value = null
    size.value = 20
    return
  }
  try {
    const detail = await fetchView(id)
    const cfg = detail.configJson ? (JSON.parse(detail.configJson) as ViewConfig) : null
    viewConfig.value = cfg
    if (cfg?.pageSize && cfg.pageSize >= 5) size.value = cfg.pageSize
  } catch (e) {
    viewConfig.value = null
  }
}

async function onViewChange() {
  await applyViewConfig(viewId.value)
  await loadData(1)
}

async function loadEntity() {
  if (!entityId.value) return
  const detail = await fetchRuntimeEntity(entityId.value)
  entity.value = { name: detail.name, tableName: detail.tableName, fields: detail.fields || [] }
  await loadDictLabels(entity.value.fields)
}

/** 列表展示字典字段时用标签代替原始值。 */
async function loadDictLabels(fields: FieldItem[]) {
  const map: Record<string, Record<string, string>> = {}
  const codes = Array.from(new Set(fields.filter(f => f.dataType === 'DICT' && f.dictCode).map(f => f.dictCode as string)))
  for (const code of codes) {
    try {
      const items = await fetchDictItems(code)
      map[code] = Object.fromEntries(items.map(i => [i.value, i.label]))
    } catch (e) {
      map[code] = {}
    }
  }
  dictLabels.value = map
}

async function loadSchemas() {
  createSchema.value = null
  editSchema.value = null
  if (!entityId.value) return
  const forms: FormRow[] = await fetchForms(entityId.value)
  const createForm = forms.find(f => f.mode === 'CREATE' && f.status === 1)
  const editForm = forms.find(f => f.mode === 'EDIT' && f.status === 1) || createForm
  if (createForm) createSchema.value = parse(await fetchFormSchema(createForm.id))
  if (editForm) editSchema.value = parse(await fetchFormSchema(editForm.id))
}

function parse(text: string): unknown {
  try {
    return JSON.parse(text)
  } catch (e) {
    return null
  }
}

async function loadData(target?: number) {
  if (!entityId.value) return
  if (target) page.value = target
  loading.value = true
  try {
    const data = await fetchDataList(entityId.value, {
      page: page.value,
      size: size.value,
      keyword: keyword.value,
      ...(viewConfig.value?.sort?.field
        ? { sortField: viewConfig.value.sort.field, sortOrder: (viewConfig.value.sort.order === 'desc' ? 'desc' : 'asc') as 'asc' | 'desc' }
        : {})
    })
    rows.value = data.rows
    total.value = data.total
  } finally {
    loading.value = false
  }
}

function emptyModel(): Record<string, unknown> {
  const model: Record<string, unknown> = {}
  for (const f of entity.value?.fields ?? []) {
    model[f.code] = f.dataType === 'BOOL' ? 0 : ''
  }
  return model
}

function openCreate() {
  editingId.value = null
  dialogSchema.value = createSchema.value
  formModel.value = emptyModel()
  dialogVisible.value = true
}

async function openEdit(row: Record<string, unknown>) {
  if (!entityId.value) return
  editingId.value = row.id as number
  dialogSchema.value = editSchema.value
  const detail = await fetchDataDetail(entityId.value, row.id as number)
  formModel.value = { ...emptyModel(), ...detail }
  dialogVisible.value = true
}

async function save() {
  if (!entityId.value) return
  const valid = await rendererRef.value?.validate().catch(() => false)
  if (valid === false) return
  saving.value = true
  try {
    const payload = { ...formModel.value }
    delete payload.id
    delete payload.tenantId
    delete payload.createdBy
    delete payload.createdAt
    delete payload.updatedBy
    delete payload.updatedAt
    delete payload.deleted
    if (editingId.value) {
      await updateData(entityId.value, editingId.value, payload)
      ElMessage.success('已保存')
    } else {
      await createData(entityId.value, payload)
      ElMessage.success('已新增')
    }
    dialogVisible.value = false
    await loadData(editingId.value ? undefined : 1)
  } finally {
    saving.value = false
  }
}

async function removeRow(row: Record<string, unknown>) {
  if (!entityId.value) return
  try {
    await ElMessageBox.confirm('删除后数据不再出现在列表中，确认删除？', '删除确认', { type: 'warning' })
  } catch (e) {
    return
  }
  await deleteData(entityId.value, row.id as number)
  ElMessage.success('已删除')
  await loadData()
}

onMounted(loadApps)
</script>

<style scoped>
.page { display: flex; flex-direction: column; height: 100%; }
.filter-card { margin-bottom: 12px; }
.filter-row { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.flex-1 { flex: 1; }
.hint { margin-top: 8px; font-size: 12px; color: #b88230; }
.table-card { flex: 1; overflow: auto; }
.pager { display: flex; justify-content: flex-end; margin-top: 12px; }
.empty-text { color: #909399; font-size: 13px; }
</style>