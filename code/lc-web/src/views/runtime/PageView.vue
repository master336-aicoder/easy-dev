<template>
  <div class="page-view">
    <div v-if="deniedText" class="denied-box">
      <el-result icon="warning" title="无权访问该页面" :sub-title="deniedText">
        <template #extra>
          <el-button type="primary" @click="goHome">返回首页</el-button>
          <el-button @click="loadPage">重新检查</el-button>
        </template>
      </el-result>
    </div>
    <div v-else-if="errorText" class="error-box">
      <el-empty :description="errorText">
        <el-button type="primary" @click="loadPage">重试</el-button>
      </el-empty>
    </div>

    <template v-else>
      <!-- 列表页 -->
      <template v-if="page && page.type === 'LIST'">
        <el-card shadow="never" class="head-card">
          <div class="head-row">
            <div class="title-wrap">
              <span class="title">{{ config.title || page.name }}</span>
            </div>
            <div class="flex-1" />
            <el-input
              v-if="config.showSearch !== false"
              v-model="keyword"
              :placeholder="config.searchPlaceholder || '关键字搜索'"
              clearable
              style="width: 240px"
              @keyup.enter="loadRows(1)"
              @clear="loadRows(1)"
            />
            <el-button v-if="config.showSearch !== false" type="primary" plain @click="loadRows(1)">查询</el-button>
            <el-button v-if="config.showCreate" type="primary" @click="openCreate">新增</el-button>
          </div>
        </el-card>

        <div v-if="activeFilters.length || activeOrGroups.length" class="filter-chips">
          <span class="chips-label">视图条件</span>
          <el-tag v-for="(f, i) in activeFilters" :key="i" type="info" effect="plain" size="small" class="chip">
            {{ filterText(f) }}
          </el-tag>
          <el-tag v-for="(g, gi) in activeOrGroups" :key="'g' + gi" type="warning" effect="plain" size="small" class="chip">
            （{{ groupText(g) }}）
          </el-tag>
        </div>

        <el-card shadow="never" class="table-card">
          <el-table v-loading="loading" :data="rows" border stripe>
            <el-table-column
              v-for="c in columns"
              :key="c.field"
              :prop="c.field"
              :label="c.label"
              :width="c.width"
              :min-width="c.width ? undefined : 180"
              show-overflow-tooltip
            >
              <template #default="{ row }">{{ display(c, row[c.field]) }}</template>
            </el-table-column>
            <el-table-column v-if="rowActions.length" label="操作" :min-width="actionWidth">
              <template #default="{ row }">
                <el-button v-for="a in rowActions" :key="a" link :type="actionType(a)" @click="onAction(a, row)">
                  {{ actionLabel(a) }}
                </el-button>
              </template>
            </el-table-column>
            <template #empty>
              <span class="empty-text">还没有数据</span>
            </template>
          </el-table>

          <div class="pager">
            <el-pagination
              v-model:current-page="pageNo"
              :page-size="size"
              :total="total"
              layout="total, prev, pager, next"
              @current-change="loadRows()"
            />
          </div>
        </el-card>
      </template>

      <!-- 表单页 -->
      <el-card v-else-if="page && page.type === 'FORM'" shadow="never" class="form-card">
        <div class="form-head">
          <div class="title-wrap">
            <span class="title">{{ config.title || page.name }}</span>
          </div>
        </div>
        <div v-if="schema" class="form-body" :style="{ maxWidth: (config.width || 760) + 'px' }">
          <FormRenderer ref="rendererRef" :schema="schema" :model="model" :parent-entity-id="page?.entityId" :parent-id="editingId" />
        </div>
        <el-empty v-else description="该页面还没有绑定可用的表单" />
        <div v-if="schema && config.showFooter !== false" class="form-foot">
          <el-button type="primary" :loading="saving" @click="submitForm">{{ config.submitText || '保存' }}</el-button>
          <el-button @click="resetForm">重置</el-button>
        </div>
      </el-card>
    </template>

    <!-- 新增 / 编辑弹窗（列表页用） -->
    <el-dialog v-model="dialogVisible" :title="dialogTitle" :width="(config.width || 760) + 'px'" destroy-on-close>
      <FormRenderer v-if="dialogSchema" ref="dialogRendererRef" :schema="dialogSchema" :model="formModel" :parent-entity-id="page?.entityId" :parent-id="editingId" />
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="dialogSaving" @click="saveDialog">保存</el-button>
      </template>
    </el-dialog>

    <!-- 查看详情 -->
    <el-drawer v-model="detailVisible" title="数据详情" size="480px">
      <el-descriptions :column="1" border>
        <el-descriptions-item v-for="c in columns" :key="c.field" :label="c.label">
          {{ display(c, detailRow[c.field]) }}
        </el-descriptions-item>
      </el-descriptions>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import FormRenderer from '@/components/FormRenderer.vue'
