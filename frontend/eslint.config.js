import js from '@eslint/js'
import globals from 'globals'
import tseslint from 'typescript-eslint'
import pluginVue from 'eslint-plugin-vue'
import vueParser from 'vue-eslint-parser'
import boundaries from 'eslint-plugin-boundaries'
import prettier from 'eslint-config-prettier'

/**
 * ESLint 扁平配置。
 *
 * 三层职责：
 * 1. 语法层：JS / TS / Vue 的 recommended 规则，抓未使用变量、错误用法
 * 2. 架构层：eslint-plugin-boundaries 强制目录边界，这是 TS 编译器做不到的
 * 3. 格式层：eslint-config-prettier 关闭所有与 Prettier 冲突的格式规则
 *
 * 为什么需要 boundaries：
 * TypeScript 没有 package-private，任何 export 出去的东西全局可见，
 * 也没有内置手段限制 "views/student 不能 import views/teaching"。
 * boundaries 把目录结构声明成「元素类型 + 依赖策略」，越界就报错，
 * 效果等价于 Java 的包可见性，但需要自己写策略。
 */

/**
 * 目录元素类型定义。
 *
 * 顺序有意义：匹配是自上而下第一个命中，所以更具体的模式要写在前面。
 * views/* 用 capture 把「端」的名字抓出来（student / teaching / system），
 * 后面的策略里就能用 captured.end 表达「只能同端互引」。
 */
const elementTypes = [
  // 基础设施
  { type: 'router', pattern: 'src/router' },
  { type: 'store', pattern: 'src/stores' },
  { type: 'api', pattern: 'src/api' },
  { type: 'style', pattern: 'src/styles' },
  { type: 'asset', pattern: 'src/assets' },
  { type: 'util', pattern: 'src/utils' },
  /**
   * 纯类型声明。
   *
   * <p>只含 {@code interface} / {@code type}，编译后完全消失，没有运行时依赖。
   * 单独归类是因为 store 需要引用 api 的类型，而 store → api 被禁止。
   * 把类型抽到本目录后，api 和 store 都能引用它，分层不被破坏。</p>
   */
  { type: 'type', pattern: 'src/types' },
  /**
   * 自定义指令。
   *
   * <p>指令在运行时需要读取 store（如判断权限），因此依赖方向是
   * {@code directive → store}。它被 view 使用，但不被任何底层依赖。</p>
   */
  { type: 'directive', pattern: 'src/directives' },
  // UI 复用层
  { type: 'component', pattern: 'src/components' },
  { type: 'layout', pattern: 'src/layouts' },
  // 页面：按端捕获，student / teaching / system
  { type: 'view', pattern: 'src/views/*', capture: ['end'] },
  // views 根目录下的公共页面（如 404），不属于任何端
  { type: 'view', pattern: 'src/views' },
  // 入口与全局装配：src 根目录下的 App.vue、main.ts
  // 放在最后，让上面的具体目录优先匹配
  { type: 'app', pattern: 'src' },
]

const boundariesSettings = {
  'boundaries/elements': elementTypes,
  'boundaries/ignore': ['**/*.d.ts'],
  /**
   * 让插件能解析 `@` 别名，指向 src。
   *
   * boundaries 内部通过 `eslint-module-utils/resolve` 解析 import 路径，
   * 而那个解析器读的是 `import/resolver` setting。
   * 不配这项时，`import x from '@/views/...'` 会被判定为「外部包」，
   * 于是所有依赖策略都会被静默跳过——这是最容易踩的坑。
   */
  'import/resolver': {
    typescript: {
      alwaysTryTypes: true,
      project: './tsconfig.app.json',
    },
  },
}

/**
 * 依赖策略。
 *
 * 默认拒绝（default: 'disallow'），然后逐条放行。
 * 这样新增一个目录时，如果不显式声明它能依赖谁，就会被拦下来，
 * 强制在架构层面做一次决策，而不是稀里糊涂地互相引用。
 *
 * 依赖方向设计为单向，从上到下只能「往下依赖」：
 *
 *   app → router / store / view / layout
 *   router → view
 *   view → component / layout / store / api / util / style / asset
 *   component / layout → store / api / util / style / asset
 *   store / api → util
 *   util → （无，只能依赖外部库）
 */
