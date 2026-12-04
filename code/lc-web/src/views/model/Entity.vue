<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">数据建模</h2>
        <p class="page-desc">实体对应一张业务表，表名自动生成为 biz_{应用编码}_{实体编码}；字段决定物理列</p>
      </div>
      <div class="page-actions">
        <el-select v-model="appId" placeholder="选择应用" style="width: 180px" @change="onAppChange">
          <el-option v-for="a in apps" :key="a.id" :label="a.name" :value="a.id" />
        </el-select>
        <el-select v-model="moduleId" placeholder="全部模块" clearable style="width: 160px" @change="load">
          <el-option v-for="m in moduleOptions" :key="m.id" :label="m.label" :value="m.id" />
        </el-select>
        <el-input v-model="keyword" placeholder="搜索编码/名称/表名" clearable style="width: 200px"
                  @keyup.enter="load" @clear="load" />
        <el-button @click="load">查询</el-button>
        <el-button type="primary" :disabled="!appId" @click="openCreate">
          <el-icon><Plus /></el-icon> 新增实体
        </el-button>
      </div>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column label="实体" min-width="220">
        <template #default="{ row }">
          <div class="cell-main">
            <span class="name">{{ row.name }}</span>
            <span class="code">{{ row.code }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column prop="tableName" label="物理表" min-width="220">
        <template #default="{ row }"><code class="mono">{{ row.tableName }}</code></template>
      </el-table-column>
      <el-table-column label="所属模块" width="140">
        <template #default="{ row }">{{ moduleName(row.moduleId) }}</template>
      </el-table-column>
      <el-table-column label="主键" width="90" align="center">
        <template #default="{ row }">{{ pkLabel(row.pkStrategy) }}</template>
      </el-table-column>
      <el-table-column prop="fieldCount" label="字段" width="80" align="center" />
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <el-switch :model-value="row.status === 1" :loading="row._busy"
                     @change="(v: boolean) => toggleStatus(row, v)" />
        </template>
      </el-table-column>
      <el-table-column prop="remark" label="说明" min-width="150" show-overflow-tooltip />
      <el-table-column label="操作" width="300" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">字段设计</el-button>
          <el-button link type="success" @click="openPublish(row)">发布</el-button>
          <el-button link type="info" @click="openHistory(row)">历史</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
      <template #empty>
        <el-empty :description="appId ? '还没有实体' : '请先选择应用'" />
      </template>
    </el-table>

    <el-drawer v-model="drawerVisible" :title="form.id ? '字段设计' : '新增实体'" size="1120px"
               class="designer-drawer">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="96px" class="head-form">
        <div class="form-row">
          <el-form-item label="实体编码" prop="code">
            <el-input v-model="form.code" placeholder="如 customer" :disabled="!!form.id" />
          </el-form-item>
          <el-form-item label="实体名称" prop="name">
            <el-input v-model="form.name" placeholder="如 客户" />
          </el-form-item>
        </div>
        <div class="form-row">
          <el-form-item label="所属模块">
            <el-select v-model="form.moduleId" clearable placeholder="不选则不归类" style="width: 100%">
              <el-option v-for="m in moduleOptions" :key="m.id" :label="m.label" :value="m.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="主键策略">
            <el-select v-model="form.pkStrategy" style="width: 100%">
              <el-option v-for="p in PK_STRATEGIES" :key="p.value" :label="p.label" :value="p.value" />
            </el-select>
          </el-form-item>
        </div>
        <div class="form-row">
          <el-form-item label="物理表名">
            <el-input :model-value="previewTable" disabled />
          </el-form-item>
          <el-form-item label="说明">
            <el-input v-model="form.remark" placeholder="选填" />
          </el-form-item>
        </div>
      </el-form>

      <div class="field-head">
        <span class="field-title">字段列表（顺序决定物理列顺序）</span>
        <div>
          <el-button size="small" :disabled="!form.id" @click="openReviews">
            <el-icon><DocumentChecked /></el-icon> 变更评审
          </el-button>
          <el-button type="primary" plain size="small" @click="addField">
            <el-icon><Plus /></el-icon> 添加字段
          </el-button>
        </div>
      </div>

      <el-alert v-if="lockedFields.length" type="info" :closable="false" show-icon class="lock-tip"
                :title="`该实体已发布，${lockedFields.length} 个字段的结构已锁定；改结构或删字段会先被拦截，需在「变更评审」里申请并审批通过后才能保存`" />

      <el-table :data="form.fields" border size="small" class="field-table">
        <el-table-column type="index" label="#" width="40" align="center" />
        <el-table-column label="字段编码" width="150">
          <template #default="{ row }">
            <el-input v-model="row.code" placeholder="name" :disabled="!!row.id || isLocked(row)" />
            <el-tag v-if="isLocked(row)" size="small" type="warning" effect="plain">已发布</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="字段名称" width="130">
          <template #default="{ row }">
            <el-input v-model="row.name" placeholder="客户名称" />
          </template>
        </el-table-column>
        <el-table-column label="类型" width="108">
          <template #default="{ row }">
            <el-select v-model="row.dataType" @change="onTypeChange(row)">
              <el-option v-for="t in FIELD_TYPES" :key="t.value" :label="t.label" :value="t.value" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="长度" width="96">
          <template #default="{ row }">
            <el-input-number v-model="row.length" :min="1" :max="4000" controls-position="right"
                             :disabled="!hasLength(row.dataType)" />
          </template>
        </el-table-column>
        <el-table-column label="小数位" width="90">
          <template #default="{ row }">
            <el-input-number v-model="row.scale" :min="0" :max="6" controls-position="right"
                             :disabled="row.dataType !== 'DECIMAL'" />
          </template>
        </el-table-column>
        <el-table-column label="必填" width="56" align="center">
          <template #default="{ row }">
            <el-checkbox :model-value="row.required === 1"
                         @change="(v: any) => (row.required = v ? 1 : 0)" />
          </template>
        </el-table-column>
        <el-table-column label="唯一" width="56" align="center">
          <template #default="{ row }">
            <el-checkbox :model-value="row.uniqueFlag === 1"
                         @change="(v: any) => (row.uniqueFlag = v ? 1 : 0)" />
          </template>
        </el-table-column>
        <el-table-column label="字典编码" width="120">
          <template #default="{ row }">
            <el-input v-model="row.dictCode" placeholder="选填"
                      :disabled="row.dataType !== 'DICT'" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="96" align="center" fixed="right">
          <template #default="{ $index }">
            <el-button link size="small" :disabled="$index === 0" @click="moveField($index, -1)">上移</el-button>
            <el-button link type="danger" size="small" @click="removeField($index)">删</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <div class="field-empty">还没有字段，点右上角「添加字段」</div>
        </template>
      </el-table>

      <template #footer>
        <el-button @click="drawerVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-drawer>

    <el-drawer v-model="publishVisible" title="发布实体" size="820px">
      <div class="publish-head">
        <div class="publish-line">
          <span class="label">实体</span>
          <span>{{ publishEntityName }}</span>
        </div>
        <div class="publish-line">
          <span class="label">物理表</span>
          <code class="mono">{{ publishTableName }}</code>
        </div>
        <div class="publish-line">
          <span class="label">变更类型</span>
          <el-tag :type="changeTagType(publishChangetype)" size="small">{{ publishChangetype || '—' }}</el-tag>
        </div>
      </div>
      <div class="ddl-title">即将执行的 DDL</div>
      <pre class="ddl-box">{{ publishDdl || '加载中…' }}</pre>
      <template #footer>
        <el-button @click="publishVisible = false">关闭</el-button>
        <el-button type="primary" :loading="publishing" @click="doPublish">
          {{ publishChangetype === 'NONE' ? '重新记录发布' : '执行发布' }}
        </el-button>
      </template>
    </el-drawer>

    <el-drawer v-model="historyVisible" title="发布历史" size="820px">
      <el-table :data="releases" border size="small">
        <el-table-column prop="version" label="版本" width="80" align="center" />
        <el-table-column prop="changeType" label="变更" width="100" align="center" />
        <el-table-column prop="tableName" label="物理表" min-width="180" />
        <el-table-column label="时间" width="170">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="DDL" min-width="120">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="viewDdl(row)">查看</el-button>
          </template>
        </el-table-column>
      </el-table>
      <template #footer>
        <el-button @click="historyVisible = false">关闭</el-button>
      </template>
    </el-drawer>

    <el-dialog v-model="historyDdlVisible" :title="historyDdlTitle" width="760px">
      <pre class="ddl-box">{{ historyDdl }}</pre>
    </el-dialog>

    <el-drawer v-model="reviewVisible" title="字段变更评审" size="900px">
      <el-alert type="info" :closable="false" show-icon class="lock-tip"
                title="已发布字段的结构变更 / 删除必须先在右侧提交申请；审批通过后保存实体即生效（物理列只加不删，删除只下线元数据）" />

      <div class="review-body">
        <div class="review-form">
          <div class="review-form-title">提交申请</div>
          <el-form label-width="78px" size="small">
            <el-form-item label="字段">
              <el-select v-model="reviewForm.fieldCode" placeholder="选择已发布字段" @change="onReviewFieldChange">
                <el-option v-for="code in lockedFields" :key="code" :label="code" :value="code" />
              </el-select>
            </el-form-item>
            <el-form-item label="变更类型">
              <el-radio-group v-model="reviewForm.changeType">
                <el-radio value="MODIFY">改结构</el-radio>
                <el-radio value="DROP">删除字段</el-radio>
              </el-radio-group>
            </el-form-item>
            <template v-if="reviewForm.changeType === 'MODIFY'">
              <el-form-item label="类型">
                <el-select v-model="reviewForm.after.dataType">
                  <el-option v-for="t in FIELD_TYPES" :key="t.value" :label="t.label" :value="t.value" />
                </el-select>
              </el-form-item>
              <el-form-item label="长度">
                <el-input-number v-model="reviewForm.after.length" :min="1" :max="4000"
                                 controls-position="right" />
              </el-form-item>
              <el-form-item label="小数位">
                <el-input-number v-model="reviewForm.after.scale" :min="0" :max="6"
                                 controls-position="right" />
              </el-form-item>
              <el-form-item label="必填">
                <el-switch :model-value="reviewForm.after.required === 1"
                           @change="(v: any) => (reviewForm.after.required = v ? 1 : 0)" />
              </el-form-item>
              <el-form-item label="唯一">
                <el-switch :model-value="reviewForm.after.uniqueFlag === 1"
                           @change="(v: any) => (reviewForm.after.uniqueFlag = v ? 1 : 0)" />
              </el-form-item>
            </template>
            <el-form-item label="申请说明">
              <el-input v-model="reviewForm.remark" type="textarea" :rows="2"
                        placeholder="为什么要改（必填，便于审批）" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" size="small" :loading="reviewSubmitting" @click="doSubmitReview">
                提交申请
              </el-button>
            </el-form-item>
          </el-form>
        </div>

        <div class="review-list">
          <div class="review-form-title">
            评审记录
            <el-button link size="small" @click="loadReviews">刷新</el-button>
          </div>
          <el-table :data="reviews" border size="small" max-height="480">
            <el-table-column prop="fieldCode" label="字段" width="120" />
            <el-table-column label="类型" width="86" align="center">
              <template #default="{ row }">{{ row.changeType === 'DROP' ? '删除' : '改结构' }}</template>
            </el-table-column>
            <el-table-column label="状态" width="130" align="center">
              <template #default="{ row }">
                <el-tag size="small" :type="STATUS_TYPE[row.status] || 'info'">{{ STATUS_TEXT[row.status] || row.status }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="applicantName" label="申请人" width="90" />
            <el-table-column prop="remark" label="说明" min-width="140" show-overflow-tooltip />
            <el-table-column label="操作" width="110" align="center">
              <template #default="{ row }">
                <template v-if="row.status === 'PENDING'">
                  <el-button link type="primary" size="small" @click="doApprove(row)">批准</el-button>
                  <el-button link type="danger" size="small" @click="doReject(row)">驳回</el-button>
                </template>
                <span v-else class="review-done">—</span>
              </template>
            </el-table-column>
            <template #empty>
              <div class="field-empty">还没有评审记录</div>
            </template>
          </el-table>
        </div>
      </div>

      <template #footer>
        <el-button @click="reviewVisible = false">关闭</el-button>
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox, type FormInstance } from 'element-plus'
import { Plus, DocumentChecked } from '@element-plus/icons-vue'
import { fetchApps, type AppRow } from '@/api/app'
import { fetchModuleTree, type ModuleNode } from '@/api/module'
import {
  REVIEW_STATUS_TEXT as STATUS_TEXT,
  REVIEW_STATUS_TYPE as STATUS_TYPE,
  approveFieldReview,
  fetchFieldReviews,
  rejectFieldReview,
  submitFieldReview,
  type FieldReviewRow,
  type FieldShape
} from '@/api/fieldReview'
import {
  FIELD_TYPES,
  PK_STRATEGIES,
  createEntity,
  deleteEntity,
  fetchDdl,
  fetchEntities,
  fetchEntity,
  fetchReleases,
  publishEntity,
  updateEntity,
  updateEntityStatus,
  type EntityRow,
  type FieldItem,
  type ReleaseRow
} from '@/api/entity'

const route = useRoute()

const apps = ref<AppRow[]>([])
const appId = ref(Number(route.query.appId || 0))
const appCode = ref('')
const moduleId = ref<number | undefined>(
  route.query.moduleId ? Number(route.query.moduleId) : undefined
)
const keyword = ref('')
const rows = ref<(EntityRow & { _busy?: boolean })[]>([])
const loading = ref(false)
const modules = ref<ModuleNode[]>([])
const drawerVisible = ref(false)
const saving = ref(false)
const formRef = ref<FormInstance>()

const form = reactive({
  id: 0,
  code: '',
  name: '',
  moduleId: undefined as number | undefined,
  pkStrategy: 'AUTO',
  remark: '',
  fields: [] as FieldItem[]
})

const tableName = ref('')

const publishVisible = ref(false)
const publishing = ref(false)
const publishTargetId = ref(0)
const publishEntityName = ref('')
const publishTableName = ref('')
const publishDdl = ref('')
const publishChangetype = ref('')

const historyVisible = ref(false)
const releases = ref<ReleaseRow[]>([])
const historyDdlVisible = ref(false)
const historyDdl = ref('')
const historyDdlTitle = ref('')

const lockedFields = ref<string[]>([])
const reviewVisible = ref(false)
const reviews = ref<FieldReviewRow[]>([])
const reviewSubmitting = ref(false)
const reviewForm = reactive({
  fieldCode: '',
  changeType: 'MODIFY' as 'MODIFY' | 'DROP',
  after: { dataType: 'STRING', length: 100, scale: 0, required: 0, uniqueFlag: 0, defaultValue: '' } as FieldShape,
  remark: ''
})

const rules = {
  code: [
    { required: true, message: '请输入实体编码', trigger: 'blur' },
    { pattern: /^[a-z][a-z0-9_]{1,40}$/, message: '小写字母开头，可含小写字母、数字、下划线', trigger: 'blur' }
  ],
  name: [{ required: true, message: '请输入实体名称', trigger: 'blur' }]
}

const moduleOptions = computed(() => {
  const out: { id: number; label: string }[] = []
  const walk = (list: ModuleNode[], prefix: string) => {
    list.forEach(item => {
      const label = prefix ? `${prefix} / ${item.name}` : item.name
      out.push({ id: item.id, label })
      if (item.children?.length) walk(item.children, label)
    })
  }
  walk(modules.value, '')
  return out
})

const previewTable = computed(() => {
  if (form.id) return tableName.value || '—'
  if (!appCode.value || !form.code) return '—'
  return `biz_${appCode.value}_${form.code}`
})

function moduleName(id: number) {
  if (!id) return '未归类'
  return moduleOptions.value.find(m => m.id === id)?.label || '—'
}

function pkLabel(value: string) {
  return PK_STRATEGIES.find(p => p.value === value)?.label || value
}

function hasLength(type: string) {
  return type === 'STRING' || type === 'DECIMAL'
}

function isLocked(row: FieldItem) {
  return !!row.code && lockedFields.value.includes(row.code)
}

async function openReviews() {
  reviewVisible.value = true
  reviewForm.fieldCode = ''
  reviewForm.changeType = 'MODIFY'
  reviewForm.remark = ''
  await loadReviews()
}

async function loadReviews() {
  if (!form.id) return
  reviews.value = await fetchFieldReviews(form.id)
}

function onReviewFieldChange(code: string) {
  const row = form.fields.find(f => f.code === code)
  if (!row) return
  reviewForm.after = {
    dataType: row.dataType,
    length: row.length ?? 0,
    scale: row.scale ?? 0,
    required: row.required ?? 0,
    uniqueFlag: row.uniqueFlag ?? 0,
    defaultValue: row.defaultValue || ''
  }
}

async function doSubmitReview() {
  if (!form.id) {
    ElMessage.warning('请先保存实体')
    return
  }
  if (!reviewForm.fieldCode) {
    ElMessage.warning('请选择要变更的字段')
    return
  }
  if (!reviewForm.remark.trim()) {
    ElMessage.warning('请填写申请说明')
    return
  }
  reviewSubmitting.value = true
  try {
    await submitFieldReview({
      entityId: form.id,
      fieldCode: reviewForm.fieldCode,
      changeType: reviewForm.changeType,
      after: reviewForm.changeType === 'MODIFY' ? { ...reviewForm.after } : undefined,
      remark: reviewForm.remark.trim()
    })
    ElMessage.success('已提交，等待管理员审批')
    reviewForm.remark = ''
    await loadReviews()
  } finally {
    reviewSubmitting.value = false
  }
}

async function doApprove(row: FieldReviewRow) {
  await approveFieldReview(row.id)
  ElMessage.success('已批准，回到字段设计保存实体即生效')
  await loadReviews()
}

async function doReject(row: FieldReviewRow) {
  const result = await ElMessageBox.prompt('驳回理由', '驳回申请', {
    inputPlaceholder: '选填',
    confirmButtonText: '确定驳回'
  }).catch(() => null)
  if (!result) return
  await rejectFieldReview(row.id, result.value || undefined)
  ElMessage.success('已驳回')
  await loadReviews()
}

function onTypeChange(row: FieldItem) {
  if (row.dataType === 'STRING' && !row.length) row.length = 100
  if (row.dataType === 'DECIMAL') {
    if (!row.length) row.length = 18
    if (row.scale === undefined || row.scale === null) row.scale = 2
  }
  if (row.dataType !== 'DICT') row.dictCode = ''
}

async function loadApps() {
  apps.value = await fetchApps()
  if (!appId.value && apps.value.length) {
    appId.value = apps.value[0].id
  }
  const app = apps.value.find(a => a.id === appId.value)
  appCode.value = app ? app.code : ''
}

async function loadModules() {
  if (!appId.value) {
    modules.value = []
    return
  }
  modules.value = await fetchModuleTree(appId.value)
}

async function load() {
  if (!appId.value) return
  loading.value = true
  try {
    rows.value = await fetchEntities(appId.value, moduleId.value, keyword.value.trim() || undefined)
  } finally {
    loading.value = false
  }
}

async function onAppChange() {
  moduleId.value = undefined
  const app = apps.value.find(a => a.id === appId.value)
  appCode.value = app ? app.code : ''
  await loadModules()
  await load()
}

function reset() {
  form.id = 0
  form.code = ''
  form.name = ''
  form.moduleId = moduleId.value
  form.pkStrategy = 'AUTO'
  form.remark = ''
  form.fields = []
  lockedFields.value = []
  formRef.value?.clearValidate()
}

function openCreate() {
  reset()
  drawerVisible.value = true
}

async function openEdit(row: EntityRow) {
  reset()
  const detail = await fetchEntity(row.id)
  form.id = detail.id
  form.code = detail.code
  form.name = detail.name
  form.moduleId = detail.moduleId || undefined
  form.pkStrategy = detail.pkStrategy
  form.remark = detail.remark || ''
  form.fields = detail.fields.map(f => ({ ...f }))
  lockedFields.value = detail.lockedFields || []
  tableName.value = detail.tableName
  drawerVisible.value = true
}

function addField() {
  form.fields.push({
    code: '',
    name: '',
    dataType: 'STRING',
    length: 100,
    required: 0,
    uniqueFlag: 0,
    sort: form.fields.length
  })
}

function removeField(index: number) {
  form.fields.splice(index, 1)
}

function moveField(index: number, delta: number) {
  const target = index + delta
  if (target < 0 || target >= form.fields.length) return
  const list = form.fields
  const [item] = list.splice(index, 1)
  list.splice(target, 0, item)
}

async function submit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  const badCode = form.fields.find(f => !/^[a-z][a-z0-9_]{1,40}$/.test(f.code || ''))
  if (badCode) {
    ElMessage.error(`字段编码不合法：${badCode.code || '(空)'}`)
    return
  }
  const codes = form.fields.map(f => f.code)
  if (new Set(codes).size !== codes.length) {
    ElMessage.error('字段编码不能重复')
    return
  }
  saving.value = true
  try {
    const payload = {
      appId: appId.value,
      moduleId: form.moduleId || 0,
      code: form.code,
      name: form.name,
      pkStrategy: form.pkStrategy,
      remark: form.remark,
      fields: form.fields.map((f, i) => ({ ...f, sort: i }))
    }
    if (form.id) {
      try {
        await updateEntity(form.id, payload)
      } catch (e: any) {
        const msg = String(e?.message || '')
        if (msg.includes('已发布')) {
          ElMessageBox.confirm(`${msg}`, '已发布字段锁定', {
            confirmButtonText: '去提交评审',
            cancelButtonText: '先不改了',
            type: 'warning'
          })
            .then(() => openReviews())
            .catch(() => undefined)
          return
        }
        throw e
      }
      ElMessage.success('已保存')
    } else {
      await createEntity(payload)
      ElMessage.success('已新增')
    }
    drawerVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: EntityRow & { _busy?: boolean }, value: boolean) {
  row._busy = true
  try {
    await updateEntityStatus(row.id, value ? 1 : 0)
    row.status = value ? 1 : 0
    ElMessage.success(value ? '已启用' : '已停用')
  } finally {
    row._busy = false
  }
}

async function remove(row: EntityRow) {
  await ElMessageBox.confirm(`确认删除实体「${row.name}」？字段会一并删除`, '提示', { type: 'warning' })
  await deleteEntity(row.id)
  ElMessage.success('已删除')
  await load()
}

function changeTagType(type: string) {
  if (type === 'CREATE') return 'success'
  if (type === 'ALTER') return 'warning'
  return 'info'
}

function formatTime(value: string | null) {
  if (!value) return '—'
  return String(value).replace('T', ' ').slice(0, 19)
}

async function openPublish(row: EntityRow) {
  publishTargetId.value = row.id
  publishEntityName.value = row.name
  publishTableName.value = row.tableName
  publishDdl.value = ''
  publishChangetype.value = ''
  publishVisible.value = true
  try {
    const preview = await fetchDdl(row.id)
    publishChangetype.value = preview.changeType
    publishDdl.value = preview.ddl
  } catch (e) {
    publishDdl.value = '-- 预览失败'
  }
}

async function doPublish() {
  publishing.value = true
  try {
    const result = await publishEntity(publishTargetId.value)
    ElMessage.success(`发布完成：v${result.version} ${result.changeType}`)
    publishVisible.value = false
    await load()
  } finally {
    publishing.value = false
  }
}

async function openHistory(row: EntityRow) {
  releases.value = await fetchReleases(row.id)
  historyVisible.value = true
}

function viewDdl(row: ReleaseRow) {
  historyDdlTitle.value = `v${row.version} · ${row.changeType}`
  historyDdl.value = row.ddlText || '-- 本次无变更'
  historyDdlVisible.value = true
}

onMounted(async () => {
  await loadApps()
  await loadModules()
  await load()
})
</script>

<style scoped>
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
}

