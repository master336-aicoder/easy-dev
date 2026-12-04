<template>
  <el-form
    ref="formRef"
    :model="model"
    :label-width="layout.labelWidth + 'px'"
    :label-position="layout.labelPosition"
    class="form-renderer"
  >
    <template v-for="(node, index) in topChildren" :key="index">
      <div v-if="node.type === 'subtable'" v-show="visibleOf(node)" class="render-subtable">
        <div class="group-title">{{ node.label || '明细' }}</div>
        <div v-if="!parentId" class="sub-tip">保存主表后才能维护明细</div>
        <template v-else>
          <el-table :data="subRows[keyOf(node)] || []" border size="small">
            <el-table-column
              v-for="col in subColumns(node)"
              :key="col.field"
              :label="col.label || col.field"
              :min-width="col.width || 140"
            >
              <template #default="{ row }">
                <el-select
                  v-if="subControl(col) === 'select'"
                  :model-value="row[col.field]"
                  size="small"
                  clearable
                  @update:model-value="v => onSubCellInput(node, row, col.field, v)"
                >
                  <el-option v-for="o in subDictOptions(col)" :key="o.value" :label="o.label" :value="o.value" />
                </el-select>
                <el-input-number
                  v-else-if="subControl(col) === 'number'"
                  :model-value="row[col.field] === '' || row[col.field] == null ? undefined : Number(row[col.field])"
                  :controls="false"
                  size="small"
                  style="width: 100%"
                  @update:model-value="v => onSubCellInput(node, row, col.field, v)"
                />
                <el-date-picker
                  v-else-if="subControl(col) === 'date'"
                  :model-value="row[col.field]"
                  type="date"
                  value-format="YYYY-MM-DD"
                  size="small"
                  style="width: 100%"
                  @update:model-value="v => onSubCellInput(node, row, col.field, v)"
                />
                <el-switch
                  v-else-if="subControl(col) === 'switch'"
                  :model-value="row[col.field]"
                  :active-value="1"
                  :inactive-value="0"
                  @update:model-value="v => onSubCellInput(node, row, col.field, v)"
                />
                <el-input
                  v-else-if="subControl(col) === 'textarea'"
                  :model-value="row[col.field]"
                  type="textarea"
                  :autosize="{ minRows: 1, maxRows: 3 }"
                  size="small"
                  @update:model-value="v => onSubCellInput(node, row, col.field, v)"
                />
                <el-input
                  v-else
                  v-model="row[col.field]"
                  size="small"
                  @change="onSubEdit(node, row, col.field)"
                />
              </template>
            </el-table-column>
            <el-table-column label="操作" width="80" align="center">
              <template #default="{ row }">
                <el-button link type="danger" size="small" @click="removeSubRow(node, row)">删除</el-button>
              </template>
            </el-table-column>
            <template #empty>
              <span class="sub-empty">还没有明细，点下面按钮添加</span>
            </template>
          </el-table>
          <el-button class="sub-add" size="small" type="primary" plain @click="addSubRow(node)">
            + 新增明细
          </el-button>
        </template>
      </div>
      <div v-else-if="node.type === 'group'" v-show="visibleOf(node)" class="render-group">
        <div class="group-title">{{ node.title }}</div>
        <el-row :gutter="layout.gutter">
          <el-col v-for="(child, ci) in node.children || []" v-show="visibleOf(child)" :key="ci" :span="spanOf(child)">
            <render-node
              :node="child"
              :model="model"
              :dicts="dicts"
              :disabled="disabledOf(child)"
              :required-override="requiredOfState(child)"
            />
          </el-col>
        </el-row>
      </div>
      <el-row v-else v-show="visibleOf(node)" :gutter="layout.gutter">
        <el-col :span="spanOf(node)">
          <render-node
            :node="node"
            :model="model"
            :dicts="dicts"
            :disabled="disabledOf(node)"
            :required-override="requiredOfState(node)"
          />
        </el-col>
      </el-row>
    </template>
  </el-form>
</template>

<script setup lang="ts">
import { computed, defineComponent, h, onMounted, ref, watch, type PropType } from 'vue'
import { ElCol, ElFormItem, ElInput, ElInputNumber, ElOption, ElSelect, ElSwitch, ElDatePicker, ElMessageBox } from 'element-plus'
import { fetchDictItems } from '@/api/dict'
import { createSubRow, deleteSubRow, fetchSubRows, updateSubRow } from '@/api/runtime'

