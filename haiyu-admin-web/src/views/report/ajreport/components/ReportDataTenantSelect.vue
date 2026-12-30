<template>
  <ContentWrap v-if="checkRole(['super_admin'])">
    <el-form inline>
      <el-form-item label="数据所属租户">
        <el-select :model-value="target" placeholder="当前平台" clearable filterable class="!w-260px"
          @change="openTenant">
          <el-option v-for="item in tenants" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
      </el-form-item>
    </el-form>
  </ContentWrap>
</template>
<script setup lang="ts">
import { getTenantList } from '@/api/system/tenant'
import { checkRole } from '@/utils/permission'

const route = useRoute()
const router = useRouter()
const target = computed(() => Number(route.query.reportDataTenant) || undefined)
const tenants = ref<{ id: number; name: string }[]>([])
onMounted(async () => {
  if (checkRole(['super_admin'])) tenants.value = await getTenantList()
})
function openTenant(id?: number) {
  const query = { ...route.query, reportDataTenant: id || undefined }
  // 重新挂载原生编辑器，避免复用上一租户的表单、列表或正在进行的请求。
  window.location.assign(router.resolve({ path: route.path, query }).href)
}
</script>
