import request from '@/config/axios'

export interface StoreFormData {
  orgId: number | undefined
  storeCode: string
  storeName: string
  cityCode: string
  timeZone: string
  address: string
  telephone?: string
  latitude: number | undefined
  longitude: number | undefined
  isDeliverySupported: boolean
  pickupGuide?: string
  status: number
}

export interface Store extends StoreFormData {
  id: number
}

export interface StorePageQuery extends PageParam {
  storeCode?: string
  status?: number
}

export const getStorePage = (params: StorePageQuery): Promise<{ list: Store[]; total: number }> =>
  request.get({ url: '/haiyu/store/page', params })

export const getStore = (id: number): Promise<Store> =>
  request.get({ url: '/haiyu/store/get', params: { id } })

export const createStore = (data: StoreFormData): Promise<number> =>
  request.post({ url: '/haiyu/store/create', data })

export const updateStore = (id: number, data: StoreFormData): Promise<boolean> =>
  request.put({ url: '/haiyu/store/update', params: { id }, data })
