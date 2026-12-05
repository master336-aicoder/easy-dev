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

      <el-tabs v-model="tab" class="designer" @tab-change="onTabChange">
        <el-tab-pane label="可视化设计" name="design">
          <div class="drag-designer">
            <div class="palette">
              <div class="palette-title">控件</div>
              <div
                v-for="p in PALETTE"
                :key="p.type"
                class="palette-item"
                draggable="true"
                @dragstart="onPaletteDragStart($event, p.type)"
                @click="addNode(p.type)"
              >
                <span class="palette-icon">{{ p.icon }}</span>
                <span>{{ p.label }}</span>
              </div>
              <div class="palette-tip">拖到右侧画布，或直接点击添加</div>
            </div>

            <div class="canvas">
              <div class="canvas-bar">
                <span class="hint">共 {{ designGroups.length }} 个分组 / {{ totalNodes }} 个字段；按 24 栅格显示占宽</span>
                <el-button size="small" type="primary" plain @click="addGroup">+ 新增分组</el-button>
              </div>

              <div
                v-for="(group, gi) in designGroups"
                :key="group.uid"
                class="group-card"
                :class="{ 'is-active': activeGroup === gi }"
              >
                <div class="group-head">
                  <span class="group-drag" title="拖动可排序（用上移/下移）">▤</span>
                  <el-input
                    v-model="group.title"
                    size="small"
                    class="group-title-input"
                    @input="syncDesign"
                  />
                  <span class="group-count">{{ group.nodes.length }} 个字段</span>
                  <el-button link type="primary" size="small" @click.stop="moveGroup(gi, -1)">上移</el-button>
                  <el-button link type="primary" size="small" @click.stop="moveGroup(gi, 1)">下移</el-button>
                  <el-button link type="danger" size="small" @click.stop="removeGroup(gi)">删除分组</el-button>
                </div>

                <div
                  class="group-body"
                  @dragover.prevent
                  @drop="onCanvasDrop($event, gi, group.nodes.length)"
                >
                  <div v-if="!group.nodes.length" class="canvas-empty">
                    还没有字段，从左侧拖入控件，或点下方按钮添加
                  </div>
                  <div
                    v-for="(node, index) in group.nodes"
                    :key="node.uid"
                    class="node-card"
                    :class="{
                      active: activeGroup === gi && activeIndex === index,
                      dragging: dragPayload?.kind === 'move' && dragPayload.g === gi && dragIndex === index
                    }"
                    :style="{ flexBasis: `calc(${(node.span / 24) * 100}% - 8px)` }"
                    draggable="true"
                    @dragstart="onNodeDragStart($event, gi, index)"
                    @dragover.prevent
                    @drop.stop="onCanvasDrop($event, gi, index)"
                    @click="selectNode(gi, index)"
                  >
                    <div class="node-main">
                      <el-tag size="small" type="info">{{ typeLabel(node.type) }}</el-tag>
                      <span class="node-label">{{ node.label || '(未命名)' }}</span>
                      <span class="node-field">{{ node.field }}</span>
                      <span v-if="node.required" class="node-required">必填</span>
                      <span class="node-span">{{ spanLabel(node.span) }}</span>
                    </div>
                    <div class="node-actions">
                      <el-button link type="primary" size="small" @click.stop="moveNode(gi, index, -1)">上移</el-button>
                      <el-button link type="primary" size="small" @click.stop="moveNode(gi, index, 1)">下移</el-button>
                      <el-button link type="danger" size="small" @click.stop="removeNode(gi, index)">删除</el-button>
                    </div>
                  </div>
                </div>

                <div class="group-foot">
                  <el-button link type="primary" size="small" @click.stop="addNodeToGroup(gi, 'input')">+ 单行文本</el-button>
                  <el-button link type="primary" size="small" @click.stop="addNodeToGroup(gi, 'select')">+ 下拉</el-button>
                  <el-button link type="primary" size="small" @click.stop="openSubDialog">+ 子表</el-button>
                </div>
              </div>
            </div>

            <div class="node-props">
              <div class="palette-title">属性</div>
              <template v-if="activeNode">
                <el-form label-width="72px" size="small">
                  <el-form-item label="标签">
                    <el-input v-model="activeNode.label" @input="syncDesign" />
                  </el-form-item>
                  <el-form-item label="绑定字段">
                    <el-select v-model="activeNode.field" filterable style="width: 100%" @change="onFieldChange">
                      <el-option v-for="f in entityFields" :key="f.code" :label="f.name + ' (' + f.code + ')'" :value="f.code" />
                    </el-select>
                  </el-form-item>
                  <el-form-item label="控件类型">
                    <el-select v-model="activeNode.type" style="width: 100%" @change="syncDesign">
                      <el-option v-for="p in PALETTE.filter(x => x.type !== 'subtable')" :key="p.type" :label="p.label" :value="p.type" />
                    </el-select>
                  </el-form-item>
                  <el-form-item label="占宽">
                    <el-select v-model="activeNode.span" style="width: 100%" @change="syncDesign">
                      <el-option v-for="s in SPAN_OPTIONS" :key="s" :label="spanLabel(s)" :value="s" />
                    </el-select>
                  </el-form-item>
                  <el-form-item label="必填">
                    <el-switch v-model="activeNode.required" @change="syncDesign" />
                  </el-form-item>
                  <el-form-item label="占位提示">
                    <el-input v-model="activeNode.placeholder" placeholder="输入框底纹文字" @input="syncDesign" />
                  </el-form-item>
                  <el-form-item v-if="activeNode.type === 'select'" label="字典编码">
                    <el-input v-model="activeNode.dictCode" placeholder="如 customer_level" @input="syncDesign" />
                  </el-form-item>
                </el-form>
                <div class="props-actions">
                  <el-button size="small" @click="insertSubtable">插入子表</el-button>
                </div>
              </template>
              <div v-else class="canvas-empty small">选中一个字段查看属性</div>
            </div>
          </div>
        </el-tab-pane>
        <el-tab-pane label="结构配置" name="json">
          <div class="json-bar">
            <span class="hint">FormSchema（JSON），字段必须是实体已有字段</span>
            <el-button size="small" @click="formatJson">格式化</el-button>
            <el-button size="small" @click="resetDefault">按实体字段重置</el-button>
            <el-button size="small" type="primary" plain @click="openSubDialog">插入子表</el-button>
          </div>
          <el-input v-model="schemaText" type="textarea" :rows="22" class="json-input" spellcheck="false" />
          <div v-if="jsonError" class="json-error">{{ jsonError }}</div>
        </el-tab-pane>
        <el-tab-pane label="联动规则" name="rules">
          <div class="rule-bar">
            <span class="hint">条件全部成立时对目标字段执行动作；最多 30 条规则</span>
            <el-button size="small" type="primary" plain :disabled="!schemaText.trim()" @click="addRule">添加规则</el-button>
          </div>
          <el-empty v-if="!rulesDraft.length" description="还没有联动规则" :image-size="80" />
          <div v-for="(rule, ri) in rulesDraft" :key="ri" class="rule-card">
            <div class="rule-head">
              <span class="rule-no">规则 {{ ri + 1 }}</span>
              <el-button link type="danger" size="small" @click="removeRule(ri)">删除</el-button>
            </div>
            <div class="rule-line">
              <span class="rule-label">当</span>
              <div class="rule-conds">
                <div v-for="(cond, ci) in rule.when" :key="ci" class="cond-row">
                  <el-select v-model="cond.field" placeholder="字段" filterable style="width: 150px">
                    <el-option v-for="f in entityFields" :key="f.code" :label="f.name + ' (' + f.code + ')'" :value="f.code" />
                  </el-select>
                  <el-select v-model="cond.op" style="width: 110px">
                    <el-option v-for="o in RULE_OPS" :key="o.value" :label="o.label" :value="o.value" />
                  </el-select>
                  <el-input
                    v-if="cond.op !== 'isnull' && cond.op !== 'notnull'"
                    v-model="cond.value"
                    placeholder="比较值（in 用逗号分隔）"
                    style="width: 190px"
                  />
                  <el-button link type="danger" size="small" :disabled="rule.when.length <= 1" @click="removeCond(rule, ci)">
                    删
                  </el-button>
                </div>
                <el-button link type="primary" size="small" :disabled="rule.when.length >= 5" @click="addCond(rule)">
                  + 条件
                </el-button>
              </div>
            </div>
            <div class="rule-line">
              <span class="rule-label">则</span>
              <el-select v-model="rule.action" style="width: 130px">
                <el-option v-for="a in RULE_ACTIONS" :key="a.value" :label="a.label" :value="a.value" />
              </el-select>
              <el-select v-model="rule.target" placeholder="目标字段" filterable style="width: 190px; margin-left: 8px">
                <el-option v-for="f in entityFields" :key="f.code" :label="f.name + ' (' + f.code + ')'" :value="f.code" />
              </el-select>
            </div>
          </div>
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

    <el-dialog v-model="subVisible" title="插入子表" width="760px">
      <el-form :model="subForm" label-width="90px">
        <el-form-item label="标题">
          <el-input v-model="subForm.label" placeholder="如 联系人明细" />
        </el-form-item>
        <el-form-item label="子实体" required>
          <el-select v-model="subForm.entityId" style="width: 100%" @change="onSubEntityChange">
            <el-option
              v-for="e in subEntities"
              :key="e.id"
              :label="e.name + ' (' + e.code + ')'"
              :value="e.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="外键字段" required>
          <el-select v-model="subForm.foreignKey" style="width: 100%" placeholder="子实体里指向主表的字段">
            <el-option v-for="f in subFields" :key="f.code" :label="f.name + ' (' + f.code + ')'" :value="f.code" />
          </el-select>
        </el-form-item>
        <el-form-item label="明细列" required>
          <div class="sub-col-table">
            <div v-for="(c, i) in subForm.columns" :key="i" class="sub-col-row">
              <el-select v-model="c.field" placeholder="字段" style="width: 180px" @change="onSubColFieldChange(c)">
                <el-option v-for="f in subFields" :key="f.code" :label="f.name + ' (' + f.code + ')'" :value="f.code" />
              </el-select>
              <el-select v-model="c.control" style="width: 120px">
                <el-option v-for="o in SUB_CONTROLS" :key="o.value" :label="o.label" :value="o.value" />
              </el-select>
              <el-input
                v-if="c.control === 'select'"
                v-model="c.dictCode"
                placeholder="字典编码"
                style="width: 150px"
              />
              <el-button link type="danger" @click="removeSubCol(i)">删除</el-button>
            </div>
            <el-button link type="primary" @click="addSubCol">+ 添加列</el-button>
            <div class="sub-tip">下拉控件必须填字典编码，其余控件可留空；不填控件按单行文本处理</div>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="subVisible = false">取消</el-button>
        <el-button type="primary" @click="insertSubtable">插入</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="previewVisible" title="表单预览" size="820px">
      <form-renderer :schema="previewSchema" :model="previewModel2" />
      <template #footer>
        <el-button @click="previewVisible = false">关闭</el-button>
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import FormRenderer from '@/components/FormRenderer.vue'
import { fetchApps, type AppRow } from '@/api/app'
import { fetchEntities, fetchEntity, type EntityRow } from '@/api/entity'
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
const tab = ref('design')
const schemaText = ref('')
const jsonError = ref('')

