<template>
  <ContentWrap class="hy-panel">
    <el-form inline @submit.prevent="refresh">
      <el-form-item label="门店">
        <el-select
          v-model="storeId"
          class="!w-240px"
          filterable
          placeholder="选择有权限的门店"
          @change="changeStore"
        >
          <el-option
            v-for="s in stores"
            :key="s.id"
            :label="s.storeName + ' · ' + s.storeCode"
            :value="s.id"
          />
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
      <el-form-item v-if="tab === 'stock'" label="门店日期">
        <el-date-picker
          v-model="day"
          type="date"
          value-format="YYYY-MM-DD"
          :clearable="false"
          @change="refresh"
        />
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="status" clearable placeholder="全部" class="!w-150px" @change="refresh">
          <el-option v-for="(name, index) in labels" :key="name" :label="name" :value="index + 1" />
        </el-select>
      </el-form-item>
      <el-button native-type="submit" type="primary"
        ><Icon icon="ep:search" class="mr-5px" />查询</el-button
      >
    </el-form>
    <el-tabs v-model="tab" @tab-change="changeTab">
      <el-tab-pane v-for="item in tabs" :key="item.code" :name="item.code" :label="item.title" />
    </el-tabs>
    <el-table
      stripe
      v-loading="busy"
      :data="rows"
      :empty-text="storeId ? '暂无符合条件的记录' : '请先创建或选择有权限的门店'"
    >
      <template v-if="tab === 'vehicles'">
        <el-table-column prop="vehicleCode" label="车辆编码" />
        <el-table-column prop="plateNo" label="车牌" class-name="hy-name" />
        <el-table-column prop="mileageKm" label="累计里程（km）" />
      </template>
      <template v-if="tab === 'stock'">
        <el-table-column prop="vehicleId" label="车辆编号" />
        <el-table-column prop="modelId" label="车型编号" />
      </template>
      <template v-if="tab === 'orders'">
        <el-table-column prop="orderNo" label="订单号" min-width="160" />
        <el-table-column prop="rentStart" label="起租时间（UTC）" min-width="155" />
        <el-table-column prop="rentEnd" label="还车时间（UTC）" min-width="155" />
        <el-table-column
          prop="payableYuan"
          min-width="150"
          align="right"
          label="应付租赁款（元）"
        />
      </template>
      <el-table-column label="状态" min-width="135" align="center">
        <template #default="{ row }">
          <el-tag :type="statusType(row.status)" effect="light">{{
            labels[row.status - 1] || row.status
          }}</el-tag>
        </template>
      </el-table-column>
    </el-table>
    <Pagination v-model:page="pageNo" v-model:limit="pageSize" :total="total" @pagination="load" />
  </ContentWrap>
</template>
<script setup lang="ts">
import request from '@/config/axios'
import { getStorePage, type Store } from '@/api/haiyu/store'
import { checkPermi } from '@/utils/permission'

defineOptions({ name: 'HaiyuOperations' })
const choices = [
  {
    code: 'vehicles',
    title: '车辆档案',
    permission: 'fleet',
    labels: ['可用', '租赁中', '整备', '维修', '调拨中', '报废']
  },
  {
    code: 'stock',
    title: '日库存',
    permission: 'stock',
    labels: ['可租', '待支付锁定', '已订或出租', '不可租']
  },
  {
    code: 'orders',
    title: '订单',
    permission: 'order',
    labels: ['待支付', '待签约', '待取车', '租赁中', '待还车验收', '待结算', '已完成', '已取消']
  }
]
const tabs = computed(() =>
  choices.filter((item) => checkPermi(['haiyu:operations:' + item.permission]))
)
const tab = ref(tabs.value[0]?.code ?? '')
const labels = computed(() => tabs.value.find((item) => item.code === tab.value)?.labels || [])
function statusType(status: number) {
  if (tab.value === 'orders') {
    if (status === 7) return 'success'
    if (status === 8) return 'info'
    return status === 1 ? 'warning' : 'primary'
  }
  if (status === 1) return 'success'
  if (tab.value === 'vehicles' && status === 4) return 'danger'
  if (tab.value === 'stock' && status === 2) return 'warning'
  return 'info'
}
const stores = ref<Store[]>([])
const storesBusy = ref(false)
const storeTotal = ref(0)
const nextStorePage = ref(1)
const storeId = ref<number>()
const status = ref<number>()
const day = ref('')
const pageNo = ref(1)
const pageSize = ref(10)
const total = ref(0)
const busy = ref(false)
const rows = ref<Record<string, unknown>[]>([])
let sequence = 0

async function loadStores() {
  if (storesBusy.value) return
  storesBusy.value = true
  try {
    const p = await getStorePage({ pageNo: nextStorePage.value, pageSize: 50 })
    stores.value.push(...p.list)
    storeTotal.value = p.total
    nextStorePage.value++
  } finally {
    storesBusy.value = false
  }
}
function changeStore() {
  const zone = stores.value.find((s) => s.id === storeId.value)?.timeZone || 'Asia/Shanghai'
  day.value = new Intl.DateTimeFormat('sv-SE', {
    timeZone: zone,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit'
  }).format(new Date())
  refresh()
}
function changeTab() {
  status.value = undefined
  refresh()
}
function refresh() {
  pageNo.value = 1
  return load()
}
async function load() {
  const current = ++sequence
  rows.value = []
  total.value = 0
  if (!storeId.value || !tab.value) {
    busy.value = false
    return
  }
  busy.value = true
  try {
    const result = await request.get({
      url: '/haiyu/operations/' + tab.value,
      params: {
        storeId: storeId.value,
        status: status.value || undefined,
        pageNo: pageNo.value,
        pageSize: pageSize.value,
        stockDate: tab.value === 'stock' ? day.value : undefined
      }
    })
    if (current === sequence) {
      rows.value = result.list
      total.value = result.total
    }
  } finally {
    if (current === sequence) busy.value = false
  }
}
onMounted(async () => {
  await loadStores()
  storeId.value = stores.value[0]?.id
  changeStore()
})
</script>
