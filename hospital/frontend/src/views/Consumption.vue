<template>
  <el-card shadow="never">
    <div class="toolbar">
      <el-button v-if="isDept" type="primary" @click="openCreate">登记消耗</el-button>
      <el-select v-model="status" placeholder="全部状态" clearable style="width:150px" @change="load">
        <el-option label="待确认" value="PENDING" />
        <el-option label="已过账" value="POSTED" />
        <el-option label="已作废" value="VOIDED" />
        <el-option label="已取消" value="CANCELLED" />
      </el-select>
      <el-button @click="load">刷新</el-button>
      <span class="hint">过账时按本地时间归属自然月账期，并固化该批次约定单价的快照。</span>
    </div>

    <PagedRows :data="rows" v-slot="{rows: pageRows}">
    <el-table :data="pageRows" size="small" border stripe>
      <el-table-column prop="consumptionNo" label="消耗单号" width="165" />
      <el-table-column prop="deptName" label="科室" width="120" />
      <el-table-column prop="warehouseName" label="二级库" width="140" />
      <el-table-column prop="status" label="状态" width="100">
        <template #default="{ row }">
          <el-tag size="small" :type="tagType(row.status)">
            {{ statusText(row.status) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="postedAt" label="过账时间" width="165">
        <template #default="{ row }">{{ fmtDateTime(row.postedAt) }}</template>
      </el-table-column>
      <el-table-column prop="totalAmount" label="金额" width="110" align="right">
        <template #default="{ row }">{{ fmtMoney(row.totalAmount) }}</template>
      </el-table-column>
      <el-table-column label="操作" min-width="270">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">明细</el-button>
          <el-button v-if="row.status === 'PENDING' && isDept" link type="success"
                     :loading="isPending('post-' + row.id)" @click="post(row)">过账</el-button>
          <el-button v-if="row.status === 'PENDING' && (isDept || isFinance)" link type="danger"
                     :loading="isPending('cancel-' + row.id)" @click="cancel(row)">取消消耗</el-button>
          <el-button v-if="row.status === 'POSTED' && (isDept || me.role === 'FINANCE')" link type="danger"
                     :loading="isPending('void-' + row.id)" @click="voidOne(row)">作废</el-button>
        </template>
      </el-table-column>
    </el-table>
    </PagedRows>
  </el-card>

  <el-dialog v-model="createDlg" title="登记实际消耗" width="600px">
    <el-table :data="lines" size="small" border>
      <el-table-column type="index" label="#" width="46" align="center" />
      <el-table-column label="本库批次" min-width="320">
        <template #default="{ row }">
          <el-select v-model="row.lotId" placeholder="选择批次" size="small" style="width:100%">
            <el-option v-for="b in myBalances" :key="b.lotId"
                       :label="`批次${b.lotId} ${b.itemCode} ${b.manufacturerLotNo} 效${b.expiryDate} 余${b.onHandQty}`"
                       :value="b.lotId" />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="消耗量" width="140">
        <template #default="{ row }">
          <el-input-number v-model="row.quantity" :min="1" :precision="0" :step-strictly="true"
                           :disabled="creating" size="small" style="width:100%" />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="64" align="center">
        <template #default="{ $index }">
          <el-button link type="danger" :disabled="creating" @click="lines.splice($index, 1)">删</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-button size="small" style="margin-top:8px" :disabled="creating"
               @click="lines.push({ lotId: null, quantity: 1 })">加一行</el-button>
    <template #footer>
      <el-button :disabled="creating" @click="createDlg = false">取消</el-button>
      <el-button type="primary" :loading="creating" @click="doCreate">保存</el-button>
    </template>
  </el-dialog>

  <el-drawer v-model="detailDlg" :title="head.consumptionNo || '消耗明细'" size="640px">
    <el-table :data="detailLines" size="small" border>
      <el-table-column prop="itemCode" label="编码" width="100" />
      <el-table-column prop="itemName" label="耗材" min-width="140" />
      <el-table-column prop="manufacturerLotNo" label="厂家批号" width="110" />
      <el-table-column prop="quantity" label="数量" width="70" align="right" />
      <el-table-column prop="unitPriceSnapshot" label="单价快照" width="100" align="right">
        <template #default="{ row }">{{ fmtPrice(row.unitPriceSnapshot) }}</template>
      </el-table-column>
      <el-table-column prop="lineAmount" label="金额" width="90" align="right">
        <template #default="{ row }">{{ fmtMoney(row.lineAmount) }}</template>
      </el-table-column>
    </el-table>
  </el-drawer>
</template>

<script setup>
import PagedRows from '../PagedRows.vue'
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api'
import { fmtDateTime, fmtMoney, fmtPrice } from '../format'
import { confirmAction, promptAction, useKeyedAction, usePending } from '../idempotency'
import { useLatest } from '../latest'
import { currentUser as me } from '../session'

const rows = ref([])
const myBalances = ref([])
const status = ref('')
const createDlg = ref(false)
const detailDlg = ref(false)
const lines = ref([])
const head = ref({})
const detailLines = ref([])

// 根据登录角色决定是否显示科室建单等操作。
const isDept = computed(() => me.value.role === 'DEPT')
// 标记财务身份，供模板判断可执行的消耗管理操作。
const isFinance = computed(() => me.value.role === 'FINANCE')

const listReq = useLatest()
const detailReq = useLatest()
const openReq = useLatest()
const { isPending, run: runPending } = usePending()
const { loading: creating, run: runCreate, resetKey: resetCreateKey } = useKeyedAction()

// 提示首个明细校验错误，返回空值让建单流程停止提交。
function warn(message) {
  ElMessage.warning(message)
  return null
}

// 将消耗状态编码转换为列表显示的中文名称。
function statusText(s) {
  return { PENDING: '待确认', POSTED: '已过账', VOIDED: '已作废', CANCELLED: '已取消' }[s] || s || '-'
}

// 根据单据状态选择标签样式，便于辨别已完成和已撤销的单据。
function tagType(s) {
  return { PENDING: 'warning', POSTED: 'success', VOIDED: 'info', CANCELLED: 'info' }[s] || 'info'
}

// 按当前筛选条件加载消耗单，只接收最近一次查询的结果。
async function load() {
  const req = listReq.begin()
  try {
    const data = await api.consumptions(status.value ? { status: status.value } : {})
    if (req.isLatest()) rows.value = data || []
  } catch (e) {
    // api 层已提示；过期响应忽略
  }
}

// 开始新的建单操作，筛出二级库中有余额的候选批次并初始化消耗明细。
async function openCreate() {
  // 新表单 = 新的一次用户动作：丢弃上一次失败/超时遗留的旧 key（不会打断仍在途的请求）
  resetCreateKey()
  const req = openReq.begin()
  try {
    const data = (await api.balances({ onlyUsable: true })) || []
    if (!req.isLatest()) return
    // 可用库存接口负责效期限制，页面再排除非二级库和无余额的批次。
    myBalances.value = data.filter(b => b.warehouseType === 'SUB' && b.onHandQty > 0)
    lines.value = [{ lotId: null, quantity: 1 }]
    createDlg.value = true
  } catch (e) {
    // api 层已提示
  }
}

// 校验每行批次与正整数数量，用批次编号记录首次出现的行，重复时提示合并。
function buildPayload() {
  const list = lines.value
  if (!list.length) return warn('请至少保留一行消耗明细')
  const seen = new Map()
  const payload = []
  for (let i = 0; i < list.length; i++) {
    const l = list[i]
    const at = `第 ${i + 1} 行：`
    if (!l.lotId) return warn(at + '请选择本库批次')
    if (typeof l.quantity !== 'number' || !Number.isFinite(l.quantity) || !Number.isInteger(l.quantity) || l.quantity <= 0) {
      return warn(at + '消耗量必须为大于 0 的整数')
    }
    if (seen.has(l.lotId)) {
      return warn(`第 ${i + 1} 行与第 ${seen.get(l.lotId)} 行批次重复，请合并为一行`)
    }
    seen.set(l.lotId, i + 1)
    payload.push({ lotId: l.lotId, quantity: l.quantity })
  }
  return payload
}

// 校验后带幂等键创建待确认消耗单。仅在建单成功后收起表单并刷新列表。
async function doCreate() {
  if (creating.value) return
  const body = buildPayload()
  if (!body) return
  // 把本次操作键与已校验明细一同交给接口，失败时保留输入供重试。
  const { ok, value: c } = await runCreate(key => api.createConsumption(body, key))
  if (!ok) return
  ElMessage.success('消耗单已建：' + c.consumptionNo)
  createDlg.value = false
  await load()
}

// 按所选消耗单查询详情，忽略用户切换单据后才返回的旧结果。
async function openDetail(row) {
  const req = detailReq.begin()
  try {
    const d = await api.consumption(row.id)
    if (!req.isLatest()) return
    // 单头与明细成对更新
    head.value = d || {}
    detailLines.value = (d && d.lines) || []
    detailDlg.value = true
  } catch (e) {
    // api 层已提示
  }
}

// 确认后提交过账，库存扣减与计价均由后端在同一事务内完成。
async function post(row) {
  const target = row
  if (!target || !target.id) return
  // 在提交前提示扣库与计价影响，只有确认后才使用捕获的单据编号。
  await runPending('post-' + target.id, async () => {
    const ok = await confirmAction('过账后扣减二级库余额并写入消耗流水，金额按批次单价快照计算。', '确认过账', {
      confirmButtonText: '确认过账', cancelButtonText: '取消'
    })
    if (!ok) return
    await api.postConsumption(target.id)
    ElMessage.success('已过账')
    await load()
  })
}

// 对待确认单执行取消，按单据编号防止重复操作，无需回补库存。
async function cancel(row) {
  const target = row
  if (!target || !target.id) return
  // 将确认和取消请求绑定到本行，避免其他消耗单的操作状态互相影响。
  await runPending('cancel-' + target.id, async () => {
    const ok = await confirmAction(
      `取消消耗单 ${target.consumptionNo}？取消后该单不再过账且不可恢复，库存不受影响。`,
      '取消待确认消耗',
      { type: 'warning', confirmButtonText: '确认取消', cancelButtonText: '取消' }
    )
    if (!ok) return
    await api.cancelConsumption(target.id)
    ElMessage.success('消耗单已取消')
    await load()
  })
}

// 获取作废原因后请求冲回已过账消耗。用户关闭输入框时不提交。
async function voidOne(row) {
  const target = row
  if (!target || !target.id) return
  // 仅在输入有效原因后发送整单作废请求，主动关闭弹窗时直接结束。
  await runPending('void-' + target.id, async () => {
    const value = await promptAction('作废原因', '整单作废（仅开放账期可作废）', {
      inputValue: '误录', inputPattern: /\S/, inputErrorMessage: '请填写作废原因',
      confirmButtonText: '确认作废', cancelButtonText: '取消'
    })
    if (value === null || value === undefined) return
    await api.voidConsumption(target.id, String(value).trim())
    ElMessage.success('已作废并冲回库存')
    await load()
  })
}

// 进入页面时加载当前用户可见的消耗单。
onMounted(async () => {
  await load()
})
</script>

<style scoped>
.hint { font-size: 12px; color: #909399; margin-left: auto; }
</style>
