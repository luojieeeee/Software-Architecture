import http from './http'

const base = '/api/v1/operations'
export const inbox = (before, silent = false) => http.get(base + '/notices', { params: { before }, silent })
export const unreadNotices = () => http.get(base + '/notices/unread', { silent: true })
export const readNotice = id => http.post(base + '/notices/' + id + '/read')
export const operationStores = () => http.get(base + '/stores')
export const listClosures = storeId => http.get(base + '/closures', { params: { storeId } })
export const previewClosure = data => http.post(base + '/closures/preview', data)
export const addClosure = data => http.post(base + '/closures', data)
export const closureImpact = (storeId, id) => http.get(base + '/closures/' + id + '/impact', { params: { storeId } })
export const revokeClosure = (storeId, id) => http.post(base + '/closures/' + id + '/revoke', null, { params: { storeId } })
export const shiftHistory = storeId => http.get(base + '/shifts', { params: { storeId } })
export const shiftPreview = params => http.get(base + '/shifts/preview', { params })
export const closeShift = (storeId, data) => http.post(base + '/shifts', data, { params: { storeId } })
export const exportShift = params => http.get(base + '/shifts/export', { params, responseType: 'blob' })
