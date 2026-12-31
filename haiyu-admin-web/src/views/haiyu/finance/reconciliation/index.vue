<template>
  <ContentWrap class="hy-panel">
    <div class="flex flex-wrap items-center justify-between gap-3 mb-4">
      <div>
        <div class="text-lg font-semibold">财务日对账与差异核销</div>
        <div class="text-sm text-gray-500 mt-1">
          导入渠道日账单（交易/清算/银行），自动比对经营账并生成差异工单，实行申请核销与复核处置双人分离。
        </div>
      </div>
      <el-button v-if="canImport" type="primary" :disabled="busy" @click="openImport">
        <Icon icon="ep:upload" class="mr-5px" />导入渠道日账单
      </el-button>
    </div>

    <el-form inline @submit.prevent="reset">
      <el-form-item label="批次号">
        <el-input-number
          v-model="batchId"
          :min="1"
          :precision="0"
          :controls="false"
          placeholder="可选"
          class="!w-140px"
        />
      </el-form-item>
      <el-form-item label="门店">
        <el-select v-model="storeId" clearable filterable placeholder="全部授权门店" class="!w-220px">
          <el-option v-for="s in stores" :key="s.id" :label="s.storeName" :value="s.id" />
        </el-select>
      </el-form-item>
      <el-button type="primary" native-type="submit" :disabled="busy || !canList">查询</el-button>
      <el-button :disabled="busy" @click="clearFilter">重置</el-button>
    </el-form>

    <el-empty v-if="!canList" description="当前账号缺少资金对账查看权限" />
    <template v-else>
      <el-table stripe v-loading="busy" :data="rows" row-key="id" empty-text="暂无对账差异工单">
        <el-table-column prop="id" label="工单号" width="90" />
        <el-table-column prop="batchId" label="批次" width="85" />
        <el-table-column prop="day" label="账单日（UTC）" width="120" />
        <el-table-column label="账单类型" width="95">
          <template #default="{ row }">{{ billTypeLabel(row.billType) }}</template>
        </el-table-column>
        <el-table-column prop="number" label="订单号" min-width="180" show-overflow-tooltip />
        <el-table-column prop="trade" label="渠道流水号" min-width="180" show-overflow-tooltip />
        <el-table-column label="差异类别" width="110">
          <template #default="{ row }">{{ kindLabel(row.kind) }}</template>
        </el-table-column>
        <el-table-column label="经营账（元）" width="115" align="right">
          <template #default="{ row }">{{
            row.platform != null ? centToYuan(row.platform) : '—'
          }}</template>
        </el-table-column>
        <el-table-column label="渠道账（元）" width="115" align="right">
          <template #default="{ row }">{{ centToYuan(row.provider) }}</template>
        </el-table-column>
        <el-table-column label="差额（元）" width="115" align="right">
          <template #default="{ row }">
            <span class="font-semibold text-red-600">{{ centToYuan(row.amount) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="resolution" label="核销说明" min-width="160" show-overflow-tooltip />
        <el-table-column label="操作" fixed="right" width="230">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 1 && canPropose"
              link
              type="primary"
              @click="openAction(row, 'propose')"
              >申请核销</el-button
            >
            <el-button
              v-if="row.status === 2 && canResolve"
              link
              type="success"
              @click="openAction(row, 'resolve')"
              >复核处置</el-button
            >
            <el-button v-if="canImport" link type="warning" @click="openSupplement(row.batchId)"
              >追加补件</el-button
            >
          </template>
        </el-table-column>
      </el-table>
      <el-button class="mt-3" :disabled="busy || !more" @click="load">加载更多</el-button>
    </template>
  </ContentWrap>

  <Dialog v-model="importOpen" title="导入渠道日账单" width="520px">
    <el-form label-width="115px">
      <el-form-item label="渠道账号 ID" required>
        <el-input-number v-model="importForm.accountId" :min="1" :precision="0" class="!w-full" />
      </el-form-item>
      <el-form-item label="UTC 账单日" required>
        <el-date-picker
          v-model="importForm.day"
          type="date"
          value-format="YYYY-MM-DD"
          placeholder="选择已结束的 UTC 账单日"
          class="!w-full"
        />
      </el-form-item>
      <el-form-item label="账单类型" required>
        <el-radio-group v-model="importForm.type">
          <el-radio :value="1">交易账单</el-radio>
          <el-radio :value="2">清算账单</el-radio>
          <el-radio :value="3">银行到账单</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="账单文件" required>
        <input type="file" accept=".csv,.txt,.tsv" @change="onImportFile" />
        <div v-if="importFile" class="text-xs text-gray-500 mt-1">已选：{{ importFile.name }}</div>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button type="primary" :loading="saving" @click="submitImport">开始导入核对</el-button>
    </template>
  </Dialog>

  <Dialog v-model="supplementOpen" :title="'追加渠道补充证据 · 批次 #' + supplementBatchId" width="480px">
    <el-form label-position="top">
      <el-form-item label="选择补充账单文件（CSV/TXT）" required>
        <input type="file" accept=".csv,.txt,.tsv" @change="onSupplementFile" />
        <div v-if="supplementFile" class="text-xs text-gray-500 mt-1">
          已选：{{ supplementFile.name }}
        </div>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button type="primary" :loading="saving" @click="submitSupplement">上传补件</el-button>
    </template>
  </Dialog>

  <Dialog
    v-model="actionOpen"
    :title="actionKind === 'propose' ? '申请差异核销' : '复核差异处置'"
    width="500px"
  >
    <p class="mb-3 text-sm text-gray-600">
      差异工单 #{{ selected?.id }} ｜ 订单：{{ selected?.number || '—' }} ｜ 差额：{{
        centToYuan(selected?.amount)
      }}
      元
    </p>
    <el-form label-position="top">
      <el-form-item label="核销 / 复核依据（必填）" required>
        <el-input v-model.trim="actionReason" type="textarea" :rows="3" maxlength="240" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button
        type="primary"
        :loading="saving"
        :disabled="!actionReason.trim()"
        @click="submitAction"
        >确认提交</el-button
      >
    </template>
  </Dialog>
