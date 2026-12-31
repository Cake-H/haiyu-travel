import request from '@/config/axios'

export interface DepositTask {
  id: number
  orderId: number
  number: string
  amount: number
  kind: number
  source: number
  status: number
  dispute?: string | null
  disputeStatus?: number | null
  applicant: number
}

export interface DepositChargeReq {
  storeId: number
  orderId: number
  kind: 1 | 2
  sourceId: number
  fileId: number
  reason: string
}

export interface DepositReleaseReq {
  storeId: number
  orderId: number
  reason: string
}

export interface DepositReviewReq {
  storeId: number
  orderId: number
  actionId: number
  reason: string
}

export interface ReconciliationSummary {
  batchId: number
  imported: number
  differences: number
}

export interface ReconciliationWork {
  id: number
  storeId?: number | null
  assignee?: number | null
  status: number
  kind: number
  amount: number
  trade?: string | null
  number?: string | null
  resolution?: string | null
  ledger?: number | null
  platform?: number | null
  provider: number
  bank?: number | null
  currency?: string | null
  batchId: number
  rowNo: number
  accountId: number
  day: string
  billType: number
  lineNo?: number | null
  evidenceId?: number | null
  latestOrder?: string | null
  latestProvider?: number | null
  latestBank?: number | null
  latestCurrency?: string | null
  latePlatform?: number | null
  latestProviderDifference?: number | string | null
  latestBankDifference?: number | string | null
}

export const getDepositList = (params: { storeId: number; after?: number }) =>
  request.get<DepositTask[]>({ url: '/haiyu/finance/deposit/list', params })

export const requestDepositCharge = (data: DepositChargeReq) =>
  request.post<number>({ url: '/haiyu/finance/deposit/request', data })

export const releaseViolationDeposit = (data: DepositReleaseReq) =>
  request.post<number>({ url: '/haiyu/finance/deposit/release', data })

export const firstApproveDeposit = (data: DepositReviewReq) =>
  request.post<boolean>({ url: '/haiyu/finance/deposit/first', data })

export const financeApproveDeposit = (data: DepositReviewReq) =>
  request.post<boolean>({ url: '/haiyu/finance/deposit/finance', data })

export const cancelDepositCharge = (data: DepositReviewReq) =>
  request.post<boolean>({ url: '/haiyu/finance/deposit/cancel', data })

export const upholdDepositDispute = (data: DepositReviewReq) =>
  request.post<boolean>({ url: '/haiyu/finance/deposit/uphold', data })

export const importReconciliationBill = (formData: FormData) =>
  request.upload<ReconciliationSummary>({
    url: '/haiyu/finance/reconciliation/import',
    data: formData
  })

export const getReconciliationList = (params: {
  after?: number
  batchId?: number
  storeId?: number
}) => request.get<ReconciliationWork[]>({ url: '/haiyu/finance/reconciliation/list', params })

export const proposeReconciliation = (data: { id: number; reason: string }) =>
  request.post<boolean>({ url: '/haiyu/finance/reconciliation/propose', data })

export const resolveReconciliation = (data: { id: number; reason: string }) =>
  request.post<boolean>({ url: '/haiyu/finance/reconciliation/resolve', data })

export const supplementReconciliation = (formData: FormData) =>
  request.upload<ReconciliationSummary>({
    url: '/haiyu/finance/reconciliation/supplement',
    data: formData
  })
