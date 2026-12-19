<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { deleteExamProject, fetchExamProjectPage } from '@/api/exam'
import type { ExamProjectListQuery, ExamProjectVO } from '@/api/exam'
import ExamProjectFormDialog from '@/components/exam/ExamProjectFormDialog.vue'
import { PROJECT_STATUS_OPTIONS, projectStatusLabel, projectStatusTagType } from '@/utils/dict'
import { PERMISSIONS } from '@/types/permission'
import { dateToYear, isDisabledYear, yearToDate } from '@/utils/year'

/**
 * 考试项目管理列表页（原型 T02）。
 *
 * <h3>本页演示的五个要点</h3>
 * <ol>
 *   <li><b>查询条件与分页联动</b>：改条件要回到第 1 页，改页码不发新查询条件</li>
 *   <li><b>加载态与空态</b>：表格 v-loading，无数据时给引导</li>
 *   <li><b>错误处理</b>：接口失败用 ElMessage 提示，不吞掉异常</li>
 *   <li><b>删除二次确认</b>：误删的代价远高于多点一次按钮</li>
 *   <li><b>时间格式化</b>：后端给 ISO-8601，页面上要变成人能读的样子</li>
 * </ol>
 *
 * <h3>为什么不把列表数据放 Pinia</h3>
 * <p>Pinia 适合跨页面共享的状态（登录用户、全局配置）。列表数据是页面私有的，
 * 放 store 只会增加「什么时候该清空」的心智负担。除非有多个页面需要共享同一份列表，
 * 否则留在组件内即可。</p>
 */

/** 查询条件。与分页参数合并在一起，避免两套状态互相不同步 */
const query = reactive<ExamProjectListQuery>({
  pageNum: 1,
  pageSize: 10,
  keyword: '',
  status: null,
  mainYear: null,
})

const router = useRouter()

const loading = ref(false)
const list = ref<ExamProjectVO[]>([])
const total = ref(0)

/**
 * 主推年度筛选框的双向桥接。
 *
 * <p>{@code el-date-picker} 的 v-model 是 {@code Date | null}，
 * {@link query.mainYear} 与请求参数是 {@code number | null}。
 * 用带 setter 的 computed 转换，让后面的 {@code loadList} /
 * {@code handleReset} 完全不用感知 Date 的存在。</p>
 */
const mainYearPicker = computed<Date | null>({
  get: () => yearToDate(query.mainYear),
  set: (date) => {
    query.mainYear = dateToYear(date)
  },
})

/** 弹窗相关状态 */
const dialogVisible = ref(false)
const editingRow = ref<ExamProjectVO | null>(null)