.mono {
  font-family: Consolas, Monaco, monospace;
  font-size: 12px;
  color: #6f5cf1;
}

.form-row {
  display: flex;
  gap: 16px;
}

.form-row :deep(.el-form-item) {
  flex: 1;
  min-width: 0;
}

.field-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 4px 0 10px;
}

.field-title {
  font-size: 13px;
  color: #606266;
}

.lock-tip {
  margin-bottom: 10px;
}

.review-body {
  display: grid;
  grid-template-columns: 300px minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}

.review-form {
  background: #f7f8fa;
  border-radius: 6px;
  padding: 12px 12px 2px;
}

.review-form-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 13px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 10px;
}

.review-done {
  color: #c0c4cc;
}

.field-empty {
  padding: 18px 0;
  color: #b1b3b8;
  font-size: 13px;
}

.publish-head {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
  padding: 12px 14px;
  background: #f7f8fa;
  border-radius: 6px;
  margin-bottom: 14px;
}

.publish-line {
  display: flex;
  flex-direction: column;
  gap: 4px;
  font-size: 13px;
  color: #1f2937;
  min-width: 0;
  word-break: break-all;
}

.publish-line .label {
  font-size: 12px;
  color: #909399;
}

.ddl-title {
  font-size: 13px;
  color: #606266;
  margin-bottom: 8px;
}

.ddl-box {
  margin: 0;
  padding: 14px;
  background: #1f2430;
  color: #d8e2ff;
  border-radius: 6px;
  font-family: Consolas, Monaco, monospace;
  font-size: 12px;
  line-height: 1.6;
  max-height: 480px;
  overflow: auto;
  white-space: pre-wrap;
  word-break: break-all;
}
</style>