import { fetchPageByCode, type PageConfig, type PageRow } from '@/api/page'
import { fetchRuntimeEntity, type FieldItem } from '@/api/entity'
import { fetchDictItems } from '@/api/dict'
import { fetchForms, fetchFormSchema, type FormRow } from '@/api/form'
import { fetchView, type ViewConfig } from '@/api/view'
import { createData, deleteData, fetchDataDetail, fetchDataList, updateData } from '@/api/runtime'
import { useUserStore } from '@/store/user'

const route = useRoute()
const store = useUserStore()

const page = ref<PageRow | null>(null)
const config = ref<PageConfig>({})
const fields = ref<FieldItem[]>([])
const dictLabels = ref<Record<string, Record<string, string>>>({})
const viewConfig = ref<ViewConfig | null>(null)
const forms = ref<FormRow[]>([])
const schema = ref<unknown>(null)
const dialogSchema = ref<unknown>(null)
const errorText = ref('')
const deniedText = ref('')

const rows = ref<Record<string, unknown>[]>([])
const total = ref(0)
const pageNo = ref(1)
const size = ref(20)
const keyword = ref('')
const loading = ref(false)

const saving = ref(false)
const dialogSaving = ref(false)
const dialogVisible = ref(false)
const detailVisible = ref(false)
const detailRow = ref<Record<string, unknown>>({})
const editingId = ref<number | string | null>(null)
const model = ref<Record<string, unknown>>({})
const formModel = ref<Record<string, unknown>>({})
const rendererRef = ref<InstanceType<typeof FormRenderer> | null>(null)
const dialogRendererRef = ref<InstanceType<typeof FormRenderer> | null>(null)

const FILTER_OP_TEXT: Record<string, string> = {
  eq: '=',
  ne: '≠',
  like: '包含',
  gt: '>',
  ge: '≥',
  lt: '<',
  le: '≤',
  in: '属于',
  isnull: '为空',
  notnull: '不为空'
}

// 视图配置里的筛选条件由服务端下推，这里只做展示，让用户知道当前列表不是全量数据。
const activeFilters = computed(() => (viewConfig.value?.filters || []).filter(f => f && f.field))
// 或条件组：每组内部为 AND，组之间为 OR，展示为多颗括号标签。
const activeOrGroups = computed(() =>
  (viewConfig.value?.orGroups || []).filter(g => Array.isArray(g) && g.some(f => f && f.field))
)

function groupText(g: { field: string; op: string; value?: string }[]) {
  return g.filter(f => f && f.field).map(filterText).join(' 且 ')
}

function filterText(f: { field: string; op: string; value?: string }) {
  const col = columns.value.find(c => c.field === f.field)
  const label = col?.label || (f.field === 'id' ? '主键' : f.field)
  const op = FILTER_OP_TEXT[f.op] || f.op
  if (f.op === 'isnull' || f.op === 'notnull') return `${label} ${op}`
  return `${label} ${op} ${f.value ?? ''}`
}

const code = computed(() => String(route.params.code || ''))
const router = useRouter()

function goHome(): void {
  router.push('/home')
}

interface Column {
  field: string
  label: string
  width?: number
  dataType?: string
  dictCode?: string
}

const columns = computed<Column[]>(() => {
  const byCode = new Map(fields.value.map(f => [f.code, f]))
  const cfg = viewConfig.value
  if (cfg && Array.isArray(cfg.columns) && cfg.columns.length) {
    return cfg.columns
      .filter(c => c.visible !== false)
      .map(c => {
        const meta = byCode.get(c.field)
        return { field: c.field, label: c.label || meta?.name || c.field, width: c.width, dataType: meta?.dataType, dictCode: meta?.dictCode }
      })
  }
  return fields.value.filter(f => f.code !== 'id').slice(0, 6).map(f => ({
    field: f.code, label: f.name, dataType: f.dataType, dictCode: f.dictCode
  }))
})

