<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import {
  assignRolePermissions,
  createSysRole,
  deleteSysRole,
  fetchSysPermissionPage,
  fetchSysRolePage,
  updateSysRole,
} from '@/api/system'
import type { SysPermissionAdminVO, SysRoleAdminVO, SysRoleSaveDTO } from '@/types/system'
import { PERMISSIONS } from '@/types/permission'
import { DISPLAY_STATUS_OPTIONS, displayStatusLabel, displayStatusTagType } from '@/utils/dict'

/**
 * 角色管理页。
 *
 * <h3>本页是 RBAC 的核心界面</h3>
 * <p>「角色是权限的打包箱」这句话，在这里变成可视化的勾选操作。
 * 用户通过角色获得权限的链路是：</p>
 * <pre>
 * 用户管理页 → 给用户选角色
 * 角色管理页 → 给角色勾权限   ← 本页
 * 最终效果：用户 → 角色 → 权限
 * </pre>
 *
 * <h3>权限按「模块:资源」分组展示</h3>
 * <p>29 个权限平铺成一个长列表，管理员很难找到要勾哪个。
 * 按 {@code code} 的前两段分组（如 {@code exam:project}、{@code system:user}），
 * 每组一个卡片，勾选时一眼能看出「这个角色能操作哪些资源」。</p>
 *
 * <h3>改权限会影响已登录用户</h3>
 * <p>权限码存在 Redis 会话里。改完角色权限后，后端会清理该角色下所有用户的会话，
 * 他们下次操作会 401 并被要求重新登录。弹窗里有明确提示。</p>
 */

// ============================================================================
// 列表状态
// ============================================================================

const loading = ref(false)
const list = ref<SysRoleAdminVO[]>([])
const total = ref(0)

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  keyword: '',
  status: '',
})

