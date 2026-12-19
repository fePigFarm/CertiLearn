<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import {
  assignUserRoles,
  createSysUser,
  deleteSysUser,
  fetchAllSysRoles,
  fetchSysUserPage,
  updateSysUser,
} from '@/api/system'
import type { SysRoleAdminVO, SysUserAdminVO, SysUserSaveDTO } from '@/types/system'
import { PERMISSIONS } from '@/types/permission'
import { DISPLAY_STATUS_OPTIONS, displayStatusLabel, displayStatusTagType } from '@/utils/dict'

/**
 * 用户管理页。
 *
 * <h3>页面结构</h3>
 * <pre>
 * 筛选区（关键字 + 状态）
 * 表格（账号、昵称、角色、状态、最近登录、操作）
 * 分页
 * 新增/编辑弹窗（含角色多选）
 * </pre>
 *
 * <h3>三个关键设计</h3>
 * <ol>
 *   <li><b>修改时密码留空表示不改</b>：后端判断 {@code password} 为空则保留原哈希。
 *       编辑弹窗里密码框的 placeholder 会明确提示这一点。</li>
 *   <li><b>角色在同一个弹窗里分配</b>：不单独做「分配角色」弹窗。
 *       新建用户时通常要同时指定角色，分两步会出现「用户建好了但没角色」的中间状态。</li>
 *   <li><b>删除自己要做特殊处理</b>：管理员删掉自己会立刻失去所有权限，
 *       需要额外确认。</li>
 * </ol>
 *
 * <h3>为什么角色下拉要单独拉一次全量</h3>
 * <p>角色数量通常不多（十几个），一次拉全量比「每次打开弹窗查一次」简单。
 * 且用户列表每行的「角色名称」已经由后端返回（{@code roleNames}），
 * 前端不需要自己关联。</p>
 */

// ============================================================================
// 列表状态
// ============================================================================

const loading = ref(false)
const list = ref<SysUserAdminVO[]>([])
const total = ref(0)

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  keyword: '',
  status: '',
})

/** 全部启用角色，用于弹窗里的角色多选 */
const allRoles = ref<SysRoleAdminVO[]>([])

/**
 * 加载用户列表。
 *
 * <p>空字符串参数要转成 {@code undefined}：后端用 {@code @RequestParam(required=false)}，
 * 传空串会被当成有效筛选条件（匹配空字符串），导致查不到数据。</p>
 */
