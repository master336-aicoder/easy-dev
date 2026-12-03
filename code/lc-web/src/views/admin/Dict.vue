<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">数据字典</h2>
        <p class="page-desc">维护枚举类型与字典项，前端下拉与表单选项统一从此读取</p>
      </div>
      <div class="page-actions">
        <el-button @click="loadTypes">刷新</el-button>
        <el-button type="primary" @click="openTypeCreate">
          <el-icon><Plus /></el-icon> 新增类型
        </el-button>
      </div>
    </div>

    <el-row :gutter="16">
      <el-col :span="11">
        <el-table
          v-loading="typeLoading"
          :data="types"
          border
          highlight-current-row
          @current-change="selectType"
        >
          <el-table-column prop="code" label="类型编码" width="150" />
          <el-table-column prop="name" label="类型名称" min-width="120" />
          <el-table-column prop="itemCount" label="项数" width="70" align="center" />
          <el-table-column label="操作" width="120" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click.stop="openTypeEdit(row)">编辑</el-button>
              <el-button link type="danger" @click.stop="removeType(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-col>

      <el-col :span="13">
        <div class="item-head">
          <span class="item-title">
            <template v-if="currentType">「{{ currentType.name }}」的字典项</template>
            <template v-else>请先在左侧选择字典类型</template>
          </span>
          <el-button type="primary" size="small" :disabled="!currentType" @click="openItemCreate">
            <el-icon><Plus /></el-icon> 新增字典项
          </el-button>
        </div>

        <el-table v-loading="itemLoading" :data="items" border>
          <el-table-column prop="label" label="显示文本" min-width="120" />
          <el-table-column prop="value" label="存储值" min-width="110" />
          <el-table-column prop="sort" label="排序" width="70" align="center" />
          <el-table-column label="操作" width="120" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openItemEdit(row)">编辑</el-button>
              <el-button link type="danger" @click="removeItem(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-col>
    </el-row>

    <el-dialog v-model="typeDialog" :title="typeForm.id ? '编辑字典类型' : '新增字典类型'" width="460px">
      <el-form ref="typeFormRef" :model="typeForm" :rules="typeRules" label-width="92px">
        <el-form-item label="类型编码" prop="code">
          <el-input v-model="typeForm.code" :disabled="!!typeForm.id" placeholder="如 order_status" />
        </el-form-item>
        <el-form-item label="类型名称" prop="name">
          <el-input v-model="typeForm.name" placeholder="如 订单状态" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="typeForm.remark" type="textarea" :rows="2" placeholder="选填" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="typeDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitType">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="itemDialog" :title="itemForm.id ? '编辑字典项' : '新增字典项'" width="460px">
      <el-form ref="itemFormRef" :model="itemForm" :rules="itemRules" label-width="92px">
        <el-form-item label="显示文本" prop="label">
          <el-input v-model="itemForm.label" placeholder="如 已完成" />
        </el-form-item>
        <el-form-item label="存储值" prop="value">
          <el-input v-model="itemForm.value" placeholder="如 3" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="itemForm.sort" :min="0" :max="9999" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="itemDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitItem">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import {
  createDictItem,
  createDictType,
  deleteDictItem,
  deleteDictType,
  fetchDictItems,
  fetchDictTypes,
  updateDictItem,
  updateDictType,
  type DictItem,
  type DictType
} from '@/api/dict'

const typeLoading = ref(false)
const itemLoading = ref(false)
const saving = ref(false)
const types = ref<DictType[]>([])
const items = ref<DictItem[]>([])
const currentType = ref<DictType | null>(null)

const typeDialog = ref(false)
const itemDialog = ref(false)
const typeFormRef = ref<FormInstance>()
const itemFormRef = ref<FormInstance>()

const typeForm = reactive({ id: 0, code: '', name: '', remark: '' })
const itemForm = reactive({ id: 0, label: '', value: '', sort: 0 })

const typeRules = {
  code: [{ required: true, message: '请输入类型编码', trigger: 'blur' }],
  name: [{ required: true, message: '请输入类型名称', trigger: 'blur' }]
}
const itemRules = {
  label: [{ required: true, message: '请输入显示文本', trigger: 'blur' }],
  value: [{ required: true, message: '请输入存储值', trigger: 'blur' }]
}

async function loadTypes() {
  typeLoading.value = true
  try {
    types.value = await fetchDictTypes()
    if (currentType.value) {
      const found = types.value.find(t => t.code === currentType.value?.code) || null
      currentType.value = found
      if (found) await loadItems(found.code)
      else items.value = []
    }
  } finally {
    typeLoading.value = false
  }
}

async function loadItems(typeCode: string) {
  itemLoading.value = true
  try {
    items.value = await fetchDictItems(typeCode)
  } finally {
    itemLoading.value = false
  }
}

async function selectType(row: DictType | null) {
  currentType.value = row
  if (row) await loadItems(row.code)
  else items.value = []
}

function openTypeCreate() {
  typeForm.id = 0
  typeForm.code = ''
  typeForm.name = ''
  typeForm.remark = ''
  typeFormRef.value?.clearValidate()
  typeDialog.value = true
}

function openTypeEdit(row: DictType) {
  typeForm.id = row.id
  typeForm.code = row.code
  typeForm.name = row.name
  typeForm.remark = row.remark || ''
  typeDialog.value = true
}

async function submitType() {
  const valid = await typeFormRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    if (typeForm.id) {
      await updateDictType(typeForm.id, { name: typeForm.name, remark: typeForm.remark })
      ElMessage.success('已保存')
    } else {
      await createDictType({ code: typeForm.code, name: typeForm.name, remark: typeForm.remark })
      ElMessage.success('已新增')
    }
    typeDialog.value = false
    await loadTypes()
  } finally {
    saving.value = false
  }
}

async function removeType(row: DictType) {
  await ElMessageBox.confirm(`确认删除字典类型「${row.name}」及其字典项？`, '提示', { type: 'warning' })
  await deleteDictType(row.id)
  ElMessage.success('已删除')
  if (currentType.value?.id === row.id) {
    currentType.value = null
    items.value = []
  }
  await loadTypes()
}

function openItemCreate() {
  itemForm.id = 0
  itemForm.label = ''
  itemForm.value = ''
  itemForm.sort = 0
  itemFormRef.value?.clearValidate()
  itemDialog.value = true
}

function openItemEdit(row: DictItem) {
  itemForm.id = row.id
  itemForm.label = row.label
  itemForm.value = row.value
  itemForm.sort = row.sort
  itemDialog.value = true
}

async function submitItem() {
  const valid = await itemFormRef.value?.validate().catch(() => false)
  if (!valid || !currentType.value) return
  saving.value = true
  try {
    if (itemForm.id) {
      await updateDictItem(itemForm.id, {
        typeCode: currentType.value.code,
        label: itemForm.label,
        value: itemForm.value,
        sort: itemForm.sort
      })
      ElMessage.success('已保存')
    } else {
      await createDictItem({
        typeCode: currentType.value.code,
        label: itemForm.label,
        value: itemForm.value,
        sort: itemForm.sort
      })
      ElMessage.success('已新增')
    }
    itemDialog.value = false
    await loadTypes()
  } finally {
    saving.value = false
  }
}

async function removeItem(row: DictItem) {
  await ElMessageBox.confirm(`确认删除字典项「${row.label}」？`, '提示', { type: 'warning' })
  await deleteDictItem(row.id)
  ElMessage.success('已删除')
  await loadTypes()
}

onMounted(loadTypes)
</script>

<style scoped>
.item-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.item-title {
  font-size: 14px;
  color: #1f2937;
}
</style>
