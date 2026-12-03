import axios from 'axios'
import type { AxiosInstance, AxiosRequestConfig, AxiosResponse } from 'axios'

/**
 * 统一响应结构，与后端 `common/result/Result.java` 保持一致。
 *
 * ```
 * { "code": 200, "message": "success", "data": {} }
 * ```
 */
export interface ApiResult<T = unknown> {
  code: number
  message: string
  data: T
}

/**
 * 成功状态码。与后端 `ResultCode.SUCCESS` 对齐。
 * 后端只用 200，不使用 0，此处不做过兼容。
 */
export const SUCCESS_CODE = 200

const service: AxiosInstance = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL,
  timeout: 15000,
  headers: {
    'Content-Type': 'application/json;charset=utf-8',
  },
})

// 请求拦截器：后续在此挂载 token
service.interceptors.request.use(
  (config) => {
    return config
  },
  (error) => Promise.reject(error),
)

// 响应拦截器：统一解包 data、集中处理业务错误码
service.interceptors.response.use(
  (response: AxiosResponse<ApiResult>) => {
    const body = response.data
    // 后端统一响应体：code === 200 表示成功，其余为业务失败
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code === SUCCESS_CODE) {
        return body.data as never
      }
      return Promise.reject(new Error(body.message || '请求失败'))
    }
    // 非统一响应体（如静态资源、第三方接口），原样返回
    return response.data as never
  },
  (error) => {
    return Promise.reject(error)
  },
)

export function request<T = unknown>(config: AxiosRequestConfig): Promise<T> {
  // 响应拦截器已把 AxiosResponse 解包为业务 data，这里的类型断言用于对齐调用方预期
  return service.request(config) as unknown as Promise<T>
}

export default service
