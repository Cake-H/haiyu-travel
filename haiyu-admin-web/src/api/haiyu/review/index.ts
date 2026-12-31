import request from '@/config/axios'

export interface ReviewRow {
  id: number
  number: string
  status: number | string
  detail: string
}

export interface RentalConfigurationResp {
  rates?: string | null
  tiers?: string | null
  models: { id: number; name: string; ref?: string; terms?: string }[]
}

export interface ReviewActionReq {
  storeId?: number
  id?: number
  reason: string
  charge?: number
}

export const getReviewList = (params: { storeId: number; kind: string; after?: number }) =>
  request.get<ReviewRow[]>({ url: '/haiyu/review/list', params })

export const getChannelJobs = (params: { after?: number }) =>
  request.get<ReviewRow[]>({ url: '/haiyu/review/jobs', params })

export const getReviewPhoto = (params: { storeId: number; id: number; slot: number }) =>
  request.download({ url: '/haiyu/review/photo', params })

export const getReviewConfiguration = (storeId: number) =>
  request.get<RentalConfigurationResp>({
    url: '/haiyu/review/configuration',
    params: { storeId }
  })

export const postReviewAction = (
  action: string,
  data: ReviewActionReq,
  params?: Record<string, unknown>
) => request.post<boolean>({ url: `/haiyu/review/${action}`, data, params })

export const inspectProcessingRefund = (data: ReviewActionReq) =>
  request.post<boolean>({ url: '/haiyu/review/refund/inspect', data })

export const returnHandoverForCorrection = (data: ReviewActionReq) =>
  request.post<boolean>({ url: '/haiyu/review/handover/return', data })

export const saveReviewConfig = (kind: string, data: Record<string, unknown>) =>
  request.post<boolean>({ url: `/haiyu/review/${kind}`, data })
