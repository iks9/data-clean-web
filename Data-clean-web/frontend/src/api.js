import axios from 'axios'

const API_BASE = '/api'

const http = axios.create({
  baseURL: API_BASE,
  timeout: 30000
})

http.interceptors.request.use((config) => {
  const username = localStorage.getItem('lastUsername')
  if (username) {
    config.headers['X-User'] = username
  }
  const token = localStorage.getItem('authToken')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use((response) => {
  const body = response.data
  if (response.config?.responseType === 'blob') {
    return body
  }
  if (body && body.code && body.code !== 200) {
    const err = new Error(body.message || '请求失败')
    err.errorCode = body.errorCode
    err.statusCode = body.code
    return Promise.reject(err)
  }
  return body.data
}, (error) => {
  if (error.code === 'ECONNABORTED') {
    return Promise.reject(new Error('请求超时，请检查后端服务是否正常运行'))
  }
  if (!error.response) {
    return Promise.reject(new Error('无法连接后端服务，请确认 SpringBoot 已启动'))
  }
  const err = new Error(error.response.data?.message || '服务异常，请稍后重试')
  err.errorCode = error.response.data?.errorCode
  err.statusCode = error.response.status
  return Promise.reject(err)
})

export const api = {
  login: (payload) => http.post('/auth/login', payload),
  register: (payload) => http.post('/auth/register', payload),
  currentAccount: () => http.get('/account/me'),
  accountRoles: () => http.get('/account/roles'),
  accountUsers: () => http.get('/account/users'),
  updateAccount: (payload) => http.put('/account/me', payload),
  updateUserProfile: (id, payload) => http.put(`/account/users/${id}`, payload),
  updateAccountRole: (id, payload) => http.put(`/account/users/${id}/role`, payload),
  changePassword: (payload) => http.put('/account/password', payload),
  dashboard: () => http.get('/dashboard'),
  health: () => http.get('/system/health'),
  recalculateStats: () => http.post('/system/recalculate'),
  files: (keyword = '') => http.get('/files', { params: keyword ? { keyword } : {} }),
  deleteFile: (id) => http.delete(`/files/${id}`),
  batchDeleteFiles: (ids) => http.delete('/files/batch', { data: ids }),
  upload: (formData) => http.post('/files/upload', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  }),
  uploadBatch: (formData) => http.post('/files/upload/batch', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  }),
  preview: (id, page = 1, size = 10, filters = {}) => http.get(`/files/${id}/preview`, { params: { page, size, ...filters } }),
  updateRow: (id, rowIndex, payload) => http.patch(`/files/${id}/rows/${rowIndex}`, payload),
  profile: (id) => http.get(`/files/${id}/profile`),
  clean: (id, payload) => http.post(`/files/${id}/clean`, payload),
  cleanAsync: (id, payload) => http.post(`/files/${id}/clean/async`, payload),
  cleanPreview: (id, payload, size = 20) => http.post(`/files/${id}/clean/preview`, payload, { params: { size } }),
  applyFieldOperations: (id, payload) => http.post(`/files/${id}/fields`, payload),
  fileVersions: (id) => http.get(`/files/${id}/versions`),
  restoreFileVersion: (id, versionId) => http.post(`/files/${id}/versions/${versionId}/restore`),
  cleanTemplates: () => http.get('/clean/templates'),
  saveCleanTemplate: (payload) => http.post('/clean/templates', payload),
  deleteCleanTemplate: (id) => http.delete(`/clean/templates/${id}`),
  cleanRuleFlows: () => http.get('/clean/rule-flows'),
  saveCleanRuleFlow: (payload) => http.post('/clean/rule-flows', payload),
  deleteCleanRuleFlow: (id) => http.delete(`/clean/rule-flows/${id}`),
  analysis: (id, params) => http.get(`/files/${id}/analysis`, { params }),
  report: (id) => http.get(`/files/${id}/report`),
  tasks: () => http.get('/tasks'),
  task: (id) => http.get(`/tasks/${id}`),
  taskDownload: (id) => http.get(`/tasks/${id}/download`, { responseType: 'blob' }),
  taskDownloadUrl: (id) => `${API_BASE}/tasks/${id}/download`,
  exportAsync: (id, format = 'csv') => http.post(`/files/${id}/export/async`, null, { params: { format } }),
  batchExportAsync: (ids) => http.post('/files/export/batch/async', ids),
  exportUrl: (id) => `${API_BASE}/files/${id}/export`,
  exportExcelUrl: (id) => `${API_BASE}/files/${id}/export/excel`,
  batchExportUrl: (ids) => `${API_BASE}/files/export/batch?${ids.map(id => `ids=${encodeURIComponent(id)}`).join('&')}`,
  cleanIssuesExport: (id) => http.get(`/files/${id}/clean/issues/export`, { responseType: 'blob' }),
  cleanIssuesExportUrl: (id) => `${API_BASE}/files/${id}/clean/issues/export`,
  analysisSnapshots: (id) => http.get(`/files/${id}/analysis/snapshots`),
  reportExportUrl: (id) => `${API_BASE}/files/${id}/report/export`
}
