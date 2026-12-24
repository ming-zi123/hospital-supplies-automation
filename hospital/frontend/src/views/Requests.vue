<template>
  <el-card shadow="never">
    <div class="toolbar">
      <el-button v-if="isDept" type="primary" @click="openCreate">新建请领</el-button>
      <el-button v-if="isDept" @click="openReturn">退回未用耗材</el-button>
      <el-select v-model="status" placeholder="全部状态" clearable style="width:170px" @change="load">
        <el-option label="草稿" value="DRAFT" />
        <el-option label="待审核" value="PENDING_APPROVAL" />
        <el-option label="待发放" value="PENDING_ISSUE" />
        <el-option label="部分发放" value="PARTIALLY_ISSUED" />
        <el-option label="已完成" value="COMPLETED" />
        <el-option label="已关闭" value="CLOSED" />
        <el-option label="已驳回" value="REJECTED" />
      </el-select>
      <el-button @click="load">刷新</el-button>
    </div>

    <PagedRows :data="rows" v-slot="{rows: pageRows}">
    <el-table :data="pageRows" size="small" border stripe>
      <el-table-column prop="requestNo" label="请领单号" width="160" />
      <el-table-column prop="deptName" label="科室" width="120" />
      <el-table-column prop="status" label="状态" width="130">
        <template #default="{ row }">
          <el-tag size="small" :type="tagType(row.status)">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="submittedAt" label="提交时间" width="170">
        <template #default="{ row }">{{ fmtDateTime(row.submittedAt) }}</template>
      </el-table-column>
      <el-table-column prop="lineCount" label="明细数" width="80" align="center" />
      <el-table-column label="操作" min-width="330">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">明细</el-button>
          <el-button v-if="isDept && row.status === 'DRAFT'" link type="primary"
                     :loading="isPending('submit-' + row.id)" @click="submit(row)">提交</el-button>
          <el-button v-if="isCentral && row.status === 'PENDING_APPROVAL'" link type="success"
                     @click="openApprove(row)">审核</el-button>
          <el-button v-if="isCentral && ['PENDING_ISSUE','PARTIALLY_ISSUED'].includes(row.status)"
                     link type="success" @click="openIssue(row)">发放</el-button>
          <el-button v-if="isCentral && ['PENDING_ISSUE','PARTIALLY_ISSUED'].includes(row.status)"
                     link type="warning" :loading="isPending('close-' + row.id)" @click="closeOrder(row)">关单</el-button>
        </template>
      </el-table-column>
    </el-table>
    </PagedRows>
  </el-card>

  <!-- 新建请领 -->
  <el-dialog v-model="createDlg" title="新建请领" width="560px">
    <el-table :data="createLines" size="small" border>
      <el-table-column type="index" label="#" width="46" align="center" />
      <el-table-column label="耗材" min-width="220">
        <template #default="{ row }">
          <el-select v-model="row.itemId" placeholder="选择耗材" style="width:100%">
            <el-option v-for="i in items" :key="i.id" :label="`${i.itemCode} ${i.itemName}`" :value="i.id" />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="申请量" width="130">
        <template #default="{ row }">
          <el-input-number v-model="row.requestedQty" :min="1" :precision="0" :step-strictly="true"
                           :disabled="creating" size="small" style="width:100%" />
        </template>
      </el-table-column>
      <el-table-column width="60" align="center">
        <template #default="{ $index }">
          <el-button link type="danger" :disabled="creating" @click="createLines.splice($index, 1)">删</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-button size="small" style="margin-top:8px" :disabled="creating"
               @click="createLines.push({ itemId: null, requestedQty: 1 })">
      加一行
    </el-button>
    <template #footer>
      <el-button :disabled="creating" @click="createDlg = false">取消</el-button>
      <el-button type="primary" :loading="creating" @click="doCreate">保存草稿</el-button>
    </template>
  </el-dialog>

  <!-- 审核 -->
  <el-dialog v-model="approveDlg" title="审核请领" width="640px">
    <el-table :data="approveLines" size="small" border>
      <el-table-column type="index" label="#" width="46" align="center" />
      <el-table-column prop="itemCode" label="编码" width="100" />
      <el-table-column prop="itemName" label="耗材" min-width="150" />
      <el-table-column prop="requestedQty" label="申请量" width="80" align="right" />
      <el-table-column label="核准量" width="140">
        <template #default="{ row }">
          <el-input-number v-model="row._approved" :min="0" :max="row.requestedQty"
                           :precision="0" :step-strictly="true" :disabled="approving"
                           size="small" style="width:100%" />
        </template>
      </el-table-column>
    </el-table>
    <el-input v-model="approveNote" placeholder="审核意见" :disabled="approving" style="margin-top:10px" />
    <template #footer>
      <el-button :disabled="approving" @click="approveDlg = false">取消</el-button>
      <el-button type="primary" :loading="approving" @click="doApprove">确认审核</el-button>
    </template>
  </el-dialog>

  <!-- 发放（可拆多个批次） -->
  <el-dialog v-model="issueDlg" title="确认发放" width="890px">
    <el-alert type="info" :closable="false" show-icon
              title="建议优先选择临近到期的批次；一次发放可拆到多个批次，合计不得超过待发量。" />
    <el-table :data="issueLines" size="small" border style="margin-top:10px">
      <el-table-column label="耗材" min-width="180">
        <template #default="{ row }">{{ row.itemCode }} {{ row.itemName }}</template>
      </el-table-column>
      <el-table-column label="核准/已发/待处理/待发" width="170">
        <template #default="{ row }">{{ row.approvedQty }} / {{ row.issuedQty }} / {{ row.pendingQty || 0 }} / {{ remain(row) }}</template>
      </el-table-column>
      <el-table-column label="批次" width="230">
        <template #default="{ row }">
          <el-select v-model="row.lotId" placeholder="选择批次" :disabled="issuing" size="small" style="width:100%">
            <el-option v-for="b in lotsOf(row.itemId)" :key="b.lotId"
                       :label="`批次${b.lotId} ${b.manufacturerLotNo} 效${b.expiryDate} 余${b.onHandQty}`"
                       :value="b.lotId" />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="本次数量" width="130">
        <template #default="{ row }">
          <el-input-number v-model="row.quantity" :min="0" :max="remain(row)" :precision="0" :step-strictly="true"
                           :disabled="issuing" size="small" style="width:100%" />
        </template>
      </el-table-column>
      <el-table-column label="拆分" width="135">
        <template #default="{ row, $index }">
          <el-button link type="primary" :disabled="issuing" @click="splitLot(row, $index)">加批次</el-button>
          <el-button v-if="row.extra" link type="danger" :disabled="issuing" @click="issueLines.splice($index, 1)">移除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <template #footer>
      <el-button :disabled="issuing" @click="issueDlg = false">取消</el-button>
      <el-button type="primary" :loading="issuing" @click="doIssue">建发放单</el-button>
    </template>
  </el-dialog>

  <!-- 退回 -->
  <el-dialog v-model="returnDlg" title="退回未用耗材" width="680px">
    <el-table :data="returnLines" size="small" border>
      <el-table-column label="原发放" width="110">
        <template #default="{ row }">#{{ row.originalIssueLineId }}</template>
      </el-table-column>
      <el-table-column label="耗材" min-width="170">
        <template #default="{ row }">{{ row.itemCode }} {{ row.itemName }}</template>
      </el-table-column>
      <el-table-column prop="manufacturerLotNo" label="批号" width="110" />
      <el-table-column label="可退" width="80" align="right">
        <template #default="{ row }">{{ row.returnableQty }}</template>
      </el-table-column>
      <el-table-column label="本次退回" width="140">
        <template #default="{ row }">
          <el-input-number v-model="row._qty" :min="0" :max="row.returnableQty" :precision="0" :step-strictly="true"
                           :disabled="returning" size="small" style="width:100%" />
        </template>
      </el-table-column>
    </el-table>
    <template #footer>
      <el-button :disabled="returning" @click="returnDlg = false">取消</el-button>
      <el-button type="primary" :loading="returning" @click="doReturn">建退回单</el-button>
    </template>
  </el-dialog>

  <!-- 明细 -->
  <el-drawer v-model="detailDlg" title="请领明细" size="620px">
    <el-descriptions :column="2" border size="small">
      <el-descriptions-item label="单号">{{ head.requestNo }}</el-descriptions-item>
      <el-descriptions-item label="状态">{{ statusText(head.status) }}</el-descriptions-item>
      <el-descriptions-item label="科室">{{ head.deptName }}</el-descriptions-item>
      <el-descriptions-item label="审核意见">{{ head.approveNote || '-' }}</el-descriptions-item>
    </el-descriptions>
    <el-table :data="detailLines" size="small" border style="margin-top:12px">
      <el-table-column prop="itemCode" label="编码" width="100" />
      <el-table-column prop="itemName" label="耗材" min-width="150" />
      <el-table-column prop="requestedQty" label="申请" width="70" align="right" />
      <el-table-column prop="approvedQty" label="核准" width="70" align="right" />
      <el-table-column prop="issuedQty" label="已发" width="70" align="right" />
      <el-table-column prop="returnedQty" label="已退" width="70" align="right" />
    </el-table>
    <div class="tools">
      <el-button v-if="isCentral && ['PENDING_ISSUE','PARTIALLY_ISSUED'].includes(head.status)"
                 type="success" size="small" @click="openIssue(head, detailLines)">发放</el-button>
      <el-button v-if="isCentral && head.status === 'PENDING_APPROVAL'"
                 size="small" @click="openApprove(head)">审核</el-button>
    </div>
  </el-drawer>
