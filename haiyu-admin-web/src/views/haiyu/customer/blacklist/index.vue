<template>
  <ContentWrap class="hy-panel">
    <div class="flex flex-wrap items-center justify-between gap-3 mb-4">
      <div>
        <div class="text-lg font-semibold">客户风控黑名单</div>
        <div class="text-sm text-gray-500 mt-1">
          限制存在严重欠款、骗租、未处理违章或高风险车损的客户下单，支持设置到期时间与留痕解除。
        </div>
      </div>
      <el-button v-hasPermi="['haiyu:customer:blacklist-update']" type="primary" @click="openCreate">
        <Icon icon="ep:plus" class="mr-5px" />新增黑名单限制
      </el-button>
    </div>

    <el-form inline @submit.prevent="reset">
      <el-form-item label="客户 ID">
        <el-input-number
          v-model="query.customerId"
          :min="1"
          :precision="0"
          :controls="false"
          placeholder="可选"
          class="!w-150px"
        />
      </el-form-item>
      <el-form-item label="原因编码">
        <el-select v-model="query.reasonCode" clearable placeholder="全部" class="!w-160px">
          <el-option v-for="item in reasonOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="仅生效中">
        <el-switch v-model="query.activeOnly" @change="reset" />
      </el-form-item>
      <el-button type="primary" native-type="submit" :disabled="busy">查询</el-button>
      <el-button :disabled="busy" @click="clearFilter">重置</el-button>
    </el-form>

    <el-table stripe v-loading="busy" :data="rows" row-key="id" empty-text="暂无黑名单记录">
      <el-table-column prop="id" label="记录 ID" width="90" />
      <el-table-column prop="customerId" label="客户 ID" width="95" />
      <el-table-column prop="customerNo" label="客户编号" min-width="155" show-overflow-tooltip />
      <el-table-column label="限制原因" width="125">
        <template #default="{ row }">{{ reasonLabel(row.reasonCode) }}</template>
      </el-table-column>
      <el-table-column prop="sourceType" label="来源类型" width="105" />
      <el-table-column prop="reason" label="风控理由" min-width="210" show-overflow-tooltip />
      <el-table-column label="生效时间" width="165">
        <template #default="{ row }">{{ formatUtcToLocal(row.effectiveAt) }}</template>
      </el-table-column>
      <el-table-column label="到期时间" width="165">
        <template #default="{ row }">{{
          row.expireAt ? formatUtcToLocal(row.expireAt) : '长期有效'
        }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.active ? 'danger' : 'info'">{{
            row.active ? '限制生效中' : '已解除'
          }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" fixed="right" width="110">
        <template #default="{ row }">
          <el-button
            v-if="row.active"
            v-hasPermi="['haiyu:customer:blacklist-update']"
            link
            type="primary"
            @click="openLift(row)"
            >解除限制</el-button
          >
        </template>
      </el-table-column>
    </el-table>
    <el-button class="mt-3" :disabled="busy || !more" @click="load">加载更多</el-button>
  </ContentWrap>

  <Dialog v-model="createOpen" title="新增客户黑名单限制" width="520px">
    <el-form label-width="105px">
      <el-form-item label="客户 ID" required>
        <el-input-number v-model="form.customerId" :min="1" :precision="0" class="!w-full" />
      </el-form-item>
      <el-form-item label="限制原因" required>
        <el-select v-model="form.reasonCode" class="!w-full">
          <el-option v-for="item in reasonOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="来源类型">
        <el-select v-model="form.sourceType" class="!w-full">
          <el-option label="人工登记 (MANUAL)" value="MANUAL" />
          <el-option label="订单风控 (ORDER)" value="ORDER" />
          <el-option label="交通违章 (VIOLATION)" value="VIOLATION" />
          <el-option label="车损异常 (INCIDENT)" value="INCIDENT" />
        </el-select>
      </el-form-item>
      <el-form-item label="来源单据 ID">
        <el-input-number
          v-model="form.sourceId"
          :min="1"
          :precision="0"
          :controls="false"
          placeholder="可选"
          class="!w-full"
        />
      </el-form-item>
      <el-form-item label="到期时间">
        <el-date-picker
          v-model="form.expireAt"
          type="datetime"
          placeholder="留空表示长期限制（按本地时间选择，自动转 UTC）"
          class="!w-full"
        />
      </el-form-item>
      <el-form-item label="风控理由" required>
        <el-input v-model.trim="form.reason" type="textarea" :rows="3" maxlength="400" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button type="primary" :loading="saving" @click="submitCreate">确认加入黑名单</el-button>
    </template>
  </Dialog>

  <Dialog v-model="liftOpen" title="解除客户黑名单" width="460px">
    <p class="mb-3 text-sm text-gray-600">
      客户 ID：<strong>{{ selected?.customerId }}</strong>（{{ selected?.customerNo || '—' }}）
    </p>
    <el-form label-position="top">
      <el-form-item label="解除原因说明（必填）" required>
        <el-input v-model.trim="liftReason" type="textarea" :rows="3" maxlength="200" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button type="primary" :loading="saving" :disabled="!liftReason.trim()" @click="submitLift"
        >确认解除</el-button
      >
    </template>
  </Dialog>
