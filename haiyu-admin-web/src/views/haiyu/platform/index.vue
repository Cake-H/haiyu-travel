<template>
  <ContentWrap class="hy-panel" v-loading="loading">
    <el-alert v-if="failed" title="平台数据加载失败" type="error" :closable="false" />
    <template v-if="data">
      <el-row :gutter="16" class="hy-metrics">
        <el-col :span="8"><el-statistic title="企业租户" :value="data.enterprises" /></el-col>
        <el-col :span="8"><el-statistic title="服务中" :value="data.active" /></el-col>
        <el-col :span="8"><el-statistic title="30 天内到期" :value="data.expiring" /></el-col>
      </el-row>
      <h3>企业供应商授权</h3>
      <el-form inline @submit.prevent="saveGrant">
        <el-form-item label="企业">
          <el-select v-model="tenantId" filterable class="!w-200px" @change="loadGrants">
            <el-option v-for="item in tenants" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-button
          v-hasPermi="['haiyu:platform:update']"
          :disabled="!tenantId || saving"
          @click="initializeBusiness"
          >补齐企业业务默认值</el-button
        >
        <el-form-item label="供应商">
          <el-select v-model="provider" class="!w-150px" @change="selectGrant">
            <el-option label="微信" value="WECHAT" />
            <el-option label="支付宝" value="ALIPAY" />
            <el-option label="信用服务" value="CREDIT" />
            <el-option label="电子发票" value="INVOICE" />
            <el-option label="GPS 厂商" value="GPS" />
            <el-option label="违章查询" value="VIOLATION" />
            <el-option label="车型库" value="MODEL" />
            <el-option label="增值服务" value="EXTRA" />
            <el-option label="OpenAI" value="OPENAI" />
            <el-option label="腾讯云" value="TENCENT" />
            <el-option label="阿里云" value="ALIYUN" />
          </el-select>
        </el-form-item>
        <el-form-item label="每日调用上限"
          ><el-input-number v-model="dailyLimit" :min="1" :max="10000"
        /></el-form-item>
        <el-form-item label="已授权"><el-switch v-model="enabled" /></el-form-item>
        <el-button
          v-hasPermi="['haiyu:platform:update']"
          type="primary"
          native-type="submit"
          :loading="saving"
          :disabled="!tenantId || grantBusy"
          >保存授权</el-button
        >
      </el-form>
      <el-table stripe :data="grants" v-loading="grantBusy" empty-text="请选择企业或添加供应商授权">
        <el-table-column prop="provider" label="服务商" />
        <el-table-column label="授权状态"
          ><template #default="{ row }">{{
            row.enabled ? '已授权' : '已收回'
          }}</template></el-table-column
        >
        <el-table-column prop="dailyLimit" label="每日调用上限" />
        <el-table-column prop="usedToday" label="今日已用（UTC）" />
      </el-table>
      <h3>第三方接入分布</h3>
      <el-table stripe :data="data.providers" empty-text="尚无租户绑定服务账号">
        <el-table-column prop="service" label="服务" />
        <el-table-column prop="provider" label="服务商" />
        <el-table-column prop="tenants" label="绑定企业数" />
        <el-table-column prop="accounts" label="接入账号数" />
        <el-table-column prop="enabled" label="启用数" />
      </el-table>
    </template>
  </ContentWrap>
</template>
<script setup lang="ts">
import request from '@/config/axios'

defineOptions({ name: 'HaiyuPlatform' })
interface Overview {
  enterprises: number
  active: number
  expiring: number
  providers: {
    service: string
    provider: string
    tenants: number
    accounts: number
    enabled: number
  }[]
}
interface Grant {
  provider: string
  enabled: boolean
  dailyLimit: number
  usedToday: number
}
const tenants = ref<{ id: number; name: string }[]>([])
const tenantId = ref<number>()
const grants = ref<Grant[]>([])
const provider = ref('OPENAI')
const dailyLimit = ref(30)
const enabled = ref(false)
const saving = ref(false)
const grantBusy = ref(false)
const message = useMessage()
let sequence = 0

function selectGrant() {
  const grant = grants.value.find((item) => item.provider === provider.value)
  dailyLimit.value = grant?.dailyLimit ?? 30
  enabled.value = grant?.enabled ?? false
}
async function loadGrants() {
  const version = ++sequence
  grantBusy.value = true
  grants.value = []
  selectGrant()
  try {
    const rows = await request.get({
      url: '/haiyu/platform/grants',
      params: { tenantId: tenantId.value }
    })
    if (version === sequence) {
      grants.value = rows
      selectGrant()
    }
  } finally {
    if (version === sequence) grantBusy.value = false
  }
}
async function initializeBusiness() {
  const id = tenantId.value
  if (!id || saving.value) return
  const name = tenants.value.find((item) => item.id === id)?.name
  await message.confirm('为“' + name + '”补齐缺少的业务配置和状态字典？')
  saving.value = true
  try {
    await request.post({ url: '/haiyu/platform/initialize-business', params: { tenantId: id } })
    message.success('业务默认值已补齐')
  } finally {
    saving.value = false
  }
}
async function saveGrant() {
  if (saving.value || !tenantId.value) return
  const edit = {
    tenantId: tenantId.value,
    provider: provider.value,
    dailyLimit: dailyLimit.value,
    enabled: enabled.value
  }
  await message.confirm('确认变更该企业的供应商授权？收回授权将停用相应的接入账号。')
  saving.value = true
  try {
    await request.put({ url: '/haiyu/platform/grants', data: edit })
    await loadGrants()
    data.value = await request.get({ url: '/haiyu/platform/overview' })
    message.success('授权已保存')
  } finally {
    saving.value = false
  }
}
const data = ref<Overview>()
const loading = ref(true)
const failed = ref(false)
onMounted(async () => {
  try {
    data.value = await request.get({ url: '/haiyu/platform/overview' })
    tenants.value = await request.get({ url: '/system/tenant/simple-list' })
  } catch {
    failed.value = true
  } finally {
    loading.value = false
  }
})
</script>
