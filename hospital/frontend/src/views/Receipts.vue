<template>
  <el-card shadow="never">
    <div class="toolbar">
      <el-button type="primary" @click="openCreate">新建入库单</el-button>
      <el-button @click="load">刷新</el-button>
    </div>
    <PagedRows :data="rows" v-slot="{rows: pageRows}">
    <el-table :data="pageRows" size="small" border stripe>
      <el-table-column prop="receiptNo" label="入库单号" width="165" />
      <el-table-column prop="supplierDocNo" label="供货单号" width="150" />
      <el-table-column prop="lotCount" label="批次数" width="90" align="center" />
      <el-table-column prop="status" label="状态" width="110">
        <template #default="{ row }">
          <el-tag size="small" :type="row.status === 'POSTED' ? 'success' : 'warning'">
            {{ row.status === 'POSTED' ? '已过账' : '待确认' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createdAt" label="创建时间" width="165">
        <template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template>
      </el-table-column>
      <el-table-column prop="postedAt" label="过账时间" width="165">
        <template #default="{ row }">{{ fmtDateTime(row.postedAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" min-width="150">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">明细</el-button>
          <el-button v-if="row.status === 'PENDING'" link type="success"
                     :loading="isPending('post-' + row.id)" @click="post(row)">确认过账</el-button>
        </template>
      </el-table-column>
    </el-table>
    </PagedRows>
  </el-card>

  <el-dialog v-model="createDlg" title="新建入库单" width="760px">
    <el-input v-model="supplierDocNo" placeholder="供货单号（可选）" style="margin-bottom:10px" />
    <el-table :data="lots" size="small" border>
      <el-table-column type="index" label="#" width="46" align="center" />
      <el-table-column label="耗材" min-width="200">
        <template #default="{ row }">
          <el-select v-model="row.itemId" placeholder="选择耗材" size="small" style="width:100%">
            <el-option v-for="i in items" :key="i.id" :label="`${i.itemCode} ${i.itemName}`" :value="i.id" />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="厂家批号" width="130">
        <template #default="{ row }"><el-input v-model="row.manufacturerLotNo" size="small" /></template>
      </el-table-column>
      <el-table-column label="有效期" width="150">
        <template #default="{ row }">
          <el-date-picker v-model="row.expiryDate" type="date" size="small" style="width:100%"
                          value-format="YYYY-MM-DD" />
        </template>
      </el-table-column>
      <el-table-column label="数量" width="110">
        <template #default="{ row }">
          <el-input-number v-model="row.quantity" :min="1" :precision="0" :step-strictly="true"
                           :disabled="creating" size="small" style="width:100%" />
        </template>
      </el-table-column>
      <el-table-column label="单价" width="120">
        <template #default="{ row }">
          <el-input-number v-model="row.unitPrice" :min="0" :precision="4" :step="0.5" size="small"
                           style="width:100%" />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="64" align="center">
        <template #default="{ $index }">
          <el-button link type="danger" :disabled="creating" @click="lots.splice($index, 1)">删</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-button size="small" style="margin-top:8px" :disabled="creating"
               @click="lots.push({ itemId: null, manufacturerLotNo: '', expiryDate: '', quantity: 100, unitPrice: 2.5 })">
      加一行
    </el-button>
    <template #footer>
      <el-button :disabled="creating" @click="createDlg = false">取消</el-button>
      <el-button type="primary" :loading="creating" @click="doCreate">保存</el-button>
    </template>
  </el-dialog>

  <el-drawer v-model="detailDlg" :title="head.receiptNo || '入库明细'" size="640px">
    <el-table :data="detailLots" size="small" border>
      <el-table-column prop="itemCode" label="编码" width="100" />
      <el-table-column prop="itemName" label="耗材" min-width="150" />
      <el-table-column prop="manufacturerLotNo" label="厂家批号" width="120" />
      <el-table-column prop="expiryDate" label="有效期" width="115">
        <template #default="{ row }">{{ fmtDate(row.expiryDate) }}</template>
      </el-table-column>
      <el-table-column prop="receivedQty" label="数量" width="80" align="right" />
      <el-table-column prop="agreedUnitPrice" label="单价" width="96" align="right">
        <template #default="{ row }">{{ fmtPrice(row.agreedUnitPrice) }}</template>
      </el-table-column>
    </el-table>
    <el-button v-if="head.status === 'PENDING'" type="success" size="small" style="margin-top:12px"
               :loading="isPending('post-' + head.id)" @click="post(head)">确认过账</el-button>
  </el-drawer>
</template>

<script setup>
import PagedRows from '../PagedRows.vue'
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api'
import { fmtDate, fmtDateTime, fmtPrice } from '../format'
import { confirmAction, useKeyedAction, usePending } from '../idempotency'
import { useLatest } from '../latest'

const rows = ref([])
const items = ref([])
const createDlg = ref(false)
const detailDlg = ref(false)
const supplierDocNo = ref('')
const lots = ref([])
const head = ref({})
const detailLots = ref([])

const listReq = useLatest()
const detailReq = useLatest()
const { isPending, run: runPending } = usePending()
const { loading: creating, run: runCreate, resetKey: resetCreateKey } = useKeyedAction()

// 显示校验提示并返回空值，阻止有问题的批次继续提交。
function warn(message) {
  ElMessage.warning(message)
  return null
}

// 判断输入是否缺失或只含空白，避免把空批号提交给后端。
function isBlank(v) {
  return v === null || v === undefined || String(v).trim() === ''
}

// 要求数量为有限且大于零的整数，拒绝小数和非数字输入。
function isPositiveInt(v) {
  return typeof v === 'number' && Number.isFinite(v) && Number.isInteger(v) && v > 0
}

// 刷新入库单列表，只允许最新请求覆盖页面数据。
async function load() {
  const req = listReq.begin()
  try {
    const data = await api.receipts()
    if (req.isLatest()) rows.value = data || []
  } catch (e) {
    // 错误提示由 api 层统一给出；过期响应直接忽略
  }
}

// 为本次入库清空旧表单与幂等键，准备首行批次数据。
function openCreate() {
  // 新表单 = 新的一次用户动作：丢弃上一次失败/超时遗留的旧 key（不会打断仍在途的请求）
  resetCreateKey()
  supplierDocNo.value = ''
  lots.value = [{ itemId: null, manufacturerLotNo: '', expiryDate: '', quantity: 100, unitPrice: 2.5 }]
  createDlg.value = true
}

/** 逐行校验，禁止用 filter 静默丢弃不完整明细。返回可提交的请求体或 null。 */
function buildPayload() {
  // 同一单内以耗材、去空格后的厂家批号和有效期判重，约定单价允许为零且最多四位小数。
  const list = lots.value
  if (!list.length) return warn('请至少添加一行批次明细')
  const seen = new Map()
  for (let i = 0; i < list.length; i++) {
    const l = list[i]
    const at = `第 ${i + 1} 行：`
    if (!l.itemId) return warn(at + '请选择耗材')
    if (isBlank(l.manufacturerLotNo)) return warn(at + '请填写厂家批号')
    if (isBlank(l.expiryDate)) return warn(at + '请选择有效期')
    if (!/^\d{4}-\d{2}-\d{2}$/.test(String(l.expiryDate)) || Number.isNaN(Date.parse(String(l.expiryDate)))) {
      return warn(at + '有效期格式应为 YYYY-MM-DD')
    }
    if (!isPositiveInt(l.quantity)) return warn(at + '数量必须为大于 0 的整数')
    if (typeof l.unitPrice !== 'number' || !Number.isFinite(l.unitPrice) || l.unitPrice < 0) {
      return warn(at + '单价必须为不小于 0 的数字')
    }
    // 校验四位小数能否还原原值，避免大额单价乘以 10000 后放大浮点误差。
    if (Number(l.unitPrice.toFixed(4)) !== l.unitPrice) {
      return warn(at + '单价最多保留 4 位小数')
    }
    const key = [l.itemId, l.manufacturerLotNo.trim(), l.expiryDate].join('|')
    if (seen.has(key)) {
      return warn(`第 ${i + 1} 行与第 ${seen.get(key) + 1} 行批次重复（耗材、厂家批号、有效期相同），请合并为一行`)
    }
    seen.set(key, i)
  }
  return {
    supplierDocNo: supplierDocNo.value.trim(),
    // 仅提取接口字段，去掉厂家批号两端的空白，并把录入数量同步到实收量。
    lots: list.map(l => ({
      itemId: l.itemId,
      manufacturerLotNo: l.manufacturerLotNo.trim(),
      expiryDate: l.expiryDate,
      quantity: l.quantity,
      unitPrice: l.unitPrice,
      receivedQty: l.quantity
    }))
  }
}

// 组装供货凭证与各批次明细，带幂等键创建入库单，成功后展示单号并刷新。
async function doCreate() {
  if (creating.value) return
  const body = buildPayload()
  if (!body) return
  // 把已校验的单头和批次一起提交，成功时取回服务端分配的入库单号。
  const { ok } = await runCreate(key => api.createReceipt(body, key))
  if (!ok) return
  ElMessage.success('入库单已建，待确认过账')
  createDlg.value = false
  await load()
}

// 查询指定入库单保存的批次明细，快速切换时忽略过期响应。
async function openDetail(row) {
  const req = detailReq.begin()
  try {
    const d = await api.receipt(row.id)
    if (!req.isLatest()) return
    // 单头与明细成对更新，避免旧响应把标题和明细配错
    head.value = d || {}
    detailLots.value = (d && d.lots) || []
    detailDlg.value = true
  } catch (e) {
    // api 层已提示
  }
}

// 二次确认后按入库单编号请求整单过账，防止同一行连续点击。
async function post(row) {
  const target = row || head.value
  if (!target || !target.id) return
  // 将确认框和过账请求共同绑定到入库单，防止列表和详情同时提交同一单。
  await runPending('post-' + target.id, async () => {
    const ok = await confirmAction('确认过账后中心库余额增加并写入入库流水，且不可撤销。', '确认入库', {
      confirmButtonText: '确认过账', cancelButtonText: '取消'
    })
    if (!ok) return
    await api.postReceipt(target.id)
    ElMessage.success('已过账')
    detailDlg.value = false
    await load()
  })
}

// 先加载启用的耗材作为入库选项，再查询已有入库单。
onMounted(async () => {
  try {
    items.value = (await api.items({ status: 'ENABLED' })) || []
  } catch (e) {
    // api 层已提示
  }
  await load()
})
</script>