const previewVisible = ref(false)
const previewSchema = ref<Record<string, unknown> | null>(null)
const previewModel = ref<Record<string, unknown>>({})
const previewModel2 = ref<Record<string, unknown>>({})

/** 联动规则编辑器：动作/操作符枚举与后端 FormService 保持一致。 */
const RULE_ACTIONS = [
  { value: 'SHOW', label: '显示' },
  { value: 'HIDE', label: '隐藏' },
  { value: 'ENABLE', label: '启用' },
  { value: 'DISABLE', label: '禁用' },
  { value: 'REQUIRED', label: '必填' },
  { value: 'OPTIONAL', label: '非必填' }
]
const RULE_OPS = [
  { value: 'eq', label: '等于' },
  { value: 'ne', label: '不等于' },
  { value: 'in', label: '属于' },
  { value: 'notnull', label: '有值' },
  { value: 'isnull', label: '为空' }
]

interface RuleCondDraft {
  field: string
  op: string
  value: string
}

interface RuleDraft {
  target: string
  action: string
  when: RuleCondDraft[]
}

const entityFields = ref<{ code: string; name: string }[]>([])
const rulesDraft = ref<RuleDraft[]>([])

// 插入子表对话框
const subVisible = ref(false)
const subEntities = ref<EntityRow[]>([])
const subFields = ref<{ code: string; name: string; dataType?: string; dictCode?: string | null }[]>([])
const SUB_CONTROLS = [
  { value: 'input', label: '单行文本' },
  { value: 'textarea', label: '多行文本' },
  { value: 'number', label: '数字' },
  { value: 'select', label: '下拉' },
  { value: 'date', label: '日期' },
  { value: 'switch', label: '开关' }
]
interface SubCol {
  field: string
  control: string
  dictCode: string
}
const subForm = reactive({
  label: '明细',
  entityId: 0,
  foreignKey: '',
  columns: [] as SubCol[]
})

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

