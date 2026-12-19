<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { deleteExamYear, fetchExamProjectDetail, fetchExamYearPage } from '@/api/exam'
import type { ExamProjectVO, ExamProjectYearListQuery, ExamProjectYearVO } from '@/api/exam'
import ExamYearFormDialog from '@/components/exam/ExamYearFormDialog.vue'
import {
  DISPLAY_STATUS_OPTIONS,
  ENROLLMENT_STATUS_OPTIONS,
  displayStatusLabel,
  displayStatusTagType,
  enrollmentStatusLabel,
  enrollmentStatusTagType,
} from '@/utils/dict'
import { dateToYear, isDisabledYear, yearToDate } from '@/utils/year'

/**
 * 考试年度列表页。
 *
 * <h3>同一个组件，两种形态</h3>
 * <table border="1">
 *   <caption>形态由路由决定</caption>
 *   <tr><th></th><th>嵌套（从项目点进来）</th><th>平铺（左侧菜单）</th></tr>
 *   <tr><td>路由</td>
 *       <td>{@code /teaching/exam/projects/:projectId/years}</td>
 *       <td>{@code /teaching/exam/years}</td></tr>
 *   <tr><td>数据范围</td><td>固定为该项目</td><td>全部项目</td></tr>
 *   <tr><td>项目名</td><td>页头显示，可返回项目列表</td><td>作为表格一列</td></tr>
 *   <tr><td>项目筛选</td><td>无（已固定）</td><td>关键字匹配项目名/编码</td></tr>
 *   <tr><td>新建时项目</td><td>锁定为当前项目</td><td>由用户选择</td></tr>
 * </table>
 *
 * <p>两种形态共用列表、分页、删除逻辑，只有"范围从哪来"和"项目怎么呈现"
 * 不同，所以做成一个组件而不是两份代码——避免两边的筛选与错误处理逐渐分叉。</p>
 *
 * <h3>三个容易忽略的点</h3>
 * <ol>
 *   <li><b>项目可能已删除</b>：{@code projectName} 为 null 时要给兜底文案，
 *       不能显示空白，否则运营会以为是数据丢失</li>
 *   <li><b>报名状态的中文来自后端</b>：优先用 {@code enrollmentStatusLabel}，
 *       前端映射只在后端没给值时兜底</li>
 *   <li><b>删除可能被拒绝</b>：存在有效年度科目时后端返回 409，
 *       错误提示要原样透出，不能笼统说「删除失败」</li>
 * </ol>
 */

const route = useRoute()
const router = useRouter()

/**
 * 嵌套形态下固定的项目ID。
 *
 * <p>来自路由参数，不是筛选条件——所以不放进 {@code query}，
 * 避免出现「筛选框和路径都声称能改项目」的两套真相。</p>
 */
const routeProjectId = computed<string | null>(() => {
  const raw = route.params.projectId
  return typeof raw === 'string' && raw.trim() ? raw.trim() : null
})

/** 是否嵌套形态 */
const isScoped = computed(() => routeProjectId.value !== null)

/** 当前项目的详情，用于页头标题与「主推」说明 */
const project = ref<ExamProjectVO | null>(null)
const projectLoading = ref(false)

/** 查询条件。分页与筛选合并，避免两套状态互相不同步 */
const query = reactive<ExamProjectYearListQuery>({
  pageNum: 1,
  pageSize: 10,
  keyword: '',
  examYear: null,
  enrollmentStatus: null,
  displayStatus: null,
})

const loading = ref(false)
const list = ref<ExamProjectYearVO[]>([])
const total = ref(0)

/**
 * 考试年度筛选框的双向桥接。
 *
 * <p>{@code el-date-picker} 的 v-model 是 {@code Date | null}，
 * 而 {@link query.examYear} 与请求参数都是 {@code number | null}。
 * 用带 setter 的 computed 做转换，好处是<b>只有这一处是 Date</b> ——
 * 后面的 {@code loadList}、{@code handleReset} 全都不用改。</p>
 */
