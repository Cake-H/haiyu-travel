import request from '@/config/axios'

export interface StoreTicketItem {
  id: number
  ticketNo: string
  customerId: number
  orderId?: number | null
  assigneeStaffId?: number | null
  ticketType: number
  sourceType: number
  priority: number
  subject: string
  description: string
  deadlineAt?: string | null
  closedAt?: string | null
  status: number
  gmtCreate: string
}

export interface StoreViolationItem {
  id: number
  violationNo: string
  externalRef?: string | null
  vehicleId: number
  plateNo: string
  orderId?: number | null
  customerId?: number | null
  occurredAt: string
  deadlineAt?: string | null
  locationDescription: string
  violationDescription: string
  evidenceFileId?: number | null
  fineCent: number
  deductCent: number
  status: number
  gmtCreate: string
}

export interface StoreIncidentItem {
  id: number
  incidentNo: string
  orderId: number
  vehicleId: number
  customerId: number
  incidentType: number
  assigneeStaffId?: number | null
  occurredAt: string
  deadlineAt?: string | null
  closedAt?: string | null
  liabilityNote?: string | null
  chargeCent: number
  description: string
  status: number
  gmtCreate: string
}

export const getStoreTickets = (params: { storeId: number; status?: number; after?: number }) =>
  request.get<StoreTicketItem[]>({ url: '/haiyu/operations/tickets', params })

export const processStoreTicket = (data: {
  storeId: number
  id: number
  status: number
  assigneeStaffId?: number
}) => request.post<boolean>({ url: '/haiyu/operations/tickets/process', data })

export const getStoreViolations = (params: { storeId: number; status?: number; after?: number }) =>
  request.get<StoreViolationItem[]>({ url: '/haiyu/operations/violations', params })

export const createStoreViolation = (data: {
  storeId: number
  vehicleId: number
  orderId?: number
  externalRef?: string
  occurredAt: string
  deadlineAt?: string
  locationDescription: string
  violationDescription: string
  evidenceFileId?: number
  fineCent: number
}) => request.post<boolean>({ url: '/haiyu/operations/violations/create', data })

export const updateStoreViolationStatus = (data: {
  storeId: number
  id: number
  status: number
  orderId?: number
}) => request.post<boolean>({ url: '/haiyu/operations/violations/status', data })

export const getStoreIncidents = (params: { storeId: number; status?: number; after?: number }) =>
  request.get<StoreIncidentItem[]>({ url: '/haiyu/operations/incidents', params })
