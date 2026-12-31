<template>
  <main class="workspace">
    <header class="welcome">
      <h1>{{ user.getUser.nickname || '您好' }}，欢迎回来</h1>
      <p>{{ app.getTitle }}</p>
      <div v-if="data" class="stats">
        <div
          ><span>运营门店</span
          ><strong>{{ data.branches.filter((b) => b.active).length }}</strong></div
        >
        <div v-if="data.available"
          ><span>可租车辆</span><strong>{{ sum('available') }}</strong></div
        >
        <div v-if="data.orders"
          ><span>今日订单</span><strong>{{ sum('orders') }}</strong></div
        >
      </div>
      <el-button v-else-if="failed" type="primary" link @click="refresh"
        >经营数据加载失败，点击重试</el-button
      >
      <p v-else-if="visitingTenantId" class="text-sm text-amber-600">
        当前处于平台只读代访视图（目标租户 #{{ visitingTenantId }}），经营工作台已自动隔离。
      </p>
      <p v-else>{{ loading ? '正在获取经营数据…' : today }}</p>
    </header>
    <section :class="{ split: tasks.length }">
      <el-card shadow="never">
        <template #header
          ><div class="caption"
            >快捷操作
            <el-input
              v-if="links.length"
              v-model="filter"
              placeholder="搜索功能"
              size="small"
              clearable
              aria-label="搜索功能"
              ><template #prefix><Icon icon="ep:search" /></template
            ></el-input> </div
        ></template>
        <div class="entries">
          <router-link
            v-for="(entry, i) in entries"
            :key="entry.path"
            :to="entry.path"
            class="entry"
          >
            <Icon
              :icon="entry.icon"
              :size="25"
              :color="'var(--el-color-' + colors[i % colors.length] + ')'"
            />{{ entry.title }}
          </router-link>
        </div>
        <el-button
          v-if="links.length > 6 && !filter.trim()"
          type="primary"
          link
          @click="expanded = !expanded"
          >{{ expanded ? '收起' : '全部功能' }}</el-button
        >
        <el-empty
          v-if="!entries.length"
          :description="links.length ? '没有匹配的功能' : '暂无已授权的业务入口'"
        />
      </el-card>
      <el-card v-if="tasks.length" shadow="never" class="todo">
        <template #header
          ><div class="caption"
            >待办事项<el-button
              text
              circle
              aria-label="刷新经营数据"
              :loading="loading"
              @click="refresh"
              ><Icon icon="ep:refresh" /></el-button></div
        ></template>
        <button v-for="item in tasks" :key="item.key" class="task" @click="selected = item.key">
          <i :style="{ background: 'var(--el-color-' + item.color + ')' }"></i>{{ item.title
          }}<b>{{ sum(item.key) }}</b
          ><Icon icon="ep:arrow-right" :size="14" />
        </button>
      </el-card>
    </section>
    <el-card v-if="data" shadow="never">
      <template #header
        ><div class="caption"
          >门店运营概览
          <el-button v-if="data.branches.length > 5" link type="primary" @click="all = !all"
            >{{ all ? '收起' : '查看全部'
            }}<Icon :icon="all ? 'ep:arrow-up' : 'ep:arrow-right'" :size="14"
          /></el-button> </div
      ></template>
      <el-table
        stripe
        :data="data.branches.slice(0, all ? undefined : 5)"
        empty-text="当前权限范围内暂无门店"
      >
        <el-table-column prop="name" label="门店名称" min-width="170" show-overflow-tooltip />
        <el-table-column label="营业状态" width="104"
          ><template #default="{ row }"
            ><el-tag :type="row.active ? 'success' : 'info'">{{
              row.active ? '营业中' : '已停用'
            }}</el-tag></template
          ></el-table-column
        >
        <el-table-column
          v-if="data.available"
          label="可租车辆"
          prop="available"
          min-width="100"
          align="center"
        />
        <el-table-column
          v-if="data.orders"
          label="今日订单"
          prop="orders"
          min-width="100"
          align="center"
        />
        <el-table-column
          v-for="item in tasks"
          :key="item.key"
          :label="item.title"
          :prop="item.key"
          min-width="110"
          align="center"
        />
      </el-table>
      <small>按门店当地日期统计，今日订单含已取消订单。每分钟更新。</small>
    </el-card>
    <el-dialog
      v-if="current"
      :model-value="true"
      :title="current.title + ' · 按门店查看'"
      width="540px"
      @close="selected = undefined"
    >
      <el-table :data="details" stripe max-height="420" empty-text="暂无此项待办">
        <el-table-column label="门店名称" prop="name" min-width="128" />
        <el-table-column label="当地日期" prop="date" width="112" />
        <el-table-column label="数量" :prop="current.key" width="74" align="right" />
      </el-table>
    </el-dialog>
  </main>