</template>

<script setup>
import PagedRows from '../PagedRows.vue'
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api'
import { currentUser as me } from '../session'
import { fmtDateTime } from '../format'
import { confirmAction, promptAction, useKeyedAction, usePending } from '../idempotency'
import { useLatest } from '../latest'

const rows = ref([])
const items = ref([])
const balances = ref([])
const status = ref('')

const createDlg = ref(false)
const approveDlg = ref(false)
const issueDlg = ref(false)
const returnDlg = ref(false)
const detailDlg = ref(false)

const createLines = ref([{ itemId: null, requestedQty: 1 }])
const detailLines = ref([])
const approveLines = ref([])
const issueLines = ref([])
const returnLines = ref([])
const head = ref({})
const approveNote = ref('')
const approveTarget = ref(null)
const issueTarget = ref(null)

// 判断是否为科室用户，控制请领和退回入口。
const isDept = computed(() => me.value.role === 'DEPT')
// 判断是否为中心库人员，控制审核和发放入口。
const isCentral = computed(() => me.value.role === 'CENTRAL')

const listReq = useLatest()
const detailReq = useLatest()
const approveReq = useLatest()
const issueReq = useLatest()
const returnReq = useLatest()
const { isPending, run: runPending } = usePending()
const { loading: creating, run: runCreate, resetKey: resetCreateKey } = useKeyedAction()
const { loading: issuing, run: runIssue, resetKey: resetIssueKey } = useKeyedAction()
const { loading: returning, run: runReturn, resetKey: resetReturnKey } = useKeyedAction()
// 将审核操作的占用状态绑定到确认按钮，防止重复提交同一份决定。
const approving = computed(() => isPending('approve'))