const dependencyPolicies = [
  // ---- app：入口可以装配一切 ----
  {
    from: { element: { type: 'app' } },
    allow: {
      to: {
        element: {
          types: [
            'router',
            'store',
            'view',
            'layout',
            'component',
            'style',
            'asset',
            'util',
            'api',
            'type',
            'directive',
          ],
        },
      },
    },
  },

  // ---- router：只允许引用页面与布局，不许直接引用业务 api/store ----
  {
    from: { element: { type: 'router' } },
    allow: { to: { element: { types: ['view', 'layout', 'type'] } } },
  },

  // ---- view：页面可以组装组件、调接口、用 store ----
  {
    from: { element: { type: 'view' } },
    allow: {
      to: {
        element: {
          types: [
            'component',
            'layout',
            'store',
            'api',
            'util',
            'style',
            'asset',
            'type',
            'directive',
          ],
        },
      },
    },
  },

  // ---- directive：指令需要读 store 判断权限，可依赖 util 与纯类型 ----
  {
    from: { element: { type: 'directive' } },
    allow: { to: { element: { types: ['store', 'util', 'type'] } } },
  },

  // ---- component / layout：复用层不许依赖页面 ----
  {
    from: { element: { types: ['component', 'layout'] } },
    allow: { to: { element: { types: ['store', 'api', 'util', 'style', 'asset', 'type'] } } },
  },

  // ---- store / api：只能依赖 util 与纯类型 ----
  // 允许 type 是因为它编译后消失，不产生运行时耦合
  {
    from: { element: { types: ['store', 'api'] } },
    allow: { to: { element: { types: ['util', 'type'] } } },
  },

  // ---- util：工具函数不依赖业务代码，但可引用纯类型与常量 ----
  // type 目录含纯 interface 与常量字面量，编译后无运行时依赖
  {
    from: { element: { type: 'util' } },
    allow: { to: { element: { types: ['type'] } } },
  },

  // ---- type：纯声明，不依赖任何项目内代码 ----
  // （不写 allow，即 default disallow）

  // ---- util：工具函数只能是纯函数，不依赖任何项目内代码 ----
  // （不写 allow，即 default disallow，只能用外部库）

  // ---- 跨端隔离：学员端 / 教学端 / 管理端互相不能引用 ----
  // 这是本配置里最重要的一条：三端最终可能拆成独立应用，
  // 提前禁止互引，拆分的成本才可控。
  {
    from: { element: { type: 'view', captured: { end: 'student' } } },
    disallow: { to: { element: { types: ['view'], captured: { end: ['teaching', 'system'] } } } },
    message: '学员端（views/student）不能引用其他端的页面，请把共用部分提取到 components 或 utils',
  },
  {
    from: { element: { type: 'view', captured: { end: 'teaching' } } },
    disallow: { to: { element: { types: ['view'], captured: { end: ['student', 'system'] } } } },
    message: '教学运营后台（views/teaching）不能引用其他端的页面',
  },
  {
    from: { element: { type: 'view', captured: { end: 'system' } } },
    disallow: { to: { element: { types: ['view'], captured: { end: ['student', 'teaching'] } } } },
    message: '平台管理后台（views/system）不能引用其他端的页面',
  },

  // ---- 反向约束：底层不许依赖页面 ----
  {
    from: { element: { types: ['component', 'layout', 'store', 'api', 'util'] } },
    disallow: { to: { element: { type: 'view' } } },
    message: '底层模块不能引用页面（views），依赖方向应为 页面 → 组件/服务',
  },
  {
    from: { element: { types: ['component', 'store', 'api', 'util'] } },
    disallow: { to: { element: { type: 'router' } } },
    message: '只有 app 可以引用 router，其余模块请通过 store 或 props 传递路由信息',
  },
]

export default tseslint.config(
  // 全局忽略
  {
    ignores: ['dist/**', 'node_modules/**', 'public/**', '*.timestamp-*'],
  },

  // 基础 JS 规则
  js.configs.recommended,

  // TS 规则（不带类型信息，速度优先；需要类型感知规则时再开 recommendedTypeChecked）
  ...tseslint.configs.recommended,

  // Vue 规则
  ...pluginVue.configs['flat/recommended'],

  // 让 .vue 文件里的 <script lang="ts"> 走 TS 解析器
  {
    files: ['**/*.vue'],
    languageOptions: {
      parser: vueParser,
      parserOptions: {
        parser: tseslint.parser,
        ecmaVersion: 'latest',
        sourceType: 'module',
        extraFileExtensions: ['.vue'],
      },
    },
  },

  // 浏览器环境全局变量
  {
    files: ['src/**/*.{ts,vue}', '*.config.ts'],
    languageOptions: {
      globals: {
        ...globals.browser,
        ...globals.es2021,
      },
    },
  },

  // Node 环境（配置文件）
  {
    files: ['*.config.{js,ts}', 'vite.config.ts'],
    languageOptions: {
      globals: globals.node,
    },
  },

  // ---- 架构边界 ----
  {
    files: ['src/**/*.{ts,vue}'],
    plugins: { boundaries },
    settings: boundariesSettings,
    rules: {
      'boundaries/dependencies': [
        'error',
        {
          default: 'disallow',
          policies: dependencyPolicies,
          // 只检查项目内的相对 / 别名引用，node_modules 不参与
          checkAllOrigins: false,
          checkUnknownLocals: false,
        },
      ],
      // 引用被 ignore 的文件视为错误
      'boundaries/no-ignored-dependencies': 'off',
      // 未归类的文件（新增目录忘了登记）暂不报错，避免阻塞局部开发
      'boundaries/no-unknown-files': 'off',
    },
  },

  // ---- 命名约定 ----
  {
    files: ['src/**/*.{ts,vue}'],
    rules: {
      // 变量与函数：小驼峰 / 大驼峰 / 常量全大写
      '@typescript-eslint/naming-convention': [
        'error',
        // 类型、接口、枚举：PascalCase
        { selector: 'typeLike', format: ['PascalCase'] },
        // 变量允许 UPPER_CASE（常量）与小驼峰
        { selector: 'variable', format: ['camelCase', 'PascalCase', 'UPPER_CASE'] },
        { selector: 'function', format: ['camelCase', 'PascalCase'] },
        // 允许 Vue 组件名与外部库要求的命名
        { selector: 'variable', modifiers: ['destructured'], format: null },
        { selector: 'parameter', format: ['camelCase'], leadingUnderscore: 'allow' },
        { selector: 'objectLiteralProperty', format: null },
        { selector: 'typeProperty', format: null },
      ],
    },
  },

  // Vue 组件文件名：PascalCase（HomeView.vue），已在 .editorconfig 之外单独约定
  // ESLint 本身不检查文件名，靠命名规范 + code review 保证

  // 放宽：配置文件里允许 default export
  {
    files: ['*.config.{js,ts}'],
    rules: {
      '@typescript-eslint/naming-convention': 'off',
    },
  },

  // 关闭与 Prettier 冲突的格式规则，必须放最后
  prettier,
)
