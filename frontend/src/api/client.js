import axios from 'axios'

const client = axios.create({
  baseURL: '/api/v1'
})

client.interceptors.request.use((config) => {
  const token = localStorage.getItem('sra_token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

client.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401 || error.response?.status === 403) {
      if (!window.location.pathname.startsWith('/login')) {
        localStorage.removeItem('sra_token')
        localStorage.removeItem('sra_user')
      }
    }
    return Promise.reject(error)
  }
)

export default client
