<template>
  <ContentWrap class="hy-panel">
    <div class="flex flex-wrap items-center justify-between gap-3 mb-4">
      <div>
        <div class="text-lg font-semibold">企业服务账号</div>
        <div class="text-sm text-gray-500 mt-1"
          >同一服务最多启用一个账号，日额度按供应商共享，UTC 零点重置。</div
        >
      </div>
      <el-button
        v-hasPermi="['haiyu:provider:create']"
        type="primary"
        :disabled="!catalog.length"
        @click="open"
        ><Icon icon="ep:plus" class="mr-5px" />绑定服务账号</el-button
      >
    </div>
    <el-table
      stripe
      v-loading="loading"
      :data="rows"
      empty-text="暂无服务账号，请先在平台获得供应商授权"
    >
      <el-table-column label="服务 / 供应商" min-width="190">
        <template #default="{ row }"
          >{{ entry(row)?.name || row.serviceType
          }}<div class="text-xs text-gray-500"
            >{{ row.providerCode }} · {{ entry(row)?.mode }}</div
          ></template
        >
      </el-table-column>
      <el-table-column label="账号编码" prop="accountCode" min-width="130" />
      <el-table-column label="凭据版本" width="100"
        ><template #default="{ row }">{{
          row.version ? 'v' + row.version : '未配置'
        }}</template></el-table-column
      >
      <el-table-column label="今日调用 / 限额" min-width="130"
        ><template #default="{ row }">
          <div>{{ row.usedToday }} / {{ row.dailyLimit }}</div>
          <el-progress
            v-if="row.dailyLimit > 0"
            :show-text="false"
            :stroke-width="4"
            :percentage="Math.max(0, Math.min(100, (100 * row.usedToday) / row.dailyLimit))"
            :status="row.usedToday >= row.dailyLimit ? 'exception' : undefined"
            class="mt-1 max-w-115px"
          /> </template
      ></el-table-column>
      <el-table-column label="状态" width="95"
        ><template #default="{ row }">
          <el-tag :type="!row.granted ? 'danger' : row.enabled ? 'success' : 'info'">{{
            !row.granted ? '未授权' : row.enabled ? '已启用' : '已停用'
          }}</el-tag>
        </template></el-table-column
      >
      <el-table-column label="操作" fixed="right" width="265">
        <template #default="{ row }">
          <el-button
            v-hasPermi="['haiyu:provider:update']"
            link
            type="primary"
            :disabled="!entry(row) || !row.granted"
            @click="configure(row)"
            >{{ row.version ? '轮换' : '配置' }}凭据</el-button
          >
          <el-button
            v-hasPermi="['haiyu:provider:update']"
            link
            type="primary"
            :disabled="!row.granted || !row.version || saving"
            @click="verify(row)"
            >校验</el-button
          >
          <el-button
            v-hasPermi="['haiyu:provider:update']"
            link
            :type="row.enabled ? 'danger' : 'primary'"
            :disabled="saving || (!row.enabled && (!row.granted || !row.version))"
            @click="toggle(row)"
            >{{ row.enabled ? '停用' : '启用' }}</el-button
          >
          <el-button link @click="audit(row)">记录</el-button>
        </template>
      </el-table-column>
    </el-table>
    <Pagination
      v-model:page="query.pageNo"
      v-model:limit="query.pageSize"
      :total="total"
      @pagination="load"
    />
    <Dialog v-model="visible" title="绑定服务账号">
      <el-form label-width="100px" @submit.prevent="save">
        <el-form-item label="服务">
          <el-select v-model="index" filterable
            ><el-option
              v-for="(item, i) in catalog"
              :key="i"
              :label="item.name + ' · ' + item.provider"
              :value="i"
          /></el-select>
        </el-form-item>
        <el-form-item label="账号编码"
          ><el-input
            v-model="code"
            :disabled="!!fixed"
            maxlength="64"
            placeholder="字母、数字、下划线或短横线"
        /></el-form-item>
        <el-alert
          v-if="catalog[index]?.mode === 'BRIDGE'"
          title="此服务依赖已部署的厂商适配服务，需要单独联调。"
          type="warning"
          :closable="false"
          class="mb-4"
        />
        <el-button type="primary" native-type="submit" :loading="saving">绑定并配置</el-button>
      </el-form>
    </Dialog>
    <Dialog
      v-model="credentialOpen"
      :title="(schema?.name || '') + ' · ' + (selected?.accountCode || '')"
    >
      <el-alert
        type="warning"
        :closable="false"
        class="mb-4"
        title="凭据只写不回显。在用账号校验通过后立即切换，校验失败保留旧版。请先完成渠道侧测试。"
      />
      <el-form v-if="credentialOpen" label-position="top" @submit.prevent="rotate">
        <el-form-item
          v-for="field in schema?.fields"
          :key="field.key"
          :label="field.label"
          required
        >
          <input
            v-if="field.multiline"
            type="file"
            accept=".pem,.key,.txt"
            class="mb-2"
            @change="readPem($event, field.key)"
          />
          <div v-if="field.secret && field.multiline" class="text-sm text-gray-500">
            {{ values[field.key] ? '私钥已读取，保存后生效' : '请选择本地 PEM 文件，内容不回显' }}
          </div>
          <el-input
            v-else
            v-model="values[field.key]"
            :type="field.multiline ? 'textarea' : field.secret ? 'password' : 'text'"
            :rows="4"
            :maxlength="field.multiline ? 16384 : 512"
            autocomplete="new-password"
            :spellcheck="false"
          />
        </el-form-item>
        <el-button type="primary" native-type="submit" :loading="saving"
          >校验并保存新版本</el-button
        >
      </el-form>
    </Dialog>
    <Dialog v-model="history" title="最近 50 条操作">
      <el-table stripe :data="records">
        <el-table-column label="操作时间" min-width="175">
          <template #default="{ row }">{{ formatUtcToLocal(row.gmt_create) }}</template>
        </el-table-column>
        <el-table-column label="操作人 ID" prop="operator_id" />
        <el-table-column label="操作"
          ><template #default="{ row }">{{
            actions[row.action_code] || row.action_code
          }}</template></el-table-column
        >
        <el-table-column label="版本" prop="version_no" />
      </el-table>
    </Dialog>
  </ContentWrap>
