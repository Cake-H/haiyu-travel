<template>
  <doc-alert title="GoView 大屏" url="https://doc.iocoder.cn/report/screen/" />

  <ContentWrap :bodyStyle="{ padding: '0px' }" class="!mb-0">
    <IFrame v-if="src" :src="src" />
  </ContentWrap>
</template>
<script lang="ts" setup>
import { getAccessToken, getRefreshToken, getTenantId } from '@/utils/auth'

defineOptions({ name: 'GoView' })

const src = computed(() => {
  const configured = import.meta.env.VITE_GOVIEW_URL
  if (!configured) return ''
  const url = new URL(configured, window.location.origin)
  const localHosts = ['localhost', '127.0.0.1', '[::1]']
  const isLocal = localHosts.includes(window.location.hostname) && localHosts.includes(url.hostname)
  if (url.origin !== window.location.origin && !(isLocal && url.protocol === 'http:')) return ''
  url.searchParams.set('accessToken', getAccessToken() ?? '')
  url.searchParams.set('refreshToken', getRefreshToken() ?? '')
  const tenantId = getTenantId()
  if (tenantId) url.searchParams.set('tenantId', String(tenantId))
  return url.href
})
</script>
