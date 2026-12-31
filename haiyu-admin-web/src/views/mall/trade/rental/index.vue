<template>
  <ContentWrap class="hy-panel">
    <el-form inline @submit.prevent="refresh">
      <el-form-item label="取还门店">
        <el-select
          v-model="storeId"
          filterable
          class="!w-240px"
          placeholder="选择门店"
          @change="resetStore"
        >
          <el-option v-for="s in stores" :key="s.id" :value="s.id" :label="s.storeName" />
          <template #footer>
            <el-button v-if="stores.length < storeTotal" link @click="moreStores"
              >加载更多门店</el-button
            >
          </template>
        </el-select>
      </el-form-item>
      <el-form-item v-if="tab === 'cars'" label="车辆">
        <el-input v-model="keyword" clearable placeholder="车牌或车型" @clear="refresh" />
      </el-form-item>
      <el-form-item v-else label="订单状态">
        <el-select v-model="status" clearable class="!w-160px" @change="refresh">
          <el-option v-for="(s, i) in states" :key="s" :value="i + 1" :label="s" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button native-type="submit"><Icon icon="ep:search" class="mr-5px" />查询</el-button>
        <el-button v-if="canRegister" type="primary" plain :disabled="!storeId" @click="register">
          <Icon icon="ep:plus" class="mr-5px" />车辆入库
        </el-button>
      </el-form-item>
    </el-form>
    <el-tabs v-model="tab" @tab-change="refresh">
      <el-tab-pane v-if="canBrowse" label="车辆与租金" name="cars" />
      <el-tab-pane v-if="canOrders" label="租赁订单" name="orders" />
    </el-tabs>
    <el-empty v-if="!canBrowse && !canOrders" description="请为角色分配车辆或订单查询权限" />
    <el-table
      v-else
      v-loading="busy"
      :data="rows"
      :empty-text="storeId ? '暂无记录' : '请先创建或选择有权限的门店'"
    >
      <template v-if="tab === 'cars'">
        <el-table-column label="车型商品" prop="modelName" min-width="150" />
        <el-table-column label="车牌" prop="plateNo" />
        <el-table-column label="车辆状态">
          <template #default="{ row }">{{ vehicleStates[row.status - 1] }}</template>
        </el-table-column>
        <el-table-column label="商品状态">
          <template #default="{ row }">{{ row.productStatus === 1 ? '上架' : '下架' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="showCalendar(row)">价格日历</el-button>
            <el-button
              v-if="canBook"
              link
              type="primary"
              :disabled="![1, 2, 3].includes(row.status) || row.productStatus !== 1"
              @click="openBooking(row)"
              >代客预订</el-button
            >
          </template>
        </el-table-column>
      </template>
      <template v-else>
        <el-table-column label="订单号" prop="orderNo" min-width="215" show-overflow-tooltip />
        <el-table-column label="车辆编号" prop="vehicleId" width="90" />
        <el-table-column label="取车时间（门店）" min-width="155">
          <template #default="{ row }">{{ storeTime(row.rentStart) }}</template>
        </el-table-column>
        <el-table-column label="还车时间（门店）" min-width="155">
          <template #default="{ row }">{{ storeTime(row.rentEnd) }}</template>
        </el-table-column>
        <el-table-column label="租赁款（元）" prop="payableYuan" min-width="110" />
        <el-table-column label="押金（元）" prop="depositYuan" min-width="100" />
        <el-table-column label="订单状态" width="110">
          <template #default="{ row }"
            ><el-tag>{{ states[row.status - 1] }}</el-tag></template
          >
        </el-table-column>
        <el-table-column label="操作" width="115" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.quoteId && [1, 2].includes(row.status)"
              v-hasPermi="['rental:booking:cancel']"
              link
              type="danger"
              @click="cancel(row)"
              >取消预订</el-button
            >
          </template>
        </el-table-column>
      </template>
    </el-table>
    <Pagination
      v-if="tab === 'orders'"
      v-model:page="page"
      v-model:limit="size"
      :total="total"
      @pagination="load"
    />
    <div v-else-if="page > 1 || rows.length === 50" class="mt-4 flex justify-end">
      <el-button :disabled="page === 1" @click="changePage(-1)">上一页</el-button>
      <el-button :disabled="rows.length < 50" @click="changePage(1)">下一页</el-button>
    </div>
  </ContentWrap>

  <Dialog v-model="adding" title="车辆入库" width="540px">
    <el-form label-width="108px">
      <el-form-item label="上架车型商品">
        <el-alert
          v-if="!products.length"
          type="info"
          :closable="false"
          title="请先在「车型与商品」中创建品牌、分类并上架车型商品。"
        />
        <el-select v-model="vehicle.spuId" filterable placeholder="请先在车型商品列表创建并上架">
          <el-option v-for="s in products" :key="s.id" :value="s.id" :label="s.name" />
        </el-select>
      </el-form-item>
      <el-form-item label="车牌号"
        ><el-input v-model.trim="vehicle.plateNo" maxlength="12"
      /></el-form-item>
      <el-form-item label="车架号"
        ><el-input v-model.trim="vehicle.vin" maxlength="17" placeholder="17 位 VIN"
      /></el-form-item>
      <el-form-item label="座位数"
        ><el-input-number v-model="vehicle.seats" :min="1" :max="99" :precision="0"
      /></el-form-item>
      <el-form-item label="变速箱">
        <el-radio-group v-model="vehicle.gearbox"
          ><el-radio :value="1">手动</el-radio><el-radio :value="2">自动</el-radio></el-radio-group
        >
      </el-form-item>
      <el-form-item label="能源类型">
        <el-radio-group v-model="vehicle.energy">
          <el-radio :value="1">燃油</el-radio><el-radio :value="2">纯电</el-radio
          ><el-radio :value="3">混合动力</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="准驾类别"
        ><el-input v-model.trim="vehicle.licenseClass" maxlength="12"
      /></el-form-item>
    </el-form>
    <template #footer
      ><el-button type="primary" :loading="saving" @click="saveVehicle"
        >确认入库</el-button
      ></template
    >
  </Dialog>

  <Dialog v-model="pricing" :title="selected.modelName + ' · 门店价格日历'" width="840px">
    <el-form inline>
      <el-form-item label="起始日期">
        <el-date-picker
          v-model="day"
          :clearable="false"
          value-format="YYYY-MM-DD"
          @change="fetchCalendar"
        />
      </el-form-item>
      <el-button v-hasPermi="['rental:price:publish']" type="primary" @click="openRates"
        >批量定价</el-button
      >
    </el-form>
    <el-table :data="calendar" max-height="420" empty-text="所选 31 天内尚未发布价格">
      <el-table-column prop="priceDate" label="计费日期" width="130" />
      <el-table-column
        v-for="field in fees"
        :key="field.key"
        :label="field.label + '（元）'"
        min-width="116"
      >
        <template #default="{ row }">{{ money(row[field.key]) }}</template>
      </el-table-column>
      <el-table-column label="起租日权益" min-width="125">
        <template #default="{ row }">{{
          Number(row.freeDays) ? '满' + row.minDays + '天免前' + row.freeDays + '天' : '无'
        }}</template>
      </el-table-column>
    </el-table>
  </Dialog>
  <Dialog v-model="editing" title="批量定价" width="560px">
    <el-form label-width="145px">
      <el-form-item label="生效日期（含首尾）">
        <el-date-picker v-model="period" type="daterange" value-format="YYYY-MM-DD" />
      </el-form-item>
      <el-form-item v-for="field in fees" :key="field.key" :label="field.label + '（元）'">
        <el-input-number v-model="rates[field.key]" :precision="2" :min="0" :max="1000000" />
      </el-form-item>
      <el-form-item label="连租满（天）"
        ><el-input-number v-model="rates.minDays" :min="0" :max="366" :precision="0"
      /></el-form-item>
      <el-form-item label="免前几天租金"
        ><el-input-number v-model="rates.freeDays" :min="0" :max="rates.minDays" :precision="0"
      /></el-form-item>
      <el-alert
        type="info"
        :closable="false"
        title="应用到本店同车型全部车辆。免租和押金按取车日规则计算，服务费按日收取。"
      />
    </el-form>
    <template #footer
      ><el-button type="primary" :loading="saving" @click="publish">确认发布</el-button></template
    >
  </Dialog>
  <BookingDialog ref="booking" @success="afterBooking" />
