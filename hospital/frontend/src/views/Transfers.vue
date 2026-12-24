<template>
  <el-card shadow="never">
    <div class="toolbar">
      <el-select v-model="status" clearable placeholder="全部状态" style="width:160px" @change="load">
        <el-option label="待处理" value="PENDING" />
        <el-option label="已过账" value="POSTED" />
        <el-option label="已取消" value="CANCELLED" />
      </el-select>
      <el-button @click="load">刷新</el-button>
    </div>
    <PagedRows :data="rows" v-slot="{rows: pageRows}">
    <el-table :data="pageRows" border stripe>
      <el-table-column label="调拨单号" prop="transferNo" min-width="170" />
      <el-table-column label="类型" width="90">
        <template #default="{ row }">{{ row.transferType === 'ISSUE' ? '发放' : '退回' }}</template>
      </el-table-column>
      <el-table-column prop="fromWarehouseName" label="调出仓" />
      <el-table-column prop="toWarehouseName" label="调入仓" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag size="small" :type="statusTag(row.status)">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作">
        <template #default="{ row }">
          <el-button type="primary" link @click="open(row)">查看明细</el-button>
        </template>
      </el-table-column>
    </el-table>
    </PagedRows>
  </el-card>
  <el-dialog v-model="visible" :title="detail.transferNo || '调拨明细'" width="720px">
    <p>{{ detail.fromWarehouseName }} → {{ detail.toWarehouseName }}
      <el-tag size="small" :type="statusTag(detail.status)" style="margin-left:8px">{{ statusText(detail.status) }}</el-tag>
    </p>
    <el-table :data="detail.lines || []" border>
      <el-table-column prop="itemName" label="耗材" />
      <el-table-column prop="lotId" label="内部批次" />
      <el-table-column prop="manufacturerLotNo" label="厂家批号" />
      <el-table-column prop="expiryDate" label="有效期">
        <template #default="{ row }">{{ fmtDate(row.expiryDate) }}</template>
      </el-table-column>
      <el-table-column prop="quantity" label="数量" />
    </el-table>
    <template #footer>
      <el-button :disabled="busy" @click="visible = false">关闭</el-button>
      <el-button v-if="canCancel(detail)" type="danger" plain
                 :loading="canceling" :disabled="posting"
                 @click="cancel(detail)">取消调拨</el-button>
      <el-button v-if="currentUser.role === 'CENTRAL' && detail.status === 'PENDING'"
                 :loading="posting" :disabled="canceling" type="primary" @click="post">
        {{ detail.transferType === 'ISSUE' ? '确认发放' : '验收退回' }}
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import PagedRows from '../PagedRows.vue'
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api'
import { currentUser } from '../session'
import { fmtDate } from '../format'
import { confirmAction, usePending } from '../idempotency'
import { useLatest } from '../latest'

const rows = ref([])
const status = ref('PENDING')
const visible = ref(false)
const detail = ref({})

const listReq = useLatest()
const detailReq = useLatest()
const { isPending, run: runPending } = usePending()
// 根据当前详情的调拨编号查询过账状态，避免其他行操作触发本单加载提示。
const posting = computed(() => isPending('post-' + (detail.value.id || 0)))
// 单独追踪当前调拨单的取消请求，供按钮控制使用。
const canceling = computed(() => isPending('cancel-' + (detail.value.id || 0)))
// 过账或取消期间锁住互斥的操作入口。
const busy = computed(() => posting.value || canceling.value)

// 把调拨状态映射为中文说明。
function statusText(s) {
  return { PENDING: '待处理', POSTED: '已过账', CANCELLED: '已取消' }[s] || s || '-'
}

// 为待处理、已完成和取消状态选择不同的标签样式。
function statusTag(s) {
  return { PENDING: 'warning', POSTED: 'success', CANCELLED: 'info' }[s] || 'info'
}

// 只对待处理单开放取消。中心库可操作两种调拨，科室端只开放退回单，归属由后端复核。
function canCancel(row) {
  if (!row || row.status !== 'PENDING') return false
  if (currentUser.value.role === 'CENTRAL') return true
  return currentUser.value.role === 'DEPT' && row.transferType === 'RETURN'
}

// 按状态读取发放和退回单，后发出的查询优先刷新列表。
async function load() {
  const req = listReq.begin()
  try {
    const data = await api.transfers({ status: status.value || undefined })
    if (req.isLatest()) rows.value = data || []
  } catch (e) {
    // api 层已提示；过期响应忽略
  }
}

// 按调拨编号查询收发仓库及批次明细，忽略已切换目标的响应。
async function open(row) {
  const req = detailReq.begin()
  try {
    const data = await api.transfer(row.id)
    if (!req.isLatest()) return
    detail.value = data || {}
    visible.value = true
  } catch (e) {
    // api 层已提示
  }
}

// 按调拨类型说明两库增减方向，确认后请求过账并关闭详情。
async function post() {
  const target = detail.value
  if (!target || !target.id) return
  // 发放和退回走相同的过账入口，回调根据类型选择对应的库存变化提示。
  await runPending('post-' + target.id, async () => {
    const ok = await confirmAction(
      target.transferType === 'ISSUE'
        ? `确认发放 ${target.transferNo}？过账后中心库减少、二级库增加，并写入两侧流水。`
        : `确认验收退回 ${target.transferNo}？过账后科室二级库减少、中心库增加，并写入两侧流水。`,
      target.transferType === 'ISSUE' ? '确认发放' : '确认验收退回',
      { confirmButtonText: '确认过账', cancelButtonText: '取消' }
    )
    if (!ok) return
    await api.postTransfer(target.id)
    visible.value = false
    ElMessage.success('调拨已过账')
    await load()
  })
}

// 从列表或详情取得目标单，复核取消资格并二次确认，成功后刷新列表。
async function cancel(row) {
  const target = row || detail.value
  if (!target || !target.id || !canCancel(target)) return
  // 将确认对话框与取消请求按调拨编号绑定，成功后关闭详情并重新加载。
  await runPending('cancel-' + target.id, async () => {
    const ok = await confirmAction(
      `取消调拨单 ${target.transferNo}？取消后该单不再过账且不可恢复，库存不受影响。`,
      '取消调拨',
      { type: 'warning', confirmButtonText: '确认取消', cancelButtonText: '取消' }
    )
    if (!ok) return
    await api.cancelTransfer(target.id)
    ElMessage.success('调拨已取消')
    visible.value = false
    await load()
  })
}

// 首次进入页面时查询可见调拨单。
onMounted(load)
</script>