// 显示校验失败的行和原因，返回空值中止本次表单组装。
function warn(message) {
  ElMessage.warning(message)
  return null
}

// 返回带字段名的整数校验错误，通过时返回空字符串，发放和退回分别检查各自的上限。
function intError(value, label, min = 1, max = Infinity) {
  if (value === null || value === undefined || value === '') return label + '不能为空'
  if (typeof value !== 'number' || !Number.isFinite(value) || !Number.isInteger(value)) return label + '必须为整数'
  if (value < min) return `${label}不能小于 ${min}`
  if (value > max) return `${label}不能大于 ${max}`
  return ''
}

// 将请领单的流程状态转换为可读的中文说明。
function statusText(s) {
  return { DRAFT: '草稿', PENDING_APPROVAL: '待审核', REJECTED: '已驳回', PENDING_ISSUE: '待发放',
    PARTIALLY_ISSUED: '部分发放', COMPLETED: '已完成', CLOSED: '已关闭' }[s] || s
}
// 为各请领状态选择标签样式，区分审核阶段和履行阶段。
function tagType(s) {
  return { DRAFT: 'info', PENDING_APPROVAL: 'warning', REJECTED: 'danger', PENDING_ISSUE: 'warning',
    PARTIALLY_ISSUED: 'warning', COMPLETED: 'success', CLOSED: 'info' }[s] || 'info'
}

// 按筛选条件刷新当前用户可见的请领单，只接受最后一次请求的响应。
async function load() {
  const req = listReq.begin()
  try {
    const data = await api.requests(status.value ? { status: status.value } : {})
    if (req.isLatest()) rows.value = data || []
  } catch (e) {
    // api 层已提示；过期响应忽略
  }
}

