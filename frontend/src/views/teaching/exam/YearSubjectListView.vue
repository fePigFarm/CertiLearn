<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { deleteExamYearSubject, fetchExamYearPage, fetchExamYearSubjectPage } from '@/api/exam'
import type { ExamProjectYearVO, ExamYearSubjectListQuery, ExamYearSubjectVO } from '@/api/exam'
import ExamYearSubjectFormDialog from '@/components/exam/ExamYearSubjectFormDialog.vue'
import {
  DISPLAY_STATUS_OPTIONS,
  SUBJECT_CATEGORY_OPTIONS,
  displayStatusLabel,
  displayStatusTagType,
  subjectCategoryLabel,
  subjectCategoryTagType,
} from '@/utils/dict'

/**
 * 年度科目管理列表页（原型 T05）。
 *
 * <h3>为什么接口是平铺的，而原型是嵌套路径</h3>
 * <p>原型 T05 的路径 {@code /teaching/exam/years/:id/subjects} 暗示
 * 「年度下的科目列表」。但真实使用有两种方向：</p>
 * <ul>
 *   <li><b>下钻</b>：看 2026 年度有哪些科目 → 传 {@code projectYearId}</li>
 *   <li><b>反查</b>：看「建设工程经济」被哪些年度开过 → 传 {@code subjectId}</li>
 * </ul>
 *
 * <p>固定成子路径后，第二种只能另开接口。后端用平铺 +
 * 两个可选筛选条件覆盖两种场景。</p>
 *
 * <p>所以本页也从<b>平铺页 + 年度下钻</b>两个入口打开：</p>
 * <pre>
 * 左侧菜单「年度科目」        → /teaching/exam/year-subjects
 * 年度列表点「查看科目」      → /teaching/exam/year-subjects?projectYearId=xxx
 * </pre>
 *
 * <p>下钻只体现在<b>前端路由的 query 和筛选框预填</b>上，不改后端接口形态。
 * 前端路由是为了让用户理解页面层级，接口是为了服务多个调用方，两者目标不同。</p>
 *
 * <h3>{@code isSpecialty} 的三态是个真坑</h3>
 * <p>它能表达三种意思：{@code true} 只要专业科目、{@code false} 只要<b>公共</b>科目、
 * {@code undefined} 不限。所以构造参数时<b>必须</b>判断是否为空，
 * 绝不能写 {@code query.isSpecialty || undefined} —— 那样 {@code false} 会被
 * 当成「没填」而丢掉，选「公共科目」却返回全部数据，且不报任何错。</p>
 */

const route = useRoute()
const router = useRouter()

/**
 * 从 URL 取预筛选的年度ID。
 *
 * <p>用 query 而不是路径参数：这个页面本质是「带筛选的平铺列表」，
 * 年度只是一个筛选条件，不是页面身份。用路径参数会让 URL 暗示
 * 「这是年度详情页」，而它并不是 —— 页面上还能把年度改掉。</p>
 */
const routeProjectYearId = computed<string | null>(() => {
  const raw = route.query.projectYearId
  return typeof raw === 'string' && raw.trim() ? raw.trim() : null
})

/** 查询条件。分页与筛选合并，避免两套状态互相不同步 */
const query = reactive<ExamYearSubjectListQuery>({
  pageNum: 1,
  pageSize: 10,
  projectYearId: null,
  keyword: '',
  // 三态：undefined 不限 / true 专业 / false 公共。
  // 注意只能用 undefined 表示「不限」—— 这个字段的类型是 boolean | undefined，
  // 用 null 会被 TS 拒绝，而用 false 会被后端理解成「只要公共科目」
  isSpecialty: undefined,
  status: null,
})

const loading = ref(false)
const list = ref<ExamYearSubjectVO[]>([])
const total = ref(0)

/** 年度候选，用于筛选下拉。需要 projectName 才能区分不同项目下的同年份 */
const yearOptions = ref<ExamProjectYearVO[]>([])
const yearLoading = ref(false)

/** 弹窗相关状态 */
const dialogVisible = ref(false)
const editingRow = ref<ExamYearSubjectVO | null>(null)