interface SchemaNode {
  type: string
  field?: string
  label?: string
  span?: number
  title?: string
  children?: SchemaNode[]
  props?: Record<string, unknown>
  validate?: { required?: boolean; message?: string }[]
}

/** 联动条件：field 与 op 必填；isnull/notnull 不需要 value。 */
interface RuleCond {
  field: string
  op: string
  value?: string
}

/** 联动规则：when 全部成立（AND）时对 target 执行 action。 */
interface Rule {
  target: string
  action: string
  when: RuleCond[]
}

interface RuleState {
  visible?: boolean
  disabled?: boolean
  required?: boolean
}

const props = defineProps<{
  schema: Record<string, unknown> | null
  model: Record<string, unknown>
  dicts?: Record<string, { label: string; value: string }[]>
  /** 主实体 id：子表接口需要它定位父行 */
  parentEntityId?: number
  /** 主行 id；新建时为 null，子表只展示提示不可编辑 */
  parentId?: number | string | null
}>()

const layout = computed(() => {
  const raw = (props.schema?.layout || {}) as Record<string, unknown>
  return {
    gutter: Number(raw.gutter ?? 16),
    labelWidth: Number(raw.labelWidth ?? 120),
    labelPosition: String(raw.labelPosition ?? 'right')
  }
})

const topChildren = computed<SchemaNode[]>(() => {
  const children = props.schema?.children
  return Array.isArray(children) ? (children as SchemaNode[]) : []
})

const rules = computed<Rule[]>(() => {
  const raw = props.schema?.rules
  return Array.isArray(raw) ? (raw as Rule[]) : []
})

const formRef = ref()
const innerDicts = ref<Record<string, { label: string; value: string }[]>>({})
const dicts = computed(() => ({ ...innerDicts.value, ...(props.dicts || {}) }))

function collectDictCodes(nodes: SchemaNode[] | undefined, out: Set<string>) {
  for (const n of nodes || []) {
    const code = n.props?.dictCode
    if (n.type === 'select' && code) out.add(String(code))
    if (n.type === 'subtable') {
      for (const col of subColumns(n)) {
        if (col.control === 'select' && col.dictCode) out.add(col.dictCode)
      }
    }
    collectDictCodes(n.children, out)
  }
}

async function loadDicts() {
  const codes = new Set<string>()
  collectDictCodes(topChildren.value, codes)
  const next: Record<string, { label: string; value: string }[]> = {}
  for (const code of codes) {
    try {
      const items = await fetchDictItems(code)
      next[code] = items.map(i => ({ label: i.label, value: i.value }))
    } catch (e) {
      next[code] = []
    }
  }
  innerDicts.value = next
}

onMounted(loadDicts)
watch(() => props.schema, loadDicts)

// ---- 子表（主从明细）：父行已存在时才能读写 ----

const subRows = ref<Record<string, Record<string, unknown>[]>>({})

interface SubColumn {
  field: string
  label?: string
  width?: number
  control?: string
  dictCode?: string
}

function subColumns(node: SchemaNode): SubColumn[] {
  const cols = node.props?.columns
  return Array.isArray(cols) ? (cols as SubColumn[]) : []
}

function subControl(col: SubColumn) {
  return col.control || 'input'
}

function subDictOptions(col: SubColumn) {
  return (col.dictCode && dicts.value[col.dictCode]) || []
}

function onSubCellInput(node: SchemaNode, row: Record<string, unknown>, field: string, value: unknown) {
  row[field] = value
  onSubEdit(node, row, field)
}

function keyOf(node: SchemaNode) {
  const p = node.props || {}
  return `${p.entityId || 0}:${String(p.foreignKey || '')}`
}

function subNodes() {
  return topChildren.value.filter(n => n.type === 'subtable')
}

function subArgs(node: SchemaNode) {
  const p = node.props || {}
  return {
    childEntityId: Number(p.entityId || 0),
    foreignKey: String(p.foreignKey || '')
  }
}