</template>
<script setup lang="ts">
import { getOverview, type Overview } from '@/api/haiyu/workspace'
import { getTenantId, getVisitTenantId, getAccessToken } from '@/utils/auth'
import { checkPermi } from '@/utils/permission'
import { useAppStore } from '@/store/modules/app'
import { useUserStore } from '@/store/modules/user'
import { usePermissionStore } from '@/store/modules/permission'

defineOptions({ name: 'Index' })

const app = useAppStore()
const user = useUserStore()
const permission = usePermissionStore()
const router = useRouter()
const filter = ref('')
const expanded = ref(false)
const now = ref(new Date())
const today = computed(() =>
  new Intl.DateTimeFormat('zh-CN', { dateStyle: 'full' }).format(now.value)
)
const clock = window.setInterval(() => {
  now.value = new Date()
}, 60000)
onUnmounted(() => window.clearInterval(clock))
const links = computed(() => {
  const items: { path: string; title: string; icon: string }[] = []
  const visit = (routes: AppRouteRecordRaw[], parent: string) => {
    for (const route of routes) {
      if (route.meta?.hidden || route.path.includes(':') || /^(https?:|\/\/)/.test(route.path))
        continue
      const path = route.path.startsWith('/')
        ? route.path
        : parent.replace(/\/$/, '') + '/' + route.path
      if (route.children?.length) {
        visit(route.children, path)
      } else if (route.meta?.title && router.resolve(path).name !== '404Page') {
        items.push({
          path,
          title: String(route.meta.title),
          icon: String(route.meta.icon || 'ep:folder-opened')
        })
      }
    }
  }
  visit(permission.addRouters, '')
  const priority = (p: string) =>
    /\/haiyu\//.test(p) ? 0 : /tenant|sms|\/system\/user/.test(p) ? 1 : 2
  return items.sort((a, b) => priority(a.path) - priority(b.path))
})
const entries = computed(() => {
  const value = filter.value.trim().toLowerCase()
  return value
    ? links.value.filter((link) => link.title.toLowerCase().includes(value))
    : expanded.value
      ? links.value
      : links.value.slice(0, 6)
})

const colors = ['primary', 'success', 'warning', 'danger', 'primary', 'info']
const data = ref<Overview>()
const loading = ref(false)
const failed = ref(false)
const all = ref(false)
type Task = 'pickup' | 'returns' | 'preparation' | 'tickets'
const selected = ref<Task>()
const tasks = computed(() => {
  const items: { key: Task; title: string; color: string }[] = []
  if (data.value?.orders)
    items.push(
      { key: 'pickup', title: '今日待取车', color: 'primary' },
      { key: 'returns', title: '今日待还车', color: 'success' }
    )
  if (data.value?.fleet) items.push({ key: 'preparation', title: '车辆整备', color: 'warning' })
  if (data.value?.tickets) items.push({ key: 'tickets', title: '待处理工单', color: 'danger' })
  return items
})
const current = computed(() => tasks.value.find((t) => t.key === selected.value))
const details = computed(
  () => data.value?.branches.filter((b) => selected.value && b[selected.value]) || []
)
const sum = (key: Task | 'available' | 'orders') =>
  data.value?.branches.reduce((n, b) => n + (b[key] ?? 0), 0)
