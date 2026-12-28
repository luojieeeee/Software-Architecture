import http from './http'

const base = '/api/v1/auth'
export const sendPhoneCode = (phone, purpose) => purpose === 'VERIFY'
  ? http.post(base + '/phone-verification/code', { phone, purpose })
  : http.post(base + '/phone-code', { phone, purpose }, { skipAuth: true })
export const verifyPhone = proof => http.post(base + '/phone-verification', proof)
export const phoneVerified = () => http.get(base + '/phone-verification')
export const resetPassword = data => http.post(base + '/password-reset', data, { skipAuth: true })
export const demoMessage = id => http.get(base + '/demo-inbox/' + encodeURIComponent(id))