async function loadSubRows() {
  const parentId = props.parentId
  const parentEntityId = props.parentEntityId
  if (!parentId || !parentEntityId) {
    subRows.value = {}
    return
  }
  const next: Record<string, Record<string, unknown>[]> = {}
  for (const node of subNodes()) {
    const { childEntityId, foreignKey } = subArgs(node)
    if (!childEntityId || !foreignKey) continue
    try {
      next[keyOf(node)] = await fetchSubRows(parentEntityId, parentId, childEntityId, foreignKey)
    } catch (e) {
      next[keyOf(node)] = []
    }
  }
  subRows.value = next
}

async function addSubRow(node: SchemaNode) {
  const parentId = props.parentId
  const parentEntityId = props.parentEntityId
  const { childEntityId, foreignKey } = subArgs(node)
  if (!parentId || !parentEntityId || !childEntityId || !foreignKey) return
  await createSubRow(parentEntityId, parentId, childEntityId, foreignKey, {})
  await loadSubRows()
}

async function onSubEdit(node: SchemaNode, row: Record<string, unknown>, field: string) {
  const parentId = props.parentId
  const parentEntityId = props.parentEntityId
  const { childEntityId, foreignKey } = subArgs(node)
  if (!parentId || !parentEntityId || !row.id) return
  await updateSubRow(parentEntityId, parentId, childEntityId, row.id as number, foreignKey, {
    [field]: row[field]
  })
}

async function removeSubRow(node: SchemaNode, row: Record<string, unknown>) {
  const parentId = props.parentId
  const parentEntityId = props.parentEntityId
  const { childEntityId, foreignKey } = subArgs(node)
  if (!parentId || !parentEntityId || !row.id) return
  await ElMessageBox.confirm('确认删除这条明细？', '提示', { type: 'warning' })
  await deleteSubRow(parentEntityId, parentId, childEntityId, row.id as number, foreignKey)
  await loadSubRows()
}

onMounted(loadSubRows)
watch(() => props.schema, loadSubRows)
watch(() => props.parentId, loadSubRows)

function textOf(value: unknown) {
  if (value === null || value === undefined) return ''
  if (typeof value === 'boolean') return value ? 'true' : 'false'
  return String(value)
}

function matchCond(cond: RuleCond, model: Record<string, unknown>) {
  const actual = textOf(model[cond.field])
  const expect = (cond.value ?? '').trim()
  switch (cond.op) {
    case 'eq':
      return actual === expect
    case 'ne':
      return actual !== expect
    case 'in':
      return expect
        .split(',')
        .map(s => s.trim())
        .filter(s => s !== '')
        .includes(actual)
    case 'notnull':
      return actual !== ''
    case 'isnull':
      return actual === ''
    default:
      return false
  }
}

/** 规则求值：只有 when 非空且全部命中才生效；按声明顺序后者覆盖前者。 */
const ruleState = computed<Record<string, RuleState>>(() => {
  const out: Record<string, RuleState> = {}
  for (const rule of rules.value) {
    const target = (rule.target || '').trim()
    const when = rule.when || []
    if (!target || when.length === 0) continue
    if (!when.every(c => matchCond(c, props.model))) continue
    const cur = out[target] || {}
    switch ((rule.action || '').toUpperCase()) {
      case 'SHOW':
        cur.visible = true
        break
      case 'HIDE':
        cur.visible = false
        break
      case 'ENABLE':
        cur.disabled = false
        break
      case 'DISABLE':
        cur.disabled = true
        break
      case 'REQUIRED':
        cur.required = true
        break
      case 'OPTIONAL':
        cur.required = false
        break
    }
    out[target] = cur
  }
  return out
})

function stateOf(node: SchemaNode): RuleState {
  const field = node.field || ''
  return (field && ruleState.value[field]) || {}
}

function visibleOf(node: SchemaNode) {
  return stateOf(node).visible !== false
}

function disabledOf(node: SchemaNode) {
  return stateOf(node).disabled === true
}

/** 规则未覆盖时返回 undefined，交给节点自身的 validate 配置。 */
function requiredOfState(node: SchemaNode) {
  return stateOf(node).required
}

function validate(): Promise<boolean> {
  if (!formRef.value) return Promise.resolve(true)
  return formRef.value
    .validate()
    .then(() => true)
    .catch(() => false)
}

defineExpose({ validate })

function spanOf(node: SchemaNode) {
  const span = Number(node.span ?? 12)
  return span >= 1 && span <= 24 ? span : 12
}

