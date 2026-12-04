<template>
  <el-form
    ref="formRef"
    :model="model"
    :label-width="layout.labelWidth + 'px'"
    :label-position="layout.labelPosition"
    class="form-renderer"
  >
    <template v-for="(node, index) in topChildren" :key="index">
      <div v-if="node.type === 'group'" v-show="visibleOf(node)" class="render-group">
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
import { ElCol, ElFormItem, ElInput, ElInputNumber, ElOption, ElSelect, ElSwitch, ElDatePicker } from 'element-plus'
import { fetchDictItems } from '@/api/dict'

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