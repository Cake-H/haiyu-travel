import request from '@/config/axios'

export interface CustomerBlacklistItem {
  id: number
  customerId: number
  customerNo?: string | null
  reasonCode: string
  sourceType: string
  sourceId?: number | null
  effectiveAt: string
  expireAt?: string | null
  liftedAt?: string | null
  staffId?: number | null
  reason?: string | null
  active: boolean
  gmtCreate: string
}

export interface CustomerBlacklistCreateReq {
  customerId: number
  reasonCode: string
  sourceType?: string
  sourceId?: number
  expireAt?: string
  reason: string
}

export const getBlacklistList = (params: {
  customerId?: number
  activeOnly?: boolean
  reasonCode?: string
  after?: number
}) => request.get<CustomerBlacklistItem[]>({ url: '/haiyu/customer/blacklist/list', params })

export const createBlacklist = (data: CustomerBlacklistCreateReq) =>
  request.post<boolean>({ url: '/haiyu/customer/blacklist/create', data })

export const liftBlacklist = (data: { id: number; reason: string }) =>
  request.put<boolean>({ url: '/haiyu/customer/blacklist/lift', data })
