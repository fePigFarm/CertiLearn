<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { deleteExamSubject, fetchExamProjectPage, fetchExamSubjectPage } from '@/api/exam'
import type { ExamProjectVO, ExamSubjectListQuery, ExamSubjectVO } from '@/api/exam'
import ExamSubjectFormDialog from '@/components/exam/ExamSubjectFormDialog.vue'
import { DISPLAY_STATUS_OPTIONS, displayStatusLabel, displayStatusTagType } from '@/utils/dict'

/**
 * 考试科目管理列表页（原型 T04）。
 *
 * <h3>为什么是平铺页，而不是挂在项目下</h3>
 * <p>科目是<b>长期档案</b>：它是「建设工程经济」这门课本身，不随年度变化，
 * 也不从属于某一次考试。原型 T04 是独立菜单页，表格有「所属项目」列、
 * 支持跨项目查询，所以这里用平铺形态，{@code projectId} 只是筛选条件。</p>
 *
 * <p>与之相对，「年度科目」（T05）虽然是年度的下游数据，但后端接口同样是
 * 平铺的 {@code /exam/year-subjects}，用 {@code projectYearId} 作为筛选条件。
 * 原因是它还要支持「查某门课被哪些年度开过」这种反向查询，
 * 固定成子路径就得多开一个接口。</p>
 *
 * <p><b>前端路由和页面层级不应约束后端接口设计。</b>前端路由是为了让用户
 * 理解页面结构，接口是为了服务多个调用方，两者目标不同。
 * 页面可以从年度页点进去，接口不必因此变成子资源。</p>
 *
 * <h3>三个容易忽略的点</h3>
 * <ol>
 *   <li><b>项目可能已删除</b>：{@code projectName} 为 null 时给「已删除项目」兜底文案，
 *       空白会让人以为数据丢了</li>
 *   <li><b>关键字只搜科目</b>：后端 {@code keyword} 匹配的是科目名称与编码，
 *       不搜项目名。想看某个项目的科目请用下拉筛选，别把项目名打进关键字</li>
 *   <li><b>删除/换项目可能被拒绝</b>：科目被年度科目引用时后端返回 409，
 *       错误提示要原样透出，笼统说「删除失败」等于把可用信息扔掉</li>
 * </ol>
 */

/** 查询条件。分页与筛选合并，避免两套状态互相不同步 */
const query = reactive<ExamSubjectListQuery>({
  pageNum: 1,
  pageSize: 10,
  projectId: null,
  keyword: '',
  status: null,
})

const loading = ref(false)
const list = ref<ExamSubjectVO[]>([])
const total = ref(0)

/**
 * 项目候选，用于筛选下拉。
 *
 * <p>为什么不给一个「手输 projectId」的输入框：{@code projectId} 是 19 位雪花ID，
 * 让运营手打不现实，也容易打错；下拉是唯一合理的交互。</p>
 */
const projectOptions = ref<ExamProjectVO[]>([])
const projectLoading = ref(false)

/** 弹窗相关状态 */
const dialogVisible = ref(false)
const editingRow = ref<ExamSubjectVO | null>(null)

/** 加载项目候选（筛选用） */
async function loadProjects() {
  projectLoading.value = true
  try {
    const data = await fetchExamProjectPage({ pageNum: 1, pageSize: 100 })
    projectOptions.value = data.list
  } catch (err) {
    ElMessage.error(err instanceof Error ? err.message : '加载项目列表失败')
  } finally {
    projectLoading.value = false
  }
}