</template>

<script setup lang="ts">
import {
  createBlacklist,
  getBlacklistList,
  liftBlacklist,
  type CustomerBlacklistItem
} from '@/api/haiyu/customer'
import { formatUtcToLocal } from '@/utils/haiyuTime'

defineOptions({ name: 'HaiyuCustomerBlacklist' })

const message = useMessage()
const reasonOptions = [
  { value: 'ARREARS', label: '恶意欠费 (ARREARS)' },
  { value: 'VIOLATION', label: '违章拒处理 (VIOLATION)' },
  { value: 'DAMAGE', label: '车损拒赔 (DAMAGE)' },
  { value: 'FRAUD', label: '疑似骗租/欺诈 (FRAUD)' },
  { value: 'MANUAL', label: '其他人工限制 (MANUAL)' }
]

const query = reactive({
  customerId: undefined as number | undefined,
  reasonCode: '',
  activeOnly: true
})
const rows = ref<CustomerBlacklistItem[]>([])
const busy = ref(false)
const saving = ref(false)
const more = ref(false)

const createOpen = ref(false)
const form = reactive({
  customerId: undefined as number | undefined,
  reasonCode: 'MANUAL',
  sourceType: 'MANUAL',
  sourceId: undefined as number | undefined,
  expireAt: undefined as Date | undefined,
  reason: ''
})

const liftOpen = ref(false)
const liftReason = ref('')
const selected = ref<CustomerBlacklistItem>()

function reasonLabel(code: string) {
  return reasonOptions.find((o) => o.value === code)?.label || code
}

async function load() {
  if (busy.value) return
  busy.value = true
  try {
    const after = rows.value[rows.value.length - 1]?.id || 0
    const list = await getBlacklistList({
      customerId: query.customerId || undefined,
      activeOnly: query.activeOnly,
      reasonCode: query.reasonCode || undefined,
      after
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
  query.customerId = undefined
  query.reasonCode = ''
  query.activeOnly = true
  reset()
}

function openCreate() {
  form.customerId = undefined
  form.reasonCode = 'MANUAL'
  form.sourceType = 'MANUAL'
  form.sourceId = undefined
  form.expireAt = undefined
  form.reason = ''
  createOpen.value = true
}

async function submitCreate() {
  if (!form.customerId || !form.reasonCode || !form.reason.trim()) {
    return message.warning('请填写客户 ID、原因编码与风控理由')
  }
  saving.value = true
  try {
    const expireIso = form.expireAt ? form.expireAt.toISOString().slice(0, 19) : undefined
    await createBlacklist({
      customerId: form.customerId,
      reasonCode: form.reasonCode,
      sourceType: form.sourceType,
      sourceId: form.sourceId || undefined,
      expireAt: expireIso,
      reason: form.reason.trim()
    })
    createOpen.value = false
    message.success('已加入黑名单')
    reset()
  } finally {
    saving.value = false
  }
}

function openLift(row: CustomerBlacklistItem) {
  selected.value = row
  liftReason.value = ''
  liftOpen.value = true
}

async function submitLift() {
  if (!selected.value || !liftReason.value.trim()) return
  saving.value = true
  try {
    await liftBlacklist({ id: selected.value.id, reason: liftReason.value.trim() })
    liftOpen.value = false
    message.success('已解除黑名单限制')
    reset()
  } finally {
    saving.value = false
  }
}

onMounted(reset)
</script>
