<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">组织架构</h2>
        <p class="page-desc">维护部门层级与负责人，拖拽节点可调整层级与顺序，存在下级或用户的部门不可删除</p>
      </div>
      <div class="page-actions">
        <el-button @click="load">刷新</el-button>
        <el-button type="primary" @click="openCreate(null)">
          <el-icon><Plus /></el-icon> 新增根部门
        </el-button>
      </div>
    </div>

    <el-tree
      v-loading="loading"
      :data="tree"
      node-key="id"
      default-expand-all
      draggable
      :allow-drop="allowDrop"
      :expand-on-click-node="false"
      :props="{ label: 'name', children: 'children' }"
      class="dept-tree"
      @node-drop="handleDrop"
    >
      <template #default="{ data }">
        <div class="dept-node">
          <div class="dept-info">
            <span class="dept-name">{{ data.name }}</span>
            <el-tag size="small" type="info" class="dept-code">{{ data.code }}</el-tag>
            <span class="dept-leader">负责人：{{ data.leader || '—' }}</span>
          </div>
          <div class="dept-actions">
            <el-button link type="primary" @click.stop="openCreate(data)">新增下级</el-button>
            <el-button link type="primary" @click.stop="openEdit(data)">编辑</el-button>
            <el-button link type="danger" @click.stop="remove(data)">删除</el-button>
          </div>
        </div>
      </template>
    </el-tree>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑部门' : '新增部门'" width="480px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
        <el-form-item label="上级部门">
          <el-tree-select
            v-model="form.parentId"
            :data="parentOptions"
            :props="{ label: 'name', children: 'children' }"
            node-key="id"
            check-strictly
            clearable
            placeholder="不选则为根部门"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="部门编码" prop="code">
          <el-input v-model="form.code" placeholder="如 RD_CENTER" />
        </el-form-item>
        <el-form-item label="部门名称" prop="name">
          <el-input v-model="form.name" placeholder="如 研发中心" />
        </el-form-item>
        <el-form-item label="负责人">
          <el-input v-model="form.leader" placeholder="选填" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sort" :min="0" :max="9999" />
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
import { ElMessage, ElMessageBox, type FormInstance } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { createDept, deleteDept, fetchDeptTree, moveDept, updateDept, type DeptNode } from '@/api/dept'

const loading = ref(false)
const saving = ref(false)
const tree = ref<DeptNode[]>([])
const dialogVisible = ref(false)
const formRef = ref<FormInstance>()

const form = reactive({
  id: 0,
  parentId: null as number | null,
  code: '',
  name: '',
  leader: '',
  sort: 0
})

const rules = {
  code: [{ required: true, message: '请输入部门编码', trigger: 'blur' }],
  name: [{ required: true, message: '请输入部门名称', trigger: 'blur' }]
}

const parentOptions = computed(() => {
  const filter = (nodes: DeptNode[]): DeptNode[] =>
    nodes
      .filter(n => n.id !== form.id)
      .map(n => ({ ...n, children: filter(n.children || []) }))
  return filter(tree.value)
})

async function load() {
  loading.value = true
  try {
    tree.value = await fetchDeptTree()
  } finally {
    loading.value = false
  }
}

function reset() {
  form.id = 0
  form.parentId = null
  form.code = ''
  form.name = ''
  form.leader = ''
  form.sort = 0
  formRef.value?.clearValidate()
}

function openCreate(parent: DeptNode | null) {
  reset()
  form.parentId = parent ? parent.id : null
  dialogVisible.value = true
}

function openEdit(node: DeptNode) {
  reset()
  form.id = node.id
  form.code = node.code
  form.name = node.name
  form.leader = node.leader || ''
  form.sort = node.sort || 0
  const parent = node.parentId && node.parentId > 0 ? node.parentId : null
  form.parentId = parent
  dialogVisible.value = true
}

async function submit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    const payload = {
      parentId: form.parentId,
      code: form.code,
      name: form.name,
      leader: form.leader,
      sort: form.sort
    }
    if (form.id) {
      await updateDept(form.id, payload)
      ElMessage.success('已保存')
    } else {
      await createDept(payload)
      ElMessage.success('已新增')
    }
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function remove(node: DeptNode) {
  await ElMessageBox.confirm(`确认删除部门「${node.name}」？`, '提示', { type: 'warning' })
  await deleteDept(node.id)
  ElMessage.success('已删除')
  await load()
}

/** 禁止把节点拖到自己的子孙内部。 */
function allowDrop(dragging: any, drop: any, type: string): boolean {
  if (dragging.data.id === drop.data.id) return false
  if (type !== 'inner') return true
  const isDescendant = (node: any, id: number): boolean =>
    (node.childNodes || []).some((c: any) => c.data.id === id || isDescendant(c, id))
  return !isDescendant(dragging, drop.data.id)
}

async function handleDrop(dragging: any, drop: any, type: string) {
  const data = dragging.data as DeptNode
  let parentId: number | null = null
  let sort = 0
  if (type === 'inner') {
    parentId = drop.data.id
    sort = Math.max(0, (drop.childNodes?.length || 1) - 1)
  } else {
    const parent = drop.parent
    parentId = !parent || parent.level === 0 ? null : parent.data.id
    const siblings = (parent?.childNodes || []).filter((n: any) => n.data.id !== data.id)
    const idx = siblings.findIndex((n: any) => n.data.id === drop.data.id)
    sort = type === 'before' ? Math.max(0, idx) : idx + 1
  }
  try {
    await moveDept(data.id, parentId, sort)
    ElMessage.success('层级已更新')
  } finally {
    await load()
  }
}

onMounted(load)
</script>

<style scoped>
.dept-tree {
  border: 1px solid #ebeef5;
  border-radius: 6px;
  padding: 8px;
  background: #fff;
}

.dept-node {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
  padding-right: 8px;
}

.dept-info {
  display: flex;
  align-items: center;
  gap: 10px;
}

.dept-name {
  font-size: 14px;
  color: #1f2937;
}

.dept-leader {
  font-size: 12px;
  color: #6b7280;
}

.dept-actions {
  display: flex;
  gap: 4px;
}
</style>