/* ------------------------- 可视化拖拽设计 ------------------------- */

interface DesignNode {
  uid: number
  type: string
  field: string
  label: string
  span: number
  required: boolean
  placeholder: string
  dictCode: string
  /** 子表节点原样保留，不参与属性编辑 */
  raw?: Record<string, unknown>
}

const PALETTE = [
  { type: 'input', label: '单行文本', icon: '文' },
  { type: 'textarea', label: '多行文本', icon: '段' },
  { type: 'number', label: '数字', icon: '#' },
  { type: 'amount', label: '金额', icon: '¥' },
  { type: 'select', label: '下拉选择', icon: '▾' },
  { type: 'date', label: '日期', icon: '日' },
  { type: 'datetime', label: '日期时间', icon: '时' },
  { type: 'switch', label: '开关', icon: '◉' },
  { type: 'subtable', label: '子表', icon: '田' }
]

interface DesignGroup {
  uid: number
  title: string
  collapsed: boolean
  /** 在原始 schema children 里的 group 索引，用于继承额外属性；-1 表示新分组 */
  rawIndex: number
  nodes: DesignNode[]
}

const MAX_GROUPS = 8
const MAX_FIELDS = 60
const SPAN_OPTIONS = [6, 8, 12, 16, 18, 24]

const designGroups = ref<DesignGroup[]>([])
const activeGroup = ref(0)
const activeIndex = ref(-1)
const dragIndex = ref(-1)
const dragPayload = ref<{ kind: 'new' | 'move'; type?: string; g?: number; n?: number } | null>(null)
let uidSeed = 1

