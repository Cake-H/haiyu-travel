<template>
  <doc-alert title="服务监控" url="https://doc.iocoder.cn/server-monitor/" />

  <ContentWrap :bodyStyle="{ padding: '0px' }" class="!mb-0">
    <IFrame v-if="src" :src="src" />
    <el-empty
      v-else-if="!loading"
      description="请先在参数配置中设置服务监控地址（url.skywalking）"
    />
  </ContentWrap>
</template>
<script lang="ts" setup>
import * as ConfigApi from '@/api/infra/config'

defineOptions({ name: 'InfraSkyWalking' })

const loading = ref(true) // 是否加载中
const src = ref('')

/** 初始化 */
onMounted(async () => {
  try {
    const data = await ConfigApi.getConfigKey('url.skywalking')
    if (
      data &&
      data.length > 0 &&
      !/^https?:\/\/skywalking\.shop\.iocoder\.cn(?:\/|$)/i.test(data)
    ) {
      src.value = data
    }
  } finally {
    loading.value = false
  }
})
</script>
