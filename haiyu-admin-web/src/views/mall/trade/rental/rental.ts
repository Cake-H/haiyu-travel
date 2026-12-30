import request from '@/config/axios'

export interface Car {
  id: number
  modelId: number
  modelName: string
  plateNo: string
  referencePrice: number
}

export function rental(action: string, values: Record<string, unknown>, post = false) {
  const url = '/rental/booking/' + action
  return post ? request.post({ url, data: values }) : request.get({ url, params: values })
}

export const money = (cent: number | string) => (Number(cent) / 100).toFixed(2)