const activeGroupObj = computed(() => designGroups.value[activeGroup.value] || null)
const activeNode = computed(() => {
  const g = activeGroupObj.value
  return g && activeIndex.value >= 0 ? g.nodes[activeIndex.value] : null
})
const totalNodes = computed(() => designGroups.value.reduce((sum, g) => sum + g.nodes.length, 0))

function typeLabel(type: string) {
  return PALETTE.find(p => p.type === type)?.label || type
}

function spanLabel(span: number) {
  if (span >= 24) return '整行'
  if (span === 12) return '半行'
  return `${span}/24`
}

function newGroup(title: string, rawIndex = -1): DesignGroup {
  return { uid: uidSeed++, title, collapsed: false, rawIndex, nodes: [] }
}

function buildNode(node: Record<string, unknown>): DesignNode {
  const type = String(node.type || 'input')
  const props = (node.props || {}) as Record<string, unknown>
  const validate = Array.isArray(node.validate) ? (node.validate as Record<string, unknown>[]) : []
  return {
    uid: uidSeed++,
    type,
    field: String(node.field || ''),
    label: String(node.label || ''),
    span: Number(node.span || 12),
    required: !!validate[0]?.required,
    placeholder: String(props.placeholder || ''),
    dictCode: String(props.dictCode || ''),
    raw: type === 'subtable' ? { ...node } : undefined
  }
}

/** 进入设计页签或切换表单时，从 schemaText 解析出全部分组与画布节点。 */
function parseDesign() {
  designGroups.value = []
  activeGroup.value = 0
  activeIndex.value = -1
  let root: Record<string, unknown> | null = null
  try {
    root = schemaText.value.trim() ? JSON.parse(schemaText.value) : null
  } catch (e) {
    root = null
  }
  if (!root) {
    designGroups.value.push(newGroup('基本信息'))
    return
  }
  const children = Array.isArray(root.children) ? (root.children as Record<string, unknown>[]) : []
  const groupRaws = children.filter(c => c && typeof c === 'object' && c.type === 'group')
  const loose = children.filter(c => c && typeof c === 'object' && c.type !== 'group')
  for (let ri = 0; ri < groupRaws.length; ri++) {
    const g = groupRaws[ri]
    const kids = Array.isArray(g.children) ? (g.children as Record<string, unknown>[]) : []
    designGroups.value.push({
      uid: uidSeed++,
      title: String(g.title || '分组'),
      collapsed: !!g.collapsed,
      rawIndex: ri,
      nodes: kids.filter(c => c && typeof c === 'object' && c.type !== 'group').map(buildNode)
    })
  }
  if (loose.length) {
    const basic = newGroup('基本信息')
    basic.nodes = loose.map(buildNode)
    designGroups.value.push(basic)
  }
  if (!designGroups.value.length) designGroups.value.push(newGroup('基本信息'))
}