/** 加载年度候选（筛选用） */
async function loadYears() {
  yearLoading.value = true
  try {
    const data = await fetchExamYearPage({ pageNum: 1, pageSize: 100 })
    yearOptions.value = data.list
  } catch (err) {
    ElMessage.error(err instanceof Error ? err.message : '加载年度列表失败')
  } finally {
    yearLoading.value = false
  }
}

/** 查询列表 */
async function loadList() {
  loading.value = true
  try {
    const params: ExamYearSubjectListQuery = {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      projectYearId: query.projectYearId || undefined,
      keyword: query.keyword?.trim() || undefined,
      // 关键：按「类型是不是 boolean」判断，而不是用 || 或 === null。
      // 只有 true / false 才传，其余（undefined、清空产生的空值）一律不传。
      // 否则 false 会被当成「没填」丢掉，选「公共科目」却返回全部数据
      isSpecialty: typeof query.isSpecialty === 'boolean' ? query.isSpecialty : undefined,
      status: query.status || undefined,
    }
    const data = await fetchExamYearSubjectPage(params)
    list.value = data.list
    total.value = data.total
  } catch (err) {
    ElMessage.error(err instanceof Error ? err.message : '加载失败')
    // 失败时清空，避免展示上一次的陈旧数据让运营误判
    list.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

/**
 * 搜索。
 *
 * <p>必须重置到第 1 页：当前在第 3 页时加筛选，结果可能只剩 1 页，
 * 停留在第 3 页会看到空表格，容易被误认为「没有数据」。</p>
 */
function handleSearch() {
  query.pageNum = 1
  loadList()
}

/** 重置筛选条件（只清筛选，不动分页大小） */
function handleReset() {
  query.projectYearId = null
  query.keyword = ''
  query.isSpecialty = undefined
  query.status = null
  query.pageNum = 1
  loadList()
}

function handlePageChange(page: number) {
  query.pageNum = page
  loadList()
}

function handleSizeChange(size: number) {
  query.pageSize = size
  // 每页条数变了，页码可能越界，回第 1 页最稳
  query.pageNum = 1
  loadList()
}

/** 打开新增弹窗。下钻形态下预选年度，省去运营再选一次 */
function handleCreate() {
  editingRow.value = null
  dialogVisible.value = true
}

/** 打开编辑弹窗 */
function handleEdit(row: ExamYearSubjectVO) {
  editingRow.value = row
  dialogVisible.value = true
}

/**
 * 下钻到该年度科目的专业方向列表（原型 T05 → T06）。
 *
 * <p>只有专业科目才会调用到这里（模板上已用 {@code v-if="row.isSpecialty"} 过滤）。</p>
 *
 * <p>用 query 参数 {@code ?yearSubjectId=xxx} 而不是路径参数：专业方向页
 * 本质是「可按多种条件筛选的平铺列表」，年度科目只是其中一维。
 * 若做成 {@code /exam/year-subjects/:id/specialties}，那个页面就无法自然表达
 * 「所有建筑工程专业分布在哪些科目下」这种跨科目查询。</p>
 */
function handleViewSpecialties(row: ExamYearSubjectVO) {
  router.push({
    name: 'teaching-exam-specialties',
    query: { yearSubjectId: row.id },
  })
}

/** 删除，带二次确认 */
async function handleDelete(row: ExamYearSubjectVO) {
  try {
    await ElMessageBox.confirm(
      `确定把「${row.nameSnapshot}」从该年度移除吗？删除后可以重新添加同一门课。` +
        `若该年度科目下已有专业方向，删除会被拒绝。`,
      '确认删除',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    )
  } catch {
    // 用户取消，ElMessageBox 会 reject，这里静默返回
    return
  }

  try {
    await deleteExamYearSubject(row.id)
    ElMessage.success('删除成功')
    // 删掉当前页唯一一条时，页码可能越界，往前退一页
    if (list.value.length === 1 && (query.pageNum ?? 1) > 1) {
      query.pageNum = (query.pageNum ?? 1) - 1
    }
    loadList()
  } catch (err) {
    // 后端在「已有专业方向」时返回 409，message 是具体原因，原样透出
    ElMessage.error(err instanceof Error ? err.message : '删除失败')
  }
}

function handleSaved() {
  loadList()
}

/**
 * 退出下钻形态，回到全部年度科目。
 *
 * <p>用 {@code router.push} 到无 query 的同一路径，让下面监听
 * {@code routeProjectYearId} 的 watch 统一处理重载 —— 不在这里同时
 * 改 query 和调 loadList，避免两条更新路径打架。</p>
 */
function exitDrillDown() {
  router.push({ path: route.path })
}

/** 格式化时间：ISO-8601 → 2026-12-15 11:20 */
function formatTime(value: string | null): string {
  if (!value) return '-'
  return value.replace('T', ' ').slice(0, 16)
}

/**
 * 项目与年度的展示文案。
 *
 * <p>项目被逻辑删除后 {@code projectName} 为 null，显示「已删除项目」而非空白。
 * {@code examYear} 也可能为 null（年度被删时 LEFT JOIN 不到），一并兜底。</p>
 */
function projectYearLabel(row: ExamYearSubjectVO): string {
  const project = row.projectName ?? '已删除项目'
  const year =
    row.examYear === null || row.examYear === undefined ? '未知年度' : `${row.examYear} 年`
  return `${project} · ${year}`
}

/** 年度下拉的展示文案，与表格列保持一致的说法 */
function yearOptionLabel(year: ExamProjectYearVO): string {
  return `${year.projectName ?? '已删除项目'} · ${year.examYear} 年`
}

/** 页头标题。下钻形态下说明「看的是哪个年度」，否则页面和菜单进来长得一样 */
const pageTitle = computed(() => {
  if (!routeProjectYearId.value) return '年度科目'
  const year = yearOptions.value.find((y) => y.id === routeProjectYearId.value)
  return year ? `${yearOptionLabel(year)} · 科目` : '年度科目'
})

/**
 * 监听 URL 上的年度筛选。
 *
 * <p>不用 onMounted 单独初始化：从年度页点「查看科目」跳过来时，
 * 路径没变（只是 query 变了），Vue Router 会复用组件实例，不会重新挂载。
 * 用 watch + immediate 让「首次进入」和「切换年度」走同一条路径。</p>
 */
watch(
  routeProjectYearId,
  (yearId) => {
    query.projectYearId = yearId
    query.pageNum = 1
    loadList()
  },
  { immediate: true },
)

onMounted(loadYears)
</script>

<template>
  <div class="page-container">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <div class="header-left">
            <el-button v-if="routeProjectYearId" link class="back-link" @click="exitDrillDown">
              ← 查看全部年度
            </el-button>
            <span class="card-title">{{ pageTitle }}</span>
            <span class="header-hint">年度科目保存当年的名称快照，科目改名不影响历史</span>
          </div>
          <el-button type="primary" @click="handleCreate">添加科目</el-button>
        </div>
      </template>

      <!-- 筛选区 -->
      <el-form :inline="true" class="filter-form" @submit.prevent="handleSearch">
        <el-form-item label="所属年度">
          <el-select
            v-model="query.projectYearId"
            placeholder="全部年度"
            clearable
            filterable
            :loading="yearLoading"
            style="width: 230px"
            @change="handleSearch"
          >
            <el-option
              v-for="item in yearOptions"
              :key="item.id"
              :label="yearOptionLabel(item)"
              :value="item.id"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="名称">
          <el-input
            v-model="query.keyword"
            placeholder="按当年名称搜索"
            clearable
            style="width: 180px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>

        <el-form-item label="分类">
          <!--
            三态筛选：清空 = 不限；选「公共科目」时值为 false，
            必须原样传给后端，不能在构造参数时被 || 吞掉。
          -->
          <el-select
            v-model="query.isSpecialty"
            placeholder="全部"
            clearable
            style="width: 130px"
            @change="handleSearch"
          >
            <el-option
              v-for="opt in SUBJECT_CATEGORY_OPTIONS"
              :key="String(opt.value)"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="展示状态">
          <el-select
            v-model="query.status"
            placeholder="全部"
            clearable
            style="width: 120px"
            @change="handleSearch"
          >
            <el-option
              v-for="opt in DISPLAY_STATUS_OPTIONS"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
        </el-form-item>

        <el-form-item>
          <el-button type="primary" native-type="submit">查询</el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>

      <!-- 表格 -->
      <el-table v-loading="loading" :data="list" border stripe style="width: 100%">
        <!-- 主标题是当年快照，副标题是科目当前名：两者含义不同，都要展示 -->
        <el-table-column label="年度科目" min-width="230">
          <template #default="{ row }">
            <div class="subject-cell">
              <span class="subject-snapshot">{{ row.nameSnapshot }}</span>
              <span
                v-if="row.subjectName && row.subjectName !== row.nameSnapshot"
                class="subject-current"
              >
                当前科目名：{{ row.subjectName }}
              </span>
              <span v-else-if="!row.subjectName" class="subject-deleted">
                基础科目已删除，名称快照保留
              </span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="项目与年度" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <span :class="{ 'project-deleted': !row.projectName }">{{
              projectYearLabel(row)
            }}</span>
          </template>
        </el-table-column>

        <el-table-column label="分类" width="120" align="center">
          <template #default="{ row }">
            <el-tag :type="subjectCategoryTagType(row.isSpecialty)" disable-transitions>
              {{ subjectCategoryLabel(row.isSpecialty, row.specialtyLabel) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="排序" width="80" align="center">
          <template #default="{ row }">{{ row.sort }}</template>
        </el-table-column>

        <el-table-column label="展示状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="displayStatusTagType(row.status)" disable-transitions>
              {{ displayStatusLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="科目说明" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ row.description || '-' }}</template>
        </el-table-column>

        <el-table-column label="创建人" width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ row.createdByName || '-' }}</template>
        </el-table-column>
        <el-table-column label="更新人" width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ row.updatedByName || '-' }}</template>
        </el-table-column>
        <el-table-column label="更新时间" width="150">
          <template #default="{ row }">{{ formatTime(row.updatedAt) }}</template>
        </el-table-column>

        <el-table-column label="操作" width="200" fixed="right" align="center">
          <template #default="{ row }">
            <!--
              专业科目才有下一层「专业方向」（原型 T06）。
              非专业科目不显示入口：公共科目不可能有专业方向，
              显示一个点了没结果的按钮只会制造困惑
            -->
            <el-button
              v-if="row.isSpecialty"
              link
              type="primary"
              @click="handleViewSpecialties(row)"
            >
              专业
            </el-button>
            <el-button link type="primary" @click="handleEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>

        <template #empty>
          <el-empty description="该年度还没有配置科目">
            <el-button type="primary" @click="handleCreate">
              {{ routeProjectYearId ? '为该年度添加科目' : '添加第一个年度科目' }}
            </el-button>
          </el-empty>
        </template>
      </el-table>

      <!-- 分页 -->
      <div class="pagination-wrap">
        <el-pagination
          :current-page="query.pageNum"
          :page-size="query.pageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="total"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @current-change="handlePageChange"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>

    <!-- 新增 / 编辑弹窗。下钻形态下预选当前年度 -->
    <ExamYearSubjectFormDialog
      v-model:visible="dialogVisible"
      :row="editingRow"
      :preset-project-year-id="routeProjectYearId"
      @success="handleSaved"
    />
  </div>
</template>

<style scoped>
.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.header-left {
  display: flex;
  align-items: baseline;
  gap: 10px;
}

.back-link {
  font-size: 13px;
}

.card-title {
  font-size: 16px;
  font-weight: 600;
}

/* 一句话说明快照语义，避免运营以为改名会连带改历史 */
.header-hint {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.filter-form {
  margin-bottom: 4px;
}

/* 快照名与当前名分层显示：一眼能看出「当年叫这个，现在叫那个」 */
.subject-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.subject-snapshot {
  font-weight: 500;
}

.subject-current,
.subject-deleted {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

/* 基础科目被删时用警示色：快照还在，但不能继续编辑关联 */
.subject-deleted {
  color: var(--el-color-warning);
}

/* 项目已删除时用弱化色，提示这是历史数据 */
.project-deleted {
  color: var(--el-text-color-placeholder);
  font-style: italic;
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
