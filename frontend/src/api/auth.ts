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

/**
 * 上传当前登录人的头像。
 *
 * <h3>与普通 JSON 请求的三个区别</h3>
 * <table border="1">
 *   <tr><th></th><th>普通请求</th><th>文件上传</th></tr>
 *   <tr><td>Content-Type</td><td>{@code application/json}</td>
 *       <td>{@code multipart/form-data; boundary=...}</td></tr>
 *   <tr><td>请求体</td><td>JSON 字符串</td><td>{@code FormData} 对象</td></tr>
 *   <tr><td>字段名</td><td>任意</td><td><b>必须与后端 {@code @RequestPart} 一致</b></td></tr>
 * </table>
 *
 * <h3>为什么不能手动设 Content-Type</h3>
 * <p>{@code multipart/form-data} 需要一个 {@code boundary} 分隔符，浏览器生成
 * {@code FormData} 时会自动算出来。手动写死 {@code 'multipart/form-data'}
 * 会丢掉 boundary，后端解析直接失败。</p>
 *
 * <p>所以这里<b>显式把 Content-Type 设为 undefined</b>：让 axios 交给浏览器处理，
 * 浏览器会补上带 boundary 的完整值。</p>
 *
 * <h3>字段名为什么是 {@code file}</h3>
 * <p>后端 {@code @RequestPart("file")} 写死了这个名字。不一致时后端收不到文件，
 * 会返回 400「请选择要上传的文件」。</p>
 *
 * @param file 用户选择的图片文件
 * @returns 新的头像相对路径
 */
export function uploadAvatar(file: File) {
  const formData = new FormData()
  formData.append('file', file)

  return request<string>({
    // 后端实际路径：SysUserAdminController 的 /system/users/me/avatar
    // 用 me 而不是 {id}：userId 从 SecurityContext 取，前端无法指定改谁的头像
    url: '/system/users/me/avatar',
    method: 'post',
    data: formData,
    // 关键：让浏览器自动设置带 boundary 的 Content-Type
    headers: { 'Content-Type': undefined },
  })
}
