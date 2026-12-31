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
      <el-button
        v-if="tab === 'violations' && canOperate"
        type="primary"
        plain
        :disabled="!storeId"
        @click="openViolationCreate"
      >
        <Icon icon="ep:plus" class="mr-5px" />登记违章
      </el-button>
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
        <el-table-column prop="rentStart" label="起租时间（门店）" min-width="155" />
        <el-table-column prop="rentEnd" label="还车时间（门店）" min-width="155" />
        <el-table-column
          prop="payableYuan"
          min-width="150"
          align="right"
          label="应付租赁款（元）"
        />
      </template>
      <template v-if="tab === 'tickets'">
        <el-table-column prop="ticketNo" label="工单号" min-width="155" />
        <el-table-column prop="subject" label="主题" min-width="170" show-overflow-tooltip />
        <el-table-column prop="description" label="描述" min-width="200" show-overflow-tooltip />
        <el-table-column label="创建时间" width="165">
          <template #default="{ row }">{{ formatUtcToLocal(row.gmtCreate) }}</template>
        </el-table-column>
      </template>
      <template v-if="tab === 'violations'">
        <el-table-column prop="violationNo" label="违章单号" min-width="155" />
        <el-table-column prop="plateNo" label="车牌" width="110" />
        <el-table-column prop="locationDescription" label="违章地点" min-width="165" show-overflow-tooltip />
        <el-table-column label="罚款（元）" width="105" align="right">
          <template #default="{ row }">{{ centToYuan(row.fineCent) }}</template>
        </el-table-column>
        <el-table-column label="违章时间" width="165">
          <template #default="{ row }">{{ formatUtcToLocal(row.occurredAt) }}</template>
        </el-table-column>
      </template>
      <template v-if="tab === 'incidents'">
        <el-table-column prop="incidentNo" label="异常单号" min-width="155" />
        <el-table-column prop="orderId" label="订单 ID" width="95" />
        <el-table-column prop="description" label="异常描述" min-width="210" show-overflow-tooltip />
        <el-table-column label="核定费用（元）" width="120" align="right">
          <template #default="{ row }">{{ centToYuan(row.chargeCent) }}</template>
        </el-table-column>
        <el-table-column label="事发时间" width="165">
          <template #default="{ row }">{{ formatUtcToLocal(row.occurredAt) }}</template>
        </el-table-column>
      </template>
      <el-table-column label="状态" min-width="135" align="center">
        <template #default="{ row }">
          <el-tag :type="statusType(row.status)" effect="light">{{
            labels[row.status - 1] || row.status
          }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column v-if="tab === 'tickets' && canOperate" label="操作" width="180" fixed="right">
        <template #default="{ row }">
          <el-button v-if="row.status < 2" link type="primary" @click="doProcessTicket(row.id, 2)">接单处理</el-button>
          <el-button v-if="row.status < 4" link type="success" @click="doProcessTicket(row.id, 4)">结单</el-button>
        </template>
      </el-table-column>
      <el-table-column v-if="tab === 'violations' && canOperate" label="操作" width="180" fixed="right">
        <template #default="{ row }">
          <el-button v-if="row.status < 4" link type="success" @click="doUpdateViolation(row.id, 4)">标记已处理</el-button>
          <el-button v-if="row.status < 4" link type="danger" @click="doUpdateViolation(row.id, 5)">撤销</el-button>
        </template>
      </el-table-column>
    </el-table>
    <Pagination
      v-if="['vehicles', 'stock', 'orders'].includes(tab)"
      v-model:page="pageNo"
      v-model:limit="pageSize"
      :total="total"
      @pagination="load"
    />
  </ContentWrap>

  <Dialog v-model="violationOpen" title="登记门店交通违章" width="520px">
    <el-form label-width="100px">
      <el-form-item label="车辆 ID" required>
        <el-input-number v-model="violationForm.vehicleId" :min="1" :precision="0" class="!w-full" />
      </el-form-item>
      <el-form-item label="关联订单 ID">
        <el-input-number v-model="violationForm.orderId" :min="1" :precision="0" :controls="false" placeholder="可选" class="!w-full" />
      </el-form-item>
      <el-form-item label="违章时间" required>
        <el-date-picker v-model="violationForm.occurredAt" type="datetime" class="!w-full" />
      </el-form-item>
      <el-form-item label="违章地点" required>
        <el-input v-model.trim="violationForm.locationDescription" maxlength="255" />
      </el-form-item>
      <el-form-item label="违章事项" required>
        <el-input v-model.trim="violationForm.violationDescription" type="textarea" :rows="2" maxlength="500" />
      </el-form-item>
      <el-form-item label="罚款（分）" required>
        <el-input-number v-model="violationForm.fineCent" :min="0" :precision="0" class="!w-full" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button type="primary" :loading="saving" @click="submitViolation">提交登记</el-button>
    </template>
  </Dialog>
</template>
<script setup lang="ts">
import request from '@/config/axios'
import { getStorePage, type Store } from '@/api/haiyu/store'
import {
  createStoreViolation,
  getStoreIncidents,
  getStoreTickets,
  getStoreViolations,
  processStoreTicket,
  updateStoreViolationStatus
} from '@/api/haiyu/operations'
import { checkPermi } from '@/utils/permission'
import { centToYuan, formatUtcToLocal } from '@/utils/haiyuTime'

defineOptions({ name: 'HaiyuOperations' })
const message = useMessage()
const canOperate = computed(() => checkPermi(['haiyu:review:operate']))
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
  },
  {
    code: 'tickets',
    title: '服务工单',
    permission: 'order',
    labels: ['待分配', '处理中', '已升级', '已结单']
  },
  {
    code: 'violations',
    title: '交通违章',
    permission: 'order',
    labels: ['待匹配', '待处理', '处理中', '已处理', '已撤销']
  },
  {
    code: 'incidents',
    title: '异常台账',
    permission: 'order',
    labels: ['待处理', '处理中', '已结案', '已撤销']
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
const saving = ref(false)
const rows = ref<Record<string, unknown>[]>([])
const violationOpen = ref(false)
const violationForm = reactive({
  vehicleId: undefined as number | undefined,
  orderId: undefined as number | undefined,
  occurredAt: undefined as Date | undefined,
  locationDescription: '',
  violationDescription: '',
  fineCent: 0
})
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
    if (tab.value === 'tickets') {
      const list = await getStoreTickets({ storeId: storeId.value, status: status.value || undefined })
      if (current === sequence) rows.value = list as unknown as Record<string, unknown>[]
    } else if (tab.value === 'violations') {
      const list = await getStoreViolations({ storeId: storeId.value, status: status.value || undefined })
      if (current === sequence) rows.value = list as unknown as Record<string, unknown>[]
    } else if (tab.value === 'incidents') {
      const list = await getStoreIncidents({ storeId: storeId.value, status: status.value || undefined })
      if (current === sequence) rows.value = list as unknown as Record<string, unknown>[]
    } else {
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
    }
  } finally {
    if (current === sequence) busy.value = false
  }
}
async function doProcessTicket(id: number, nextStatus: number) {
  if (!storeId.value) return
  await processStoreTicket({ storeId: storeId.value, id, status: nextStatus })
  message.success('工单状态已更新')
  await load()
}
function openViolationCreate() {
  violationForm.vehicleId = undefined
  violationForm.orderId = undefined
  violationForm.occurredAt = new Date()
  violationForm.locationDescription = ''
  violationForm.violationDescription = ''
  violationForm.fineCent = 0
  violationOpen.value = true
}
async function submitViolation() {
  if (
    !storeId.value ||
    !violationForm.vehicleId ||
    !violationForm.occurredAt ||
    !violationForm.locationDescription.trim() ||
    !violationForm.violationDescription.trim()
  ) {
    return message.warning('请完整填写车辆 ID、违章时间、地点和事项')
  }
  saving.value = true
  try {
    await createStoreViolation({
      storeId: storeId.value,
      vehicleId: violationForm.vehicleId,
      orderId: violationForm.orderId || undefined,
      occurredAt: violationForm.occurredAt.toISOString().slice(0, 19),
      locationDescription: violationForm.locationDescription.trim(),
      violationDescription: violationForm.violationDescription.trim(),
      fineCent: violationForm.fineCent
    })
    violationOpen.value = false
    message.success('交通违章已登记')
    await load()
  } finally {
    saving.value = false
  }
}
async function doUpdateViolation(id: number, nextStatus: number) {
  if (!storeId.value) return
  await updateStoreViolationStatus({ storeId: storeId.value, id, status: nextStatus })
  message.success('违章状态已更新')
  await load()
}
onMounted(async () => {
  await loadStores()
  storeId.value = stores.value[0]?.id
  changeStore()
})
</script>
