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
      <el-table-column label="操作" width="105" fixed="right">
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
