/**
 * Prettier 配置。
 *
 * <p>只负责格式（缩进、引号、换行），不负责代码质量——代码质量交给 ESLint。
 * 两者分工：ESLint 抓「这样写会出错」，Prettier 抓「这样写不好看」。
 * 配置了 eslint-config-prettier 关闭所有与 Prettier 冲突的 ESLint 格式规则，
 * 所以不存在"两个工具互相打架"的情况。</p>
 */
export default {
  // 单引号，与现有代码一致
  singleQuote: true,
  // 语句末尾不加分号，与现有代码一致
  semi: false,
  // 每行最大长度，超过自动折行
  printWidth: 100,
  // 缩进 2 空格
  tabWidth: 2,
  useTabs: false,
  // 对象/数组末尾保留逗号（多行时），减少 diff 噪音
  trailingComma: 'all',
  // 箭头函数单参数不加括号：x => x
  arrowParens: 'always',
  // 换行符统一 LF（跨 macOS / Windows 协作）
  endOfLine: 'lf',
  // Vue 文件里 <script> 和 <style> 的缩进
  vueIndentScriptAndStyle: false,
}
