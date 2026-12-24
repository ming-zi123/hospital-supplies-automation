<template>
  <slot :rows="data.slice((page-1)*size,page*size)" />
  <el-pagination v-if="data.length>size" v-model:current-page="page"
    :page-size="size" :total="data.length" layout="total, prev, pager, next" :pager-count="5"
    style="margin-top:14px;overflow:auto" />
</template>
<script setup>
import { ref, watch } from 'vue'
const props = defineProps({ data: { type:Array, required:true }, size:{type:Number,default:20} })
const page=ref(1)
// 监听传入数组的替换。筛选或刷新数据后回到第一页，避免旧页码超出新列表范围。
watch(()=>props.data,()=>{page.value=1})
</script>
