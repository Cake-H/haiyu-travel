<template>
  <Dialog v-model="visible" title="门店代客预订" width="650px" @close="reset">
    <el-form label-width="100px" :disabled="loading">
      <el-form-item label="取还门店">{{ store?.storeName }} · {{ store?.timeZone }}</el-form-item>
      <el-form-item label="预订车辆">{{ car?.modelName }} · {{ car?.plateNo }}</el-form-item>
      <el-form-item label="会员">
        <el-select
          v-model="memberId"
          filterable
          remote
          :remote-method="search"
          placeholder="输入会员昵称或手机号"
          class="!w-300px"
          @change="changeMember"
        >
          <el-option
            v-for="item in members"
            :key="item.id"
            :label="item.nickname + ' · ' + item.id"
            :value="item.id"
          />
        </el-select>
        <el-button
          v-hasPermi="['rental:member:create']"
          class="ml-2"
          link
          type="primary"
          @click="register"
          >登记会员</el-button
        >
      </el-form-item>
      <el-form-item label="取还时间">
        <el-date-picker
          v-model="period"
          type="datetimerange"
          value-format="YYYY-MM-DDTHH:mm:ss"
          start-placeholder="取车时间"
          end-placeholder="还车时间"
          @change="invalidate"
        />
      </el-form-item>
      <el-form-item v-if="canCoupon" label="优惠券">
        <el-select v-model="couponId" clearable placeholder="不使用优惠券" @change="invalidate">
          <el-option
            v-for="c in coupons"
            :key="c.id"
            :value="c.id"
            :label="c.name + ' · ' + c.id"
          />
        </el-select>
      </el-form-item>
    </el-form>
    <el-alert
      title="按门店当地时间计费，不足一天按一天计。车辆按占用的自然日锁定，免租日也占用库存。"
      type="info"
      :closable="false"
    />
    <template v-if="preview">
      <el-table :data="preview.quote.days" max-height="190" class="mt-3">
        <el-table-column label="计费日" prop="date" />
        <el-table-column label="日租金（元）"
          ><template #default="{ row }">{{ money(row.price) }}</template></el-table-column
        >
        <el-table-column label="减免"
          ><template #default="{ row }">{{ row.free ? '免租' : '—' }}</template></el-table-column
        >
      </el-table>
      <el-descriptions class="mt-4" border :column="2">
        <el-descriptions-item v-for="item in summary" :key="item.key" :label="item.title">
          {{ money(preview.quote[item.key]) }} 元
        </el-descriptions-item>
      </el-descriptions>
      <p
        >报价有效期 10 分钟。租赁款和两项押金均为零时进入待签约，其余订单待支付，30
        分钟后自动取消。</p
      >
    </template>
    <template #footer>
      <el-button :loading="loading" @click="estimate">试算费用</el-button>
      <el-button type="primary" :disabled="!preview" :loading="loading" @click="submit"
        >确认预订</el-button
      >
    </template>
  </Dialog>
</template>

<script setup lang="ts">
import request from '@/config/axios'
import type { Store } from '@/api/haiyu/store'
import { checkPermi } from '@/utils/permission'
import { rental, money, type Car } from './rental'
import { ElMessageBox } from 'element-plus'

const emit = defineEmits(['success'])
const message = useMessage()
const visible = ref(false)
const loading = ref(false)
const store = ref<Store>()
const car = ref<Car>()
const members = ref<{ id: number; nickname: string }[]>([])
const memberId = ref<number>()
const couponId = ref<number>()
const canCoupon = checkPermi(['promotion:coupon:query'])
const coupons = ref<{ id: number; name: string }[]>([])
const period = ref<string[]>([])
const summary = [
  { key: 'rent', title: '原租金' },
  { key: 'service', title: '服务费' },
  { key: 'free', title: '免租金额' },
  { key: 'coupon', title: '优惠券抵扣' },
  { key: 'deposit', title: '租车押金' },
  { key: 'violation', title: '违章押金' },
  { key: 'payable', title: '应付租赁款（不含押金）' }
] as const
type Quote = Record<(typeof summary)[number]['key'], number> & {
  days: { date: string; price: number; free: boolean }[]
}
const preview = ref<{ quoteId: number; quote: Quote }>()
let version = 0
let searchVersion = 0
function invalidate() {
  preview.value = undefined
  version++
}
function reset() {
  invalidate()
  searchVersion++
  memberId.value = undefined
  couponId.value = undefined
  period.value = []
  members.value = []
  coupons.value = []
}
function open(selected: Store, vehicle: Car) {
  reset()
  store.value = selected
  car.value = vehicle
  visible.value = true
  search('')
}
defineExpose({ open })
async function search(input: string) {
  const current = ++searchVersion
  const field = /^\d+$/.test(input) ? 'mobile' : 'nickname'
  const result = await request.get({
    url: '/member/user/page',
    params: { pageNo: 1, pageSize: 30, status: 0, [field]: input }
  })
  if (current === searchVersion) members.value = result.list
}
async function changeMember() {
  invalidate()
  coupons.value = []
  couponId.value = undefined
  if (!memberId.value || !canCoupon) return
  const selected = memberId.value
  const list = await rental('coupons', { storeId: store.value?.id, memberId: selected })
  if (selected === memberId.value) coupons.value = list
}
async function register() {
  const { value } = await ElMessageBox.prompt(
    '请输入客户授权登记的手机号，已有会员将自动关联。',
    '登记会员',
    {
      inputPattern: /^1[3-9]\d{9}$/,
      inputErrorMessage: '请填写 11 位手机号'
    }
  )
  const id = await rental('member', { storeId: store.value?.id, mobile: value }, true)
  await search(value)
  memberId.value = id
  await changeMember()
}
async function estimate() {
  if (!memberId.value || !period.value?.length) return message.warning('请选择会员和取还时间')
  invalidate()
  const current = version
  loading.value = true
  try {
    const result = await rental(
      'preview',
      {
        storeId: store.value?.id,
        vehicleId: car.value?.id,
        memberId: memberId.value,
        start: period.value[0],
        end: period.value[1],
        couponId: couponId.value || undefined
      },
      true
    )
    if (version === current) preview.value = result
  } finally {
    loading.value = false
  }
}
async function submit() {
  if (!preview.value || loading.value) return
  loading.value = true
  try {
    const order = await rental(
      'create',
      { storeId: store.value?.id, id: preview.value.quoteId },
      true
    )
    visible.value = false
    message.success('已生成预订 ' + order)
    emit('success')
  } finally {
    loading.value = false
  }
}
</script>