</template>

<script setup lang="ts">
import request from '@/config/axios'
import { getStorePage, type Store } from '@/api/haiyu/store'
import { getSpuSimpleList } from '@/api/mall/product/spu'
import { checkPermi } from '@/utils/permission'
import BookingDialog from './BookingDialog.vue'
import { rental, money, type Car } from './rental'

defineOptions({ name: 'RentalBooking' })
const message = useMessage()
const canBrowse = checkPermi(['haiyu:operations:fleet']) && checkPermi(['rental:booking:query'])
const canOrders = checkPermi(['haiyu:operations:order'])
const canRegister =
  canBrowse && checkPermi(['rental:fleet:create']) && checkPermi(['product:spu:query'])
const canBook =
  canBrowse &&
  canOrders &&
  checkPermi(['rental:booking:create']) &&
  checkPermi(['member:user:query'])
const tab = ref(canBrowse ? 'cars' : 'orders')
const stores = ref<Store[]>([])
const storeId = ref<number>()
const storeTotal = ref(0)
const busy = ref(false)
const saving = ref(false)
const keyword = ref('')
const states = ['待支付', '待签约', '待取车', '租赁中', '待还车验收', '待结算', '已完成', '已取消']
const vehicleStates = ['可用', '租赁中', '整备', '维修', '调拨中', '报废']
const status = ref<number>()
const rows = ref<Record<string, unknown>[]>([])
const page = ref(1)
const size = ref(20)
const total = ref(0)
const selected = ref<Car>({ id: 0, modelId: 0, modelName: '', plateNo: '', referencePrice: 0 })
const adding = ref(false)
const pricing = ref(false)
const editing = ref(false)
const products = ref<{ id: number; name: string }[]>([])
const vehicle = reactive({
  spuId: undefined as number | undefined,
  plateNo: '',
  vin: '',
  seats: 5,
  energy: 1,
  gearbox: 2,
  licenseClass: 'C1'
})
const booking = ref<InstanceType<typeof BookingDialog>>()
const store = computed(() => stores.value.find((s) => s.id === storeId.value))
const day = ref('')
const period = ref<string[]>([])
const calendar = ref<Record<string, number | string>[]>([])
const fees = [
  { key: 'daily', label: '日租金' },
  { key: 'service', label: '日服务费' },
  { key: 'deposit', label: '租车押金' },
  { key: 'violation', label: '违章押金' }
] as const
const rates = reactive({ daily: 0, service: 0, deposit: 0, violation: 0, minDays: 0, freeDays: 0 })
const storeDateFormat = computed(
  () =>
    new Intl.DateTimeFormat('sv-SE', {
      timeZone: store.value?.timeZone || 'UTC',
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      hourCycle: 'h23'
    })
)
function storeTime(utc?: string) {
  if (!utc) return '—'
  return storeDateFormat.value.format(new Date(utc.replace(' ', 'T') + ':00Z'))
}
let version = 0
async function moreStores() {
  const result = await getStorePage({
    pageNo: Math.floor(stores.value.length / 50) + 1,
    pageSize: 50,
    status: 1
  })
  stores.value.push(...result.list)
  storeTotal.value = result.total
}
function resetStore() {
  keyword.value = ''
  status.value = undefined
  refresh()
}
function changePage(offset: number) {
  page.value += offset
  return load()
}
function afterBooking() {
  if (canOrders) tab.value = 'orders'
  status.value = undefined
  return refresh()
}
function refresh() {
  page.value = 1
  return load()
}
async function load() {
  const current = ++version
  rows.value = []
  if (!storeId.value || (!canBrowse && !canOrders)) return
  busy.value = true
  try {
    const result =
      tab.value === 'cars'
        ? await rental('vehicles', {
            storeId: storeId.value,
            keyword: keyword.value,
            page: page.value
          })
        : await request.get({
            url: '/haiyu/operations/orders',
            params: {
              storeId: storeId.value,
              status: status.value || undefined,
              pageNo: page.value,
              pageSize: size.value
            }
          })
    if (version === current) {
      rows.value = result.list ?? result
      total.value = result.total ?? 0
    }
  } finally {
    if (current === version) busy.value = false
  }
}
async function register() {
  products.value = await getSpuSimpleList()
  vehicle.vin = ''
  vehicle.plateNo = ''
  adding.value = true
}
async function saveVehicle() {
  if (!vehicle.spuId || !vehicle.plateNo || vehicle.vin.length !== 17)
    return message.warning('请填写车型、车牌号及 17 位车架号')
  saving.value = true
  try {
    await rental(
      'vehicle',
      { ...vehicle, vin: vehicle.vin.toUpperCase(), storeId: storeId.value },
      true
    )
    adding.value = false
    tab.value = 'cars'
    resetStore()
    message.success('车辆已入库')
  } finally {
    saving.value = false
  }
}
async function showCalendar(car: Car) {
  selected.value = car
  day.value = new Intl.DateTimeFormat('sv-SE', { timeZone: store.value?.timeZone }).format(
    new Date()
  )
  pricing.value = true
  await fetchCalendar()
}
let calendarVersion = 0
async function fetchCalendar() {
  const current = ++calendarVersion
  calendar.value = []
  const result = await rental('calendar', {
    storeId: storeId.value,
    modelId: selected.value.modelId,
    start: day.value
  })
  if (current === calendarVersion) calendar.value = result
}
function openRates() {
  period.value = [day.value, day.value]
  const first = calendar.value.find((row) => row.priceDate === day.value)
  for (const f of fees)
    rates[f.key] =
      Number(first?.[f.key] ?? (f.key === 'daily' ? selected.value.referencePrice : 0)) / 100
  rates.minDays = Number(first?.minDays ?? 0)
  rates.freeDays = Number(first?.freeDays ?? 0)
  editing.value = true
}
async function publish() {
  if (!period.value?.length || Object.values(rates).some((v) => !Number.isFinite(v)))
    return message.warning('请填写生效日期和完整金额')
  const amounts = Object.fromEntries(fees.map((f) => [f.key, Math.round(rates[f.key] * 100)]))
  saving.value = true
  try {
    await rental(
      'rates',
      {
        ...rates,
        ...amounts,
        storeId: storeId.value,
        modelId: selected.value.modelId,
        start: period.value[0],
        end: period.value[1]
      },
      true
    )
    day.value = period.value[0]
    editing.value = false
    await fetchCalendar()
    message.success('价格已发布')
  } finally {
    saving.value = false
  }
}
function openBooking(car: Car) {
  if (store.value) booking.value?.open(store.value, car)
}
async function cancel(row: { id: number; orderNo: string }) {
  await message.confirm('确认取消订单 ' + row.orderNo + ' 并释放车辆档期？')
  await rental('cancel', { storeId: storeId.value, id: row.id }, true)
  message.success('已取消预订')
  await load()
}
onMounted(async () => {
  await moreStores()
  storeId.value = stores.value[0]?.id
  await refresh()
})
</script>
