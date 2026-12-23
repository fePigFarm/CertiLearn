<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { fetchTeacherPage, updateTeacher } from '@/api/teaching'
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
 * <h3>没有删除，只有上线 / 下线</h3>
 * <p>讲师不提供删除能力。下线通过把 {@code status} 改成 {@code DISABLED}
 * 实现，走的是同一个 {@code PUT} 接口。</p>
 *
 * <p>为什么不做删除：</p>
 * <ul>
 *   <li><b>历史可追溯</b>：三年前的课程是谁讲的，删了讲师就查不到</li>
 *   <li><b>被引用概率高</b>：讲师是业务链起点，几乎被所有课程引用</li>
 * </ul>
 *
 * <h3>为什么列表要显示「课程数」</h3>
 * <p>下线前需要知道影响范围。有数字才能判断：0 门课可以放心下线，
 * 20 门课得先和运营确认。</p>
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

// ---- 上线 / 下线 ----
/**
 * 切换讲师的上线状态。
 *
 * <h3>为什么复用 update 接口</h3>
 * <p>下线只是把 {@code status} 改成 {@code DISABLED}，和"改简介"没有本质区别。
 * 单独开一个 {@code PUT /{id}/status} 会让权限码分裂——
 * 改状态要不要单独授权？能改讲师的人本来就能改状态。</p>
 *
 * <h3>为什么提交完整字段</h3>
 * <p>后端的 {@code update} 是<b>覆盖式</b>更新：{@code updateById} 会写入
 * 实体里所有非 null 字段。如果只传 {@code status}，其他字段为 null 时
 * MyBatis-Plus 不会更新它们（只更新非 null），看起来能工作——
 * 但这是依赖了实现细节。传完整字段更稳妥，也避免将来改成
 * 全量更新时出错。</p>
 *
 * <h3>下线前的确认</h3>
 * <p>被课程引用时给出提示。与删除不同，<b>下线不会被拒绝</b>——
 * 已关联的课程不受影响，这是刻意设计（否则停用一个讲师会让一批在线课程下架）。</p>
 */
async function handleToggleStatus(row: TeachingTeacherAdminVO) {
  const isEnabled = row.status === DISPLAY_STATUS.ENABLED
  const action = isEnabled ? '下线' : '上线'
  const tip = isEnabled
    ? row.courseCount > 0
      ? `「${row.name}」正被 ${row.courseCount} 门课程使用。下线后这些课程不受影响，但该讲师不能再被新课程选用。`
      : `确定将「${row.name}」下线吗？下线后不能再被新课程选用。`
    : `确定将「${row.name}」重新上线吗？`

  try {
    await ElMessageBox.confirm(tip, `${action}确认`, {
      type: isEnabled && row.courseCount > 0 ? 'warning' : 'info',
      confirmButtonText: `确定${action}`,
      cancelButtonText: '取消',
    })
  } catch {
    // 用户取消
    return
  }

  try {
    await updateTeacher(row.id, {
      name: row.name,
      cooperationType: row.cooperationType,
      introduction: row.introduction ?? '',
      expertise: row.expertise ?? '',
      status: isEnabled ? DISPLAY_STATUS.DISABLED : DISPLAY_STATUS.ENABLED,
    })
    ElMessage.success(`已${action}`)
    loadList()
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : `${action}失败`)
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
        讲师不提供删除，只支持上线 / 下线——下线后不能再被新课程选用，已关联的课程不受影响。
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

        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag
              :type="row.status === DISPLAY_STATUS.ENABLED ? 'success' : 'info'"
              size="small"
              disable-transitions
            >
              {{ row.status === DISPLAY_STATUS.ENABLED ? '已上线' : '已下线' }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="更新人" width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ row.updatedByName || '-' }}</template>
        </el-table-column>

        <el-table-column label="操作" width="140" align="center" fixed="right">
          <template #default="{ row }">
            <el-button v-if="canUpdate" link type="primary" size="small" @click="handleEdit(row)">
              编辑
            </el-button>
            <!--
              上线 / 下线切换。用 link 按钮而不是开关组件：
              开关会让人误以为改动即时生效，而这里需要二次确认。
            -->
            <el-button
              v-if="canUpdate"
              link
              :type="row.status === DISPLAY_STATUS.ENABLED ? 'warning' : 'success'"
              size="small"
              @click="handleToggleStatus(row)"
            >
              {{ row.status === DISPLAY_STATUS.ENABLED ? '下线' : '上线' }}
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
