import request from '@/config/axios'

interface Branch {
  name: string
  active: boolean
  date: string
  available?: number | null
  orders?: number | null
  pickup?: number | null
  returns?: number | null
  preparation?: number | null
  tickets?: number | null
}
export interface Overview {
  fleet: boolean
  available: boolean
  orders: boolean
  tickets: boolean
  branches: Branch[]
}
export const getOverview = () => request.get<Overview>({ url: '/haiyu/operations/workspace' })
