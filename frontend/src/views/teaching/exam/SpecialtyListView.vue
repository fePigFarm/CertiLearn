<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { deleteExamSpecialty, fetchExamSpecialtyPage, fetchExamYearSubjectPage } from '@/api/exam'
import type { ExamSpecialtyListQuery, ExamSpecialtyVO, ExamYearSubjectVO } from '@/api/exam'
import ExamSpecialtyFormDialog from '@/components/exam/ExamSpecialtyFormDialog.vue'
import { DISPLAY_STATUS_OPTIONS, displayStatusLabel, displayStatusTagType } from '@/utils/dict'

/**
 * 专业方向管理列表页（原型 T06）。
 *
 * <h3>它是业务链的叶子</h3>
 * <pre>
 * 项目 → 年度 → 年度科目（专业科目）→ 专业方向（本页）
 * </pre>
 *
 * <p>因为课程版本关联的是「年度科目」而不是专业，所以专业没有下游引用。
 * 这带来一个和前面三个模块不同的地方：<b>删除不需要引用保护</b>，
 * 不会出现「已被引用，无法删除」的 409。确认弹窗的措辞也要相应调整 ——
 * 不能吓唬运营说「可能被拒绝」。</p>
 *
 * <h3>为什么三层父级信息都要展示</h3>
 * <p>「建筑工程」这个名字在一建、二建、多个科目下都存在。只显示专业名的话，
 * 列表里会出现一排「建筑工程」，运营完全分不清哪个是哪个。
 * 所以主标题是专业名，副标题是「项目 · 年度 · 科目」完整路径。</p>
 *
 * <h3>为什么要显式标出脏数据</h3>
 * <p>后端 VO 返回了 {@code yearSubjectIsSpecialty}。正常一定是 {@code true}
 * （新增时就拦了），但历史数据或直接改库可能产生 {@code false} ——
 * 即「专业挂在公共科目下」。</p>
 *
 * <p>列表里把它标红，运营才能发现并清理。后端有意不过滤掉这类数据，
 * 理由是<b>隐藏问题不如暴露问题</b>。</p>
 */

const route = useRoute()
const router = useRouter()

/**
 * 从 URL 取预筛选的年度科目ID。
 *
 * <p>从年度科目页点「专业」按钮跳过来时带上。用 query 而不是路径参数，
 * 理由同年度科目页：这个页面本质是「带筛选的平铺列表」，
 * 年度科目只是其中一维，不是页面身份。</p>
 */
const routeYearSubjectId = computed<string | null>(() => {
  const raw = route.query.yearSubjectId
  return typeof raw === 'string' && raw.trim() ? raw.trim() : null
})

/** 查询条件。分页与筛选合并，避免两套状态互相不同步 */
const query = reactive<ExamSpecialtyListQuery>({
  pageNum: 1,
  pageSize: 10,
  yearSubjectId: null,
  keyword: '',
  status: null,
})

const loading = ref(false)
const list = ref<ExamSpecialtyVO[]>([])
const total = ref(0)

/**
 * 年度科目候选，用于筛选下拉。
 *
 * <p>只取专业科目（{@code isSpecialty: true}）：公共科目下不可能有专业方向，
 * 把它们放进筛选下拉只会制造「选了却永远查不到结果」的困惑。</p>
 */
const yearSubjectOptions = ref<ExamYearSubjectVO[]>([])
const yearSubjectLoading = ref(false)

/** 弹窗相关状态 */
const dialogVisible = ref(false)
const editingRow = ref<ExamSpecialtyVO | null>(null)

/** 加载年度科目候选（筛选用，只含专业科目） */
async function loadYearSubjects() {
  yearSubjectLoading.value = true
  try {
    const data = await fetchExamYearSubjectPage({
      pageNum: 1,
      pageSize: 100,
      isSpecialty: true,
    })
    yearSubjectOptions.value = data.list
  } catch (err) {
    ElMessage.error(err instanceof Error ? err.message : '加载专业科目列表失败')
  } finally {
    yearSubjectLoading.value = false
  }
}

