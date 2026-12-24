<template>
  <el-card shadow="never">
    <div class="toolbar">
      <el-input v-model="keyword" placeholder="编码或名称" clearable style="width:220px"
                @change="load" @keyup.enter="load" @clear="load" />
      <el-select v-model="status" placeholder="全部状态" clearable style="width:140px" @change="load">
        <el-option label="启用" value="ENABLED" />
        <el-option label="停用" value="DISABLED" />
      </el-select>
      <el-button @click="load">刷新</el-button>
      <el-button v-if="canEdit" type="primary" @click="editItem()">新增耗材</el-button>
      <el-button v-if="canEdit" @click="categoryVisible = true">分类管理</el-button>
      <span class="hint">停用后暂停新请领与新入库，已有库存仍可履行已核准请领、退回或消耗。</span>
    </div>
    <PagedRows :data="rows" v-slot="{rows: pageRows}">
    <el-table :data="pageRows" size="small" border stripe>
      <el-table-column prop="itemCode" label="耗材编码" width="120" />
      <el-table-column prop="itemName" label="名称" min-width="180" />
      <el-table-column prop="spec" label="规格" width="110" />
      <el-table-column prop="unit" label="单位" width="80" />
      <el-table-column prop="manufacturer" label="生产厂家" width="130" />
      <el-table-column prop="categoryName" label="分类" width="110" />
      <el-table-column prop="status" label="状态" width="100">
        <template #default="{ row }">
          <el-tag size="small" :type="row.status === 'ENABLED' ? 'success' : 'info'">
            {{ row.status === 'ENABLED' ? '启用' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column v-if="canEdit" label="操作" width="135">
        <template #default="{ row }">
          <el-button link type="primary" @click="editItem(row)">编辑</el-button>
          <el-button link type="primary" :loading="isPending('toggle-' + row.id)" @click="toggle(row)">
            {{ row.status === 'ENABLED' ? '停用' : '启用' }}
          </el-button>
        </template>
      </el-table-column>
    </el-table>
    </PagedRows>
  </el-card>
  <el-dialog v-model="itemVisible" :title="form.id ? '编辑耗材' : '新增耗材'" width="490px">
    <el-form label-width="90px">
      <el-form-item label="分类" required>
        <el-select v-model="form.categoryId">
          <el-option v-for="c in categories" :key="c.id" :label="c.categoryName" :value="c.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="耗材编码" required><el-input v-model.trim="form.itemCode" maxlength="32" /></el-form-item>
      <el-form-item label="名称" required><el-input v-model.trim="form.itemName" maxlength="100" /></el-form-item>
      <el-form-item label="规格"><el-input v-model.trim="form.spec" maxlength="100" /></el-form-item>
      <el-form-item label="发放单位" required><el-input v-model.trim="form.unit" maxlength="16" /></el-form-item>
      <el-form-item label="生产厂家"><el-input v-model.trim="form.manufacturer" maxlength="100" /></el-form-item>
    </el-form>
    <template #footer><el-button type="primary" :loading="saving" @click="saveItem">保存耗材</el-button></template>
  </el-dialog>
  <el-dialog v-model="categoryVisible" title="分类管理" width="550px" @closed="category = {}">
    <el-table :data="categories">
      <el-table-column prop="categoryCode" label="编码" />
      <el-table-column prop="categoryName" label="名称" />
      <el-table-column width="80">
        <template #default="{ row }">
          <el-button link type="primary" @click="category = { ...row }">编辑</el-button>
        </template>
      </el-table-column>
    </el-table>
    <div class="toolbar" style="margin-top:16px">
      <el-input v-model.trim="category.categoryCode" placeholder="分类编码" maxlength="32" />
      <el-input v-model.trim="category.categoryName" placeholder="分类名称" maxlength="100" />
      <el-button type="primary" :loading="saving" @click="saveCategory">{{ category.id ? '更新分类' : '新增分类' }}</el-button>
      <el-button v-if="category.id" :disabled="saving" @click="category = {}">取消</el-button>
    </div>
  </el-dialog>
</template>

<script setup>
import PagedRows from '../PagedRows.vue'
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api'
import { confirmAction, usePending } from '../idempotency'
import { useLatest } from '../latest'

import { canAccess } from '../session'

// 管理员和中心库可见编辑入口，其他角色只浏览目录。
const canEdit = computed(() => canAccess(['CENTRAL', 'ADMIN']))
const categories = ref([])
const category = ref({})
const form = ref({})
const categoryVisible = ref(false)
const itemVisible = ref(false)
const saving = ref(false)
const rows = ref([])
const keyword = ref('')
const status = ref('')
const listReq = useLatest()
const { isPending, run: runPending } = usePending()

// 空条件省略不传，按关键字和状态查耗材，仅用最后一次查询结果更新列表。
async function load() {
  const req = listReq.begin()
  try {
    const data = await api.items({
      keyword: keyword.value.trim() || undefined,
      status: status.value || undefined
    })
    if (req.isLatest()) rows.value = data || []
  } catch (e) {
    // api 层已提示；过期响应忽略
  }
}

// 锁定当前行并提示启停影响。确认后切换状态，再按原筛选条件刷新目录。
async function toggle(row) {
  const target = row
  if (!target || !target.id) return
  // 给操作键附上耗材主键，同一行在确认框关闭或更新完成前不能再次切换。
  await runPending('toggle-' + target.id, async () => {
    const next = target.status === 'ENABLED' ? 'DISABLED' : 'ENABLED'
    const stopping = next === 'DISABLED'
    const ok = await confirmAction(
      stopping
        ? `确认停用耗材 ${target.itemCode} ${target.itemName}？停用后暂停新请领与新入库，已有库存仍可履行已核准请领、退回或消耗。`
        : `确认启用耗材 ${target.itemCode} ${target.itemName}？启用后恢复新请领与新入库。`,
      stopping ? '停用耗材' : '启用耗材',
      { type: 'warning', confirmButtonText: stopping ? '确认停用' : '确认启用', cancelButtonText: '取消' }
    )
    if (!ok) return
    await api.setItemStatus(target.id, next)
    ElMessage.success('已' + (next === 'ENABLED' ? '启用' : '停用'))
    await load()
  })
}

// 复制所选行到编辑表单，新增时从空对象开始，取消不会修改列表中的原行。
function editItem(row = {}) {
  form.value = { ...row }
  itemVisible.value = true
}

// 提交耗材表单并阻止重复保存，成功后关闭弹窗，失败时保留输入便于更正。
async function saveItem() {
  if (saving.value) return
  saving.value = true
  try {
    await api.saveItem(form.value)
    itemVisible.value = false
    await load()
    ElMessage.success('耗材已保存')
  } catch (e) {
    // api 层已提示，保留弹窗与已填内容
  } finally {
    saving.value = false
  }
}

// 保存分类后重置输入，重新获取分类和耗材列表，使两处分类信息一致。
async function saveCategory() {
  if (saving.value) return
  saving.value = true
  try {
    await api.saveCategory(category.value)
    category.value = {}
    categories.value = await api.categories()
    await load()
    ElMessage.success('分类已保存')
  } catch (e) {
    // api 层已提示
  } finally {
    saving.value = false
  }
}

// 首次进入先加载分类选项，即使分类查询失败仍尝试展示耗材。
onMounted(async () => {
  try {
    categories.value = (await api.categories()) || []
  } catch (e) {
    // api 层已提示
  }
  await load()
})
</script>

<style scoped>
.hint { font-size: 12px; color: #909399; margin-left: auto; }
</style>