/** 行操作只认配置里的白名单，且受 showEdit/showDelete 再兜一层。 */
const rowActions = computed<string[]>(() => {
  const list = Array.isArray(config.value.rowActions) ? config.value.rowActions : []
  return list.filter(a => {
    if (a === 'edit') return config.value.showEdit !== false
    if (a === 'delete') return config.value.showDelete !== false
    return true
  })
})

const actionWidth = computed(() => 72 * Math.max(1, rowActions.value.length) + 24)

const dialogTitle = computed(() => (editingId.value ? '编辑数据' : '新增数据'))

function actionLabel(a: string): string {
  return a === 'edit' ? '编辑' : a === 'delete' ? '删除' : a === 'view' ? '查看' : a
}

function actionType(a: string): 'primary' | 'danger' | 'default' {
  return a === 'delete' ? 'danger' : a === 'edit' ? 'primary' : 'default'
}

function display(c: Column, value: unknown): string {
  if (value === null || value === undefined || value === '') return '—'
  if (c.dataType === 'BOOL') return value === 1 || value === true ? '是' : '否'
  if (c.dataType === 'DICT' && c.dictCode) {
    const label = dictLabels.value[c.dictCode]?.[String(value)]
    if (label) return label
  }
  return String(value)
}

function parse(text: string | null | undefined): unknown {
  if (!text) return null
  try {
    return JSON.parse(text)
  } catch (e) {
    return null
  }
}

async function loadPage() {
  errorText.value = ''
  deniedText.value = ''
  page.value = null
  try {
    const detail = await fetchPageByCode(code.value)
    page.value = detail.page
    config.value = (parse(detail.configJson) as PageConfig) || {}
    store.setPageTitle(config.value.title || detail.page.name)
    await loadEntity()
    await loadView()
    await loadForms()
    if (page.value.type === 'LIST') {
      size.value = config.value.pageSize && config.value.pageSize >= 5 ? config.value.pageSize : 20
      await loadRows(1)
    } else {
      resetForm()
    }
  } catch (e) {
    const err = e as { code?: number; message?: string }
    if (err.code === 20002) {
      deniedText.value = err.message || '当前账号无权访问该页面'
      return
    }
    errorText.value = '页面不存在或已停用'
  }
}

async function loadEntity() {
  if (!page.value) return
  const detail = await fetchRuntimeEntity(page.value.entityId)
  fields.value = detail.fields || []
  const map: Record<string, Record<string, string>> = {}
  const dictCodes = Array.from(new Set(fields.value.filter(f => f.dataType === 'DICT' && f.dictCode).map(f => f.dictCode as string)))
  for (const dictCode of dictCodes) {
    try {
      const items = await fetchDictItems(dictCode)
      map[dictCode] = Object.fromEntries(items.map(i => [i.value, i.label]))
    } catch (e) {
      map[dictCode] = {}
    }
  }
  dictLabels.value = map
}

async function loadView() {
  viewConfig.value = null
  if (!page.value?.viewId) return
  try {
    const detail = await fetchView(page.value.viewId)
    viewConfig.value = detail.configJson ? (JSON.parse(detail.configJson) as ViewConfig) : null
  } catch (e) {
    viewConfig.value = null
  }
}

/** 页面配置里的标签宽度优先于表单 schema 自带的 layout。 */
function applyLabelWidth(raw: unknown): unknown {
  if (!raw || typeof raw !== 'object') return raw
  const source = raw as Record<string, unknown>
  const layout = { ...((source.layout || {}) as Record<string, unknown>) }
  if (config.value.labelWidth) layout.labelWidth = config.value.labelWidth
  return { ...source, layout }
}