// 开始一次新的请领操作，重置建单键和待填写明细。
function openCreate() {
  // 新表单 = 新的一次用户动作：丢弃上一次失败/超时遗留的旧 key（不会打断仍在途的请求）
  resetCreateKey()
  createLines.value = [{ itemId: null, requestedQty: 1 }]
  createDlg.value = true
}

// 逐行检查耗材、申请量及重复项，只提交耗材主键和申请量。
function buildCreatePayload() {
  const list = createLines.value
  if (!list.length) return warn('至少保留一行请领明细')
  const seen = new Map()
  for (let i = 0; i < list.length; i++) {
    const l = list[i]
    const at = `第 ${i + 1} 行：`
    if (!l.itemId) return warn(at + '请选择耗材')
    const err = intError(l.requestedQty, '申请量', 1)
    if (err) return warn(at + err)
    if (seen.has(l.itemId)) return warn(`第 ${i + 1} 行与第 ${seen.get(l.itemId)} 行耗材重复，请合并为一行`)
    seen.set(l.itemId, i + 1)
  }
  return list.map(l => ({ itemId: l.itemId, requestedQty: l.requestedQty }))
}

// 使用本次操作的幂等键保存草稿，提交审核是后续独立步骤。
async function doCreate() {
  if (creating.value) return
  const lines = buildCreatePayload()
  if (!lines) return
  // 把防重组件分配的键传给建单接口，失败重试仍对应本次草稿。
  const { ok } = await runCreate(key => api.createRequest(lines, key))
  if (!ok) return
  ElMessage.success('请领单已创建')
  createDlg.value = false
  await load()
}

// 把指定草稿提交审核，按请领单编号隔离并发点击。
async function submit(row) {
  const target = row
  if (!target || !target.id) return
  // 从目标行取得单号对应的主键，提交成功后重查审核状态。
  await runPending('submit-' + target.id, async () => {
    await api.submitRequest(target.id)
    ElMessage.success('已提交')
    await load()
  })
}

// 获取关单原因并结束剩余需求，关闭输入框时保留原状态。
async function closeOrder(row) {
  const target = row
  if (!target || !target.id) return
  // 将填写原因和关单请求置于同一防重范围，避免重复打开对话框。
  await runPending('close-' + target.id, async () => {
    const reason = await promptAction('请输入停止发放的原因', '关闭请领单', {
      inputPattern: /\S/, inputErrorMessage: '请填写原因',
      confirmButtonText: '确认关单', cancelButtonText: '取消'
    })
    if (reason === null || reason === undefined) return
    await api.closeRequest(target.id, String(reason).trim())
    ElMessage.success('请领单已关闭')
    await load()
  })
}

// 查询单头与各行申请、审核、发放进度，只展示最后选中的单据。
async function openDetail(row) {
  const req = detailReq.begin()
  try {
    const d = await api.request(row.id)
    if (!req.isLatest()) return
    // 单头与明细成对更新
    head.value = d || {}
    detailLines.value = (d && d.lines) || []
    detailDlg.value = true
  } catch (e) {
    // api 层已提示
  }
}

// 以申请量初始化各行核准量，保存本次审核对应的请领单，避免切换列表后目标变化。
async function openApprove(row) {
  const req = approveReq.begin()
  try {
    const detail = await api.request(row.id)
    if (!req.isLatest()) return
    // 捕获审核目标；后续确认/提交只认这个 id，不随列表刷新或其它弹窗变化
    approveTarget.value = { ...row }
    // 在副本上编辑核准量，保留原申请量作为审核上限。
    approveLines.value = ((detail && detail.lines) || []).map(l => ({ ...l, _approved: l.requestedQty }))
    approveNote.value = ''
    approveDlg.value = true
    detailDlg.value = false
  } catch (e) {
    // api 层已提示
  }
}