async function loadList() {
  loading.value = true
  try {
    const data = await fetchSysRolePage({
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

function handleSearch() {
  query.pageNum = 1
  loadList()
}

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
// 权限数据（供勾选）
// ============================================================================

/** 全部权限 */
const allPermissions = ref<SysPermissionAdminVO[]>([])

/**
 * 按「模块:资源」分组的权限。
 *
 * <p>分组 key 取 {@code code} 的前两段：{@code exam:project:add} → {@code exam:project}。
 * 只取一段的话（{@code exam}）会把 20 个考试权限挤在一起，仍然难找。</p>
 */
const permissionGroups = computed(() => {
  const map = new Map<string, SysPermissionAdminVO[]>()
  for (const p of allPermissions.value) {
    const parts = p.code.split(':')
    const key = parts.length >= 2 ? `${parts[0]}:${parts[1]}` : p.code
    const arr = map.get(key)
    if (arr) {
      arr.push(p)
    } else {
      map.set(key, [p])
    }
  }
  // 保持后端返回的顺序（按 sort 升序），Map 的插入顺序就是遍历顺序
  return Array.from(map.entries()).map(([key, items]) => ({ key, items }))
})

async function loadAllPermissions() {
  try {
    const data = await fetchSysPermissionPage({ pageSize: 200 })
    allPermissions.value = data.list
  } catch {
    allPermissions.value = []
  }
}

// ============================================================================
// 新增 / 编辑弹窗
// ============================================================================

const dialogVisible = ref(false)
const dialogTitle = ref('新建角色')
const submitting = ref(false)
const formRef = ref<FormInstance>()
const editingId = ref<string | null>(null)

const form = reactive<SysRoleSaveDTO>({
  name: '',
  code: '',
  description: '',
  status: 'ENABLED',
})

/**
 * 勾选的权限ID。
 *
 * <p>不放进 {@code form} 而用独立 ref：{@code SysRoleSaveDTO.permissionIds} 是可选字段，
 * 类型上是 {@code string[] | undefined}，直接操作需要到处判空。
 * 独立 ref 初始化为空数组，类型收窄为 {@code string[]}。</p>
 *
 * <p>提交时再赋给 payload。</p>
 */
const selectedPermissionIds = ref<string[]>([])

const isEdit = computed(() => editingId.value !== null)

const rules: FormRules = {
  name: [
    { required: true, message: '请输入角色名称', trigger: 'blur' },
    { max: 50, message: '角色名称不能超过 50 个字符', trigger: 'blur' },
  ],
  code: [
    { required: true, message: '请输入角色编码', trigger: 'blur' },
    { max: 50, message: '角色编码不能超过 50 个字符', trigger: 'blur' },
    {
      pattern: /^[A-Z0-9_]+$/,
      message: '只能包含大写字母、数字和下划线，建议以 ROLE_ 开头',
      trigger: 'blur',
    },
  ],
  status: [{ required: true, message: '请选择状态', trigger: 'change' }],
}

function resetForm() {
  form.name = ''
  form.code = ''
  form.description = ''
  form.status = 'ENABLED'
  selectedPermissionIds.value = []
  formRef.value?.clearValidate()
}

function handleCreate() {
  editingId.value = null
  dialogTitle.value = '新建角色'
  resetForm()
  dialogVisible.value = true
}

function handleEdit(row: SysRoleAdminVO) {
  editingId.value = row.id
  dialogTitle.value = '编辑角色'
  resetForm()
  form.name = row.name
  form.code = row.code
  form.description = row.description ?? ''
  form.status = row.status
  selectedPermissionIds.value = [...row.permissionIds]
  dialogVisible.value = true
}

/**
 * 全选 / 取消全选某组权限。
 *
 * <p>勾选一个资源下的所有操作（view/add/update/delete）是最常见的操作，
 * 逐个点四次很烦。</p>
 */
function toggleGroup(items: SysPermissionAdminVO[], checked: boolean) {
  const ids = items.map((p) => p.id)
  if (checked) {
    // 合并去重
    selectedPermissionIds.value = Array.from(new Set([...selectedPermissionIds.value, ...ids]))
  } else {
    selectedPermissionIds.value = selectedPermissionIds.value.filter((id) => !ids.includes(id))
  }
}

/** 某组是否全选 */
function isGroupChecked(items: SysPermissionAdminVO[]): boolean {
  return items.every((p) => selectedPermissionIds.value.includes(p.id))
}

/** 某组是否部分选中 */
function isGroupIndeterminate(items: SysPermissionAdminVO[]): boolean {
  const count = items.filter((p) => selectedPermissionIds.value.includes(p.id)).length
  return count > 0 && count < items.length
}

async function handleSubmit() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    const payload: SysRoleSaveDTO = {
      name: form.name,
      code: form.code,
      description: form.description || undefined,
      status: form.status,
      permissionIds: selectedPermissionIds.value,
    }

    if (isEdit.value && editingId.value) {
      await updateSysRole(editingId.value, payload)
      ElMessage.success('修改成功')
    } else {
      await createSysRole(payload)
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
// 删除与权限分配
// ============================================================================

async function handleDelete(row: SysRoleAdminVO) {
  // 角色下有用户时给出更明确的警告
  const extra =
    row.userCount > 0 ? `\n该角色下有 ${row.userCount} 个用户，删除后他们将失去对应权限。` : ''

  try {
    await ElMessageBox.confirm(`确定删除角色「${row.name}」吗？${extra}`, '删除确认', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
  } catch {
    return
  }

  try {
    await deleteSysRole(row.id)
    ElMessage.success('删除成功')
    loadList()
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '删除失败')
  }
}

/** 快速分配权限弹窗 */
const assignVisible = ref(false)
const assigningRole = ref<SysRoleAdminVO | null>(null)
const assignPermissionIds = ref<string[]>([])

function handleAssignPermissions(row: SysRoleAdminVO) {
  assigningRole.value = row
  assignPermissionIds.value = [...row.permissionIds]
  assignVisible.value = true
}

async function submitAssignPermissions() {
  if (!assigningRole.value) return
  submitting.value = true
  try {
    await assignRolePermissions(assigningRole.value.id, assignPermissionIds.value)
    ElMessage.success('权限已更新')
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
  loadAllPermissions()
})
</script>

<template>
  <div class="page-container">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <span class="card-title">角色管理</span>
          <el-button v-permission="PERMISSIONS.SYS_ROLE_ADD" type="primary" @click="handleCreate">
            新建角色
          </el-button>
        </div>
      </template>

      <!-- 筛选区 -->
      <el-form :inline="true" class="filter-form" @submit.prevent="handleSearch">
        <el-form-item label="关键字">
          <el-input
            v-model="query.keyword"
            placeholder="角色名称或编码"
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
        <el-table-column prop="name" label="角色名称" min-width="140" show-overflow-tooltip />
        <el-table-column prop="code" label="角色编码" width="180">
          <template #default="{ row }">
            <code class="code-text">{{ row.code }}</code>
          </template>
        </el-table-column>
        <el-table-column prop="description" label="说明" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ row.description || '-' }}</template>
        </el-table-column>
        <el-table-column label="权限数" width="90" align="center">
          <template #default="{ row }">{{ row.permissionIds?.length ?? 0 }}</template>
        </el-table-column>
        <el-table-column label="用户数" width="90" align="center">
          <template #default="{ row }">{{ row.userCount }}</template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100" align="center">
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
        <el-table-column label="操作" width="220" fixed="right" align="center">
          <template #default="{ row }">
            <el-button
              v-permission="PERMISSIONS.SYS_ROLE_UPDATE"
              link
              type="primary"
              @click="handleEdit(row)"
            >
              编辑
            </el-button>
            <el-button
              v-permission="PERMISSIONS.SYS_ROLE_UPDATE"
              link
              type="primary"
              @click="handleAssignPermissions(row)"
            >
              分配权限
            </el-button>
            <el-button
              v-permission="PERMISSIONS.SYS_ROLE_DELETE"
              link
              type="danger"
              @click="handleDelete(row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>

        <template #empty>
          <el-empty description="暂无角色">
            <el-button v-permission="PERMISSIONS.SYS_ROLE_ADD" type="primary" @click="handleCreate">
              新建第一个角色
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
      width="760px"
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="角色名称" prop="name">
          <el-input v-model="form.name" placeholder="如：平台管理员" />
        </el-form-item>

        <el-form-item label="角色编码" prop="code">
          <el-input v-model="form.code" placeholder="如：ROLE_ADMIN" :disabled="isEdit" />
          <div v-if="isEdit" class="form-tip">编码创建后不可修改</div>
        </el-form-item>

        <el-form-item label="说明" prop="description">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="2"
            placeholder="这个角色能做什么"
          />
        </el-form-item>

        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio v-for="opt in DISPLAY_STATUS_OPTIONS" :key="opt.value" :value="opt.value">
              {{ opt.label }}
            </el-radio>
          </el-radio-group>
        </el-form-item>

        <el-form-item label="权限">
          <div class="permission-panel">
            <div class="permission-summary">
              已选 <strong>{{ selectedPermissionIds.length }}</strong> / {{ allPermissions.length }}
            </div>

            <el-scrollbar max-height="320px">
              <div v-for="group in permissionGroups" :key="group.key" class="permission-group">
                <div class="group-header">
                  <el-checkbox
                    :model-value="isGroupChecked(group.items)"
                    :indeterminate="isGroupIndeterminate(group.items)"
                    @change="(v: boolean) => toggleGroup(group.items, v)"
                  >
                    {{ group.key }}
                  </el-checkbox>
                </div>
                <div class="group-items">
                  <el-checkbox
                    v-for="p in group.items"
                    :key="p.id"
                    v-model="selectedPermissionIds"
                    :value="p.id"
                  >
                    {{ p.name }}
                  </el-checkbox>
                </div>
              </div>
            </el-scrollbar>
          </div>
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 快速分配权限弹窗 -->
    <el-dialog v-model="assignVisible" title="分配权限" width="640px">
      <p class="assign-role">
        角色：<strong>{{ assigningRole?.name }}</strong>
        <span class="assign-code">{{ assigningRole?.code }}</span>
      </p>

      <el-scrollbar max-height="360px">
        <div v-for="group in permissionGroups" :key="group.key" class="permission-group">
          <div class="group-header">{{ group.key }}</div>
          <div class="group-items">
            <el-checkbox
              v-for="p in group.items"
              :key="p.id"
              v-model="assignPermissionIds"
              :value="p.id"
            >
              {{ p.name }}
            </el-checkbox>
          </div>
        </div>
      </el-scrollbar>

      <div class="form-tip assign-tip">
        保存后该角色下所有用户的会话会被清除，需要重新登录才能获得新权限。
      </div>

      <template #footer>
        <el-button @click="assignVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitAssignPermissions">
          保存
        </el-button>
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

.code-text {
  font-size: 12px;
  padding: 2px 6px;
  border-radius: 3px;
  background-color: var(--el-fill-color);
}

.form-tip {
  margin-top: 4px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 1.4;
}

/* 权限勾选面板：边框 + 内边距，视觉上归为一组 */
.permission-panel {
  width: 100%;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: var(--el-border-radius-base);
  padding: 12px;
}

.permission-summary {
  margin-bottom: 8px;
  font-size: 13px;
  color: var(--el-text-color-regular);
}

.permission-group {
  margin-bottom: 12px;
}

.permission-group:last-child {
  margin-bottom: 0;
}

.group-header {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
  margin-bottom: 6px;
}

/* 权限项横向排列，每行尽量多放，减少滚动 */
.group-items {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 16px;
  padding-left: 8px;
}

.assign-role {
  margin: 0 0 12px;
  font-size: 14px;
}

.assign-code {
  margin-left: 8px;
  font-size: 12px;
  padding: 2px 6px;
  border-radius: 3px;
  background-color: var(--el-fill-color);
  color: var(--el-text-color-secondary);
}

.assign-tip {
  margin-top: 12px;
}
</style>