</template>
<script setup lang="ts">
import request from '@/config/axios'
import { formatUtcToLocal } from '@/utils/haiyuTime'

defineOptions({ name: 'HaiyuProvider' })
interface Account {
  id: number
  accountCode: string
  serviceType: string
  providerCode: string
  enabled: boolean
  version: number
  granted: boolean
  usedToday: number
  dailyLimit: number
}
interface Entry {
  type: string
  name: string
  provider: string
  mode: string
  fields: { key: string; label: string; secret: boolean; multiline: boolean }[]
}
const root = '/haiyu/provider/'
const rows = ref<Account[]>([])
const catalog = ref<Entry[]>([])
const total = ref(0)
const query = reactive({ pageNo: 1, pageSize: 10 })
const visible = ref(false)
const loading = ref(false)
const saving = ref(false)
const history = ref(false)
const records = ref([])
const actions: Record<string, string> = {
  CREATE: '绑定',
  ROTATE: '轮换',
  VALIDATED: '格式通过',
  CONNECTED: '连接通过',
  FAILED: '校验失败',
  ENABLE: '启用',
  DISABLE: '停用'
}
const index = ref(0)
const fixed = computed(
  () =>
    (({ PAY: 'haiyu-rental', ALIPAY: 'haiyu-rental', MINI: 'mini' }) as Record<string, string>)[
      catalog.value[index.value]?.type
    ] || ''
)
const code = ref('')
watch(index, () => {
  code.value = fixed.value
})
const message = useMessage()
const selected = ref<Account>()
const credentialOpen = ref(false)
const values = ref<Record<string, string>>({})
const entry = (row: Account) =>
  catalog.value.find((item) => item.type === row.serviceType && item.provider === row.providerCode)
const schema = computed(() => selected.value && entry(selected.value))
function clear() {
  values.value = {}
  selected.value = undefined
  credentialOpen.value = false
}
watch(credentialOpen, (show) => {
  if (!show) clear()
})
onDeactivated(clear)
onBeforeUnmount(clear)
async function load() {
  loading.value = true
  try {
    const page = await request.get({ url: root + 'page', params: query })
    rows.value = page.list
    total.value = page.total
  } finally {
    loading.value = false
  }
}
function open() {
  index.value = 0
  code.value = fixed.value
  visible.value = true
}
function configure(row: Account) {
  values.value = {}
  selected.value = row
  credentialOpen.value = true
}
async function save() {
  if (saving.value) return
  if (!/^[A-Za-z0-9_-]{1,64}$/.test(code.value)) {
    message.warning('请输入有效的账号编码')
    return
  }
  saving.value = true
  try {
    const { type, provider } = catalog.value[index.value]
    await request.post({
      url: root + 'create',
      data: { provider, serviceType: type, accountCode: code.value }
    })
    visible.value = false
    query.pageNo = 1
    await load()
    const row = rows.value.find((r) => r.serviceType === type && r.accountCode === code.value)
    if (row) configure(row)
  } finally {
    saving.value = false
  }
}
async function readPem(event: Event, key: string) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  const current = selected.value
  input.value = ''
  if (!file || !current) return
  if (file.size > 16384) {
    message.warning('PEM 文件过大（上限 16KB），请检查文件类型')
    return
  }
  try {
    const text = await file.text()
    if (selected.value === current && credentialOpen.value) values.value[key] = text.trim()
  } catch {
    message.warning('文件读取失败，请重新选择')
  }
}
async function rotate() {
  if (!selected.value || saving.value) return
  if (schema.value?.fields.some((f) => !values.value[f.key]?.trim())) {
    message.warning('请填写全部必填字段')
    return
  }
  const { apiKey, apiSecret, templateId, ...options } = values.value
  const id = selected.value.id
  saving.value = true
  try {
    await request.put({
      url: root + 'credential',
      params: { id, version: selected.value.version },
      data: { apiKey, apiSecret, templateId, options }
    })
    clear()
    message.success('凭据已保存，请核对账号状态')
    await load()
  } finally {
    saving.value = false
  }
}
async function verify(row: Account) {
  saving.value = true
  try {
    const result = await request.post({ url: root + 'verify', params: { id: row.id } })
    message.success(
      result === 'CONNECTED' ? '连接验证通过' : '本地参数校验通过，尚未验证厂商连通性'
    )
  } finally {
    saving.value = false
    await load()
  }
}
async function toggle(row: Account) {
  await message.confirm(
    row.enabled ? '停用后该服务将不可用，确认停用？' : '确认已完成渠道联调并启用该账号？'
  )
  saving.value = true
  try {
    await request.put({ url: root + 'status', params: { id: row.id, enabled: !row.enabled } })
    await load()
  } finally {
    saving.value = false
  }
}
async function audit(row: Account) {
  records.value = await request.get({ url: root + 'audit', params: { id: row.id } })
  history.value = true
}
onMounted(async () => {
  catalog.value = await request.get({ url: root + 'catalog' })
  await load()
})
</script>
