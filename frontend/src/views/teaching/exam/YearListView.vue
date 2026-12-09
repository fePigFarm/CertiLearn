<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { deleteExamYear, fetchExamYearPage } from '@/api/exam'
import type { ExamProjectYearListQuery, ExamProjectYearVO } from '@/api/exam'
import ExamYearFormDialog from '@/components/exam/ExamYearFormDialog.vue'
import {
  DISPLAY_STATUS_OPTIONS,
  ENROLLMENT_STATUS_OPTIONS,
  displayStatusLabel,
  displayStatusTagType,
  enrollmentStatusLabel,
  enrollmentStatusTagType,
} from '@/utils/dict'

/**
 * 考试年度管理列表页（原型 T03）。
 *
 * <h3>与考试项目页的关键差异：这是跨项目的平铺列表</h3>
 * <p>原型 T03 的列有「所属项目」，说明它展示的是<b>全部项目的年度</b>，
 * 不是某个项目下的子列表。所以：</p>
 * <ul>
 *   <li>项目用「关键字」模糊匹配名称或编码，而不是精确 ID</li>
 *   <li>支持从项目页带 {@code projectId} 跳进来做收窄，但那是可选的筛选条件</li>
 * </ul>
 *
 * <h3>本页处理的三个容易忽略的点</h3>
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
 * 查询条件。与分页参数合并，避免两套状态互相不同步。
 *
 * <p>{@code projectId} 的初始值故意留空，由下面的 {@code watch} 从 URL
 * 统一填充——这样「首次进入」和「同路由切换项目」走同一条代码路径，
 * 不需要维护两处赋值逻辑。</p>
 */
const query = reactive<ExamProjectYearListQuery>({
  pageNum: 1,
  pageSize: 10,
  projectId: null,
  keyword: '',
  examYear: null,
  enrollmentStatus: null,
  displayStatus: null,
})

const loading = ref(false)
const list = ref<ExamProjectYearVO[]>([])
const total = ref(0)

/** 弹窗相关状态 */
const dialogVisible = ref(false)
const editingRow = ref<ExamProjectYearVO | null>(null)

/** 是否处于「按项目筛选」状态，用于展示顶部提示条 */
const filteringByProject = computed(() => Boolean(query.projectId))

/** 查询列表 */
async function loadList() {
  loading.value = true
  try {
    const params: ExamProjectYearListQuery = {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      // 空字符串会被后端当成"搜索空值"，统一转成 undefined 不传
      projectId: query.projectId || undefined,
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

/** 重置筛选条件。同时清掉 URL 上的 projectId，避免刷新后又回到筛选态 */
function handleReset() {
  query.projectId = null
  query.keyword = ''
  query.examYear = null
  query.enrollmentStatus = null
  query.displayStatus = null
  query.pageNum = 1
  if (route.query.projectId) {
    // replace 而非 push：重置筛选不该产生一条新的历史记录
    router.replace({ query: {} })
  }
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
    // 后端在"存在年度科目"时返回 409，message 是具体原因。
    // 这里原样透出，比统一说「删除失败」有用得多
    ElMessage.error(err instanceof Error ? err.message : '删除失败')
  }
}

function handleSaved() {
  loadList()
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
 * 响应 URL 上 {@code projectId} 的变化。
 *
 * <p><b>为什么不能只 {@code onMounted(loadList)}</b>：从「一级建造师」点「查看年度」
 * 进入本页后，再退回项目列表、点「二级建造师」的「查看年度」，路由目标完全相同
 * （{@code /teaching/exam/years}），只是 query 变了。Vue Router 此时会
 * <b>复用同一个组件实例</b>，不会重新挂载，所以 {@code onMounted} 不会再次执行——
 * 结果就是页面仍停留在上一个项目的筛选结果上。</p>
 *
 * <p>用 {@code watch} 才能覆盖两种进入方式：首次挂载（immediate）
 * 与同路由不同 query。{@code initialized} 标记用来区分这两种情况——
 * 没有它的话，首次进入时 {@code nextId} 与初始的 {@code null} 相等会被判为
 * "没变化"而跳过，首屏就不会加载数据。</p>
 */
const initialized = ref(false)

watch(
  () => route.query.projectId,
  (next) => {
    const nextId = typeof next === 'string' && next.trim() ? next.trim() : null
    // 非首次且值没变：可能是 reset 后自己触发的，跳过避免重复请求
    if (initialized.value && nextId === query.projectId) return
    initialized.value = true
    query.projectId = nextId
    query.pageNum = 1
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
          <span class="card-title">项目考试年度</span>
          <el-button type="primary" @click="handleCreate">新建年度</el-button>
        </div>
      </template>

      <!-- 从项目页跳进来时的提示 -->
      <el-alert
        v-if="filteringByProject"
        type="info"
        :closable="false"
        show-icon
        class="project-filter-tip"
        title="当前按所属项目筛选"
      >
        <template #default>
          <span>正在查看单个项目的年度。点击「重置」可查看全部项目的年度。</span>
        </template>
      </el-alert>

      <!-- 筛选区 -->
      <el-form :inline="true" class="filter-form" @submit.prevent="handleSearch">
        <el-form-item label="关键字">
          <el-input
            v-model="query.keyword"
            placeholder="项目名称或编码"
            clearable
            style="width: 200px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>

        <el-form-item label="考试年度">
          <el-input-number
            v-model="query.examYear"
            :min="2000"
            :max="2100"
            :controls="false"
            placeholder="全部"
            style="width: 120px"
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
        <el-table-column label="考试年度" width="140" align="center">
          <template #default="{ row }">
            <span class="year-cell">{{ row.examYear }} 年</span>
            <el-tag v-if="row.isMainYear" size="small" type="primary" class="main-year-tag">
              主推
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="所属项目" min-width="200" show-overflow-tooltip>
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

        <el-table-column label="更新时间" width="150">
          <template #default="{ row }">{{ formatTime(row.updatedAt) }}</template>
        </el-table-column>

        <el-table-column label="操作" width="140" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="handleEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>

        <template #empty>
          <el-empty description="暂无考试年度">
            <el-button type="primary" @click="handleCreate">新建第一个年度</el-button>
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

    <!-- 新增 / 编辑弹窗 -->
    <ExamYearFormDialog
      v-model:visible="dialogVisible"
      :row="editingRow"
      :preset-project-id="query.projectId"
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

.card-title {
  font-size: 16px;
  font-weight: 600;
}

.project-filter-tip {
  margin-bottom: 16px;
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