const RenderNode = defineComponent({
  name: 'RenderNode',
  props: {
    node: { type: Object as PropType<SchemaNode>, required: true },
    model: { type: Object as PropType<Record<string, unknown>>, required: true },
    dicts: { type: Object as PropType<Record<string, { label: string; value: string }[]>>, default: () => ({}) },
    disabled: { type: Boolean, default: false },
    requiredOverride: { type: Boolean as PropType<boolean | undefined>, default: undefined }
  },
  setup(p) {
    return () => {
      const node = p.node
      const field = node.field || ''
      const conf = node.props || {}
      const label = node.label || field
      const required =
        p.requiredOverride === undefined
          ? (node.validate || []).some(v => v.required)
          : p.requiredOverride
      const rules = required
        ? [{ required: true, message: (node.validate || []).find(v => v.required)?.message || `请填写${label}`, trigger: 'blur' }]
        : []

      const model: Record<string, unknown> = p.model
      const set = (value: unknown) => {
        model[field] = value
      }

      const common = { clearable: true, disabled: p.disabled, placeholder: (conf.placeholder as string) || `请输入${label}` }

      const control = () => {
        switch (node.type) {
          case 'textarea':
            return h(ElInput, {
              modelValue: model[field] as string,
              'onUpdate:modelValue': set,
              type: 'textarea',
              rows: 3,
              maxlength: conf.maxlength as number,
              ...common
            })
          case 'number':
            return h(ElInputNumber, {
              modelValue: model[field] as number,
              'onUpdate:modelValue': set,
              disabled: p.disabled,
              controlsPosition: 'right',
              style: 'width:100%'
            })
          case 'amount':
            return h(ElInputNumber, {
              modelValue: model[field] as number,
              'onUpdate:modelValue': set,
              disabled: p.disabled,
              precision: Number(conf.precision ?? 2),
              controlsPosition: 'right',
              style: 'width:100%'
            })
          case 'switch':
            return h(ElSwitch, {
              modelValue: model[field] as boolean,
              'onUpdate:modelValue': set,
              disabled: p.disabled
            })
          case 'date':
            return h(ElDatePicker, {
              modelValue: model[field] as string,
              'onUpdate:modelValue': set,
              disabled: p.disabled,
              type: 'date',
              valueFormat: 'YYYY-MM-DD',
              placeholder: `请选择${label}`,
              style: 'width:100%'
            })
          case 'datetime':
            return h(ElDatePicker, {
              modelValue: model[field] as string,
              'onUpdate:modelValue': set,
              disabled: p.disabled,
              type: 'datetime',
              valueFormat: 'YYYY-MM-DD HH:mm:ss',
              placeholder: `请选择${label}`,
              style: 'width:100%'
            })
          case 'select': {
            const options = p.dicts?.[String(conf.dictCode ?? '')] || []
            return h(
              ElSelect,
              {
                modelValue: model[field] as string,
                'onUpdate:modelValue': set,
                placeholder: `请选择${label}`,
                clearable: true,
                disabled: p.disabled,
                style: 'width:100%'
              },
              () => options.map(o => h(ElOption, { key: o.value, label: o.label, value: o.value }))
            )
          }
          default:
            return h(ElInput, {
              modelValue: model[field] as string,
              'onUpdate:modelValue': set,
              maxlength: conf.maxlength as number,
              ...common
            })
        }
      }

      return h(
        ElFormItem,
        { label, prop: field, rules },
        { default: control }
      )
    }
  }
})

// 供模板使用
const renderNode = RenderNode
</script>

<style scoped>
.form-renderer {
  padding: 4px 2px;
}

.render-group {
  margin-bottom: 8px;
}

.render-subtable {
  margin-bottom: 14px;
}

.sub-tip {
  padding: 8px 12px;
  background: #fdf6ec;
  color: #b88230;
  border-radius: 4px;
  font-size: 12px;
  margin-bottom: 8px;
}

.sub-add {
  margin-top: 8px;
}

.sub-empty {
  color: #909399;
  font-size: 12px;
}

.group-title {
  font-size: 13px;
  font-weight: 600;
  color: #1f2937;
  padding: 8px 12px;
  background: #f5f7fa;
  border-left: 3px solid #6f5cf1;
  border-radius: 4px;
  margin-bottom: 14px;
}
</style>