/** 查询列表 */
async function loadList() {
  loading.value = true
  try {
    const params: ExamSpecialtyListQuery = {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      yearSubjectId: query.yearSubjectId || undefined,
      // 空字符串会被后端当成「搜索空值」，统一转成 undefined 不传
      keyword: query.keyword?.trim() || undefined,
      status: query.status || undefined,
    }
    const data = await fetchExamSpecialtyPage(params)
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
  query.yearSubjectId = null
  query.keyword = ''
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

/** 打开新增弹窗。下钻形态下预选年度科目 */
function handleCreate() {
  editingRow.value = null
  dialogVisible.value = true
}

/** 打开编辑弹窗 */
function handleEdit(row: ExamSpecialtyVO) {
  editingRow.value = row
  dialogVisible.value = true
}

/**
 * 删除，带二次确认。
 *
 * <p>措辞与前面几个模块不同：这里<b>不会</b>提示「可能被拒绝」，
 * 因为专业是叶子节点、没有下游引用，删除一定能成功。
 * 如果照抄前几个模块的「若已被引用会被拒绝」，运营会白担心一场。</p>
 */
async function handleDelete(row: ExamSpecialtyVO) {
  try {
    await ElMessageBox.confirm(
      `确定删除专业「${row.name}」吗？删除后可以重新添加同编码的专业。`,
      '确认删除',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    )
  } catch {
    // 用户取消，ElMessageBox 会 reject，这里静默返回
    return
  }

  try {
    await deleteExamSpecialty(row.id)
    ElMessage.success('删除成功')
    // 删掉当前页唯一一条时，页码可能越界，往前退一页
    if (list.value.length === 1 && (query.pageNum ?? 1) > 1) {
      query.pageNum = (query.pageNum ?? 1) - 1
    }
    loadList()
  } catch (err) {
    ElMessage.error(err instanceof Error ? err.message : '删除失败')
  }
}

function handleSaved() {
  loadList()
}

/**
 * 退出下钻形态，回到全部专业方向。
 *
 * <p>用 router.push 到无 query 的同一路径，让监听
 * {@code routeYearSubjectId} 的 watch 统一处理重载。</p>
 */
function exitDrillDown() {
  router.push({ path: route.path })
}

/** 格式化时间：ISO-8601 → 2026-12-16 11:45 */
function formatTime(value: string | null): string {
  if (!value) return '-'
  return value.replace('T', ' ').slice(0, 16)
}

/**
 * 父级路径文案：「项目 · 年度 · 科目」。
 *
 * <p>三层都要，缺一层就分不清 —— 「建筑工程」在多个项目下都有。
 * 任何一层为空时给兜底文案，不留空白（空白会让人以为页面出错）。</p>
 */
function parentPath(row: ExamSpecialtyVO): string {
  const project = row.projectName ?? '已删除项目'
  const year =
    row.examYear === null || row.examYear === undefined ? '未知年度' : `${row.examYear} 年`
  const subject = row.yearSubjectName ?? '已删除科目'
  return `${project} · ${year} · ${subject}`
}

/** 年度科目下拉的展示文案，与表格列保持同一套说法 */
function yearSubjectLabel(item: ExamYearSubjectVO): string {
  const project = item.projectName ?? '已删除项目'
  const year =
    item.examYear === null || item.examYear === undefined ? '未知年度' : `${item.examYear} 年`
  return `${project} · ${year} · ${item.nameSnapshot}`
}

/** 页头标题。下钻形态下说明「看的是哪个科目」，否则页面和菜单进来长得一样 */
const pageTitle = computed(() => {
  if (!routeYearSubjectId.value) return '专业方向'
  const subject = yearSubjectOptions.value.find((y) => y.id === routeYearSubjectId.value)
  if (!subject) return '专业方向'
  return `${subject.nameSnapshot} · 专业方向`
})

/**
 * 监听 URL 上的年度科目筛选。
 *
 * <p>不用 onMounted 单独初始化：从年度科目页下钻过来时，路径没变（只是 query
 * 变了），Vue Router 会复用组件实例，不会重新挂载。
 * 用 watch + immediate 让「首次进入」和「切换科目」走同一条路径。</p>
 */
watch(
  routeYearSubjectId,
  (yearSubjectId) => {
    query.yearSubjectId = yearSubjectId
    query.pageNum = 1
    loadList()
  },
  { immediate: true },
)

onMounted(loadYearSubjects)
</script>

<template>
  <div class="page-container">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <div class="header-left">
            <el-button v-if="routeYearSubjectId" link class="back-link" @click="exitDrillDown">
              ← 查看全部专业
            </el-button>
            <span class="card-title">{{ pageTitle }}</span>
            <span class="header-hint">仅专业科目可配置专业方向</span>
          </div>
          <el-button type="primary" @click="handleCreate">新增专业</el-button>
        </div>
      </template>

      <!-- 筛选区 -->
      <el-form :inline="true" class="filter-form" @submit.prevent="handleSearch">
        <el-form-item label="所属科目">
          <el-select
            v-model="query.yearSubjectId"
            placeholder="全部专业科目"
            clearable
            filterable
            :loading="yearSubjectLoading"
            style="width: 280px"
            @change="handleSearch"
          >
            <el-option
              v-for="item in yearSubjectOptions"
              :key="item.id"
              :label="yearSubjectLabel(item)"
              :value="item.id"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="关键字">
          <el-input
            v-model="query.keyword"
            placeholder="专业名称或编码"
            clearable
            style="width: 180px"
            @keyup.enter="handleSearch"
          />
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
        <!-- 主标题是专业名，副标题是「项目 · 年度 · 科目」完整路径 -->
        <el-table-column label="专业" min-width="240">
          <template #default="{ row }">
            <div class="specialty-cell">
              <span class="specialty-name">
                {{ row.name }}
                <el-tag v-if="row.code" size="small" type="info" class="code-tag">
                  {{ row.code }}
                </el-tag>
              </span>
              <span :class="['specialty-parent', { 'parent-deleted': !row.projectName }]">
                {{ parentPath(row) }}
              </span>
            </div>
          </template>
        </el-table-column>

        <!--
          脏数据提示：专业挂在公共科目下。正常不会出现（后端新增时就拦了），
          但历史数据或直接改库可能产生。显式标出来，便于运营发现并清理。
        -->
        <el-table-column label="数据校验" width="130" align="center">
          <template #default="{ row }">
            <el-tooltip
              v-if="row.yearSubjectIsSpecialty === false"
              content="该专业挂在公共科目下，属于异常数据。公共科目不应有专业方向，请编辑后改挂到专业科目。"
              placement="top"
            >
              <el-tag type="danger" size="small" disable-transitions>父级非专业</el-tag>
            </el-tooltip>
            <span v-else class="ok-mark">正常</span>
          </template>
        </el-table-column>

        <el-table-column label="展示状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="displayStatusTagType(row.status)" disable-transitions>
              {{ displayStatusLabel(row.status) }}
            </el-tag>
          </template>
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

        <el-table-column label="操作" width="140" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="handleEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>

        <template #empty>
          <el-empty description="该科目还没有配置专业方向">
            <el-button type="primary" @click="handleCreate">
              {{ routeYearSubjectId ? '为该科目新增专业' : '新增第一个专业' }}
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

    <!-- 新增 / 编辑弹窗。下钻形态下预选年度科目 -->
    <ExamSpecialtyFormDialog
      v-model:visible="dialogVisible"
      :row="editingRow"
      :preset-year-subject-id="routeYearSubjectId"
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

/* 说明「只有专业科目能配」，避免运营在公共科目下找不到入口时困惑 */
.header-hint {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.filter-form {
  margin-bottom: 4px;
}

/* 专业名与其父级路径分层显示：一眼能看出「哪个项目哪一年的哪门课」 */
.specialty-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.specialty-name {
  font-weight: 500;
}

.code-tag {
  margin-left: 6px;
  font-weight: 400;
}

.specialty-parent {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

/* 项目已删除时用弱化色，提示这是历史数据 */
.parent-deleted {
  color: var(--el-text-color-placeholder);
  font-style: italic;
}

/* 「正常」用极轻的灰：它不该抢走异常标签的注意力 */
.ok-mark {
  font-size: 12px;
  color: var(--el-text-color-placeholder);
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
