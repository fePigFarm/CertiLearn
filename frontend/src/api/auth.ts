import { request } from './request'
import type { CaptchaVO, LoginParams, LoginVO, MeVO, RegisterParams } from '@/types/auth'

/**
 * 认证相关接口。
 *
 * <h3>五个接口的分工</h3>
 * <table border="1">
 *   <caption>调用时机</caption>
 *   <tr><th>接口</th><th>何时调</th><th>需要 token</th></tr>
 *   <tr><td>{@code getCaptcha}</td><td>打开注册页 / 点「换一张」</td><td>否</td></tr>
 *   <tr><td>{@code register}</td><td>提交注册表单</td><td>否</td></tr>
 *   <tr><td>{@code login}</td><td>提交登录表单</td><td>否</td></tr>
 *   <tr><td>{@code fetchMe}</td><td>页面刷新后验 token</td><td>是</td></tr>
 *   <tr><td>{@code logout}</td><td>点「退出登录」</td><td>是</td></tr>
 * </table>
 *
 * <h3>类型定义为什么不在本文件</h3>
 * <p>抽到了 {@code @/types/auth}。因为 store 也需要这些类型，而 boundaries 规则
 * 禁止 store 依赖 api——把类型放独立文件后，两边都能引用且不破坏分层。</p>
 *
 * <h3>字段类型注意</h3>
 * <p>{@code userId} 后端标了 {@code @JsonLongToString}，实际传输是字符串。
 * 这里必须声明为 {@code string}，否则会写出 {@code userId === 1} 这种永远为 false 的判断。</p>
 */

/** 获取图形验证码 */
export function getCaptcha() {
  return request<CaptchaVO>({
    url: '/auth/captcha',
    method: 'get',
  })
}

/** 登录，成功返回 token */
export function login(data: LoginParams) {
  return request<LoginVO>({
    url: '/auth/login',
    method: 'post',
    data,
  })
}

/**
 * 注册。
 *
 * <p>后端返回 {@code data: null}——注册只建账号，不签发 token。
 * 前端应跳转到登录页，让用户自己再输入一次密码，确认记住了。</p>
 */
export function register(data: RegisterParams) {
  return request<void>({
    url: '/auth/register',
    method: 'post',
    data,
  })
}

/**
 * 获取当前登录者信息。
 *
 * <p>页面刷新后调用：成功说明 token 仍有效，可直接进首页；
 * 失败（401）说明已失效，拦截器会清 token 并跳登录页。</p>
 */
export function fetchMe() {
  return request<MeVO>({
    url: '/auth/me',
    method: 'get',
  })
}

/**
 * 登出。
 *
 * <p>后端会删除 Redis 会话，使 token 立即失效。
 * 前端同时需要清掉本地存的 token。</p>
 */
export function logout() {
  return request<void>({
    url: '/auth/logout',
    method: 'post',
  })
}
