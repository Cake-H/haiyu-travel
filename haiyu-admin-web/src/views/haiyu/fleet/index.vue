<template>
  <ContentWrap class="hy-panel">
    <div class="flex flex-wrap items-center justify-between gap-3 mb-4">
      <div>
        <div class="text-lg font-semibold">车辆资产、证照预警与 GPS 中心</div>
        <div class="text-sm text-gray-500 mt-1">
          支持车辆证照到期预警、Excel 批量导入、车辆二维码核验码生成以及 GPS 设备绑定与实时定位查看。
        </div>
      </div>
      <div class="flex flex-wrap gap-2">
        <el-button v-if="canEdit" type="primary" plain :disabled="!storeId" @click="openImport">
          <Icon icon="ep:upload" class="mr-5px" />Excel 批量导入车辆
        </el-button>
        <el-button v-if="canEdit && tab === 'docs'" type="primary" :disabled="!storeId" @click="openDocForm()">
          <Icon icon="ep:plus" class="mr-5px" />登记车辆证照
        </el-button>
      </div>
    </div>

    <el-form inline @submit.prevent="refresh">
      <el-form-item label="门店">
        <el-select v-model="storeId" class="!w-240px" filterable placeholder="选择授权门店" @change="refresh">
          <el-option v-for="s in stores" :key="s.id" :label="s.storeName" :value="s.id" />
        </el-select>
      </el-form-item>
      <el-form-item v-if="tab === 'docs'" label="到期筛选">
        <el-select v-model="expiringDays" clearable placeholder="全部证照" class="!w-160px" @change="refresh">
          <el-option label="已过期（<=0天）" :value="0" />
          <el-option label="30天内到期" :value="30" />
          <el-option label="60天内到期" :value="60" />
        </el-select>
      </el-form-item>
      <el-button type="primary" native-type="submit" :disabled="busy || !storeId">刷新</el-button>
    </el-form>

    <el-tabs v-model="tab" @tab-change="refresh">
      <el-tab-pane label="车辆证照与到期预警" name="docs" />
      <el-tab-pane label="GPS 绑定、实时定位与车辆二维码" name="gps" />
    </el-tabs>

    <el-table v-if="tab === 'docs'" stripe v-loading="busy" :data="docs" row-key="id" empty-text="暂无车辆证照记录">
      <el-table-column prop="vehicleId" label="车辆 ID" width="90" />
      <el-table-column prop="plateNo" label="车牌号" width="120" />
      <el-table-column label="证照类型" width="105">
        <template #default="{ row }">{{ docTypeLabel(row.docType) }}</template>
      </el-table-column>
      <el-table-column prop="docNo" label="证照编号" min-width="160" show-overflow-tooltip />
      <el-table-column prop="issuedDate" label="签发日期" width="120" />
      <el-table-column prop="expireDate" label="到期日期" width="120" />
      <el-table-column label="预警状态" width="135">
        <template #default="{ row }">
          <el-tag
            :type="
              row.alertLevel === 'EXPIRED'
                ? 'danger'
                : row.alertLevel === 'WARNING'
                  ? 'warning'
                  : 'success'
            "
          >
            {{
              row.alertLevel === 'EXPIRED'
                ? `已过期 ${Math.abs(row.daysLeft ?? 0)} 天`
                : row.alertLevel === 'WARNING'
                  ? `剩 ${row.daysLeft} 天到期`
                  : '正常'
            }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" fixed="right" width="190">
        <template #default="{ row }">
          <el-button link type="primary" @click="openQr(row.vehicleId)">车辆码</el-button>
          <el-button v-if="canEdit" link type="primary" @click="openDocForm(row)">编辑</el-button>
          <el-button v-if="canEdit" link type="danger" @click="removeDoc(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-table v-else stripe v-loading="busy" :data="gpsList" row-key="vehicleId" empty-text="当前门店暂无车辆">
      <el-table-column prop="vehicleId" label="车辆 ID" width="90" />
      <el-table-column prop="plateNo" label="车牌号" width="120" />
      <el-table-column prop="serialNo" label="GPS 设备号" min-width="150">
        <template #default="{ row }">{{ row.serialNo || '未绑定' }}</template>
      </el-table-column>
      <el-table-column label="设备在线" width="100">
        <template #default="{ row }">
          <el-tag v-if="row.deviceId" :type="row.online ? 'success' : 'info'">
            {{ row.online ? '在线' : '离线' }}
          </el-tag>
          <span v-else class="text-gray-400">—</span>
        </template>
      </el-table-column>
      <el-table-column label="最新坐标（纬度, 经度）" min-width="185">
        <template #default="{ row }">
          {{ row.latitude != null && row.longitude != null ? `${row.latitude}, ${row.longitude}` : '暂无定位' }}
        </template>
      </el-table-column>
      <el-table-column label="最新定位时间" width="170">
        <template #default="{ row }">{{ formatUtcToLocal(row.locatedAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" fixed="right" width="275">
        <template #default="{ row }">
          <el-button link type="primary" @click="openQr(row.vehicleId)">二维码</el-button>
          <el-button v-if="canEdit" link type="primary" @click="openBindGps(row)">
            {{ row.deviceId ? '换绑 GPS' : '绑定 GPS' }}
          </el-button>
          <el-button v-if="canEdit && row.deviceId" link type="success" @click="openLocation(row)"
            >上报/校准定位</el-button
          >
          <el-button v-if="canEdit && row.deviceId" link type="danger" @click="doUnbindGps(row)"
            >解绑</el-button
          >
        </template>
      </el-table-column>
    </el-table>
  </ContentWrap>

  <Dialog v-model="docOpen" :title="docForm.id ? '编辑车辆证照' : '登记车辆证照'" width="520px">
    <el-form label-width="100px">
      <el-form-item label="车辆 ID" required>
        <el-input-number v-model="docForm.vehicleId" :min="1" :precision="0" :disabled="!!docForm.id" class="!w-full" />
      </el-form-item>
      <el-form-item label="证照类型" required>
        <el-select v-model="docForm.docType" class="!w-full">
          <el-option :value="1" label="行驶证" />
          <el-option :value="2" label="商业/交强保险" />
          <el-option :value="3" label="年检合格证" />
          <el-option :value="4" label="道路营运证" />
        </el-select>
      </el-form-item>
      <el-form-item label="证照编号">
        <el-input v-model.trim="docForm.docNo" maxlength="80" />
      </el-form-item>
      <el-form-item label="签发日期">
        <el-date-picker v-model="docForm.issuedDate" type="date" value-format="YYYY-MM-DD" class="!w-full" />
      </el-form-item>
      <el-form-item label="到期日期" required>
        <el-date-picker v-model="docForm.expireDate" type="date" value-format="YYYY-MM-DD" class="!w-full" />
      </el-form-item>
      <el-form-item label="状态" required>
        <el-radio-group v-model="docForm.status">
          <el-radio :value="1">有效</el-radio>
          <el-radio :value="2">失效</el-radio>
        </el-radio-group>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button type="primary" :loading="saving" @click="submitDoc">保存证照</el-button>
    </template>
  </Dialog>

  <Dialog v-model="importOpen" title="Excel 批量导入门店车辆" width="560px">
    <div class="mb-3 flex items-center justify-between">
      <span class="text-sm text-gray-600">单次最多导入 500 辆，按车型商品 SPU ID 自动入库并初始化日历。</span>
      <el-button link type="primary" @click="downloadTemplate">下载标准模板</el-button>
    </div>
    <input type="file" accept=".xlsx,.xls" @change="onImportFile" />
    <div v-if="importResult" class="mt-4">
      <el-alert
        :type="importResult.failures.length ? 'warning' : 'success'"
        :closable="false"
        :title="`共解析 ${importResult.total} 行，成功入库 ${importResult.created} 辆，失败 ${importResult.failures.length} 行`"
      />
      <el-table v-if="importResult.failures.length" :data="importResult.failures" max-height="220" class="mt-2">
        <el-table-column prop="rowNo" label="行号" width="75" />
        <el-table-column prop="plateNo" label="车牌号" width="110" />
        <el-table-column prop="reason" label="失败原因" />
      </el-table>
    </div>
    <template #footer>
      <el-button type="primary" :loading="saving" :disabled="!importFile" @click="submitImport"
        >开始导入</el-button
      >
    </template>
  </Dialog>

  <Dialog v-model="qrOpen" title="车辆专属二维码" width="400px">
    <div v-if="qrData" class="flex flex-col items-center gap-2 py-2">
      <Qrcode :text="qrData.qrContent" :width="220" />
      <div class="text-base font-semibold">{{ qrData.plateNo }}</div>
      <div class="text-xs text-gray-500">门店：{{ qrData.storeName }} ｜ VIN：{{ qrData.maskedVin }}</div>
      <div class="text-xs text-gray-400 break-all">{{ qrData.qrContent }}</div>
    </div>
  </Dialog>

  <Dialog v-model="gpsBindOpen" title="绑定车辆 GPS 设备" width="480px">
    <el-form label-width="115px">
      <el-form-item label="目标车辆">
        <el-input :model-value="`${gpsBindForm.plateNo} (ID:${gpsBindForm.vehicleId})`" disabled />
      </el-form-item>
      <el-form-item label="物联账号 ID" required>
        <el-input-number v-model="gpsBindForm.providerAccountId" :min="1" :precision="0" class="!w-full" />
      </el-form-item>
      <el-form-item label="设备序列号" required>
        <el-input v-model.trim="gpsBindForm.serialNo" maxlength="96" placeholder="GPS/T-BOX 序列号" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button type="primary" :loading="saving" @click="submitBindGps">确认绑定</el-button>
    </template>
  </Dialog>

  <Dialog v-model="locationOpen" title="上报 / 校准车辆实时定位" width="460px">
    <el-form label-width="95px">
      <el-form-item label="车辆">
        <el-input :model-value="`${locationForm.plateNo} (ID:${locationForm.vehicleId})`" disabled />
      </el-form-item>
      <el-form-item label="纬度" required>
        <el-input-number v-model="locationForm.latitude" :min="-90" :max="90" :precision="6" :controls="false" class="!w-full" />
      </el-form-item>
      <el-form-item label="经度" required>
        <el-input-number v-model="locationForm.longitude" :min="-180" :max="180" :precision="6" :controls="false" class="!w-full" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button type="primary" :loading="saving" @click="submitLocation">更新定位</el-button>
    </template>
  </Dialog>
</template>

<script setup lang="ts">
import { Qrcode } from '@/components/Qrcode'
import { getStorePage, type Store } from '@/api/haiyu/store'
import {
  bindVehicleGps,
  deleteVehicleDoc,
  downloadVehicleImportTemplate,
  getVehicleDocs,
  getVehicleGpsList,
  getVehicleQrCode,
  importVehiclesExcel,
  reportVehicleLocation,
  saveVehicleDoc,
  unbindVehicleGps,
  type VehicleDocItem,
  type VehicleGpsItem,
  type VehicleImportResult,
  type VehicleQrCode
} from '@/api/haiyu/fleet'
import { checkPermi } from '@/utils/permission'
import download from '@/utils/download'
import { formatUtcToLocal } from '@/utils/haiyuTime'

defineOptions({ name: 'HaiyuFleetAsset' })

const message = useMessage()
const canEdit = computed(
  () => checkPermi(['haiyu:operations:fleet']) && checkPermi(['rental:fleet:create'])
)
const stores = ref<Store[]>([])
const storeId = ref<number>()
const tab = ref<'docs' | 'gps'>('docs')
const expiringDays = ref<number>()
const busy = ref(false)
const saving = ref(false)
const docs = ref<VehicleDocItem[]>([])
const gpsList = ref<VehicleGpsItem[]>([])

const docOpen = ref(false)
const docForm = reactive({
  id: undefined as number | undefined,
  vehicleId: undefined as number | undefined,
  docType: 1,
  docNo: '',
  issuedDate: '',
  expireDate: '',
  status: 1
})

const importOpen = ref(false)
const importFile = ref<File | null>(null)
const importResult = ref<VehicleImportResult>()

const qrOpen = ref(false)
const qrData = ref<VehicleQrCode>()

const gpsBindOpen = ref(false)
const gpsBindForm = reactive({
  vehicleId: 0,
  plateNo: '',
  providerAccountId: undefined as number | undefined,
  serialNo: ''
})

const locationOpen = ref(false)
const locationForm = reactive({
  vehicleId: 0,
  plateNo: '',
  latitude: undefined as number | undefined,
  longitude: undefined as number | undefined
})

function docTypeLabel(type: number) {
  return ['', '行驶证', '保险保单', '年检合格证', '营运证'][type] || `类型 ${type}`
}

async function refresh() {
  if (!storeId.value || busy.value) return
  busy.value = true
  try {
    if (tab.value === 'docs') {
      docs.value = await getVehicleDocs({
        storeId: storeId.value,
        expiringDays: expiringDays.value
      })
    } else {
      gpsList.value = await getVehicleGpsList(storeId.value)
    }
  } finally {
    busy.value = false
  }
}

function openDocForm(row?: VehicleDocItem) {
  docForm.id = row?.id
  docForm.vehicleId = row?.vehicleId
  docForm.docType = row?.docType ?? 1
  docForm.docNo = row?.docNo ?? ''
  docForm.issuedDate = row?.issuedDate ?? ''
  docForm.expireDate = row?.expireDate ?? ''
  docForm.status = row?.status ?? 1
  docOpen.value = true
}

async function submitDoc() {
  if (!storeId.value || !docForm.vehicleId || !docForm.expireDate) {
    return message.warning('请填写车辆 ID 与证照到期日期')
  }
  saving.value = true
  try {
    await saveVehicleDoc({
      id: docForm.id,
      storeId: storeId.value,
      vehicleId: docForm.vehicleId,
      docType: docForm.docType,
      docNo: docForm.docNo || undefined,
      issuedDate: docForm.issuedDate || undefined,
      expireDate: docForm.expireDate,
      status: docForm.status
    })
    docOpen.value = false
    message.success('车辆证照已保存')
    await refresh()
  } finally {
    saving.value = false
  }
}

async function removeDoc(row: VehicleDocItem) {
  if (!storeId.value) return
  await message.confirm(`确认删除 ${row.plateNo} 的${docTypeLabel(row.docType)}记录？`)
  await deleteVehicleDoc({ storeId: storeId.value, id: row.id })
  message.success('已删除')
  await refresh()
}

function openImport() {
  importFile.value = null
  importResult.value = undefined
  importOpen.value = true
}

function onImportFile(e: Event) {
  const input = e.target as HTMLInputElement
  importFile.value = input.files?.[0] || null
}

async function downloadTemplate() {
  const blob = await downloadVehicleImportTemplate()
  download.excel(blob, '车辆批量导入模板.xlsx')
}

async function submitImport() {
  if (!storeId.value || !importFile.value) return
  saving.value = true
  try {
    importResult.value = await importVehiclesExcel(storeId.value, importFile.value)
    if (importResult.value.created > 0) await refresh()
  } finally {
    saving.value = false
  }
}

async function openQr(vehicleId: number) {
  if (!storeId.value) return
  qrData.value = await getVehicleQrCode({ storeId: storeId.value, vehicleId })
  qrOpen.value = true
}

function openBindGps(row: VehicleGpsItem) {
  gpsBindForm.vehicleId = row.vehicleId
  gpsBindForm.plateNo = row.plateNo
  gpsBindForm.providerAccountId = row.providerAccountId ?? undefined
  gpsBindForm.serialNo = row.serialNo ?? ''
  gpsBindOpen.value = true
}

async function submitBindGps() {
  if (!storeId.value || !gpsBindForm.providerAccountId || !gpsBindForm.serialNo.trim()) {
    return message.warning('请填写物联账号 ID 与设备序列号')
  }
  saving.value = true
  try {
    await bindVehicleGps({
      storeId: storeId.value,
      vehicleId: gpsBindForm.vehicleId,
      providerAccountId: gpsBindForm.providerAccountId,
      serialNo: gpsBindForm.serialNo.trim()
    })
    gpsBindOpen.value = false
    message.success('GPS 设备已绑定')
    await refresh()
  } finally {
    saving.value = false
  }
}

async function doUnbindGps(row: VehicleGpsItem) {
  if (!storeId.value) return
  await message.confirm(`确认解绑车辆 ${row.plateNo} 的 GPS 设备 ${row.serialNo}？`)
  await unbindVehicleGps({ storeId: storeId.value, vehicleId: row.vehicleId })
  message.success('已解绑')
  await refresh()
}

function openLocation(row: VehicleGpsItem) {
  locationForm.vehicleId = row.vehicleId
  locationForm.plateNo = row.plateNo
  locationForm.latitude = row.latitude ?? undefined
  locationForm.longitude = row.longitude ?? undefined
  locationOpen.value = true
}

async function submitLocation() {
  if (!storeId.value || locationForm.latitude == null || locationForm.longitude == null) {
    return message.warning('请填写完整的经纬度')
  }
  saving.value = true
  try {
    await reportVehicleLocation({
      storeId: storeId.value,
      vehicleId: locationForm.vehicleId,
      latitude: locationForm.latitude,
      longitude: locationForm.longitude,
      locationStatus: 1
    })
    locationOpen.value = false
    message.success('车辆实时定位已更新')
    await refresh()
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  const page = await getStorePage({ pageNo: 1, pageSize: 100 })
  stores.value = page.list
  storeId.value = stores.value[0]?.id
  await refresh()
})
</script>
