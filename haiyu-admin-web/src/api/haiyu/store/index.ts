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

export interface StoreServiceHour {
  id?: number
  serviceType: number
  weekdayNo: number
  startMinute: number
  endMinute: number
}

export interface StoreDeliveryRule {
  id?: number
  ruleCode: string
  serviceType: number
  minDistanceMeter: number
  maxDistanceMeter?: number | null
  feeCent: number
  freeOrderAmountCent?: number | null
  priority: number
  enabled: boolean
}

export const getStoreHours = (storeId: number): Promise<StoreServiceHour[]> =>
  request.get({ url: `/haiyu/store/${storeId}/hours` })

export const replaceStoreHours = (storeId: number, data: StoreServiceHour[]): Promise<boolean> =>
  request.put({ url: `/haiyu/store/${storeId}/hours`, data })

export const getStoreDeliveryRules = (storeId: number): Promise<StoreDeliveryRule[]> =>
  request.get({ url: `/haiyu/store/${storeId}/delivery-rules` })

export const saveStoreDeliveryRule = (storeId: number, data: StoreDeliveryRule): Promise<boolean> =>
  request.post({ url: `/haiyu/store/${storeId}/delivery-rules`, data })

export const deleteStoreDeliveryRule = (storeId: number, ruleId: number): Promise<boolean> =>
  request.delete({ url: `/haiyu/store/${storeId}/delivery-rules/${ruleId}` })

