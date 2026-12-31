import request from '@/config/axios'

export interface VehicleDocItem {
  id: number
  vehicleId: number
  plateNo: string
  vehicleCode: string
  docType: number
  docNo?: string | null
  fileId?: number | null
  issuedDate?: string | null
  expireDate?: string | null
  status: number
  daysLeft?: number | null
  alertLevel: 'EXPIRED' | 'WARNING' | 'NORMAL'
}

export interface VehicleDocSaveReq {
  id?: number
  storeId: number
  vehicleId: number
  docType: number
  docNo?: string
  fileId?: number
  issuedDate?: string
  expireDate: string
  status: number
}

export interface VehicleImportResult {
  total: number
  created: number
  failures: { rowNo: number; plateNo: string; reason: string }[]
}

export interface VehicleQrCode {
  vehicleId: number
  vehicleCode: string
  plateNo: string
  maskedVin: string
  storeId: number
  storeName: string
  qrContent: string
}

export interface VehicleGpsItem {
  vehicleId: number
  vehicleCode: string
  plateNo: string
  vehicleStatus: number
  deviceId?: number | null
  providerAccountId?: number | null
  serialNo?: string | null
  online: boolean
  lastHeartbeatAt?: string | null
  latitude?: number | null
  longitude?: number | null
  locatedAt?: string | null
  locationStatus?: number | null
}

export const getVehicleDocs = (params: {
  storeId: number
  vehicleId?: number
  expiringDays?: number
}) => request.get<VehicleDocItem[]>({ url: '/haiyu/fleet/doc/list', params })

export const saveVehicleDoc = (data: VehicleDocSaveReq) =>
  request.post<boolean>({ url: '/haiyu/fleet/doc/save', data })

export const deleteVehicleDoc = (params: { storeId: number; id: number }) =>
  request.delete<boolean>({ url: '/haiyu/fleet/doc/delete', params })

export const downloadVehicleImportTemplate = () =>
  request.download({ url: '/haiyu/fleet/vehicle/import-template' })

export const importVehiclesExcel = (storeId: number, file: File) => {
  const formData = new FormData()
  formData.append('file', file)
  return request.upload<VehicleImportResult>({
    url: `/haiyu/fleet/vehicle/import?storeId=${storeId}`,
    data: formData
  })
}

export const getVehicleQrCode = (params: { storeId: number; vehicleId: number }) =>
  request.get<VehicleQrCode>({ url: '/haiyu/fleet/vehicle/qrcode', params })

export const getVehicleGpsList = (storeId: number) =>
  request.get<VehicleGpsItem[]>({ url: '/haiyu/fleet/gps/list', params: { storeId } })

export const bindVehicleGps = (data: {
  storeId: number
  vehicleId: number
  providerAccountId: number
  serialNo: string
}) => request.post<boolean>({ url: '/haiyu/fleet/gps/bind', data })

export const unbindVehicleGps = (params: { storeId: number; vehicleId: number }) =>
  request.post<boolean>({ url: '/haiyu/fleet/gps/unbind', params })

export const reportVehicleLocation = (data: {
  storeId: number
  vehicleId: number
  latitude: number
  longitude: number
  locationStatus?: number
}) => request.post<boolean>({ url: '/haiyu/fleet/gps/location', data })