const examYearPicker = computed<Date | null>({
  get: () => yearToDate(query.examYear),
  set: (date) => {
    query.examYear = dateToYear(date)
  },
})

/** 弹窗相关状态 */
const dialogVisible = ref(false)
const editingRow = ref<ExamProjectYearVO | null>(null)

/** 加载当前项目（仅嵌套形态） */
async function loadProject() {
  const id = routeProjectId.value
  if (!id) {
    project.value = null
    return
  }
  projectLoading.value = true
  try {
    project.value = await fetchExamProjectDetail(id)
  } catch (err) {
    // 项目不存在或已删除：不回退到平铺列表，而是明确告知。
    // 静默切换形态会让运营以为自己点错了菜单
    project.value = null
    ElMessage.error(err instanceof Error ? err.message : '加载项目失败')
  } finally {
    projectLoading.value = false
  }
}

/** 查询列表 */
async function loadList() {
  loading.value = true
  try {
    const params: ExamProjectYearListQuery = {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      // 嵌套形态固定按路径上的项目过滤；平铺形态不传 projectId
      projectId: routeProjectId.value ?? undefined,
      // 空字符串会被后端当成「搜索空值」，统一转成 undefined 不传
      keyword: query.keyword?.trim() || undefined,
      examYear: query.examYear ?? undefined,
      enrollmentStatus: query.enrollmentStatus || undefined,
      displayStatus: query.displayStatus || undefined,
    }
    const data = await fetchExamYearPage(params)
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

/** 重置筛选条件（只清筛选，不动分页大小与项目范围） */
function handleReset() {
  query.keyword = ''
  query.examYear = null
  query.enrollmentStatus = null
  query.displayStatus = null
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

/** 打开新增弹窗 */
function handleCreate() {
  editingRow.value = null
  dialogVisible.value = true
}

/** 打开编辑弹窗 */
function handleEdit(row: ExamProjectYearVO) {
  editingRow.value = row
  dialogVisible.value = true
}

/**
 * 下钻到该年度的科目列表（原型 T03 → T05）。
 *
 * <p>用 query 参数 {@code ?projectYearId=xxx} 而不是路径参数：
 * 年度科目页本质是「可按多种条件筛选的平铺列表」，年度只是其中一维。
 * 若做成 {@code /exam/years/:id/subjects}，那个页面就无法自然表达
 * 「把年度改掉看别的年度」或「按科目反查被哪些年度开过」。</p>
 *
 * <p>年度科目页据此渲染成「该年度的专属视图」：页头显示项目与年度、
 * 筛选框预填、新增时锁定年度。</p>
 */
function handleViewSubjects(row: ExamProjectYearVO) {
  router.push({
    name: 'teaching-exam-year-subjects',
    query: { projectYearId: row.id },
  })
}

/** 删除，带二次确认 */
async function handleDelete(row: ExamProjectYearVO) {
  const label = `${row.projectName ?? '已删除项目'} · ${row.examYear} 年`
  try {
    await ElMessageBox.confirm(
      `确定删除「${label}」吗？删除后不可恢复，但可以重新创建同项目同年度的记录。`,
      '确认删除',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    )
  } catch {
    // 用户取消，ElMessageBox 会 reject，这里静默返回
    return
  }

  try {
    await deleteExamYear(row.id)
    ElMessage.success('删除成功')
    // 删掉当前页唯一一条时，页码可能越界，往前退一页
    if (list.value.length === 1 && (query.pageNum ?? 1) > 1) {
      query.pageNum = (query.pageNum ?? 1) - 1
    }
    loadList()
  } catch (err) {
    // 后端在「存在年度科目」时返回 409，message 是具体原因。
    // 这里原样透出，比统一说「删除失败」有用得多
    ElMessage.error(err instanceof Error ? err.message : '删除失败')
  }
}

function handleSaved() {
  loadList()
}

/** 返回项目列表（仅嵌套形态显示该入口） */
function backToProjects() {
  router.push('/teaching/exam/projects')
}

/**
 * 格式化时间。
 *
 * <p>后端返回 ISO-8601，直接展示对运营不友好。截断成 {@code 2026-12-04 18:39}。
 * 不引入 dayjs：只为一个格式化加依赖不值得，且切片不受时区影响。</p>
 */
function formatTime(value: string | null): string {
  if (!value) return '-'
  return value.replace('T', ' ').slice(0, 16)
}

/**
 * 所属项目的展示文案。
 *
 * <p>项目被逻辑删除后 {@code projectName} 为 null，此时显示「已删除项目」，
 * 而不是空白——空白会让运营以为页面出错。</p>
 */
function projectLabel(row: ExamProjectYearVO): string {
  if (!row.projectName) return '已删除项目'
  return row.projectCode ? `${row.projectName}（${row.projectCode}）` : row.projectName
}

/**
 * 页头标题。
 *
 * <p>嵌套形态要说出「是谁的年度」，否则页面和左侧菜单点进来长得一样，
 * 运营无法确认自己在哪个项目下。</p>
 */
const pageTitle = computed(() => {
  if (!isScoped.value) return '项目考试年度'
  if (!project.value) return projectLoading.value ? '加载中…' : '项目考试年度'
  return `${project.value.name} · 考试年度`
})

/**
 * 主推年度提示。
 *
 * <p><b>主推年度是营销语义，不是考试年度。</b>它只存年份值、不指向任何年度记录，
 * 所以这里刻意分成两处显示，并明确写出「与下方年度列表无强制关系」——
 * 否则运营会以为两者必须同时存在。</p>
 */
const mainYearHint = computed(() => {
  const main = project.value?.mainYear
  if (main === null || main === undefined) return '未设置主推年度'
  return `主推年度 ${main}（营销展示用，与下方年度列表无强制关系）`
})

/**
 * 监听路由变化（项目切换 + 形态切换）。
 *
 * <p>不能只用 {@code onMounted}：从「一级建造师」的年度页返回项目列表，
 * 再点「二级建造师」的「查看年度」，路径参数变了但仍是同一个组件 ——
 * Vue Router 会复用实例，不会重新挂载。</p>
 *
 * <p>{@code immediate: true} 让首次进入也走这条路径，避免两处初始化逻辑。</p>
 */
watch(
  () => routeProjectId.value,
  () => {
    // 切换项目时清掉筛选，否则上一个项目的年份条件会带过来
    query.keyword = ''
    query.examYear = null
    query.enrollmentStatus = null
    query.displayStatus = null
    query.pageNum = 1
    loadProject()
    loadList()
  },
  { immediate: true },
)
</script>

<template>
  <div class="page-container">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <div class="header-left">
            <el-button v-if="isScoped" link class="back-link" @click="backToProjects">
              ← 返回考试项目
            </el-button>
            <span class="card-title">{{ pageTitle }}</span>
          </div>
          <el-button type="primary" @click="handleCreate">新建年度</el-button>
        </div>
      </template>

      <!-- 嵌套形态：说明当前项目与主推年度 -->
      <div v-if="isScoped" class="scope-bar">
        <div class="scope-main">
          <span class="scope-label">当前项目</span>
          <span class="scope-value">
            {{ project?.name ?? '—' }}
            <span v-if="project?.code" class="scope-code">（{{ project.code }}）</span>
          </span>
        </div>
        <el-tooltip
          content="主推年度是运营希望对外展示的年份，仅存年份值，不指向某条年度记录。它可以与下方任何年度都不相同。"
          placement="top"
        >
          <span class="main-year-hint">{{ mainYearHint }}</span>
        </el-tooltip>
      </div>

      <!-- 筛选区 -->
      <el-form :inline="true" class="filter-form" @submit.prevent="handleSearch">
        <el-form-item v-if="!isScoped" label="关键字">
          <el-input
            v-model="query.keyword"
            placeholder="项目名称或编码"
            clearable
            style="width: 200px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>

        <el-form-item label="考试年度">
          <!--
            年份用日期面板而不是数字输入框：只能选到「年」，且超范围的年份直接置灰，
            运营不会手打出 20261 这类脏值。v-model 通过 computed 在 Date 与数字间转换。
          -->
          <el-date-picker
            v-model="examYearPicker"
            type="year"
            format="YYYY 年"
            placeholder="全部"
            :clearable="true"
            :disabled-date="isDisabledYear"
            style="width: 140px"
            @change="handleSearch"
          />
        </el-form-item>

        <el-form-item label="报名状态">
          <el-select
            v-model="query.enrollmentStatus"
            placeholder="全部"
            clearable
            style="width: 130px"
            @change="handleSearch"
          >
            <el-option
              v-for="opt in ENROLLMENT_STATUS_OPTIONS"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="展示状态">
          <el-select
            v-model="query.displayStatus"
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
        <el-table-column label="考试年度" width="150" align="center">
          <template #default="{ row }">
            <span class="year-cell">{{ row.examYear }} 年</span>
            <el-tooltip
              v-if="row.isMainYear"
              content="该年份与项目的主推年度数值相同，仅用于标识展示重点"
              placement="top"
            >
              <el-tag size="small" type="primary" class="main-year-tag">主推</el-tag>
            </el-tooltip>
          </template>
        </el-table-column>

        <!-- 平铺形态才需要「所属项目」列；嵌套形态整表都是同一个项目 -->
        <el-table-column v-if="!isScoped" label="所属项目" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <span :class="{ 'project-deleted': !row.projectName }">{{ projectLabel(row) }}</span>
          </template>
        </el-table-column>

        <el-table-column label="报名状态" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="enrollmentStatusTagType(row.enrollmentStatus)" disable-transitions>
              {{ enrollmentStatusLabel(row.enrollmentStatus, row.enrollmentStatusLabel) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="展示状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="displayStatusTagType(row.displayStatus)" disable-transitions>
              {{ displayStatusLabel(row.displayStatus) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column prop="description" label="年度说明" min-width="200" show-overflow-tooltip>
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
            <el-button link type="primary" @click="handleViewSubjects(row)">查看科目</el-button>
            <el-button link type="primary" @click="handleEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>

        <template #empty>
          <el-empty :description="isScoped ? '该项目还没有年度' : '暂无考试年度'">
            <el-button type="primary" @click="handleCreate">
              {{ isScoped ? '为该项目新建年度' : '新建第一个年度' }}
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

    <!-- 新增 / 编辑弹窗。嵌套形态下锁定项目，不允许改成别的项目 -->
    <ExamYearFormDialog
      v-model:visible="dialogVisible"
      :row="editingRow"
      :locked-project-id="routeProjectId"
      :locked-project-label="project?.name ?? null"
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
  align-items: center;
  gap: 12px;
}

.back-link {
  font-size: 13px;
}

.card-title {
  font-size: 16px;
  font-weight: 600;
}

/* 嵌套形态的项目说明条：把「当前项目」和「主推年度」分开表达 */
.scope-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 24px;
  padding: 10px 14px;
  margin-bottom: 16px;
  background-color: var(--el-fill-color-lighter);
  border-radius: 4px;
  font-size: 13px;
}

.scope-label {
  color: var(--el-text-color-secondary);
  margin-right: 6px;
}

.scope-value {
  font-weight: 600;
}

.scope-code {
  font-weight: 400;
  color: var(--el-text-color-secondary);
}

.main-year-hint {
  color: var(--el-text-color-secondary);
  cursor: help;
  border-bottom: 1px dashed var(--el-border-color);
}

.filter-form {
  margin-bottom: 4px;
}

.year-cell {
  font-weight: 500;
}

.main-year-tag {
  margin-left: 6px;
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
