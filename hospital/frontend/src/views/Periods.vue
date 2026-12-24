<template>
  <el-card shadow="never">
    <div class="toolbar">
      <el-button v-if="isFinance" :loading="creatingPeriod" @click="newPeriod">新建开放账期</el-button>
      <el-button @click="load">刷新</el-button>
      <span class="hint">关闭账期后该月消耗冻结；确认结算每个账期只允许一张结算单。</span>
    </div>

    <el-table :data="rows" size="small" border stripe>
      <el-table-column prop="periodMonth" label="账期" width="130">
        <template #default="{ row }">{{ fmtMonth(row.periodMonth) }}</template>
      </el-table-column>
      <el-table-column prop="status" label="状态" width="100">
        <template #default="{ row }">
          <el-tag size="small" :type="row.status === 'OPEN' ? 'warning' : 'info'">
            {{ row.status === 'OPEN' ? '开放' : '已关闭' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="postedCount" label="有效消耗单" width="110" align="center" />
      <el-table-column prop="voidedCount" label="作废单" width="90" align="center" />
      <el-table-column prop="settlementNo" label="结算单号" width="165" />
      <el-table-column prop="totalAmount" label="结算金额" width="120" align="right">
        <template #default="{ row }">{{ fmtMoney(row.totalAmount) }}</template>
      </el-table-column>
      <el-table-column prop="closedByName" label="关闭人" width="110" />
      <el-table-column label="操作" min-width="300">
        <template #default="{ row }">
          <el-button v-if="!row.settlementNo" link type="primary" @click="preview(row)">对账预览</el-button>
          <el-button v-if="isFinance && row.status === 'OPEN'" link type="warning"
                     :loading="isPending('close-' + row.id)" @click="close(row)">关闭账期</el-button>
          <el-button v-if="isFinance && row.status === 'CLOSED' && !row.settlementNo"
                     link type="success" :loading="isPending('settle-' + row.id)" @click="confirm(row)">确认结算</el-button>
          <el-button v-if="row.settlementNo" link @click="openSettlement(row)">结算明细</el-button>
        </template>
      </el-table-column>
    </el-table>
  </el-card>

  <el-drawer v-model="previewDlg" :title="`对账预览 · ${cur.periodMonth || ''}`" size="720px">
    <el-descriptions :column="2" border size="small">
      <el-descriptions-item label="待结算合计">{{ fmtMoney(previewData.totalAmount) }}</el-descriptions-item>
      <el-descriptions-item label="明细行数">{{ (previewData.lines || []).length }}</el-descriptions-item>
    </el-descriptions>

    <h4>科室小计</h4>
    <el-table :data="previewData.deptSummary || []" size="small" border>
      <el-table-column prop="deptName" label="科室" />
      <el-table-column prop="lineCount" label="明细行数" width="100" align="center" />
      <el-table-column prop="amount" label="金额" width="120" align="right">
        <template #default="{ row }">{{ fmtMoney(row.amount) }}</template>
      </el-table-column>
    </el-table>

    <h4>待结算明细</h4>
    <PagedRows :data="previewData.lines || []" v-slot="{rows: pageRows}">
    <el-table :data="pageRows" size="small" border>
      <el-table-column prop="consumptionNo" label="消耗单" width="150" />
      <el-table-column prop="deptName" label="科室" width="100" />
      <el-table-column prop="itemName" label="耗材" min-width="140" />
      <el-table-column prop="manufacturerLotNo" label="批号" width="100" />
      <el-table-column prop="quantity" label="数量" width="70" align="right" />
      <el-table-column prop="unitPrice" label="单价" width="96" align="right">
        <template #default="{ row }">{{ fmtPrice(row.unitPrice) }}</template>
      </el-table-column>
      <el-table-column prop="lineAmount" label="金额" width="96" align="right">
        <template #default="{ row }">{{ fmtMoney(row.lineAmount) }}</template>
      </el-table-column>
    </el-table>
    </PagedRows>
  </el-drawer>

  <el-drawer v-model="settleDlg" :title="`结算单 ${settleData.settlementNo || ''}`" size="760px">
    <el-descriptions :column="3" border size="small">
      <el-descriptions-item label="账期">{{ settleData.periodMonth }}</el-descriptions-item>
      <el-descriptions-item label="总额">{{ fmtMoney(settleData.totalAmount) }}</el-descriptions-item>
      <el-descriptions-item label="明细数">{{ settleData.lineCount }}</el-descriptions-item>
    </el-descriptions>
    <PagedRows :data="settleData.lines || []" v-slot="{rows: pageRows}">
    <el-table :data="pageRows" size="small" border style="margin-top:12px">
      <el-table-column prop="deptName" label="科室" width="100" />
      <el-table-column prop="itemName" label="耗材" min-width="140" />
      <el-table-column prop="lotId" label="内部批次" width="90" align="center" />
      <el-table-column prop="manufacturerLotNo" label="厂家批号" width="110" />
      <el-table-column prop="expiryDate" label="有效期" width="115">
        <template #default="{ row }">{{ fmtDate(row.expiryDate) }}</template>
      </el-table-column>
      <el-table-column prop="quantity" label="数量" width="70" align="right" />
      <el-table-column prop="unitPrice" label="单价" width="96" align="right">
        <template #default="{ row }">{{ fmtPrice(row.unitPrice) }}</template>
      </el-table-column>
      <el-table-column prop="lineAmount" label="金额" width="96" align="right">
        <template #default="{ row }">{{ fmtMoney(row.lineAmount) }}</template>
      </el-table-column>
    </el-table>
    </PagedRows>
    <p class="tip">追溯链：结算明细 → 消耗明细 → 入库批次（厂家批号/有效期）→ 耗材目录。</p>
  </el-drawer>
</template>

<script setup>
import PagedRows from '../PagedRows.vue'
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api'
import { fmtDate, fmtMoney, fmtMonth, fmtPrice } from '../format'
import { confirmAction, promptAction, useKeyedAction, usePending } from '../idempotency'
import { useLatest } from '../latest'
import { currentUser as me } from '../session'

const rows = ref([])
const cur = ref({})
const previewDlg = ref(false)
const previewData = ref({})
const settleDlg = ref(false)
const settleData = ref({})

// 判断当前用户是否为财务人员，用于控制建账、关账和确认结算入口。
const isFinance = computed(() => me.value.role === 'FINANCE')
const listReq = useLatest()
const previewReq = useLatest()
const settleReq = useLatest()
const { isPending, run: runPending } = usePending()
const { loading: creatingPeriod, run: runCreatePeriod, resetKey: resetCreatePeriodKey } = useKeyedAction()

// 加载账期列表，忽略较早发出的查询，避免旧状态覆盖已刷新数据。
async function load() {
  const req = listReq.begin()
  try {
    const data = await api.periods()
    if (req.isLatest()) rows.value = data || []
  } catch (e) {
    // api 层已提示；过期响应忽略
  }
}

// 读取选中账期的待结算明细与汇总金额，仅打开最后一次选中的预览。
async function preview(row) {
  const req = previewReq.begin()
  try {
    const data = await api.previewSettlement(row.id)
    if (!req.isLatest()) return
    // 标题账期与预览数据成对更新，旧响应不覆盖新选择
    cur.value = { ...row }
    previewData.value = data || {}
    previewDlg.value = true
  } catch (e) {
    // api 层已提示
  }
}

// 先提示关账对消耗作废的影响，确认后按账期编号提交并更新状态。
async function close(row) {
  const target = { ...row }
  if (!target.id) return
  // 关闭确认与实际关账共用同一个操作键，避免用户连续触发确认框。
  await runPending('close-' + target.id, async () => {
    const ok = await confirmAction(
      `关闭 ${fmtMonth(target.periodMonth)} 账期后，该月消耗将冻结，未结算明细不再接受作废。`,
      '关闭账期',
      { type: 'warning', confirmButtonText: '确认关闭', cancelButtonText: '取消' }
    )
    if (!ok) return
    await api.closePeriod(target.id)
    ElMessage.success('账期已关闭')
    await load()
  })
}

// 重新预览得到本次明细数和总额，预览失败或用户取消时均不生成结算单。
async function confirm(row) {
  const target = { ...row }
  if (!target.id) return
  // 将金额复核、用户确认和正式生成凭证放进同一个防重流程。
  await runPending('settle-' + target.id, async () => {
    let p
    try {
      p = await api.previewSettlement(target.id)
    } catch (e) {
      return // api 层已提示，未确认前不生成结算单
    }
    const count = ((p && p.lines) || []).length
    const ok = await confirmAction(
      `本账期将结算 ${count} 条明细，合计 ${fmtMoney(p && p.totalAmount)} 元。确认后生成结算单。`,
      '确认结算',
      { confirmButtonText: '确认结算', cancelButtonText: '取消' }
    )
    if (!ok) return
    const s = await api.confirmSettlement(target.id)
    ElMessage.success('结算单已生成：' + s.settlementNo)
    await load()
  })
}

// 按账期加载已确认的凭证和来源明细，只展示最新选中的账期。
async function openSettlement(row) {
  const req = settleReq.begin()
  try {
    const data = await api.settlement(row.id)
    if (!req.isLatest()) return
    settleData.value = data || {}
    settleDlg.value = true
  } catch (e) {
    // api 层已提示
  }
}

// 默认使用上海时区的当前月份，校验年月格式后用本次操作的幂等键创建开放账期。
async function newPeriod() {
  if (creatingPeriod.value) return
  // 每次打开“新建账期”输入框都是一次新的用户动作；失败后再次打开换新 key
  resetCreatePeriodKey()
  const value = await promptAction('新账期月份（yyyy-MM）', '新建开放账期', {
    inputValue: new Date().toLocaleDateString('sv-SE', { timeZone: 'Asia/Shanghai' }).slice(0, 7),
    inputPattern: /^\d{4}-(0[1-9]|1[0-2])$/,
    inputErrorMessage: '请输入 yyyy-MM 格式的月份，例如 2026-12',
    confirmButtonText: '创建账期', cancelButtonText: '取消'
  })
  if (value === null || value === undefined) return
  const month = String(value).trim()
  // 传入的是年月文本，具体使用哪一天标识这个账期由后端转换。
  const { ok } = await runCreatePeriod(key => api.createPeriod(month, key))
  if (!ok) return
  ElMessage.success('账期已创建')
  await load()
}

// 首次进入结算页面时查询可用账期与状态。
onMounted(async () => {
  await load()
})
</script>

<style scoped>
.hint { font-size: 12px; color: #909399; margin-left: auto; }
.tip { font-size: 12px; color: #909399; margin-top: 10px; }
h4 { margin: 18px 0 8px; font-size: 14px; color: #303133; }
</style>
