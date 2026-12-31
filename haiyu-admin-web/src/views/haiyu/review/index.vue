<template>
  <ContentWrap class="hy-panel">
    <el-form inline @submit.prevent>
      <el-form-item label="门店">
        <el-select
          v-model="storeId"
          class="!w-240px"
          filterable
          :disabled="busy || tab === 'JOBS'"
          @change="reset"
        >
          <el-option v-for="s in stores" :key="s.id" :label="s.storeName" :value="s.id" />
          <template #footer
            ><el-button v-if="stores.length < total" link @click="loadStores"
              >加载更多门店</el-button
            ></template
          >
        </el-select>
      </el-form-item>
      <el-button :disabled="busy" @click="reset">刷新</el-button>
    </el-form>
    <el-tabs v-model="tab" @tab-change="reset">
      <el-tab-pane
        v-for="(name, key) in tabs"
        :key="key"
        :name="key"
        :label="name"
        :disabled="busy"
      />
      <el-tab-pane v-if="can('configure')" label="费率与合同" name="CONFIG" :disabled="busy" />
      <el-tab-pane
        v-if="can('dispatch') && checkPermi(['haiyu:provider:update'])"
        label="全企业渠道任务"
        name="JOBS"
        :disabled="busy"
      />
    </el-tabs>
    <template v-if="tab === 'CONFIG'">
      <el-alert
        title="金额均以分计。保存费率将替换本店现有费率。发布合同后只对新申请生效。"
        :closable="false"
      />
      <el-form label-width="155px" class="mt-5" :disabled="!storeId || busy">
        <el-form-item v-for="(label, key) in fields" :key="key" :label="label">
          <el-input-number v-model="rates[key]" :min="0" :precision="0" />
        </el-form-item>
        <el-form-item
          ><el-button type="primary" @click="configure('rates')"
            >保存还车费率</el-button
          ></el-form-item
        >
        <el-divider />
        <el-alert
          title="取消费按距取车时间满足的最高小时档计算，须含 0 小时。100 基点等于 1%。"
          :closable="false"
        />
        <el-form-item v-for="(tier, i) in tiers" :key="i" label="提前小时 / 费率基点">
          <el-input-number v-model="tier.hours" :min="0" :max="87600" :precision="0" />
          <el-input-number v-model="tier.basisPoints" :min="0" :max="10000" :precision="0" />
          <el-button link @click="tiers.splice(i, 1)">删除</el-button>
        </el-form-item>
        <el-form-item>
          <el-button :disabled="tiers.length >= 20" @click="tiers.push({})">添加时段</el-button>
          <el-button type="primary" @click="configure('cancellation')">保存取消规则</el-button>
        </el-form-item>
        <el-divider />
        <el-form-item label="本店车型">
          <el-select v-model="modelId" filterable @change="selectModel">
            <el-option
              v-for="model in models"
              :key="model.id"
              :value="model.id"
              :label="model.name + ' / ' + model.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="渠道模板编号"
          ><el-input v-model="reference" maxlength="64"
        /></el-form-item>
        <el-form-item label="顾客签约前阅读条款"
          ><el-input v-model="text" type="textarea" :rows="5" maxlength="8000"
        /></el-form-item>
        <el-form-item
          ><el-button type="primary" @click="configure('template')"
            >发布合同模板</el-button
          ></el-form-item
        >
      </el-form>
    </template>
    <template v-else>
      <el-alert
        v-if="tab === 'JOBS'"
        title="已提交的任务只查单催回执。未提交的任务可恢复调度。消息等待送达回执，不会自动重发。"
        :closable="false"
      />
      <el-table stripe v-loading="busy" :data="rows" row-key="id">
        <el-table-column
          prop="number"
          :label="tab === 'JOBS' ? '请求号' : '订单号'"
          min-width="205"
        />
        <el-table-column prop="detail" label="业务信息" min-width="235" />
        <el-table-column label="状态" width="145"
          ><template #default="{ row }">{{ status(row.status) }}</template></el-table-column
        >
        <el-table-column label="操作" width="235">
          <template #default="{ row }">
            <el-button
              v-for="a in actions(row)"
              :key="a"
              link
              type="primary"
              :disabled="busy"
              @click="open(row, a)"
              >{{ labels[a] }}</el-button
            >
          </template>
        </el-table-column>
      </el-table>
      <el-button class="mt-3" :disabled="busy || !more" @click="load">加载更多</el-button>
    </template>
  </ContentWrap>
  <Dialog v-model="visible" :title="labels[action]" @closed="clean">
    <p>{{ current?.number }}　{{ current?.detail }}</p>
    <div v-if="tab === 'HANDOVER'" class="grid grid-cols-3 gap-2">
      <el-image
        v-for="src in photos"
        :key="src"
        :src="src"
        :preview-src-list="photos"
        :initial-index="photos.indexOf(src)"
        fit="contain"
      />
    </div>
    <el-alert
      v-if="tab === 'HANDOVER' && photoFailed > 0"
      class="mt-2"
      type="warning"
      :closable="false"
      :title="`有 ${photoFailed} 张交接照片未能加载（当前已加载 ${photos.length}/6 张）；若凭证缺失可直接点击“退回补正”。`"
    />
    <el-form label-position="top" class="mt-3">
      <el-form-item v-if="tab === 'INCIDENT'" label="确认责任费用（分）"
        ><el-input-number v-model="charge" :min="0" :precision="0"
      /></el-form-item>
      <el-form-item label="复核意见或渠道核对依据" required
        ><el-input v-model="reason" type="textarea" maxlength="240"
      /></el-form-item>
      <el-button
        type="primary"
        :disabled="
          !reason.trim() ||
          busy ||
          (tab === 'HANDOVER' && action === 'operate' && photos.length !== 6)
        "
        @click="decide"
        >确认{{ labels[action] }}</el-button
      >
    </el-form>
  </Dialog>
