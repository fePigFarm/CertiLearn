/**
 * 认证相关的数据结构。
 *
 * <h3>为什么类型单独抽出来</h3>
 * <p>项目的 boundaries 规则禁止 store 依赖 api。但 store 需要知道「用户信息长什么样」，
 * 而那个类型定义在 {@code api/auth.ts} 里。</p>
 *
 * <p>解法：把纯类型（无运行时代码）抽到独立文件，api 和 store 都从这里引用。
 * 类型文件没有运行时依赖，不会破坏分层——它只是「契约的声明」。</p>
 *
 * <p>为什么放在 {@code types/} 而不是 {@code utils/}：{@code utils} 是函数集合，
 * 这里是纯声明。分开后语义更清晰，也让 boundaries 的 element 归类更准确
 * （{@code types/} 未登记为 element，视为 unknown，不参与依赖检查）。</p>
 */

/** 验证码。{@code imageBase64} 不含 data URI 前缀，前端需自己拼 */
export interface CaptchaVO {
  /** 验证码标识，注册时原样回传 */
  captchaKey: string
  /** PNG 图片的 base64，用于 {@code <img :src="...">} */
  imageBase64: string
}

/** 登录请求 */
export interface LoginParams {
  username: string
  password: string
}

/** 登录响应 */
export interface LoginVO {
  /** JWT，后续请求放在 Authorization 头 */
  token: string
  /** 有效期（秒） */
  expiresIn: number
  /** 用户ID，字符串形式 */
  userId: string
  username: string
  nickname: string
  /**
   * 头像相对路径，如 avatar/2026/12/xxx.png。
   *
   * <p>登录时一并返回，前端无需再调 /auth/me 才能显示头像。
   * 为 null 表示未设置头像，显示默认头像（昵称首字母）。</p>
   */
  avatar: string | null
  /** 权限码列表，用于控制按钮和菜单显隐 */
  permissions: string[]
}

/** 注册请求 */
export interface RegisterParams {
  username: string
  password: string
  nickname?: string
  captchaKey: string
  captchaCode: string
}

/** 当前登录者信息 */
export interface MeVO {
  /** 雪花ID，字符串形式 */
  userId: string
  username: string
  nickname: string
  /**
   * 头像相对路径，如 avatar/2026/12/xxx.png。
   *
   * <p>不是完整 URL：后端存的是相对路径，前端用 {@code toFileUrl()} 拼成可访问地址。
   * 为 null 表示未设置头像，应显示默认头像。</p>
   */
  avatar: string | null
  permissions: string[]
}