/** 查询列表 */
async function loadList() {
  loading.value = true
  try {
    const params: ExamSubjectListQuery = {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      projectId: query.projectId || undefined,
      // 空字符串会被后端当成「搜索空值」，统一转成 undefined 不传
      keyword: query.keyword?.trim() || undefined,
      status: query.status || undefined,
    }
    const data = await fetchExamSubjectPage(params)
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
  query.projectId = null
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

/** 打开新增弹窗 */
function handleCreate() {
  editingRow.value = null
  dialogVisible.value = true
}

/** 打开编辑弹窗 */
function handleEdit(row: ExamSubjectVO) {
  editingRow.value = row
  dialogVisible.value = true
}

/** 删除，带二次确认 */
async function handleDelete(row: ExamSubjectVO) {
  try {
    await ElMessageBox.confirm(
      `确定删除科目「${row.name}」吗？删除后不可恢复。若该科目已被年度科目引用，删除会被拒绝。`,
      '确认删除',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    )
  } catch {
    // 用户取消，ElMessageBox 会 reject，这里静默返回
    return
  }

  try {
    await deleteExamSubject(row.id)
    ElMessage.success('删除成功')
    // 删掉当前页唯一一条时，页码可能越界，往前退一页
    if (list.value.length === 1 && (query.pageNum ?? 1) > 1) {
      query.pageNum = (query.pageNum ?? 1) - 1
    }
    loadList()
  } catch (err) {
    // 后端在「已被年度科目引用」时返回 409，message 是具体原因，原样透出
    ElMessage.error(err instanceof Error ? err.message : '删除失败')
  }
}

/** 保存成功后的回调 */
function handleSaved() {
  loadList()
}

/**
 * 格式化时间。
 *
 * <p>后端返回 ISO-8601，截断成 {@code 2026-12-15 11:20}。
 * 不引入 dayjs：只为一个格式化加依赖不值得，且切片不受时区影响。</p>
 */
function formatTime(value: string | null): string {
  if (!value) return '-'
  return value.replace('T', ' ').slice(0, 16)
}

/**
 * 所属项目的展示文案。
 *
 * <p>项目被逻辑删除后 {@code projectName} 为 null，
 * 此时显示「已删除项目」而不是空白 —— 空白会让运营以为页面出错。</p>
 */
function projectLabel(row: ExamSubjectVO): string {
  if (!row.projectName) return '已删除项目'
  return row.projectCode ? `${row.projectName}（${row.projectCode}）` : row.projectName
}

onMounted(() => {
  loadProjects()
  loadList()
})
</script>

<template>
  <div class="page-container">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <div class="header-left">
            <span class="card-title">考试科目</span>
            <span class="header-hint">科目是长期档案，与某一年度无关</span>
          </div>
          <el-button type="primary" @click="handleCreate">新建科目</el-button>
        </div>
      </template>

      <!-- 筛选区 -->
      <el-form :inline="true" class="filter-form" @submit.prevent="handleSearch">
        <el-form-item label="所属项目">
          <el-select
            v-model="query.projectId"
            placeholder="全部项目"
            clearable
            filterable
            :loading="projectLoading"
            style="width: 200px"
            @change="handleSearch"
          >
            <el-option
              v-for="item in projectOptions"
              :key="item.id"
              :label="item.code ? `${item.name}（${item.code}）` : item.name"
              :value="item.id"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="关键字">
          <el-input
            v-model="query.keyword"
            placeholder="科目名称或编码"
            clearable
            style="width: 200px"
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
        <el-table-column label="所属项目" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <span :class="{ 'project-deleted': !row.projectName }">{{ projectLabel(row) }}</span>
          </template>
        </el-table-column>

        <el-table-column prop="name" label="科目名称" min-width="180" show-overflow-tooltip />

        <el-table-column label="科目编码" width="140">
          <template #default="{ row }">{{ row.code || '-' }}</template>
        </el-table-column>

        <el-table-column label="展示状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="displayStatusTagType(row.status)" disable-transitions>
              {{ displayStatusLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="科目描述" min-width="200" show-overflow-tooltip>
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

        <el-table-column label="操作" width="140" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="handleEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>

        <template #empty>
          <el-empty description="暂无考试科目">
            <el-button type="primary" @click="handleCreate">新建第一个科目</el-button>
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
    <ExamSubjectFormDialog
      v-model:visible="dialogVisible"
      :row="editingRow"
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

.card-title {
  font-size: 16px;
  font-weight: 600;
}

/* 一句话说明「科目为什么是独立菜单」，避免运营把它当成某个项目的子项 */
.header-hint {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.filter-form {
  margin-bottom: 4px;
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
