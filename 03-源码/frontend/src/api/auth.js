import http from './http'

export function login(username, password) {
  return http.post('/api/v1/auth/login', { username, password }, { skipAuth: true })
}

export function register(details) {
  return http.post('/api/v1/auth/register-verified', details, { skipAuth: true })
}

export function me() {
  return http.get('/api/v1/auth/me')
}