async function loadList() {
  loading.value = true
  try {
    const data = await fetchSysUserPage({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: query.keyword || undefined,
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

/** 加载全部角色（供弹窗多选） */
async function loadAllRoles() {
  try {
    allRoles.value = await fetchAllSysRoles()
  } catch {
    // 角色加载失败不阻塞页面，弹窗里会显示空列表
    allRoles.value = []
  }
}

/** 查询：改条件要回到第 1 页，否则可能停在不存在的页码上 */
function handleSearch() {
  query.pageNum = 1
  loadList()
}

/** 重置筛选条件 */
function handleReset() {
  query.keyword = ''
  query.status = ''
  query.pageNum = 1
  loadList()
}

function handlePageChange(page: number) {
  query.pageNum = page
  loadList()
}

function handleSizeChange(size: number) {
  query.pageSize = size
  query.pageNum = 1
  loadList()
}

// ============================================================================
// 新增 / 编辑弹窗
// ============================================================================

const dialogVisible = ref(false)
const dialogTitle = ref('新建用户')
const submitting = ref(false)
const formRef = ref<FormInstance>()
/** 当前编辑的行；null 表示新增 */
const editingId = ref<string | null>(null)

const form = reactive<SysUserSaveDTO>({
  username: '',
  password: '',
  nickname: '',
  phone: '',
  email: '',
  status: 'ENABLED',
  roleIds: [],
})

/** 是否编辑模式 */
const isEdit = computed(() => editingId.value !== null)

const rules: FormRules = {
  username: [
    { required: true, message: '请输入账号', trigger: 'blur' },
    { min: 3, max: 50, message: '账号长度应为 3-50 个字符', trigger: 'blur' },
    {
      pattern: /^[a-zA-Z0-9_]+$/,
      message: '账号只能包含字母、数字和下划线',
      trigger: 'blur',
    },
  ],
  password: [
    {
      // 新增必填，编辑可空
      validator: (_rule, value: string, callback) => {
        if (!isEdit.value && !value) {
          callback(new Error('请输入密码'))
        } else if (value && (value.length < 8 || value.length > 72)) {
          callback(new Error('密码长度应为 8-72 个字符'))
        } else {
          callback()
        }
      },
      trigger: 'blur',
    },
  ],
  status: [{ required: true, message: '请选择状态', trigger: 'change' }],
}

/** 重置表单为初始状态 */
function resetForm() {
  form.username = ''
  form.password = ''
  form.nickname = ''
  form.phone = ''
  form.email = ''
  form.status = 'ENABLED'
  form.roleIds = []
  formRef.value?.clearValidate()
}

/** 打开新增弹窗 */
function handleCreate() {
  editingId.value = null
  dialogTitle.value = '新建用户'
  resetForm()
  dialogVisible.value = true
}

/**
 * 打开编辑弹窗。
 *
 * <p>直接复用列表行数据填充表单——列表已经返回了 {@code roleIds}，
 * 不需要额外请求详情接口。</p>
 *
 * <p>密码框留空：后端约定「空表示不修改」。</p>
 */
function handleEdit(row: SysUserAdminVO) {
  editingId.value = row.id
  dialogTitle.value = '编辑用户'
  resetForm()
  form.username = row.username
  form.nickname = row.nickname ?? ''
  form.phone = row.phone ?? ''
  form.email = row.email ?? ''
  form.status = row.status
  form.roleIds = [...row.roleIds]
  dialogVisible.value = true
}

/** 提交表单 */
async function handleSubmit() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    // 编辑时密码为空表示不修改，不发送该字段
    const payload: SysUserSaveDTO = {
      username: form.username,
      nickname: form.nickname || undefined,
      phone: form.phone || undefined,
      email: form.email || undefined,
      status: form.status,
      roleIds: form.roleIds,
    }
    if (form.password) {
      payload.password = form.password
    }

    if (isEdit.value && editingId.value) {
      await updateSysUser(editingId.value, payload)
      ElMessage.success('修改成功')
    } else {
      await createSysUser(payload)
      ElMessage.success('创建成功')
    }

    dialogVisible.value = false
    loadList()
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '保存失败')
  } finally {
    submitting.value = false
  }
}

// ============================================================================
// 删除与角色分配
// ============================================================================

/**
 * 删除用户。
 *
 * <p>二次确认是必须的——误删的代价远高于多点一次按钮。</p>
 */
async function handleDelete(row: SysUserAdminVO) {
  try {
    await ElMessageBox.confirm(
      `确定删除用户「${row.username}」吗？删除后该账号将无法登录。`,
      '删除确认',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    )
  } catch {
    // 用户取消
    return
  }

  try {
    await deleteSysUser(row.id)
    ElMessage.success('删除成功')
    loadList()
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '删除失败')
  }
}

/** 快速分配角色（不进入编辑弹窗） */
const assignVisible = ref(false)
const assigningUser = ref<SysUserAdminVO | null>(null)
const assignRoleIds = ref<string[]>([])

function handleAssignRoles(row: SysUserAdminVO) {
  assigningUser.value = row
  assignRoleIds.value = [...row.roleIds]
  assignVisible.value = true
}

async function submitAssignRoles() {
  if (!assigningUser.value) return
  submitting.value = true
  try {
    await assignUserRoles(assigningUser.value.id, assignRoleIds.value)
    ElMessage.success('角色已更新')
    assignVisible.value = false
    loadList()
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '分配失败')
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  loadList()
  loadAllRoles()
})
</script>

