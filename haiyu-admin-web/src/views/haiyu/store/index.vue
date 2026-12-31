<template>
  <ContentWrap class="hy-panel">
    <el-form :model="query" inline @submit.prevent="search">
      <el-form-item label="门店编码">
        <el-input v-model="query.storeCode" placeholder="输入完整门店编码" clearable />
      </el-form-item>
      <el-form-item label="营业状态">
        <el-select v-model="query.status" placeholder="全部" class="!w-120px" clearable>
          <el-option label="营业中" :value="1" />
          <el-option label="已停用" :value="2" />
          <el-option label="已合并" :value="3" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button native-type="submit"><Icon icon="ep:search" class="mr-5px" />查询</el-button>
        <el-button @click="reset"><Icon icon="ep:refresh" class="mr-5px" />重置</el-button>
        <el-button type="primary" plain v-hasPermi="['haiyu:store:create']" @click="openForm()">
          <Icon icon="ep:plus" class="mr-5px" />新增门店
        </el-button>
      </el-form-item>
    </el-form>
  </ContentWrap>

  <ContentWrap class="hy-panel">
    <el-table
      stripe
      v-loading="listLoading"
      :data="stores"
      row-key="id"
      empty-text="当前范围内暂无门店"
    >
      <el-table-column label="门店编码" prop="storeCode" min-width="120" />
      <el-table-column label="门店名称" class-name="hy-name" prop="storeName" min-width="160" />
      <el-table-column label="门店地址" prop="address" min-width="240" show-overflow-tooltip />
      <el-table-column label="联系电话" prop="telephone" min-width="145" />
      <el-table-column label="上门服务" width="100">
        <template #default="{ row }">{{ row.isDeliverySupported ? '支持' : '暂未开放' }}</template>
      </el-table-column>
      <el-table-column label="营业状态" width="105">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">{{
            statusLabels[row.status]
          }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="185" fixed="right">
        <template #default="{ row }">
          <el-button
            v-if="row.status !== 3"
            v-hasPermi="['haiyu:store:update']"
            type="primary"
            link
            @click="openForm(row.id)"
          >
            编辑
          </el-button>
          <el-button
            v-if="row.status !== 3"
            v-hasPermi="['haiyu:store:query']"
            type="primary"
            link
            @click="openRules(row)"
          >
            营业与配送规则
          </el-button>
        </template>
      </el-table-column>
    </el-table>
    <Pagination
      v-model:page="query.pageNo"
      v-model:limit="query.pageSize"
      :total="total"
      @pagination="load"
    />
  </ContentWrap>

  <Dialog
    v-model="dialogVisible"
    :title="editingId === undefined ? '新增门店' : '编辑门店'"
    width="760px"
    scroll
    max-height="min(660px, max(220px, 100dvh - 222px))"
  >
    <el-form
      class="store-form"
      ref="formRef"
      v-loading="formLoading"
      :model="form"
      :rules="rules"
      label-position="top"
    >
      <h3 class="wide">门店信息</h3>
      <el-form-item label="所属部门" prop="orgId">
        <DeptSelect :model-value="form.orgId" @update:model-value="setDepartment" />
      </el-form-item>
      <el-form-item label="门店编码" prop="storeCode">
        <el-input v-model.trim="form.storeCode" maxlength="32" />
      </el-form-item>
      <el-form-item label="门店名称" class-name="hy-name" prop="storeName">
        <el-input v-model.trim="form.storeName" maxlength="120" />
      </el-form-item>
      <el-form-item label="行政区划编码" prop="cityCode">
        <el-input v-model.trim="form.cityCode" placeholder="六位行政区划编码" maxlength="6" />
      </el-form-item>
      <el-form-item class="wide" label="门店地址" prop="address">
        <el-input v-model.trim="form.address" maxlength="255" />
      </el-form-item>
      <h3 class="wide">位置与服务</h3>
      <el-form-item label="纬度" prop="latitude">
        <el-input-number
          v-model="form.latitude"
          :min="-90"
          :max="90"
          :precision="6"
          :controls="false"
        />
      </el-form-item>
      <el-form-item label="经度" prop="longitude">
        <el-input-number
          v-model="form.longitude"
          :min="-180"
          :max="180"
          :precision="6"
          :controls="false"
        />
      </el-form-item>
      <el-form-item label="门店时区" prop="timeZone">
        <el-input v-model.trim="form.timeZone" maxlength="64" placeholder="Asia/Shanghai" />
      </el-form-item>
      <el-form-item label="联系电话" prop="telephone">
        <el-input v-model.trim="form.telephone" maxlength="32" />
      </el-form-item>
      <el-form-item label="上门服务">
        <el-switch v-model="form.isDeliverySupported" />
      </el-form-item>
      <el-form-item label="营业状态">
        <el-radio-group v-model="form.status">
          <el-radio :value="1">营业中</el-radio>
          <el-radio :value="2">已停用</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item class="wide" label="到店指引">
        <el-input v-model="form.pickupGuide" type="textarea" maxlength="500" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="dialogVisible = false">取消</el-button>
      <el-button type="primary" :disabled="formLoading" :loading="saving" @click="save">
        保存
      </el-button>
    </template>
  </Dialog>

  <Dialog
    v-model="rulesVisible"
    :title="(ruleStore?.storeName || '') + ' · 营业时段与配送规则'"
    width="860px"
  >
    <el-tabs v-model="ruleTab" v-loading="ruleLoading">
      <el-tab-pane label="营业与取还时段" name="hours">
        <div class="mb-3 flex justify-between items-center">
          <span class="text-xs text-gray-500">按门店本地分钟数配置（例如 08:00=480，22:00=1320，24:00=1440）。</span>
          <div class="flex gap-2">
            <el-button v-hasPermi="['haiyu:store:update']" size="small" @click="addHourRow">添加时段</el-button>
            <el-button v-hasPermi="['haiyu:store:update']" size="small" type="primary" :loading="ruleSaving" @click="saveHours">保存全部时段</el-button>
          </div>
        </div>
        <el-table :data="hours" max-height="320" empty-text="暂未配置营业时段">
          <el-table-column label="时段类型" width="130">
            <template #default="{ row }">
              <el-select v-model="row.serviceType" size="small">
                <el-option :value="1" label="门店营业" />
                <el-option :value="2" label="取车时段" />
                <el-option :value="3" label="还车时段" />
                <el-option :value="4" label="上门配送" />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="星期" width="115">
            <template #default="{ row }">
              <el-select v-model="row.weekdayNo" size="small">
                <el-option v-for="d in 7" :key="d" :value="d" :label="'周' + ['一', '二', '三', '四', '五', '六', '日'][d - 1]" />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="起始分钟" width="145">
            <template #default="{ row }">
              <el-input-number v-model="row.startMinute" :min="0" :max="1439" :precision="0" size="small" />
            </template>
          </el-table-column>
          <el-table-column label="结束分钟" width="145">
            <template #default="{ row }">
              <el-input-number v-model="row.endMinute" :min="1" :max="1440" :precision="0" size="small" />
            </template>
          </el-table-column>
          <el-table-column label="展示时段" width="120">
            <template #default="{ row }">{{ fmtMin(row.startMinute) }} - {{ fmtMin(row.endMinute) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="80">
            <template #default="{ $index }">
              <el-button v-hasPermi="['haiyu:store:update']" link type="danger" @click="hours.splice($index, 1)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="上门配送费用规则" name="delivery">
        <el-form v-hasPermi="['haiyu:store:update']" inline class="mb-3">
          <el-form-item label="编码">
            <el-input v-model.trim="deliveryDraft.ruleCode" maxlength="32" class="!w-115px" placeholder="如 D0_5KM" />
          </el-form-item>
          <el-form-item label="服务">
            <el-select v-model="deliveryDraft.serviceType" class="!w-105px">
              <el-option :value="1" label="送车" />
              <el-option :value="2" label="取车" />
              <el-option :value="3" label="通用" />
            </el-select>
          </el-form-item>
          <el-form-item label="距离(米)">
            <el-input-number v-model="deliveryDraft.minDistanceMeter" :min="0" :controls="false" class="!w-80px" />
            <span class="mx-1">~</span>
            <el-input-number v-model="deliveryDraft.maxDistanceMeter" :min="1" :controls="false" class="!w-80px" />
          </el-form-item>
          <el-form-item label="费用(分)">
            <el-input-number v-model="deliveryDraft.feeCent" :min="0" :controls="false" class="!w-90px" />
          </el-form-item>
          <el-button type="primary" :loading="ruleSaving" @click="saveDelivery">新增规则</el-button>
        </el-form>
        <el-table :data="deliveryRules" max-height="280" empty-text="暂未配置上门配送规则">
          <el-table-column prop="ruleCode" label="规则编码" width="120" />
          <el-table-column label="服务类型" width="95">
            <template #default="{ row }">{{ ['', '送车', '取车', '送取通用'][row.serviceType] }}</template>
          </el-table-column>
          <el-table-column label="距离区间（米）" width="150">
            <template #default="{ row }">{{ row.minDistanceMeter }} ~ {{ row.maxDistanceMeter ?? '不限' }}</template>
          </el-table-column>
          <el-table-column label="配送费（元）" width="115" align="right">
            <template #default="{ row }">{{ (row.feeCent / 100).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="85">
            <template #default="{ row }">
              <el-tag :type="row.enabled ? 'success' : 'info'">{{ row.enabled ? '启用' : '停用' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="90">
            <template #default="{ row }">
              <el-button
                v-if="row.id"
                v-hasPermi="['haiyu:store:update']"
                link
                type="danger"
                @click="removeDelivery(row.id)"
                >删除</el-button
              >
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>
  </Dialog>
</template>

<script lang="ts" setup>
import type { FormInstance, FormRules } from 'element-plus'
import * as StoreApi from '@/api/haiyu/store'
import DeptSelect from '@/views/system/dept/components/DeptSelect.vue'

defineOptions({ name: 'HaiyuStore' })

const message = useMessage()
const stores = ref<StoreApi.Store[]>([])
const total = ref(0)
const listLoading = ref(false)
const query = reactive<StoreApi.StorePageQuery>({ pageNo: 1, pageSize: 10 })
const statusLabels: Record<number, string> = { 1: '营业中', 2: '已停用', 3: '已合并' }
let latestRequest = 0

const load = async () => {
  const requestNumber = ++latestRequest
  listLoading.value = true
  try {
    const result = await StoreApi.getStorePage({
      ...query,
      storeCode: query.storeCode?.trim() || undefined
    })
    if (requestNumber === latestRequest) {
      stores.value = result.list
      total.value = result.total
    }
  } finally {
    if (requestNumber === latestRequest) listLoading.value = false
  }
}

const search = () => {
  query.pageNo = 1
  return load()
}

const reset = () => {
  query.storeCode = undefined
  query.status = undefined
  return search()
}

const newForm = (): StoreApi.StoreFormData => ({
  orgId: undefined,
  storeCode: '',
  storeName: '',
  cityCode: '',
  timeZone: 'Asia/Shanghai',
  address: '',
  telephone: '',
  latitude: undefined,
  longitude: undefined,
  isDeliverySupported: false,
  pickupGuide: '',
  status: 1
})
const form = ref(newForm())
const formRef = ref<FormInstance>()
const dialogVisible = ref(false)
const formLoading = ref(false)
const saving = ref(false)
const editingId = ref<number>()
const rules: FormRules<StoreApi.StoreFormData> = {
  orgId: [{ required: true, message: '请选择部门' }],
  storeCode: [
    { required: true, pattern: /^[A-Za-z0-9_-]{1,32}$/, message: '请输入有效的门店编码' }
  ],
  storeName: [{ required: true, message: '请输入门店名称' }],
  cityCode: [{ required: true, pattern: /^[0-9]{6}$/, message: '请输入六位行政区划编码' }],
  address: [{ required: true, message: '请输入门店地址' }],
  timeZone: [{ required: true, message: '请输入 IANA 时区' }],
  latitude: [{ required: true, message: '请输入纬度' }],
  longitude: [{ required: true, message: '请输入经度' }],
  telephone: [{ pattern: /^[0-9+() -]{0,32}$/, message: '请输入有效的联系电话' }]
}

const setDepartment = (value: number | number[] | undefined) => {
  form.value.orgId = typeof value === 'number' ? value : undefined
}

const openForm = async (id?: number) => {
  if (formLoading.value || saving.value) return
  formLoading.value = true
  try {
    form.value = id === undefined ? newForm() : await StoreApi.getStore(id)
    editingId.value = id
    dialogVisible.value = true
    await nextTick()
    formRef.value?.clearValidate()
  } finally {
    formLoading.value = false
  }
}

const save = async () => {
  if (saving.value || !formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    if (editingId.value === undefined) {
      await StoreApi.createStore(form.value)
    } else {
      await StoreApi.updateStore(editingId.value, form.value)
    }
    message.success('门店已保存')
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

const rulesVisible = ref(false)
const ruleTab = ref<'hours' | 'delivery'>('hours')
const ruleStore = ref<StoreApi.Store>()
const ruleLoading = ref(false)
const ruleSaving = ref(false)
const hours = ref<StoreApi.StoreServiceHour[]>([])
const deliveryRules = ref<StoreApi.StoreDeliveryRule[]>([])
const deliveryDraft = reactive<StoreApi.StoreDeliveryRule>({
  ruleCode: '',
  serviceType: 3,
  minDistanceMeter: 0,
  maxDistanceMeter: 5000,
  feeCent: 3000,
  freeOrderAmountCent: null,
  priority: 10,
  enabled: true
})

const fmtMin = (m: number) =>
  `${String(Math.floor((m || 0) / 60)).padStart(2, '0')}:${String((m || 0) % 60).padStart(2, '0')}`

const openRules = async (store: StoreApi.Store) => {
  ruleStore.value = store
  ruleTab.value = 'hours'
  rulesVisible.value = true
  await loadRules()
}

const loadRules = async () => {
  if (!ruleStore.value) return
  ruleLoading.value = true
  try {
    const [h, d] = await Promise.all([
      StoreApi.getStoreHours(ruleStore.value.id),
      StoreApi.getStoreDeliveryRules(ruleStore.value.id)
    ])
    hours.value = h
    deliveryRules.value = d
  } finally {
    ruleLoading.value = false
  }
}

const addHourRow = () => {
  hours.value.push({ serviceType: 1, weekdayNo: 1, startMinute: 480, endMinute: 1320 })
}

const saveHours = async () => {
  if (!ruleStore.value) return
  ruleSaving.value = true
  try {
    await StoreApi.replaceStoreHours(ruleStore.value.id, hours.value)
    message.success('门店营业与服务时段已保存')
    await loadRules()
  } finally {
    ruleSaving.value = false
  }
}

const saveDelivery = async () => {
  if (!ruleStore.value || !deliveryDraft.ruleCode.trim()) {
    return message.warning('请填写规则编码')
  }
  ruleSaving.value = true
  try {
    await StoreApi.saveStoreDeliveryRule(ruleStore.value.id, {
      ...deliveryDraft,
      ruleCode: deliveryDraft.ruleCode.trim()
    })
    deliveryDraft.ruleCode = ''
    message.success('配送规则已保存')
    await loadRules()
  } finally {
    ruleSaving.value = false
  }
}

const removeDelivery = async (ruleId: number) => {
  if (!ruleStore.value) return
  await message.confirm('确认删除该条上门配送规则？')
  await StoreApi.deleteStoreDeliveryRule(ruleStore.value.id, ruleId)
  message.success('已删除')
  await loadRules()
}

onMounted(load)
</script>

<style scoped lang="scss">
.store-form {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 2px 24px;
  padding: 4px 10px;

  @media (width < 620px) {
    grid-template-columns: minmax(0, 1fr);
  }

  .wide {
    grid-column: 1 / -1;
  }

  h3 {
    padding-left: 9px;
    margin: 0 0 12px;
    font-size: 15px;
    font-weight: 600;
    color: var(--el-text-color-primary);
    border-left: 3px solid var(--el-color-primary);
  }

  .el-input-number {
    width: 100%;
  }
}
</style>