/** 画布节点回写成 FormSchema，写回 schemaText（保留 layout / rules / 子表节点）。 */
function syncDesign() {
  let root: Record<string, unknown>
  try {
    root = schemaText.value.trim() ? JSON.parse(schemaText.value) : {}
  } catch (e) {
    root = {}
  }
  if (!root.schemaVersion) {
    root = {
      schemaVersion: '1.0',
      formId: form.id || 0,
      code: form.code,
      entityId: entityId.value || 0,
      layout: { type: 'grid', gutter: 16, labelWidth: 120, labelPosition: 'right' },
      children: [],
      rules: []
    }
  }
  const toSchemaNode = (node: DesignNode) => {
    if (node.raw) return node.raw
    const item: Record<string, unknown> = {
      type: node.type,
      field: node.field,
      label: node.label,
      span: node.span,
      props: {} as Record<string, unknown>
    }
    const props = item.props as Record<string, unknown>
    if (node.placeholder) props.placeholder = node.placeholder
    if (node.type === 'select' && node.dictCode) props.dictCode = node.dictCode
    item.validate = [{ required: node.required, message: `${node.label || node.field}${node.required ? '不能为空' : '格式不正确'}` }]
    return item
  }
  const rawGroups = (Array.isArray(root.children) ? (root.children as Record<string, unknown>[]) : [])
    .filter(g => g && typeof g === 'object' && g.type === 'group')
  // 松散节点在 parseDesign 时已并入「基本信息」组，这里不再重复写回。
  const filled = designGroups.value.filter(g => g.nodes.length > 0)
  const source = filled.length ? filled : designGroups.value.slice(0, 1)
  root.children = source.map((group, gi) => ({
    ...(group.rawIndex >= 0 && rawGroups[group.rawIndex] ? rawGroups[group.rawIndex] : {}),
    type: 'group',
    title: group.title || `分组${gi + 1}`,
    collapsed: group.collapsed,
    children: group.nodes.map(toSchemaNode)
  }))
  schemaText.value = JSON.stringify(root, null, 2)
  jsonError.value = ''
}

function onTabChange(name: string | number) {
  if (name === 'design') {
    parseDesign()
  } else if (name === 'json') {
    syncDesign()
  } else if (name === 'rules') {
    syncDesign()
    loadRulesFromSchema()
  }
}

function onPaletteDragStart(event: DragEvent, type: string) {
  dragPayload.value = { kind: 'new', type }
  event.dataTransfer?.setData('text/plain', type)
}

function onNodeDragStart(event: DragEvent, gi: number, ni: number) {
  dragIndex.value = ni
  dragPayload.value = { kind: 'move', g: gi, n: ni }
  event.dataTransfer?.setData('text/plain', `${gi}:${ni}`)
}

function selectNode(gi: number, ni: number) {
  activeGroup.value = gi
  activeIndex.value = ni
}

function onCanvasDrop(event: DragEvent, gi: number, ni: number) {
  const payload = dragPayload.value
  dragPayload.value = null
  dragIndex.value = -1
  if (!payload) return
  const target = designGroups.value[gi]
  if (!target) return
  if (payload.kind === 'move' && typeof payload.g === 'number' && typeof payload.n === 'number') {
    const source = designGroups.value[payload.g]
    if (!source) return
    const from = payload.n
    if (payload.g === gi && (from === ni || from + 1 === ni)) return
    const [item] = source.nodes.splice(from, 1)
    const to = payload.g === gi && from < ni ? ni - 1 : ni
    target.nodes.splice(to, 0, item)
    selectNode(gi, to)
    syncDesign()
    return
  }
  if (payload.kind === 'new' && payload.type) {
    insertNode(payload.type, gi, ni)
  }
}

function addNode(type: string) {
  const gi = activeGroupObj.value ? activeGroup.value : 0
  const group = designGroups.value[gi]
  insertNode(type, gi, group ? group.nodes.length : 0)
}

function insertNode(type: string, gi: number, ni: number) {
  if (type === 'subtable') {
    openSubDialog()
    return
  }
  const group = designGroups.value[gi]
  if (!group) return
  if (totalNodes.value >= MAX_FIELDS) {
    ElMessage.warning(`一张表单最多 ${MAX_FIELDS} 个字段`)
    return
  }
  const used = designGroups.value.flatMap(g => g.nodes.map(n => n.field))
  const field = entityFields.value.find(f => f.code && !used.includes(f.code))
  const node: DesignNode = {
    uid: uidSeed++,
    type,
    field: field?.code || '',
    label: field?.name || typeLabel(type),
    span: 12,
    required: false,
    placeholder: field ? `请输入${field.name}` : '',
    dictCode: ''
  }
  group.nodes.splice(ni, 0, node)
  selectNode(gi, ni)
  syncDesign()
}

function removeNode(gi: number, ni: number) {
  const group = designGroups.value[gi]
  if (!group) return
  group.nodes.splice(ni, 1)
  activeGroup.value = gi
  activeIndex.value = Math.min(activeIndex.value, group.nodes.length - 1)
  syncDesign()
}

function moveNode(gi: number, ni: number, step: number) {
  const group = designGroups.value[gi]
  if (!group) return
  const to = ni + step
  if (to < 0 || to >= group.nodes.length) return
  const [item] = group.nodes.splice(ni, 1)
  group.nodes.splice(to, 0, item)
  selectNode(gi, to)
  syncDesign()
}