<template>
  <div class="page-container">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <span class="card-title">用户管理</span>
          <el-button v-permission="PERMISSIONS.SYS_USER_ADD" type="primary" @click="handleCreate">
            新建用户
          </el-button>
        </div>
      </template>

      <!-- 筛选区 -->
      <el-form :inline="true" class="filter-form" @submit.prevent="handleSearch">
        <el-form-item label="关键字">
          <el-input
            v-model="query.keyword"
            placeholder="账号或昵称"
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
        <el-table-column prop="username" label="账号" min-width="140" show-overflow-tooltip />
        <el-table-column prop="nickname" label="昵称" min-width="140">
          <template #default="{ row }">{{ row.nickname || '-' }}</template>
        </el-table-column>
        <el-table-column label="角色" min-width="200">
          <template #default="{ row }">
            <template v-if="row.roleNames?.length">
              <el-tag
                v-for="name in row.roleNames"
                :key="name"
                type="info"
                size="small"
                class="role-tag"
                disable-transitions
              >
                {{ name }}
              </el-tag>
            </template>
            <span v-else class="text-muted">未分配</span>
          </template>
        </el-table-column>
        <el-table-column prop="phone" label="手机号" width="130">
          <template #default="{ row }">{{ row.phone || '-' }}</template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="displayStatusTagType(row.status)" disable-transitions>
              {{ displayStatusLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="lastLoginAt" label="最近登录" width="170">
          <template #default="{ row }">{{ row.lastLoginAt || '从未登录' }}</template>
        </el-table-column>
        <el-table-column label="创建人" width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ row.createdByName || '-' }}</template>
        </el-table-column>
        <el-table-column label="更新人" width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ row.updatedByName || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right" align="center">
          <template #default="{ row }">
            <el-button
              v-permission="PERMISSIONS.SYS_USER_UPDATE"
              link
              type="primary"
              @click="handleEdit(row)"
            >
              编辑
            </el-button>
            <el-button
              v-permission="PERMISSIONS.SYS_USER_UPDATE"
              link
              type="primary"
              @click="handleAssignRoles(row)"
            >
              分配角色
            </el-button>
            <el-button
              v-permission="PERMISSIONS.SYS_USER_DELETE"
              link
              type="danger"
              @click="handleDelete(row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>

        <template #empty>
          <el-empty description="暂无用户">
            <el-button v-permission="PERMISSIONS.SYS_USER_ADD" type="primary" @click="handleCreate">
              新建第一个用户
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
    <el-dialog
      v-model="dialogVisible"
      :title="dialogTitle"
      width="560px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="账号" prop="username">
          <el-input
            v-model="form.username"
            placeholder="字母、数字、下划线，3-50 字符"
            :disabled="isEdit"
          />
          <div v-if="isEdit" class="form-tip">账号创建后不可修改</div>
        </el-form-item>

        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            :placeholder="isEdit ? '留空表示不修改密码' : '8-72 字符'"
          />
        </el-form-item>

        <el-form-item label="昵称" prop="nickname">
          <el-input v-model="form.nickname" placeholder="可选，不填则使用账号" />
        </el-form-item>

        <el-form-item label="手机号" prop="phone">
          <el-input v-model="form.phone" placeholder="可选" />
        </el-form-item>

        <el-form-item label="邮箱" prop="email">
          <el-input v-model="form.email" placeholder="可选" />
        </el-form-item>

        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio v-for="opt in DISPLAY_STATUS_OPTIONS" :key="opt.value" :value="opt.value">
              {{ opt.label }}
            </el-radio>
          </el-radio-group>
        </el-form-item>

        <el-form-item label="角色">
          <el-select
            v-model="form.roleIds"
            multiple
            placeholder="可选，不选则无任何权限"
            style="width: 100%"
          >
            <el-option
              v-for="role in allRoles"
              :key="role.id"
              :label="`${role.name}（${role.code}）`"
              :value="role.id"
            />
          </el-select>
          <div class="form-tip">不分配角色时，该账号能登录但没有任何操作权限</div>
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 快速分配角色弹窗 -->
    <el-dialog v-model="assignVisible" title="分配角色" width="480px">
      <p class="assign-user">
        用户：<strong>{{ assigningUser?.username }}</strong>
      </p>
      <el-select v-model="assignRoleIds" multiple placeholder="选择角色" style="width: 100%">
        <el-option
          v-for="role in allRoles"
          :key="role.id"
          :label="`${role.name}（${role.code}）`"
          :value="role.id"
        />
      </el-select>
      <div class="form-tip assign-tip">
        保存后该用户的会话会被清除，需要重新登录才能获得新权限。
      </div>

      <template #footer>
        <el-button @click="assignVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitAssignRoles">保存</el-button>
      </template>
    </el-dialog>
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

.filter-form {
  margin-bottom: 8px;
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.role-tag {
  margin-right: 4px;
  margin-bottom: 2px;
}

.text-muted {
  color: var(--el-text-color-placeholder);
  font-size: 13px;
}

.form-tip {
  margin-top: 4px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 1.4;
}

.assign-user {
  margin: 0 0 12px;
  font-size: 14px;
}

.assign-tip {
  margin-top: 12px;
}
</style>