let seq = 0
let timer: number | undefined
const visitingTenantId = computed(() => getVisitTenantId())
const allowed = () => !getVisitTenantId() && checkPermi(['haiyu:store:query'])
async function refresh() {
  const request = ++seq
  const tenant = getTenantId()
  const token = getAccessToken()
  failed.value = false
  if (!allowed() || !token) {
    data.value = undefined
    loading.value = false
    return
  }
  loading.value = true
  try {
    const result = await getOverview()
    if (request === seq) data.value = Array.isArray(result?.branches) ? result : undefined
  } catch {
    if (request === seq) {
      data.value = undefined
      failed.value = true
    }
  } finally {
    if (request === seq) {
      if (tenant !== getTenantId() || token !== getAccessToken() || !allowed())
        data.value = undefined
      loading.value = false
    }
  }
}
function start() {
  if (timer !== undefined) return
  refresh()
  timer = window.setInterval(refresh, 60000)
}
function stop() {
  seq++
  window.clearInterval(timer)
  timer = undefined
  data.value = undefined
  selected.value = undefined
}
onMounted(start)
onActivated(start)
onDeactivated(stop)
onUnmounted(stop)
</script>
<style scoped lang="scss">
.workspace {
  display: grid;
  gap: 16px;
  grid-template-columns: minmax(0, 1fr);
  font-size: 14px;
  color: var(--el-text-color-primary);
}
.welcome {
  padding: 26px 32px;
  min-height: 190px;
  border-radius: 5px;
  border: 1px solid var(--el-border-color-light);
  background:
    linear-gradient(
      90deg,
      var(--el-bg-color) 5%,
      color-mix(in srgb, var(--el-bg-color) 93%, transparent) 32%,
      transparent 65%
    ),
    url('@/assets/yunxiu/silver.webp') right 59% / 73% auto no-repeat,
    var(--el-bg-color);
  h1 {
    font-size: 24px;
    font-weight: 600;
    line-height: 1.4;
    overflow-wrap: anywhere;
  }
  p {
    color: var(--el-text-color-regular);
    margin: 6px 0 18px;
  }
}
.stats {
  display: flex;
  gap: clamp(24px, 4vw, 70px);
  color: var(--el-text-color-regular);
}
strong {
  display: block;
  margin-top: 3px;
  font-size: 26px;
  color: var(--el-text-color-primary);
  font-weight: 600;
}
.split {
  display: grid;
  grid-template-columns: minmax(0, 1.65fr) minmax(280px, 1fr);
  gap: 16px;
}
.caption {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 16px;
  font-weight: 600;
  height: 26px;
}
.caption .el-input {
  width: 145px;
}
:deep(.el-card__header) {
  padding: 13px 20px;
}
.entries {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}
.entry,
.task {
  display: flex;
  align-items: center;
  gap: 10px;
  color: inherit;
  cursor: pointer;
}
.entry {
  flex-direction: column;
  justify-content: center;
  min-height: 78px;
  border-radius: 4px;
  text-align: center;
  background: var(--el-fill-color-lighter);
}
.entries + .el-button {
  margin-top: 12px;
}
.todo :deep(.el-card__body) {
  padding: 11px 20px;
}
.task {
  width: 100%;
  height: 46px;
  border: none;
  background: none;
  font: inherit;
  border-bottom: 1px solid var(--el-border-color-lighter);
}
.task:last-child {
  border: 0;
}
.task i {
  width: 7px;
  height: 7px;
  border-radius: 50%;
}
.task b {
  margin-left: auto;
  font-size: 16px;
}
.entry:hover,
.task:hover {
  color: var(--el-color-primary);
  background: var(--el-color-primary-light-9);
}
small {
  display: block;
  margin-top: 14px;
  color: var(--el-text-color-secondary);
}
@media (width < 1050px) {
  .split {
    grid-template-columns: minmax(0, 1fr);
  }
  .welcome {
    background-size:
      auto,
      65% auto,
      auto;
    background-position:
      center,
      right center,
      center;
  }
}
@media (width < 768px) {
  .welcome {
    padding: 18px;
    background-size:
      auto,
      68% auto,
      auto;
    background-position:
      center,
      right top,
      center;
  }
  .welcome h1 {
    font-size: 18px;
    max-width: 55%;
  }
  .stats {
    justify-content: space-between;
    background: var(--el-bg-color);
    padding-top: 8px;
    gap: 4px;
  }
  .entries {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