// 核准量必须显式填写且介于零和申请量之间，按明细主键提交核准结果及整单意见。
async function doApprove() {
  if (approving.value) return
  const target = approveTarget.value
  if (!target || !target.id) {
    ElMessage.warning('审核目标已失效，请重新打开审核')
    return
  }
  const list = approveLines.value
  if (!list.length) {
    ElMessage.warning('请领单没有可审核的明细')
    return
  }
  const lines = []
  for (let i = 0; i < list.length; i++) {
    const l = list[i]
    const at = `第 ${i + 1} 行（${l.itemName || l.itemCode || '明细'}）：`
    if (l._approved === null || l._approved === undefined || l._approved === '') {
      return warn(at + '核准量不能为空，如不核准请明确填写 0')
    }
    if (typeof l._approved !== 'number' || !Number.isFinite(l._approved) || !Number.isInteger(l._approved)) {
      return warn(at + '核准量必须为整数')
    }
    if (l._approved < 0 || l._approved > l.requestedQty) {
      return warn(at + `核准量必须在 0 与申请量 ${l.requestedQty} 之间`)
    }
    lines.push({ lineId: l.lineId, approvedQty: l._approved })
  }
  await runPending('approve', async () => {
    // 确认提交时使用捕获的目标 id，避免弹窗期间列表/详情切换导致误审其它单
    await api.approveRequest(target.id, lines, String(approveNote.value || '').trim())
    ElMessage.success('审核完成')
    approveDlg.value = false
    await load()
  })
}

/** 可发量 = 核准量 − 已发量 − 待处理发放单占用量（后端 GET /requests/{id} 返回 pendingQty）。 */
function remain(row) {
  const approved = row.approvedQty ?? 0
  return Math.max(0, approved - (row.issuedQty || 0) - (row.pendingQty || 0))
}

// 只为当前品种展示中心库中仍有余额的候选批次。
function lotsOf(itemId) {
  return balances.value.filter(b => b.warehouseType === 'CENTRAL' && b.itemId === itemId && b.onHandQty > 0)
}

// 同步准备可用库存和请领明细，仅保留尚有可发量的行，再同时打开单头和明细。
async function openIssue(row, lines) {
  if (issuing.value) return
  // 每次重新打开发放弹窗都是一次新动作；失败后弹窗仍开着重试时 key 保持不变
  resetIssueKey()
  const req = issueReq.begin()
  try {
    const balanceList = await api.balances({ onlyUsable: true })
    const src = lines || ((await api.request(row.id)) || {}).lines || []
    if (!req.isLatest()) return
    balances.value = balanceList || []
    // 先排除已无额度的行，再给每个候选行初始化独立的批次和本次数量。
    const next = (src || []).filter(l => remain(l) > 0).map(l => ({ ...l, lotId: null, quantity: 0 }))
    if (!next.length) return ElMessage.warning('没有待发数量')
    // 捕获发放目标；单头与明细行同时就位后再打开弹窗
    issueTarget.value = { ...row }
    issueLines.value = next
    issueDlg.value = true
    detailDlg.value = false
  } catch (e) {
    // api 层已提示
  }
}

// 在当前行后追加同一请领明细的空批次，允许从多个批次凑齐一次发放。
function splitLot(row, index) {
  issueLines.value.splice(index + 1, 0, { ...row, extra: true, lotId: null, quantity: 0 })
}

/** 逐非空行校验：选了批次或有数量即视为非空行，必须两者齐全且为正整数；禁止静默丢弃。 */
function buildIssuePayload() {
  // 按请领行和批次组合判重，再按请领行累计各批次数量，防止拆行绕过可发量限制。
  const list = issueLines.value
  if (!list.length) return warn('请至少填写一个批次的发放数量')
  const seen = new Set()
  const totals = new Map()
  const payload = []
  for (let i = 0; i < list.length; i++) {
    const row = list[i]
    const at = `第 ${i + 1} 行${row.itemName ? '（' + row.itemName + '）' : ''}：`
    const hasLot = row.lotId !== null && row.lotId !== undefined && row.lotId !== ''
    const rawQty = row.quantity
    const hasQty = rawQty !== null && rawQty !== undefined && rawQty !== '' && Number(rawQty) !== 0
    // 完全空白的行（未选批次且数量为 0/空）视为未填写，允许忽略
    if (!hasLot && !hasQty) continue
    if (!hasLot) return warn(at + '请选择批次')
    const err = intError(rawQty, '本次数量', 1)
    if (err) return warn(at + err)
    const key = row.lineId + '/' + row.lotId
    if (seen.has(key)) return warn(at + '与前面的行重复选择了同一批次，请合并为一行')
    seen.add(key)
    const total = (totals.get(row.lineId) || 0) + rawQty
    const left = remain(row)
    if (total > left) return warn(`${at}${row.itemName || '该耗材'}合计超过待发量 ${left}，请调整数量`)
    totals.set(row.lineId, total)
    payload.push({ requestLineId: row.lineId, lotId: row.lotId, quantity: rawQty })
  }
  if (!payload.length) return warn('请至少填写一个批次的发放数量')
  return payload
}

