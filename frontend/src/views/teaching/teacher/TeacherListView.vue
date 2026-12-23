<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { deleteTeacher, fetchTeacherPage } from '@/api/teaching'
import type { TeachingTeacherQuery } from '@/api/teaching'
import type { TeachingTeacherAdminVO } from '@/types/teaching'
import { useAuthStore } from '@/stores/auth'
import { PERMISSIONS } from '@/types/permission'
import { DISPLAY_STATUS, DISPLAY_STATUS_OPTIONS } from '@/utils/dict'
import TeacherFormDialog from '@/components/teaching/TeacherFormDialog.vue'

/**
 * 讲师列表页。
 *
 * <h3>讲师是教学体系的起点</h3>
 * <p>它没有上游依赖，所以本页是整个教学体系的第一站。后续的课程、章节、
 * 课时都会引用这里的记录。</p>
 *
 * <h3>为什么列表要显示「课程数」</h3>
 * <p>删除讲师前需要知道影响范围。没有这个数字，运营只能点删除试一下，
 * 被拒绝后再去查是哪几门课用了它。</p>
 *
 * <p>有了数字，能直接判断：0 可以删，1 门课去改一下，20 门课得排期处理。</p>
 */

const authStore = useAuthStore()

const loading = ref(false)
const list = ref<TeachingTeacherAdminVO[]>([])
const total = ref(0)

const query = reactive<TeachingTeacherQuery>({
  pageNum: 1,
  pageSize: 10,
  keyword: '',
  cooperationType: '',
  status: '',
})

/** 合作类型选项。与后端 {@code CooperationType} 枚举一一对应 */
const COOPERATION_TYPE_OPTIONS = [
  { label: '自营', value: 'INTERNAL' },
  { label: '外部合作', value: 'EXTERNAL' },
]

/**
 * 合作类型的展示文案。
 *
 * <p>为什么不直接用后端的值：{@code INTERNAL} 对运营不直观。
 * 映射放在前端，后端保持"机器可读"的枚举值。</p>
 */
const COOPERATION_TYPE_LABELS: Record<string, string> = {
  INTERNAL: '自营',
  EXTERNAL: '外部合作',
}

function cooperationTypeLabel(type: string | null): string {
  return type ? (COOPERATION_TYPE_LABELS[type] ?? type) : '-'
}

/** 合作类型的标签颜色：自营用主色，外部合作用警告色（提示需要关注结算） */
function cooperationTypeTagType(type: string | null): string {
  return type === 'EXTERNAL' ? 'warning' : 'primary'
}

// ---- 权限 ----
const canAdd = computed(() => authStore.hasPermission(PERMISSIONS.TEACHER_ADD))
const canUpdate = computed(() => authStore.hasPermission(PERMISSIONS.TEACHER_UPDATE))
const canDelete = computed(() => authStore.hasPermission(PERMISSIONS.TEACHER_DELETE))

