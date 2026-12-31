<template>
  <ContentWrap class="hy-panel">
    <div class="flex flex-wrap items-center justify-between gap-3 mb-4">
      <div>
        <div class="text-lg font-semibold">押金扣款与争议管理</div>
        <div class="text-sm text-gray-500 mt-1">
          支持原单押金扣款登记、违章押金释放、双人复核审批及客户申诉裁决（驳回争议须回避原审批人）。
        </div>
      </div>
      <div class="flex gap-2">
        <el-button
          v-if="canRequest"
          type="primary"
          :disabled="!storeId || busy"
          @click="openRequest"
        >
          <Icon icon="ep:plus" class="mr-5px" />登记扣款
        </el-button>
        <el-button
          v-if="canRequest"
          type="success"
          plain
          :disabled="!storeId || busy"
          @click="openRelease"
        >
          <Icon icon="ep:refresh-left" class="mr-5px" />退还违章押金
        </el-button>
      </div>
    </div>

    <el-form inline @submit.prevent="reset">
      <el-form-item label="门店">
        <el-select
          v-model="storeId"
          class="!w-240px"
          filterable
          :disabled="busy"
          placeholder="选择授权门店"
          @change="reset"
        >
          <el-option v-for="s in stores" :key="s.id" :label="s.storeName" :value="s.id" />
          <template #footer>
            <el-button v-if="stores.length < storeTotal" link @click="loadStores"
              >加载更多门店</el-button
            >
          </template>
        </el-select>
      </el-form-item>
      <el-button :disabled="busy || !canList" @click="reset">刷新</el-button>
    </el-form>

    <el-empty v-if="!canList" description="当前账号缺少押金扣款查询权限" />
    <template v-else>
      <el-table stripe v-loading="busy" :data="rows" row-key="id" empty-text="暂无待处理押金任务">
        <el-table-column prop="id" label="动作编号" width="95" />
        <el-table-column prop="number" label="订单号" min-width="195" show-overflow-tooltip />
        <el-table-column label="扣款来源" width="110">
          <template #default="{ row }">
            <el-tag :type="row.kind === 1 ? 'warning' : 'danger'" effect="light">
              {{ row.kind === 1 ? '异常/车损' : '交通违章' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="source" label="来源单据" width="100" />
        <el-table-column label="扣款金额（元）" width="130" align="right">
          <template #default="{ row }">{{ centToYuan(row.amount) }}</template>
        </el-table-column>
        <el-table-column label="动作状态" width="115">
          <template #default="{ row }">
            <el-tag :type="actionStatusType(row.status)">{{
              actionStatusLabel(row.status)
            }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="申诉信息" min-width="190" show-overflow-tooltip>
          <template #default="{ row }">
            <template v-if="row.dispute || row.disputeStatus">
              <el-tag size="small" :type="disputeTagType(row.disputeStatus)" class="mr-1">
                {{ disputeStatusLabel(row.disputeStatus) }}
              </el-tag>
              <span>{{ row.dispute || '—' }}</span>
            </template>
            <span v-else class="text-gray-400">无申诉</span>
          </template>
        </el-table-column>
        <el-table-column prop="applicant" label="申请人 ID" width="95" />
        <el-table-column label="操作" fixed="right" width="260">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 1 && canFirst"
              link
              type="primary"
              :disabled="busy"
              @click="openDecision(row, 'first')"
              >初审通过</el-button
            >
            <el-button
              v-if="[1, 2].includes(row.status) && canFinance"
              link
              type="primary"
              :disabled="busy"
              @click="openDecision(row, 'finance')"
              >财务复核</el-button
            >
            <el-button
              v-if="canFinance && (row.status === 1 || row.status === 2 || row.disputeStatus === 1)"
              link
              type="danger"
              :disabled="busy"
              @click="openDecision(row, 'cancel')"
              >{{ row.disputeStatus === 1 ? '支持申诉/冲正' : '撤销扣款' }}</el-button
            >
            <el-button
              v-if="canFinance && row.disputeStatus === 1"
              link
              type="warning"
              :disabled="busy"
              @click="openDecision(row, 'uphold')"
              >驳回申诉</el-button
            >
          </template>
        </el-table-column>
      </el-table>
      <el-button class="mt-3" :disabled="busy || !more" @click="load">加载更多</el-button>
    </template>
  </ContentWrap>

  <Dialog v-model="requestOpen" title="登记原单押金扣款" width="520px">
    <el-form label-width="110px">
      <el-form-item label="订单 ID" required>
        <el-input-number v-model="reqForm.orderId" :min="1" :precision="0" class="!w-full" />
      </el-form-item>
      <el-form-item label="来源类型" required>
        <el-radio-group v-model="reqForm.kind">
          <el-radio :value="1">异常 / 车损</el-radio>
          <el-radio :value="2">交通违章</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="来源单据 ID" required>
        <el-input-number v-model="reqForm.sourceId" :min="1" :precision="0" class="!w-full" />
      </el-form-item>
      <el-form-item label="凭证文件 ID" required>
        <el-input-number v-model="reqForm.fileId" :min="1" :precision="0" class="!w-full" />
      </el-form-item>
      <el-form-item label="扣款依据说明" required>
        <el-input v-model.trim="reqForm.reason" type="textarea" :rows="3" maxlength="240" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button type="primary" :loading="saving" @click="submitRequest">提交申请</el-button>
    </template>
  </Dialog>

  <Dialog v-model="releaseOpen" title="申请退还违章押金" width="480px">
    <el-form label-width="110px">
      <el-form-item label="订单 ID" required>
        <el-input-number v-model="releaseForm.orderId" :min="1" :precision="0" class="!w-full" />
      </el-form-item>
      <el-form-item label="退还原因说明" required>
        <el-input v-model.trim="releaseForm.reason" type="textarea" :rows="3" maxlength="240" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button type="primary" :loading="saving" @click="submitRelease">提交退押</el-button>
    </template>
  </Dialog>

  <Dialog v-model="decisionOpen" :title="decisionTitle" width="500px">
    <p class="mb-3 text-sm text-gray-600">
      订单号：<strong>{{ selected?.number }}</strong> ｜ 金额：<strong>{{
        centToYuan(selected?.amount)
      }}</strong>
      元
    </p>
    <el-form label-position="top">
      <el-form-item label="审批或裁决依据（必填）" required>
        <el-input v-model.trim="decisionReason" type="textarea" :rows="3" maxlength="240" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button
        type="primary"
        :loading="saving"
        :disabled="!decisionReason.trim()"
        @click="submitDecision"
        >确认提交</el-button
      >
    </template>
  </Dialog>
</template>

<script setup lang="ts">
import { getStorePage, type Store } from '@/api/haiyu/store'
import {
  getDepositList,
  requestDepositCharge,
  releaseViolationDeposit,
  firstApproveDeposit,
  financeApproveDeposit,
  cancelDepositCharge,
  upholdDepositDispute,
  type DepositTask
} from '@/api/haiyu/finance'
import { checkPermi } from '@/utils/permission'
import { centToYuan } from '@/utils/haiyuTime'

defineOptions({ name: 'HaiyuFinanceDeposit' })

const message = useMessage()
const canList = computed(
  () => checkPermi(['haiyu:review:query']) && checkPermi(['haiyu:finance:deposit-query'])
)
const canRequest = computed(() => checkPermi(['haiyu:finance:deposit-request']))
const canFirst = computed(
  () => checkPermi(['haiyu:review:first']) && checkPermi(['haiyu:finance:deposit-first'])
)
const canFinance = computed(
  () => checkPermi(['haiyu:review:finance']) && checkPermi(['haiyu:finance:deposit-finance'])
)

const stores = ref<Store[]>([])
const storeId = ref<number>()
const storeTotal = ref(0)
const storePage = ref(1)
const rows = ref<DepositTask[]>([])
const busy = ref(false)
const saving = ref(false)
const more = ref(false)

const requestOpen = ref(false)
const reqForm = reactive({
  orderId: undefined as number | undefined,
  kind: 1 as 1 | 2,
  sourceId: undefined as number | undefined,
  fileId: undefined as number | undefined,
  reason: ''
})

const releaseOpen = ref(false)
const releaseForm = reactive({
  orderId: undefined as number | undefined,
  reason: ''
})

type DecisionKind = 'first' | 'finance' | 'cancel' | 'uphold'
const decisionOpen = ref(false)
const decisionKind = ref<DecisionKind>('first')
const decisionReason = ref('')
const selected = ref<DepositTask>()

const decisionTitle = computed(() => {
  const map: Record<DecisionKind, string> = {
    first: '扣款初审通过',
    finance: '财务复核执行',
    cancel: '撤销扣款 / 支持申诉',
    uphold: '驳回客户申诉'
  }
  return map[decisionKind.value]
})

function actionStatusLabel(status: number) {
  return ['', '待初审', '待财务复核', '已执行扣款', '已撤销/驳回'][status] || `状态 ${status}`
}
function actionStatusType(status: number): 'warning' | 'primary' | 'success' | 'info' {
  if (status === 3) return 'success'
  if (status === 4) return 'info'
  return status === 2 ? 'primary' : 'warning'
}
function disputeStatusLabel(status?: number | null) {
  return status === 1 ? '申诉待裁决' : status === 2 ? '已支持申诉' : status === 3 ? '已驳回申诉' : '—'
}
function disputeTagType(status?: number | null): 'danger' | 'success' | 'info' {
  return status === 1 ? 'danger' : status === 2 ? 'success' : 'info'
}

async function loadStores() {
  const result = await getStorePage({ pageNo: storePage.value, pageSize: 50 })
  stores.value.push(...result.list)
  storeTotal.value = result.total
  storePage.value++
}

async function load() {
  if (!storeId.value || !canList.value || busy.value) return
  busy.value = true
  try {
    const after = rows.value[rows.value.length - 1]?.id || 0
    const list = await getDepositList({ storeId: storeId.value, after })
    rows.value.push(...list)
    more.value = list.length === 50
  } finally {
    busy.value = false
  }
}

function reset() {
  rows.value = []
  more.value = false
  load()
}

function openRequest() {
  reqForm.orderId = undefined
  reqForm.kind = 1
  reqForm.sourceId = undefined
  reqForm.fileId = undefined
  reqForm.reason = ''
  requestOpen.value = true
}

async function submitRequest() {
  if (
    !storeId.value ||
    !reqForm.orderId ||
    !reqForm.sourceId ||
    !reqForm.fileId ||
    !reqForm.reason.trim()
  ) {
    return message.warning('请完整填写扣款订单、来源单据、凭证文件及原因')
  }
  saving.value = true
  try {
    await requestDepositCharge({
      storeId: storeId.value,
      orderId: reqForm.orderId,
      kind: reqForm.kind,
      sourceId: reqForm.sourceId,
      fileId: reqForm.fileId,
      reason: reqForm.reason.trim()
    })
    requestOpen.value = false
    message.success('扣款申请已提交')
    reset()
  } finally {
    saving.value = false
  }
}

function openRelease() {
  releaseForm.orderId = undefined
  releaseForm.reason = ''
  releaseOpen.value = true
}

async function submitRelease() {
  if (!storeId.value || !releaseForm.orderId || !releaseForm.reason.trim()) {
    return message.warning('请填写订单 ID 及退押说明')
  }
  saving.value = true
  try {
    await releaseViolationDeposit({
      storeId: storeId.value,
      orderId: releaseForm.orderId,
      reason: releaseForm.reason.trim()
    })
    releaseOpen.value = false
    message.success('违章押金退还申请已提交')
    reset()
  } finally {
    saving.value = false
  }
}

function openDecision(row: DepositTask, kind: DecisionKind) {
  selected.value = row
  decisionKind.value = kind
  decisionReason.value = ''
  decisionOpen.value = true
}

async function submitDecision() {
  if (!storeId.value || !selected.value || !decisionReason.value.trim()) return
  const payload = {
    storeId: storeId.value,
    orderId: selected.value.orderId,
    actionId: selected.value.id,
    reason: decisionReason.value.trim()
  }
  saving.value = true
  try {
    if (decisionKind.value === 'first') await firstApproveDeposit(payload)
    else if (decisionKind.value === 'finance') await financeApproveDeposit(payload)
    else if (decisionKind.value === 'cancel') await cancelDepositCharge(payload)
    else await upholdDepositDispute(payload)
    decisionOpen.value = false
    message.success('处理已提交')
    reset()
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  await loadStores()
  storeId.value = stores.value[0]?.id
  reset()
})
</script>