async function loadForms() {
  forms.value = []
  schema.value = null
  if (!page.value) return
  forms.value = await fetchForms(page.value.entityId)
  const target = page.value.formId
    ? forms.value.find(f => f.id === page.value?.formId)
    : forms.value.find(f => f.mode === 'CREATE' && f.status === 1)
  if (target?.status === 1) {
    schema.value = applyLabelWidth(parse(await fetchFormSchema(target.id)))
  }
}

function emptyModel(): Record<string, unknown> {
  const data: Record<string, unknown> = {}
  for (const f of fields.value) {
    data[f.code] = f.dataType === 'BOOL' ? 0 : ''
  }
  return data
}

async function loadRows(target?: number) {
  if (!page.value) return
  if (target) pageNo.value = target
  loading.value = true
  try {
    const data = await fetchDataList(page.value.entityId, {
      page: pageNo.value,
      size: size.value,
      keyword: keyword.value,
      viewId: page.value.viewId || undefined
    })
    rows.value = data.rows
    total.value = data.total
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingId.value = null
  dialogSchema.value = schema.value
  formModel.value = emptyModel()
  dialogVisible.value = true
}

async function onAction(action: string, row: Record<string, unknown>) {
  if (!page.value) return
  if (action === 'view') {
    detailRow.value = row
    detailVisible.value = true
    return
  }
  if (action === 'edit') {
    editingId.value = row.id as number
    dialogSchema.value = schema.value
    const detail = await fetchDataDetail(page.value.entityId, row.id as number)
    formModel.value = { ...emptyModel(), ...detail }
    dialogVisible.value = true
    return
  }
  if (action === 'delete') {
    try {
      await ElMessageBox.confirm('删除后数据不再出现在列表中，确认删除？', '删除确认', { type: 'warning' })
    } catch (e) {
      return
    }
    await deleteData(page.value.entityId, row.id as number)
    ElMessage.success('已删除')
    await loadRows()
  }
}

function cleanPayload(source: Record<string, unknown>): Record<string, unknown> {
  const payload = { ...source }
  for (const key of ['id', 'tenantId', 'createdBy', 'createdAt', 'updatedBy', 'updatedAt', 'deleted']) {
    delete payload[key]
  }
  return payload
}

async function saveDialog() {
  if (!page.value) return
  const valid = await dialogRendererRef.value?.validate().catch(() => false)
  if (valid === false) return
  dialogSaving.value = true
  try {
    if (editingId.value) {
      await updateData(page.value.entityId, editingId.value, cleanPayload(formModel.value))
      ElMessage.success('已保存')
    } else {
      await createData(page.value.entityId, cleanPayload(formModel.value))
      ElMessage.success('已新增')
    }
    dialogVisible.value = false
    await loadRows(editingId.value ? undefined : 1)
  } finally {
    dialogSaving.value = false
  }
}

async function submitForm() {
  if (!page.value) return
  const valid = await rendererRef.value?.validate().catch(() => false)
  if (valid === false) return
  saving.value = true
  try {
    await createData(page.value.entityId, cleanPayload(model.value))
    ElMessage.success('提交成功')
    resetForm()
  } finally {
    saving.value = false
  }
}

function resetForm() {
  model.value = emptyModel()
}

watch(code, () => {
  loadPage()
})

onMounted(loadPage)
</script>

<style scoped>
.page-view { display: flex; flex-direction: column; height: 100%; }
.head-card { margin-bottom: 12px; }
.head-row { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.title-wrap { display: flex; align-items: baseline; gap: 10px; }
.title { font-size: 17px; font-weight: 600; color: #1f2329; }
.code { font-size: 12px; color: #a2a6ad; font-family: Consolas, monospace; }
.flex-1 { flex: 1; }
.table-card { flex: 1; overflow: auto; }
.filter-chips {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin: 0 0 12px;
}
.filter-chips .chips-label {
  font-size: 13px;
  color: #909399;
}
.pager { display: flex; justify-content: flex-end; margin-top: 12px; }
.empty-text { color: #909399; font-size: 13px; }
.error-box { padding-top: 80px; }
.form-card { max-width: 980px; }
.form-head { padding-bottom: 14px; border-bottom: 1px solid #f0f1f3; margin-bottom: 18px; }
.form-body { padding-bottom: 8px; }
.form-foot { padding-top: 16px; border-top: 1px solid #f0f1f3; display: flex; gap: 10px; }
</style>