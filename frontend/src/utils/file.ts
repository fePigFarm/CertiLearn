/**
 * 文件 URL 工具。
 *
 * <h3>为什么需要这一层</h3>
 * <p>后端返回的是相对路径 {@code avatar/2026/12/xxx.png}，不能直接给
 * {@code <img src>} 用。必须拼成完整地址才能访问。</p>
 *
 * <p>拼接逻辑集中在这里的原因：</p>
 * <ul>
 *   <li>前缀只有一个地方需要改（换域名、换存储时）</li>
 *   <li>不同页面不会各写一套，避免出现 {@code /api/files/} 和 {@code /files/} 混用</li>
 * </ul>
 *
 * <h3>为什么用相对路径而不是绝对 URL</h3>
 * <p>开发环境走 Vite 代理，生产环境走 Nginx，两者的域名不同。
 * 用相对路径 {@code /api/files/...} 两边都能工作，无需环境判断。</p>
 */

/**
 * 静态资源访问前缀。
 *
 * <p>对应后端 {@code WebMvcConfig.URL_PREFIX = "/files/**"}，
 * 叠加 {@code context-path: /api} 后是 {@code /api/files}。</p>
 *
 * <p>不要写成 {@code http://localhost:8080/api/files}：那样部署到生产就失效了。</p>
 */
const FILE_BASE = '/api/files'

/**
 * 把后端返回的相对路径转成可直接访问的 URL。
 *
 * @param relativePath 相对路径，如 {@code avatar/2026/12/xxx.png}；允许为 null
 * @returns 可访问的 URL；入参为空时返回空串（调用方据此显示默认头像）
 */
export function toFileUrl(relativePath: string | null | undefined): string {
  if (!relativePath) {
    return ''
  }
  // 去掉可能存在的开头的斜杠，避免拼出 /api/files//avatar/...
  const cleaned = relativePath.replace(/^\/+/, '')
  return `${FILE_BASE}/${cleaned}`
}
