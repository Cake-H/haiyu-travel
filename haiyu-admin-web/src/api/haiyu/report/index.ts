import request from '@/config/axios'

export type BusinessReportType = 'orders' | 'payments' | 'funds'

export interface BusinessReportQuery {
  start: string
  end: string
  storeId?: number
}

export const getBusinessReport = (type: BusinessReportType, params: BusinessReportQuery) =>
  request.get<({ day: string } & Record<string, string | number>)[]>({
    url: `/haiyu/reports/${type}`,
    params
  })

export const exportBusinessReport = (type: BusinessReportType, params: BusinessReportQuery) =>
  request.download({
    url: `/haiyu/reports/${type}/export`,
    params
  })
