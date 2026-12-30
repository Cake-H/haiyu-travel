<template>
  <ContentWrap class="hy-panel">
    <el-tabs v-model="active" @tab-change="refresh">
      <el-tab-pane v-if="canOrders" name="orders" label="门店订单日报" />
      <el-tab-pane v-if="canPayments" name="payments" label="支付收退款日报" />
    </el-tabs>
    <el-form v-if="active" inline @submit.prevent="refresh">
      <el-form-item v-if="active === 'orders'" label="门店">
        <el-select
          v-model="storeId"
          filterable
          class="!w-220px"
          placeholder="选择有权限的门店"
          @change="refresh"
        >
          <el-option v-for="s in stores" :key="s.id" :label="s.storeName" :value="s.id" />
          <template #footer>
            <el-button
              v-if="stores.length < storeTotal"
              :loading="storesBusy"
              link
              @click="loadStores"
              >加载更多门店</el-button
            >
          </template>
        </el-select>
      </el-form-item>
      <el-form-item label="统计日期">
        <el-date-picker
          v-model="dates"
          type="daterange"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          value-format="YYYY-MM-DD"
          :clearable="false"
          @change="clearRows"
        />
      </el-form-item>
      <el-button native-type="submit" type="primary" :loading="busy" :disabled="!canRun"
        >查询</el-button
      >
      <el-button :loading="exporting" :disabled="!canRun" @click="exportReport"
        >导出 Excel</el-button
      >
    </el-form>
    <p v-if="active === 'orders'" class="report-note"
      >按订单创建日期（UTC）归组。完成和取消数按订单当前状态统计。</p
    >
    <p v-if="active === 'payments'" class="report-note"
      >按支付、退款各自成功的记账日期统计。净收款等于收款减成功退款。</p
    >
    <Echart v-if="rows.length" :height="260" :options="chart" />
    <el-table stripe v-if="active" v-loading="busy" :data="rows" :empty-text="emptyText">
      <el-table-column prop="day" label="日期" width="140" />
      <el-table-column
        v-for="col in columns"
        :key="col.key"
        :prop="col.key"
        :label="col.name"
        align="right"
        min-width="145"
      />
    </el-table>
    <el-empty v-else description="当前账号暂无报表查询权限" />
  </ContentWrap>
</template>

<script setup lang="ts">
import type { EChartsOption } from 'echarts'
import { useAppStore } from '@/store/modules/app'
import request from '@/config/axios'
import { getStorePage, type Store } from '@/api/haiyu/store'
import { checkPermi } from '@/utils/permission'
import download from '@/utils/download'

defineOptions({ name: 'HaiyuBusinessReport' })

const canOrders = computed(
  () => checkPermi(['haiyu:report:orders']) && checkPermi(['haiyu:store:query'])
)
const canPayments = computed(() =>
  ['haiyu:report:payment', 'pay:order:query', 'pay:refund:query'].every((permission) =>
    checkPermi([permission])
  )
)
const active = ref<'orders' | 'payments' | ''>(
  canOrders.value ? 'orders' : canPayments.value ? 'payments' : ''
)
const today = new Date()
const sevenDaysAgo = new Date(today)
sevenDaysAgo.setDate(today.getDate() - 6)
const dateLabel = (d: Date) =>
  new Intl.DateTimeFormat('sv-SE', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit'
  }).format(d)
const dates = ref<[string, string]>([dateLabel(sevenDaysAgo), dateLabel(today)])
const storeId = ref<number>()
const stores = ref<Store[]>([])
const storeTotal = ref(0)
const storePage = ref(1)
const storesBusy = ref(false)
const busy = ref(false)
const exporting = ref(false)
const rows = ref<({ day: string } & Record<string, string | number>)[]>([])
const message = useMessage()
let sequence = 0

const canRun = computed(() =>
  Boolean(active.value && dates.value?.length === 2 && (active.value !== 'orders' || storeId.value))
)
const emptyText = computed(() =>
  active.value === 'orders' && !storeId.value ? '请先选择有权限的门店' : '所选范围暂无报表数据'
)
const columns = computed(() =>
  active.value === 'orders'
    ? [
        { key: 'created', name: '建单数' },
        { key: 'completed', name: '其中当前已完成' },
        { key: 'cancelled', name: '其中当前已取消' },
        { key: 'due', name: '未取消订单应付（元）' }
      ]
    : [
        { key: 'paidCount', name: '收款笔数' },
        { key: 'refundCount', name: '成功退款笔数' },
        { key: 'paid', name: '收款（元）' },
        { key: 'refund', name: '成功退款（元）' },
        { key: 'net', name: '净收款（元）' }
      ]
)
const app = useAppStore()
const chart = computed<EChartsOption>(() => {
  const series = active.value === 'orders' ? columns.value.slice(0, 3) : columns.value.slice(2)
  return {
    color: app.getIsDark ? ['#d7e2ef', '#89b4dd', '#77889c'] : ['#409eff', '#67c23a', '#e6a23c'],
    tooltip: { trigger: 'axis' },
    legend: { top: 0 },
    grid: { left: 75, right: 26, bottom: 34, top: 48 },
    xAxis: { type: 'category', data: rows.value.map((row) => row.day) },
    yAxis: { type: 'value', name: active.value === 'orders' ? '单' : '元' },
    series: series.map((item) => ({
      name: item.name,
      type: 'bar',
      barMaxWidth: 28,
      itemStyle: { borderRadius: 3 },
      data: rows.value.map((row) => Number(row[item.key]))
    }))
  }
})

async function loadStores() {
  if (storesBusy.value) return
  storesBusy.value = true
  try {
    const page = await getStorePage({ pageNo: storePage.value, pageSize: 50 })
    stores.value.push(...page.list)
    storeTotal.value = page.total
    storePage.value++
  } finally {
    storesBusy.value = false
  }
}

function clearRows() {
  sequence++
  rows.value = []
  busy.value = false
}

function isRangeValid() {
  const [start, end] = dates.value
  if (Date.parse(end) - Date.parse(start) >= 31 * 86400000) {
    message.warning('单次最多查询或导出 31 天')
    return false
  }
  return true
}

function params() {
  return {
    start: dates.value[0],
    end: dates.value[1],
    ...(active.value === 'orders' ? { storeId: storeId.value } : {})
  }
}

async function refresh() {
  clearRows()
  if (!canRun.value || !isRangeValid()) return
  const current = sequence
  busy.value = true
  try {
    const data = await request.get({ url: '/haiyu/reports/' + active.value, params: params() })
    if (current === sequence) rows.value = data
  } finally {
    if (current === sequence) busy.value = false
  }
}

async function exportReport() {
  if (!canRun.value || exporting.value || !isRangeValid()) return
  const file = active.value === 'orders' ? '门店订单日报.xlsx' : '支付收退款日报.xlsx'
  exporting.value = true
  try {
    const data = await request.download({
      url: '/haiyu/reports/' + active.value + '/export',
      params: params()
    })
    download.excel(data, file)
  } finally {
    exporting.value = false
  }
}

onMounted(async () => {
  if (canOrders.value) {
    await loadStores()
    storeId.value = stores.value[0]?.id
  }
  await refresh()
})
</script>

<style scoped>
.report-note {
  padding: 10px 14px;
  margin: 0 0 20px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
  border-radius: 6px;
}
</style>
