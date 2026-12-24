<template>
  <el-card shadow="never">
    <div class="toolbar">
      <el-select v-model="q.warehouseId" placeholder="全部仓库" clearable style="width:190px" @change="load">
        <el-option v-for="w in warehouses" :key="w.id" :label="w.warehouseName" :value="w.id" />
      </el-select>
      <el-select v-model="q.itemId" placeholder="全部耗材" clearable style="width:230px" @change="load">
        <el-option v-for="i in items" :key="i.id" :label="`${i.itemCode} ${i.itemName}`" :value="i.id" />
      </el-select>
      <el-checkbox v-model="q.onlyUsable" @change="load">只看可用批次</el-checkbox>
      <el-button @click="load">刷新</el-button>
    </div>

    <PagedRows :data="rows" v-slot="{rows: pageRows}">
    <el-table :data="pageRows" size="small" border stripe @row-click="showMovements">
      <el-table-column prop="warehouseName" label="仓库" width="150" />
      <el-table-column prop="itemCode" label="耗材编码" width="110" />
      <el-table-column prop="itemName" label="耗材" min-width="170" />
      <el-table-column prop="lotId" label="内部批次" width="90" align="center" />
      <el-table-column prop="manufacturerLotNo" label="厂家批号" width="120" />
      <el-table-column prop="expiryDate" label="有效期" width="115">
        <template #default="{ row }">{{ fmtDate(row.expiryDate) }}</template>
      </el-table-column>
      <el-table-column prop="onHandQty" label="现存量" width="90" align="right" />
      <el-table-column label="可用" width="70" align="center">
        <template #default="{ row }">
          <el-tag :type="row.usableQty > 0 ? 'success' : 'info'" size="small">
            {{ row.usableQty > 0 ? '可用' : '不可用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="updatedAt" label="更新时间" width="165">
        <template #default="{ row }">{{ fmtDateTime(row.updatedAt) }}</template>
      </el-table-column>
    </el-table>
    </PagedRows>
    <p class="tip">点击任意行查看该仓库该批次的库存流水（余额 = 流水带符号之和）。</p>
  </el-card>

  <el-drawer v-model="drawer" :title="drawerTitle" size="560px">
    <el-table :data="movements" size="small" border>
      <el-table-column prop="movementType" label="类型" width="130" />
      <el-table-column prop="deltaQty" label="增减" width="80" align="right" />
      <el-table-column prop="postedAt" label="过账时间" width="175">
        <template #default="{ row }">{{ fmtDateTime(row.postedAt) }}</template>
      </el-table-column>
      <el-table-column prop="operatorName" label="操作人" />
    </el-table>
  </el-drawer>
</template>

<script setup>
import PagedRows from '../PagedRows.vue'
import { onMounted, ref } from 'vue'
import { api } from '../api'
import { fmtDate, fmtDateTime } from '../format'
import { useLatest } from '../latest'

const rows = ref([])
const warehouses = ref([])
const items = ref([])
const movements = ref([])
const drawer = ref(false)
const drawerTitle = ref('')
const q = ref({ warehouseId: null, itemId: null, onlyUsable: false })
const listReq = useLatest()
const moveReq = useLatest()

// 将空筛选项转为未指定，按仓库、品种和可用性查余额，只展示最新结果。
async function load() {
  const req = listReq.begin()
  try {
    const data = await api.balances({
      warehouseId: q.value.warehouseId || undefined,
      itemId: q.value.itemId || undefined,
      onlyUsable: q.value.onlyUsable
    })
    if (req.isLatest()) rows.value = data || []
  } catch (e) {
    // api 层已提示；过期响应忽略
  }
}

// 以仓库和内部批次联合定位流水，标题和明细同时更新，避免快速切换后标题与流水不匹配。
async function showMovements(row) {
  const req = moveReq.begin()
  try {
    const data = await api.movements({ warehouseId: row.warehouseId, lotId: row.lotId })
    if (!req.isLatest()) return
    // 标题与流水成对更新，快速连续点击时只展示最后一次点击的批次
    drawerTitle.value = `${row.warehouseName} · 批次 ${row.lotId} · ${row.itemCode}`
    movements.value = data || []
    drawer.value = true
  } catch (e) {
    // api 层已提示
  }
}

// 并行准备仓库和耗材筛选项，再按默认条件读取余额。
onMounted(async () => {
  try {
    const [warehouseList, itemList] = await Promise.all([api.warehouses(), api.items({})])
    warehouses.value = warehouseList || []
    items.value = itemList || []
  } catch (e) {
    // api 层已提示
  }
  await load()
})
</script>

<style scoped>
.tip { font-size: 12px; color: #909399; margin-top: 8px; }
</style>