// ---- 加载 ----
async function loadList() {
  loading.value = true
  try {
    const data = await fetchTeacherPage({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: query.keyword || undefined,
      cooperationType: query.cooperationType || undefined,
      status: query.status || undefined,
    })
    list.value = data.list
    total.value = data.total
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载失败')
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.pageNum = 1
  loadList()
}

function handleReset() {
  query.keyword = ''
  query.cooperationType = ''
  query.status = ''
  query.pageNum = 1
  loadList()
}

// ---- 新增 / 编辑 ----
const dialogVisible = ref(false)
const editingRow = ref<TeachingTeacherAdminVO | null>(null)

function handleCreate() {
  editingRow.value = null
  dialogVisible.value = true
}

function handleEdit(row: TeachingTeacherAdminVO) {
  editingRow.value = row
  dialogVisible.value = true
}

function handleSaved() {
  loadList()
}

// ---- 删除 ----
/**
 * 删除讲师。
 *
 * <p><b>二次确认里带上课程数</b>：如果讲师被引用，删除一定会失败。
 * 与其让用户点确定后看到报错，不如在确认框里就提示"这个讲师还被 3 门课用着"，
 * 让用户先决定要不要继续。</p>
 *
 * <p>但确认框不阻止提交——引用状态可能在打开确认框后变化（别人刚建了课程），
 * 真正的判定仍以后端为准。</p>
 */
async function handleDelete(row: TeachingTeacherAdminVO) {
  const hasCourses = row.courseCount > 0
  const tip = hasCourses
    ? `「${row.name}」已被 ${row.courseCount} 门课程引用，删除会被拒绝。仍要尝试吗？`
    : `确定删除讲师「${row.name}」吗？`

  try {
    await ElMessageBox.confirm(tip, '删除确认', {
      type: hasCourses ? 'warning' : 'info',
      confirmButtonText: '确定删除',
      cancelButtonText: '取消',
    })
  } catch {
    // 用户取消
    return
  }

  try {
    await deleteTeacher(row.id)
    ElMessage.success('已删除')
    loadList()
  } catch (e) {
    // 后端的 409 消息带课程数量，原样展示比「删除失败」有用
    ElMessage.error(e instanceof Error ? e.message : '删除失败')
  }
}

onMounted(loadList)
</script>

<template>
  <div class="page-container">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <span class="card-title">讲师</span>
          <el-button v-if="canAdd" type="primary" size="small" @click="handleCreate">
            新增讲师
          </el-button>
        </div>
      </template>

      <el-alert type="info" :closable="false" show-icon class="tip">
        讲师是教学体系的起点，课程、章节、课时都直接或间接引用它。
        被课程引用时无法删除。
      </el-alert>

      <!-- 筛选区 -->
      <el-form :inline="true" class="filter-form" @submit.prevent="handleSearch">
        <el-form-item label="关键字">
          <el-input
            v-model="query.keyword"
            placeholder="姓名或擅长领域"
            clearable
            style="width: 200px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>

        <el-form-item label="合作类型">
          <el-select
            v-model="query.cooperationType"
            placeholder="全部"
            clearable
            style="width: 130px"
            @change="handleSearch"
          >
            <el-option
              v-for="opt in COOPERATION_TYPE_OPTIONS"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="状态">
          <el-select
            v-model="query.status"
            placeholder="全部"
            clearable
            style="width: 110px"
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

      <!-- 列表 -->
      <el-table v-loading="loading" :data="list" border stripe size="small">
        <el-table-column prop="name" label="讲师姓名" min-width="120" show-overflow-tooltip />

        <el-table-column label="合作类型" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="cooperationTypeTagType(row.cooperationType)" size="small" disable-transitions>
              {{ cooperationTypeLabel(row.cooperationType) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column prop="expertise" label="擅长领域" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ row.expertise || '-' }}</template>
        </el-table-column>

        <el-table-column prop="introduction" label="简介" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ row.introduction || '-' }}</template>
        </el-table-column>

        <el-table-column label="课程数" width="90" align="center">
          <template #default="{ row }">
            <!-- 有课程引用时用警告色，暗示"删不掉" -->
            <span :class="{ 'text-warning': row.courseCount > 0, 'text-muted': row.courseCount === 0 }">
              {{ row.courseCount }}
            </span>
          </template>
        </el-table-column>

        <el-table-column label="状态" width="80" align="center">
          <template #default="{ row }">
            <el-tag
              :type="row.status === DISPLAY_STATUS.ENABLED ? 'success' : 'info'"
              size="small"
              disable-transitions
            >
              {{ row.status === DISPLAY_STATUS.ENABLED ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="更新人" width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ row.updatedByName || '-' }}</template>
        </el-table-column>

        <el-table-column label="操作" width="130" align="center" fixed="right">
          <template #default="{ row }">
            <el-button v-if="canUpdate" link type="primary" size="small" @click="handleEdit(row)">
              编辑
            </el-button>
            <el-button v-if="canDelete" link type="danger" size="small" @click="handleDelete(row)">
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!loading && list.length === 0" description="暂无讲师，点击右上角新增" />

      <!-- 分页 -->
      <div class="pagination-wrap">
        <el-pagination
          :current-page="query.pageNum"
          :page-size="query.pageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="total"
          layout="total, sizes, prev, pager, next"
          background
          @current-change="
            (p: number) => {
              query.pageNum = p
              loadList()
            }
          "
          @size-change="
            (s: number) => {
              query.pageSize = s
              query.pageNum = 1
              loadList()
            }
          "
        />
      </div>
    </el-card>

    <!-- 新增 / 编辑弹窗 -->
    <TeacherFormDialog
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
  font-size: 15px;
  font-weight: 600;
}

.tip {
  margin-bottom: 16px;
}

.filter-form {
  margin-bottom: 8px;
}

.text-muted {
  color: var(--el-text-color-placeholder);
}

.text-warning {
  color: var(--el-color-warning);
  font-weight: 600;
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
