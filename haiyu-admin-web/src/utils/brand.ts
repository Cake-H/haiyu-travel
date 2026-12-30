export const platformTitle = import.meta.env.VITE_APP_TITLE || '海域出行管理平台'
export const brandMark = import.meta.env.BASE_URL + 'haiyu-mark.png'

// 保留显示适配函数签名，按接口原值展示真实企业/组织/员工数据，不再硬编码替换演示 ID。
export function displayOrganization<T extends { id: number; name: string }>(item: T): T {
  return item
}

export function displayTenant<T extends { id: number; name: string; contactName?: string }>(
  tenant: T
): T {
  return tenant
}

export function displayAccount<
  T extends {
    id: number
    nickname?: string
    avatar?: string
    deptName?: string
    dept?: { id: number; name: string }
  }
>(account: T): T {
  return account
}
