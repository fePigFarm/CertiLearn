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

/**
 * 未登录 / 令牌失效。
 *
 * <p>后端所有接口的 HTTP 状态都是 200，401 通过响应体的 `code` 表达。
 * 所以不能靠 axios 的 HTTP 错误分支判断，必须在成功分支里检查 `code`。</p>
 */
export const UNAUTHORIZED_CODE = 401

/** localStorage 中存 token 的 key。与 `stores/auth.ts` 保持一致 */
const TOKEN_KEY = 'certilearn_token'

/** 权限缓存 key。401 时要一并清除，否则旧权限会残留 */
const PERMISSIONS_KEY = 'certilearn_permissions'

const service: AxiosInstance = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL,
  timeout: 15000,
  headers: {
    'Content-Type': 'application/json;charset=utf-8',
  },
})

/**
 * 请求拦截器：自动挂上 token。
 *
 * <p>为什么直接读 localStorage 而不是 import auth store：</p>
 * <ul>
 *   <li>避免循环依赖——store 会 import api，api 再 import store 就成环了</li>
 *   <li>拦截器在 Pinia 初始化之前就可能被调用（如首屏守卫），直接读 localStorage 更可靠</li>
 * </ul>
 *
 * <p>没有 token 时不加头，让公开接口（登录、验证码）正常工作。</p>
 */
service.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem(TOKEN_KEY)
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => Promise.reject(error),
)

/**
 * 响应拦截器：统一解包 data、集中处理业务错误码。
 *
 * <p>两件事：</p>
 * <ol>
 *   <li>{@code code === 200} → 返回 {@code data}，调用方不用写 {@code res.data.data}</li>
 *   <li>{@code code === 401} → 清 token 并跳登录页</li>
 * </ol>
 *
 * <p><b>为什么 401 要在这里统一处理</b>：任何接口都可能因为 token 过期返回 401。
 * 如果每个调用方都写一遍「判断 401 → 跳登录」，漏掉一处就会出现
 * 「页面空白但不跳转」的诡异状态。</p>
 *
 * <p><b>为什么用 {@code window.location} 而不是 router</b>：
 * 拦截器不在组件上下文里，拿不到 router 实例。而且 401 意味着登录态已失效，
 * 整页重载反而是最干净的做法——所有内存状态一并清空。</p>
 */
service.interceptors.response.use(
  (response: AxiosResponse<ApiResult>) => {
    const body = response.data
    // 后端统一响应体：code === 200 表示成功，其余为业务失败
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code === SUCCESS_CODE) {
        return body.data as never
      }

      // 令牌失效：清掉本地 token 与权限缓存，整页跳到登录页
      if (body.code === UNAUTHORIZED_CODE) {
        localStorage.removeItem(TOKEN_KEY)
        localStorage.removeItem(PERMISSIONS_KEY)
        // 避免在登录页本身反复跳转
        if (!window.location.pathname.startsWith('/login')) {
          window.location.href = '/login'
        }
        return Promise.reject(new Error(body.message || '登录已过期'))
      }

      return Promise.reject(new Error(body.message || '请求失败'))
    }
    // 非统一响应体（如静态资源、第三方接口），原样返回
    return response.data as never
  },
  (error) => {
    // 网络层错误（超时、断网、5xx 等）。后端正常时不会走到这里
    return Promise.reject(error)
  },
)

export function request<T = unknown>(config: AxiosRequestConfig): Promise<T> {
  // 响应拦截器已把 AxiosResponse 解包为业务 data，这里的类型断言用于对齐调用方预期
  return service.request(config) as unknown as Promise<T>
}

export default service