</template>

<script setup lang="ts">
import { getStorePage, type Store } from '@/api/haiyu/store'
import {
  getReconciliationList,
  importReconciliationBill,
  proposeReconciliation,
  resolveReconciliation,
  supplementReconciliation,
  type ReconciliationWork
} from '@/api/haiyu/finance'
import { checkPermi } from '@/utils/permission'
import { centToYuan } from '@/utils/haiyuTime'

defineOptions({ name: 'HaiyuFinanceReconciliation' })

const message = useMessage()
const hasBase = computed(() =>
  ['haiyu:report:payment', 'pay:order:query', 'pay:refund:query'].every((p) => checkPermi([p]))
)
const canList = computed(() => hasBase.value)
const canImport = computed(() => hasBase.value && checkPermi(['haiyu:finance:import']))
const canPropose = computed(() => hasBase.value && checkPermi(['haiyu:finance:propose']))
const canResolve = computed(() => hasBase.value && checkPermi(['haiyu:finance:resolve']))

const stores = ref<Store[]>([])
const storeId = ref<number>()
const batchId = ref<number>()
const rows = ref<ReconciliationWork[]>([])
const busy = ref(false)
const saving = ref(false)
const more = ref(false)

const importOpen = ref(false)
const importFile = ref<File | null>(null)
const importForm = reactive({
  accountId: undefined as number | undefined,
  day: '',
  type: 1 as 1 | 2 | 3
})

const supplementOpen = ref(false)
const supplementBatchId = ref<number>(0)
const supplementFile = ref<File | null>(null)

const actionOpen = ref(false)
const actionKind = ref<'propose' | 'resolve'>('propose')
const actionReason = ref('')
const selected = ref<ReconciliationWork>()

function billTypeLabel(t: number) {
  return ['', '交易账单', '清算账单', '银行到账'][t] || `类型 ${t}`
}
function kindLabel(k: number) {
  return ['', '渠道长款', '平台长款', '金额不符', '清算/到账差'][k] || `类别 ${k}`
}
function statusLabel(s: number) {
  return ['', '待处理', '待复核', '已核销'][s] || `状态 ${s}`
}
function statusTagType(s: number): 'danger' | 'warning' | 'success' | 'info' {
  return s === 1 ? 'danger' : s === 2 ? 'warning' : s === 3 ? 'success' : 'info'
}

async function loadStores() {
  if (!checkPermi(['haiyu:store:query'])) return
  const result = await getStorePage({ pageNo: 1, pageSize: 100 })
  stores.value = result.list
}

async function load() {
  if (!canList.value || busy.value) return
  busy.value = true
  try {
    const after = rows.value[rows.value.length - 1]?.id || 0
    const list = await getReconciliationList({
      after,
      batchId: batchId.value || undefined,
      storeId: storeId.value || undefined
    })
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

function clearFilter() {
  batchId.value = undefined
  storeId.value = undefined
  reset()
}

function openImport() {
  importForm.accountId = undefined
  importForm.day = ''
  importForm.type = 1
  importFile.value = null
  importOpen.value = true
}

function onImportFile(e: Event) {
  const input = e.target as HTMLInputElement
  importFile.value = input.files?.[0] || null
}

async function submitImport() {
  if (!importForm.accountId || !importForm.day || !importFile.value) {
    return message.warning('请填写账号 ID、UTC 账单日并选择账单文件')
  }
  const fd = new FormData()
  fd.append('accountId', String(importForm.accountId))
  fd.append('day', importForm.day)
  fd.append('type', String(importForm.type))
  fd.append('file', importFile.value)
  saving.value = true
  try {
    const res = await importReconciliationBill(fd)
    importOpen.value = false
    message.success(`批次 #${res.batchId} 导入 ${res.imported} 条，发现差异 ${res.differences} 条`)
    batchId.value = res.batchId
    reset()
  } finally {
    saving.value = false
  }
}

function openSupplement(bId: number) {
  supplementBatchId.value = bId
  supplementFile.value = null
  supplementOpen.value = true
}

function onSupplementFile(e: Event) {
  const input = e.target as HTMLInputElement
  supplementFile.value = input.files?.[0] || null
}

async function submitSupplement() {
  if (!supplementBatchId.value || !supplementFile.value) {
    return message.warning('请选择补充账单文件')
  }
  const fd = new FormData()
  fd.append('batchId', String(supplementBatchId.value))
  fd.append('file', supplementFile.value)
  saving.value = true
  try {
    const res = await supplementReconciliation(fd)
    supplementOpen.value = false
    message.success(`批次 #${res.batchId} 补件导入 ${res.imported} 条，更新差异 ${res.differences} 条`)
    reset()
  } finally {
    saving.value = false
  }
}

function openAction(row: ReconciliationWork, kind: 'propose' | 'resolve') {
  selected.value = row
  actionKind.value = kind
  actionReason.value = ''
  actionOpen.value = true
}

async function submitAction() {
  if (!selected.value || !actionReason.value.trim()) return
  saving.value = true
  try {
    if (actionKind.value === 'propose') {
      await proposeReconciliation({ id: selected.value.id, reason: actionReason.value.trim() })
    } else {
      await resolveReconciliation({ id: selected.value.id, reason: actionReason.value.trim() })
    }
    actionOpen.value = false
    message.success('已提交')
    reset()
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  await loadStores()
  reset()
})
</script>