function addGroup() {
  if (designGroups.value.length >= MAX_GROUPS) {
    ElMessage.warning(`最多 ${MAX_GROUPS} 个分组`)
    return
  }
  designGroups.value.push(newGroup(`分组${designGroups.value.length + 1}`))
  activeGroup.value = designGroups.value.length - 1
  activeIndex.value = -1
  syncDesign()
}

function removeGroup(gi: number) {
  if (designGroups.value.length <= 1) {
    ElMessage.warning('至少保留一个分组')
    return
  }
  const group = designGroups.value[gi]
  if (group && group.nodes.length) {
    ElMessageBox.confirm(`分组「${group.title}」下还有 ${group.nodes.length} 个字段，删除会一并移除`, '提示', { type: 'warning' })
      .then(() => doRemoveGroup(gi))
      .catch(() => {})
    return
  }
  doRemoveGroup(gi)
}

function doRemoveGroup(gi: number) {
  designGroups.value.splice(gi, 1)
  activeGroup.value = Math.min(activeGroup.value, designGroups.value.length - 1)
  activeIndex.value = -1
  syncDesign()
}

function moveGroup(gi: number, step: number) {
  const to = gi + step
  if (to < 0 || to >= designGroups.value.length) return
  const [item] = designGroups.value.splice(gi, 1)
  designGroups.value.splice(to, 0, item)
  activeGroup.value = to
  syncDesign()
}

function addNodeToGroup(gi: number, type: string) {
  const group = designGroups.value[gi]
  if (!group) return
  insertNode(type, gi, group.nodes.length)
}

function onFieldChange() {
  const node = activeNode.value
  if (!node) return
  const f = entityFields.value.find(x => x.code === node.field)
  if (f) node.label = f.name
  syncDesign()
}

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
  tab.value = 'design'
  drawerVisible.value = true
  // 让后端按实体字段生成默认 schema：先取一份临时预览
  try {
    const temp = await previewDefaultSchema()
    schemaText.value = temp
    loadRulesFromSchema()
    parseDesign()
  } catch (e) {
    schemaText.value = ''
  }
}

async function fetchEntityDetail() {
  const res = await fetch(`/api/model/entity/${entityId.value}`, {
    headers: { Authorization: `Bearer ${localStorage.getItem('lc_token') || ''}` }
  })
  const json = await res.json()
  return json.data as Record<string, unknown>
}