// 先创建发放单，再由用户决定是否立即过账。若只有过账失败，提示使用已有调拨单重试，避免重复建单。
async function doIssue() {
  if (issuing.value) return
  const target = issueTarget.value
  if (!target || !target.id) {
    ElMessage.warning('发放目标已失效，请重新打开发放')
    return
  }
  const lines = buildIssuePayload()
  if (!lines) return
  // 本次键只发给建单请求，后续是否立即过账由确认框的选择决定。
  await runIssue(async key => {
    const t = await api.createIssue(target.id, lines, key)
    ElMessage.success(`发放单 ${t.transferNo} 已建好，待处理`)
    issueDlg.value = false
    await load()
    // 建单成功后再询问是否立即过账；用户取消只代表“稍后处理”，不是错误
    const confirmed = await confirmAction(
      `发放单 ${t.transferNo} 已建好，确认过账后中心库减、二级库增，两侧各写一条流水；若过账失败，单据会保留为待处理，可在“调拨与验收”中重试。`,
      '确认过账',
      { type: 'info', confirmButtonText: '立即过账', cancelButtonText: '稍后在调拨与验收处理' }
    )
    if (!confirmed) {
      ElMessage.info(`发放单 ${t.transferNo} 已保留为待处理，可稍后在“调拨与验收”过账`)
      return
    }
    try {
      await api.postTransfer(t.id)
      ElMessage.success('发放已过账')
      await load()
    } catch (e) {
      // 过账失败 ≠ 建单失败：明确告知已建单、仍为待处理，并引导到调拨与验收重试
      ElMessage.warning(`发放单 ${t.transferNo} 已建好但过账失败，仍为待处理，请到“调拨与验收”重试过账`)
      await load()
    }
  })
}

// 查询可退的原发放记录，将本次退回量初始化为零，等待科室选择。
async function openReturn() {
  resetReturnKey()
  const req = returnReq.begin()
  try {
    const data = await api.returnableLines()
    if (!req.isLatest()) return
    returnLines.value = (data || []).map(l => ({ ...l, _qty: 0 }))
    returnDlg.value = true
  } catch (e) {
    // api 层已提示
  }
}

// 跳过未填写或零数量行，按原发放明细判重并检查本次退回量不超过可退上限。
function buildReturnPayload() {
  const list = returnLines.value
  const payload = []
  for (let i = 0; i < list.length; i++) {
    const row = list[i]
    const rawQty = row._qty
    if (rawQty === null || rawQty === undefined || rawQty === '' || Number(rawQty) === 0) continue
    const at = `第 ${i + 1} 行（${row.itemName || row.itemCode || '退回明细'}）：`
    const err = intError(rawQty, '本次退回数量', 1, row.returnableQty)
    if (err) return warn(at + err)
    // 比较原发放明细编号，同一批次来自不同发放记录时仍可分别退回。
    if (payload.some(p => p.originalIssueLineId === row.originalIssueLineId)) {
      return warn(at + '原发放明细重复，请合并为一行')
    }
    payload.push({ originalIssueLineId: row.originalIssueLineId, quantity: rawQty })
  }
  if (!payload.length) return warn('请填写退回数量')
  return payload
}

// 用原发放明细编号和退回量创建待验收单，验收前不改变两库余额。
async function doReturn() {
  if (returning.value) return
  const lines = buildReturnPayload()
  if (!lines) return
  const { ok, value: t } = await runReturn(key => api.createReturn(lines, key))
  if (!ok) return
  ElMessage.success('退回单 ' + t.transferNo + ' 已提交，请中心库在调拨与验收中处理')
  returnDlg.value = false
  await load()
}

// 先获取可供新请领使用的启用耗材，再加载请领单列表。
onMounted(async () => {
  try {
    items.value = (await api.items({ status: 'ENABLED' })) || []
  } catch (e) {
    // api 层已提示
  }
  await load()
})
</script>

<style scoped>
.tools { margin-top: 12px; display: flex; gap: 8px; }
</style>