/** 查询列表 */
async function loadList() {
  loading.value = true
  try {
    // 后端不接受空字符串作为筛选条件（会被当成"搜索空字符串"），这里清理掉
    const params: ExamProjectListQuery = {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: query.keyword?.trim() || undefined,
      status: query.status || undefined,
      mainYear: query.mainYear ?? undefined,
    }
    const data = await fetchExamProjectPage(params)
    list.value = data.list
    total.value = data.total
  } catch (err) {
    ElMessage.error(err instanceof Error ? err.message : '加载失败')
    // 失败时清空列表，避免展示上一次的陈旧数据让运营误判
    list.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

/**
 * 搜索。
 *
 * <p>必须重置到第 1 页：如果当前在第 3 页，加了筛选条件后结果可能只有 1 页，
 * 停留在第 3 页会看到空表格，运营会以为"没数据"。</p>
 */
function handleSearch() {
  query.pageNum = 1
  loadList()
}

/** 重置筛选条件 */
function handleReset() {
  query.keyword = ''
  query.status = null
  query.mainYear = null
  query.pageNum = 1
  loadList()
}

/** 页码或每页条数变化 */
function handlePageChange(page: number) {
  query.pageNum = page
  loadList()
}

function handleSizeChange(size: number) {
  query.pageSize = size
  // 每页条数变了，页码可能越界，回到第 1 页最稳
  query.pageNum = 1
  loadList()
}

/** 打开新增弹窗 */
function handleCreate() {
  editingRow.value = null
  dialogVisible.value = true
}

/** 打开编辑弹窗 */
function handleEdit(row: ExamProjectVO) {
  editingRow.value = row
  dialogVisible.value = true
}

/**
 * 跳转到该项目的年度列表（原型 T02 → T03 的嵌套关系）。
 *
 * <p>用路径参数 {@code /teaching/exam/projects/:id/years} 而不是 query：
 * 「某个项目的年度」在语义上是项目的子资源，年度页据此渲染成
 * 「该项目专属视图」——页头显示项目名、隐藏「所属项目」列、新建时锁定项目。
 * 若用 query 表达，页面无法区分「从项目进来」和「主动筛选」，只能退化成一个提示条。</p>
 */
function handleViewYears(row: ExamProjectVO) {
  router.push({ name: 'teaching-exam-project-years', params: { projectId: row.id } })
}

/** 删除，带二次确认 */
async function handleDelete(row: ExamProjectVO) {
  try {
    await ElMessageBox.confirm(`确定删除「${row.name}」吗？删除后不可恢复。`, '确认删除', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
  } catch {
    // 用户点了取消，ElMessageBox 会 reject，这里静默返回
    return
  }

  try {
    await deleteExamProject(row.id)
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

/** 保存成功后的回调 */
function handleSaved() {
  loadList()
}

/**
 * 格式化时间。
 *
 * <p>后端返回 ISO-8601（{@code 2026-12-04T18:39:52.585}），
 * 直接展示对运营很不友好。这里截断成 {@code 2026-12-04 18:39}。</p>
 *
 * <p>为什么不用 dayjs：只为一个格式化引入 2KB 依赖不值得。
 * 若将来需要相对时间（"3 分钟前"）、时区转换，再引入。</p>
 */
function formatTime(value: string | null): string {
  if (!value) return '-'
  // ISO 字符串格式固定，直接切片比 new Date() 更省事，也不受时区影响
  return value.replace('T', ' ').slice(0, 16)
}

onMounted(loadList)
</script>

<template>
  <div class="page-container">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <span class="card-title">考试项目</span>
          <el-button v-permission="PERMISSIONS.PROJECT_ADD" type="primary" @click="handleCreate">
            新建项目
          </el-button>
        </div>
      </template>

      <!-- 筛选区 -->
      <el-form :inline="true" class="filter-form" @submit.prevent="handleSearch">
        <el-form-item label="关键字">
          <el-input
            v-model="query.keyword"
            placeholder="名称或编码"
            clearable
            style="width: 200px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>

        <el-form-item label="状态">
          <el-select
            v-model="query.status"
            placeholder="全部"
            clearable
            style="width: 140px"
            @change="handleSearch"
          >
            <el-option
              v-for="opt in PROJECT_STATUS_OPTIONS"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="主推年度">
          <!-- 同年度页：只能选到年，超范围年份置灰 -->
          <el-date-picker
            v-model="mainYearPicker"
            type="year"
            format="YYYY 年"
            placeholder="全部"
            :clearable="true"
            :disabled-date="isDisabledYear"
            style="width: 140px"
            @change="handleSearch"
          />
        </el-form-item>

        <el-form-item>
          <el-button type="primary" native-type="submit">查询</el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>

      <!-- 表格 -->
      <el-table v-loading="loading" :data="list" border stripe style="width: 100%">
        <el-table-column prop="name" label="项目名称" min-width="160" show-overflow-tooltip />
        <el-table-column prop="code" label="编码" width="140">
          <template #default="{ row }">{{ row.code || '-' }}</template>
        </el-table-column>
        <el-table-column prop="mainYear" label="主推年度" width="110" align="center">
          <template #default="{ row }">{{ row.mainYear ?? '-' }}</template>
        </el-table-column>
        <el-table-column prop="sort" label="排序" width="80" align="center" />
        <el-table-column prop="status" label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="projectStatusTagType(row.status)" disable-transitions>
              {{ projectStatusLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="description" label="描述" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ row.description || '-' }}</template>
        </el-table-column>
        <el-table-column label="创建人" width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ row.createdByName || '-' }}</template>
        </el-table-column>
        <el-table-column label="更新人" width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ row.updatedByName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="updatedAt" label="更新时间" width="150">
          <template #default="{ row }">{{ formatTime(row.updatedAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="handleViewYears(row)">查看年度</el-button>
            <el-button
              v-permission="PERMISSIONS.PROJECT_UPDATE"
              link
              type="primary"
              @click="handleEdit(row)"
            >
              编辑
            </el-button>
            <el-button
              v-permission="PERMISSIONS.PROJECT_DELETE"
              link
              type="danger"
              @click="handleDelete(row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>

        <template #empty>
          <el-empty description="暂无考试项目">
            <el-button v-permission="PERMISSIONS.PROJECT_ADD" type="primary" @click="handleCreate">
              新建第一个项目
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

    <!-- 新增 / 编辑弹窗 -->
    <ExamProjectFormDialog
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

.card-title {
  font-size: 16px;
  font-weight: 600;
}

.filter-form {
  margin-bottom: 4px;
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