/** 按实体字段生成默认 schema 预览文本。 */
async function previewDefaultSchema() {
  const detail = await fetchEntityDetail()
  entityFields.value = ((detail.fields || []) as Record<string, unknown>[]).map(f => ({
    code: String(f.code),
    name: String(f.name)
  }))
  const children = ((detail.fields || []) as Record<string, unknown>[]).map(f => ({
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
  tab.value = 'design'
  drawerVisible.value = true
  try {
    const entityDetail = await fetchEntityDetail()
    entityFields.value = ((entityDetail.fields || []) as Record<string, unknown>[]).map(f => ({
      code: String(f.code),
      name: String(f.name)
    }))
  } catch (e) {
    entityFields.value = []
  }
  loadRulesFromSchema()
  parseDesign()
}

/** 把 schema 里的 rules 读进编辑草稿。 */
function loadRulesFromSchema() {
  const raw = parsedSchema.value?.rules
  if (!Array.isArray(raw)) {
    rulesDraft.value = []
    return
  }
  rulesDraft.value = raw.map((r: Record<string, unknown>) => ({
    target: String(r.target || ''),
    action: String(r.action || 'HIDE').toUpperCase(),
    when: Array.isArray(r.when)
      ? (r.when as Record<string, unknown>[]).map(c => ({
          field: String(c.field || ''),
          op: String(c.op || 'eq'),
          value: c.value === undefined || c.value === null ? '' : String(c.value)
        }))
      : [{ field: '', op: 'eq', value: '' }]
  }))
}

/** 把编辑草稿写回 schemaText，让 JSON 与规则两个页签一致。 */
function syncRules() {
  const base = parsedSchema.value
  if (!base) return
  const next = { ...base } as Record<string, unknown>
  next.rules = rulesDraft.value.map(r => ({
    target: r.target,
    action: r.action,
    when: r.when.map(c => {
      const cond: Record<string, unknown> = { field: c.field, op: c.op }
      if (c.op !== 'isnull' && c.op !== 'notnull') cond.value = c.value
      return cond
    })
  }))
  schemaText.value = JSON.stringify(next, null, 2)
}

function addRule() {
  if (rulesDraft.value.length >= 30) {
    ElMessage.warning('最多 30 条规则')
    return
  }
  rulesDraft.value.push({ target: '', action: 'HIDE', when: [{ field: '', op: 'eq', value: '' }] })
  syncRules()
}

function removeRule(index: number) {
  rulesDraft.value.splice(index, 1)
  syncRules()
}

function addCond(rule: RuleDraft) {
  if (rule.when.length >= 5) {
    ElMessage.warning('单条规则最多 5 个条件')
    return
  }
  rule.when.push({ field: '', op: 'eq', value: '' })
  syncRules()
}

function removeCond(rule: RuleDraft, index: number) {
  rule.when.splice(index, 1)
  syncRules()
}

// 规则页签的编码改动同样要回写到 schemaText
watch(rulesDraft, () => syncRules(), { deep: true })

// tab 切换不触发 openEdit，切回规则页签需要重新从 JSON 读取
watch(tab, value => {
  if (value === 'rules') loadRulesFromSchema()
})

// ---- 插入子表节点 ----

async function openSubDialog() {
  if (!parsedSchema.value) {
    ElMessage.error('请先修正表单 JSON 语法')
    return
  }
  if (!appId.value) {
    ElMessage.error('未选择应用')
    return
  }
  subEntities.value = (await fetchEntities(appId.value)).filter(e => e.id !== entityId.value)
  subForm.label = '明细'
  subForm.entityId = subEntities.value.length ? subEntities.value[0].id : 0
  subForm.foreignKey = ''
  subForm.columns = []
  await onSubEntityChange()
  subVisible.value = true
}

async function onSubEntityChange() {
  subForm.foreignKey = ''
  subForm.columns = []
  subFields.value = []
  if (!subForm.entityId) return
  const detail = await fetchEntity(subForm.entityId)
  subFields.value = (detail.fields || []).map(f => ({
    code: f.code,
    name: f.name,
    dataType: f.dataType,
    dictCode: f.dictCode
  }))
}

/** 按字段类型给列控件的默认值：字典字段优先下拉，数字/日期/长文本自动对应。 */
function guessControl(f: { dataType?: string; dictCode?: string | null } | undefined) {
  if (!f) return 'input'
  if (f.dictCode) return 'select'
  const t = (f.dataType || '').toUpperCase()
  if (t === 'INT' || t === 'BIGINT' || t === 'DECIMAL') return 'number'
  if (t === 'DATE' || t === 'DATETIME') return 'date'
  if (t === 'TEXT' || t === 'LONGTEXT') return 'textarea'
  return 'input'
}

function addSubCol() {
  if (subForm.columns.length >= 20) {
    ElMessage.warning('明细列最多 20 列')
    return
  }
  const used = new Set(subForm.columns.map(c => c.field))
  const next = subFields.value.find(f => !used.has(f.code))
  subForm.columns.push({
    field: next?.code || '',
    control: guessControl(next),
    dictCode: (next?.dictCode as string) || ''
  })
}

function removeSubCol(index: number) {
  subForm.columns.splice(index, 1)
}

function onSubColFieldChange(col: SubCol) {
  const f = subFields.value.find(x => x.code === col.field)
  col.control = guessControl(f)
  col.dictCode = (f?.dictCode as string) || ''
}

function insertSubtable() {
  const base = parsedSchema.value
  if (!base) return
  if (!subForm.entityId || !subForm.foreignKey || !subForm.columns.length) {
    ElMessage.error('请选择子实体、外键字段与明细列')
    return
  }
  const picked = subForm.columns.map(c => c.field).filter(Boolean)
  if (picked.length !== subForm.columns.length) {
    ElMessage.error('存在未选择字段的明细列')
    return
  }
  if (new Set(picked).size !== picked.length) {
    ElMessage.error('明细列字段不能重复')
    return
  }
  for (const c of subForm.columns) {
    if (c.control === 'select' && !c.dictCode.trim()) {
      ElMessage.error('下拉列 ' + c.field + ' 必须填写字典编码')
      return
    }
  }
  const next = { ...base } as Record<string, unknown>
  const children = Array.isArray(next.children) ? [...(next.children as unknown[])] : []
  children.push({
    type: 'subtable',
    label: subForm.label || '明细',
    span: 24,
    props: {
      entityId: subForm.entityId,
      foreignKey: subForm.foreignKey,
      columns: subForm.columns.map(c => {
        const f = subFields.value.find(x => x.code === c.field)
        const item: Record<string, unknown> = {
          field: c.field,
          label: f?.name || c.field,
          control: c.control
        }
        if (c.control === 'select') item.dictCode = c.dictCode.trim()
        return item
      })
    }
  })
  next.children = children
  schemaText.value = JSON.stringify(next, null, 2)
  subVisible.value = false
  if (tab.value === 'design') parseDesign()
  ElMessage.success('已插入子表节点，保存后生效')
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
  loadRulesFromSchema()
  if (tab.value === 'design') parseDesign()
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
  if (tab.value === 'design') syncDesign()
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

.sub-col-table {
  width: 100%;
}

.sub-col-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}

.sub-tip {
  font-size: 12px;
  color: #909399;
  line-height: 1.6;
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

.rule-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
}

.rule-bar .hint {
  flex: 1;
  font-size: 12px;
  color: #909399;
}

.rule-card {
  border: 1px solid #e4e7ed;
  border-radius: 6px;
  padding: 10px 12px 12px;
  margin-bottom: 10px;
  background: #fcfcfd;
}

.rule-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}

.rule-no {
  font-size: 12px;
  font-weight: 600;
  color: #6f5cf1;
}

.rule-line {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin-top: 8px;
}

.rule-label {
  flex: none;
  width: 22px;
  line-height: 32px;
  font-size: 12px;
  color: #606266;
}

.rule-conds {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.cond-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

/* 可视化拖拽设计 */
.drag-designer {
  display: grid;
  grid-template-columns: 150px minmax(0, 1fr) 260px;
  gap: 12px;
  min-height: 460px;
}

.palette,
.node-props {
  border: 1px solid #e4e7ed;
  border-radius: 6px;
  padding: 10px;
  background: #fafbfc;
}

.palette-title {
  font-size: 13px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 8px;
}

.palette-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 7px 10px;
  margin-bottom: 6px;
  border: 1px dashed #dcdfe6;
  border-radius: 4px;
  background: #fff;
  font-size: 13px;
  cursor: grab;
  user-select: none;
}

.palette-item:hover {
  border-color: #409eff;
  color: #409eff;
}

.palette-icon {
  width: 18px;
  text-align: center;
  color: #909399;
}

.palette-tip {
  margin-top: 10px;
  font-size: 12px;
  line-height: 1.5;
  color: #909399;
}

.canvas {
  border: 1px solid #e4e7ed;
  border-radius: 6px;
  padding: 10px;
  background: #fff;
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-height: 300px;
}

.canvas-empty {
  padding: 40px 12px;
  text-align: center;
  color: #909399;
  font-size: 13px;
  border: 1px dashed #dcdfe6;
  border-radius: 4px;
}

.canvas-empty.small {
  padding: 20px 8px;
}

.node-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 9px 12px;
  border: 1px solid #dcdfe6;
  border-left: 3px solid #c0c4cc;
  border-radius: 4px;
  background: #fff;
  cursor: grab;
}

.node-card.active {
  border-color: #409eff;
  border-left-color: #409eff;
  box-shadow: 0 0 0 2px rgba(64, 158, 255, 0.12);
}

.node-card.dragging {
  opacity: 0.5;
}

.node-main {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.node-label {
  font-size: 13px;
  color: #303133;
}

.node-field {
  font-size: 12px;
  color: #909399;
}

.node-required {
  font-size: 12px;
  color: #f56c6c;
}

.node-span {
  font-size: 12px;
  color: #b1b3b8;
}

.node-actions {
  flex: none;
}

.props-actions {
  margin-top: 10px;
  text-align: right;
}

.canvas-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: 12px;
  color: #909399;
}

.group-card {
  border: 1px solid #e4e7ed;
  border-radius: 6px;
  background: #fafafa;
}

.group-card.is-active {
  border-color: #c6e2ff;
}

.group-head {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  border-bottom: 1px dashed #e4e7ed;
  background: #f5f7fa;
  border-radius: 6px 6px 0 0;
}

.group-drag {
  color: #c0c4cc;
  font-size: 12px;
  cursor: grab;
}

.group-title-input {
  width: 180px;
}

.group-count {
  margin-left: auto;
  font-size: 12px;
  color: #909399;
}

.group-body {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  padding: 10px;
  min-height: 76px;
}

.group-body .canvas-empty {
  flex: 1 1 100%;
  margin: 0;
  padding: 18px 12px;
}

.group-body .node-card {
  box-sizing: border-box;
  flex-direction: column;
  align-items: stretch;
  gap: 4px;
  padding: 7px 9px;
  cursor: grab;
}

.group-body .node-main {
  flex-wrap: wrap;
  gap: 6px;
}

.group-body .node-actions {
  text-align: right;
}

.group-foot {
  display: flex;
  gap: 4px;
  padding: 0 10px 8px;
}
</style>