</template>
<script setup lang="ts">
import {
  getChannelJobs,
  getReviewConfiguration,
  getReviewList,
  getReviewPhoto,
  inspectProcessingRefund,
  postReviewAction,
  returnHandoverForCorrection,
  saveReviewConfig,
  type ReviewRow
} from '@/api/haiyu/review'
import { getStorePage, type Store } from '@/api/haiyu/store'
import { checkPermi } from '@/utils/permission'
defineOptions({ name: 'HaiyuReview' })
type Row = ReviewRow
const can = (key: string) => checkPermi(['haiyu:review:' + key])
const tabs = {
  HANDOVER: '交接稽核',
  INCIDENT: '异常结案',
  CHANGE: '订单变更',
  REFUND: '退款与退押',
  INVOICE: '发票审核'
}
const labels: Record<string, string> = {
  operate: '审核通过',
  handoverReturn: '退回补正',
  decline: '驳回变更',
  apply: '核对并生效',
  first: '初审通过',
  finance: '财务复核',
  refund: '提交原路退款',
  inspect: '查证渠道结果',
  retry: '恢复调度或查单'
}
const fields = {
  hourly: '超时每小时',
  cap: '超时费用封顶',
  energy: '每少一格百分比',
  includedKm: '包含公里数',
  excessKm: '超出每公里'
}
const tiers = ref<{ hours?: number; basisPoints?: number }[]>([])
const rates = reactive<Partial<Record<keyof typeof fields, number>>>({})
const tab = ref('HANDOVER')
const storeId = ref<number>()
const stores = ref<Store[]>([])
const total = ref(0)
const page = ref(1)
const busy = ref(false)
const visible = ref(false)
const rows = ref<Row[]>([])
const current = ref<Row>()
const more = ref(false)
const action = ref('')
const reason = ref('')
const charge = ref(0)
const models = ref<{ id: number; name: string; ref?: string; terms?: string }[]>([])
function selectModel(id: number) {
  const model = models.value.find((item) => item.id === id)
  reference.value = model?.ref || ''
  text.value = model?.terms || ''
}
const modelId = ref<number>()
const reference = ref('')
const text = ref('')
const photos = ref<string[]>([])
const photoFailed = ref(0)
const message = useMessage()
function safeJsonParse<T>(raw: string | null | undefined, fallback: T): T {
  if (!raw || !raw.trim()) return fallback
  try {
    return JSON.parse(raw) as T
  } catch {
    return fallback
  }
}
function status(v: string | number) {
  if (tab.value === 'JOBS')
    return (
      (
        {
          WAIT: '待渠道确认',
          REVERSE: '已转解冻补偿',
          READY: '待处理',
          FAILED: '已拒绝'
        } as Record<string, string>
      )[v] || v
    )
  if (tab.value === 'REFUND')
    return ['', '待双人审核', '已批准', '等待到账', '已退款', '退款失败'][Number(v)] || `状态 ${v}`
  if (tab.value === 'CHANGE' && v === 2) return '待补退或生效'
  return '待复核'
}
function actions(row: Row) {
  if (tab.value === 'JOBS')
    return ['WAIT', 'READY'].includes(String(row.status)) &&
      !row.detail.includes('MESSAGE') &&
      !row.detail.includes('IDENTITY')
      ? ['retry']
      : []
  if (tab.value === 'REFUND') {
    if (row.status === 1) return ['first', 'finance'].filter(can)
    if (Number(row.status) === 3 && can('finance')) return ['inspect']
    return can('finance') && [2, 5].includes(Number(row.status)) ? ['refund'] : []
  }
  if (tab.value === 'HANDOVER' && can('operate')) return ['operate', 'handoverReturn']
  if (tab.value === 'CHANGE' && row.status === 1 && can('operate')) return ['operate', 'decline']
  return can('operate') ? [tab.value === 'CHANGE' && row.status === 2 ? 'apply' : 'operate'] : []
}
async function loadStores() {
  const result = await getStorePage({ pageNo: page.value, pageSize: 50 })
  stores.value.push(...result.list)
  total.value = result.total
  page.value++
}
async function load() {
  const jobs = tab.value === 'JOBS'
  if ((!jobs && !storeId.value) || busy.value) return
  busy.value = true
  try {
    if (tab.value === 'CONFIG') {
      const result = await getReviewConfiguration(storeId.value!)
      models.value = result.models || []
      tiers.value = safeJsonParse<{ hours?: number; basisPoints?: number }[]>(result.tiers, [])
      const data = safeJsonParse<Record<string, number>>(result.rates, {})
      for (const key of Object.keys(fields) as (keyof typeof fields)[]) rates[key] = data[key]
      return
    }
    const after = rows.value[rows.value.length - 1]?.id || 0
    const result: Row[] = jobs
      ? await getChannelJobs({ after })
      : await getReviewList({ after, storeId: storeId.value!, kind: tab.value })
    rows.value.push(...result)
    more.value = result.length === 50
  } finally {
    busy.value = false
  }
}
function reset() {
  rows.value = []
  more.value = false
  models.value = []
  tiers.value = []
  modelId.value = undefined
  reference.value = ''
  text.value = ''
  for (const key of Object.keys(fields) as (keyof typeof fields)[]) delete rates[key]
  load()
}
function clean() {
  photos.value.forEach((src) => URL.revokeObjectURL(src))
  photos.value = []
  photoFailed.value = 0
}
onBeforeUnmount(clean)
async function open(row: Row, key: string) {
  clean()
  action.value = key
  current.value = row
  charge.value = 0
  reason.value = ''
  if (tab.value === 'HANDOVER' && storeId.value) {
    busy.value = true
    try {
      const results = await Promise.allSettled(
        [0, 1, 2, 3, 4, 5].map((slot) => getReviewPhoto({ storeId: storeId.value!, id: row.id, slot }))
      )
      let failed = 0
      for (const item of results) {
        if (item.status === 'fulfilled' && item.value) {
          photos.value.push(URL.createObjectURL(item.value))
        } else {
          failed++
        }
      }
      photoFailed.value = failed
    } finally {
      busy.value = false
    }
  }
  visible.value = true
}
async function decide() {
  busy.value = true
  try {
    const data = {
      storeId: storeId.value,
      id: current.value?.id,
      reason: reason.value,
      charge: charge.value
    }
    if (action.value === 'inspect') {
      const found = await inspectProcessingRefund(data)
      visible.value = false
      message.success(found ? '已找到原支付通道关联记录，请刷新核对终态' : '尚未查到渠道关联记录')
    } else if (action.value === 'handoverReturn') {
      await returnHandoverForCorrection(data)
      visible.value = false
      message.success('已退回门店补正交接凭证')
    } else {
      await postReviewAction(
        action.value,
        data,
        action.value === 'operate' ? { kind: tab.value } : undefined
      )
      visible.value = false
      message.success('操作已记录，渠道结果请刷新核对')
    }
  } finally {
    busy.value = false
  }
  reset()
}
async function configure(kind: string) {
  const data =
    kind === 'cancellation'
      ? { tiers: tiers.value }
      : kind === 'rates'
        ? { ...rates }
        : { modelId: modelId.value, reference: reference.value, text: text.value }
  if (kind === 'rates' && Object.values(rates).filter((v) => v != null).length !== 5)
    return message.warning('请填写全部费率')
  const store = storeId.value
  await message.confirm('确认将本次配置发布到所选门店？')
  if (store !== storeId.value) return
  busy.value = true
  try {
    await saveReviewConfig(kind, { storeId: store, ...data })
    message.success('已发布')
  } finally {
    busy.value = false
  }
  reset()
}
onMounted(async () => {
  await loadStores()
  storeId.value = stores.value[0]?.id
  reset()
})
</script>
