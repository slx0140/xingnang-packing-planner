import http from './http'

export const authApi = {
  login: (data) => http.post('/auth/login', data),
  register: (data) => http.post('/auth/register', data),
}

export const meApi = {
  get: () => http.get('/me'),
  update: (data) => http.put('/me', data),
  changePassword: (data) => http.put('/me/password', data),
}

export const userItemsApi = {
  list: (params) => http.get('/me/items', { params }),
  create: (data) => http.post('/me/items', data),
  update: (id, data) => http.put(`/me/items/${id}`, data),
  toggle: (id, enabled) => http.put(`/me/items/${id}/toggle`, { enabled }),
  remove: (id) => http.delete(`/me/items/${id}`),
}

export const dashboardApi = {
  get: () => http.get('/dashboard'),
}

export const tripsApi = {
  list: (params) => http.get('/trips', { params }),
  get: (id) => http.get(`/trips/${id}`),
  create: (data) => http.post('/trips', data),
  update: (id, data) => http.put(`/trips/${id}`, data),
  remove: (id) => http.delete(`/trips/${id}`),
  copy: (id) => http.post(`/trips/${id}/copy`),
  generate: (id) => http.post(`/trips/${id}/generate-items`),
  batchSave: (id, items) => http.post(`/trips/${id}/items/batch`, { items }),
  applyOmissions: (id, payload) => http.post(`/trips/${id}/items/apply-omissions`, payload),
  checkOmissions: (id, items) => http.post(`/trips/${id}/check-omissions`, { items }),
  items: (id, params) => http.get(`/trips/${id}/items`, { params }),
  addItem: (id, data) => http.post(`/trips/${id}/items`, data),
  summary: (id) => http.get(`/trips/${id}/summary`),
  applyTemplate: (id, templateId) => http.post(`/trips/${id}/apply-template/${templateId}`),
  saveTemplate: (id, data) => http.post(`/trips/${id}/save-template`, data),
  weather: (id) => http.get(`/trips/${id}/weather`),
  review: (id) => http.get(`/trips/${id}/review`),
}

export const tripItemsApi = {
  update: (id, data) => http.put(`/trip-items/${id}`, data),
  remove: (id) => http.delete(`/trip-items/${id}`),
  markUsed: (id, used) => http.put(`/trip-items/${id}/used`, { used }),
}

export const itemsApi = {
  list: (params) => http.get('/items', { params }),
  create: (data) => http.post('/items', data),
  update: (id, data) => http.put(`/items/${id}`, data),
  remove: (id) => http.delete(`/items/${id}`),
}

export const categoriesApi = {
  list: () => http.get('/categories'),
}

export const templatesApi = {
  list: (params) => http.get('/templates', { params }),
  detail: (id) => http.get(`/templates/${id}`),
  update: (id, data) => http.put(`/templates/${id}`, data),
  remove: (id) => http.delete(`/templates/${id}`),
}
