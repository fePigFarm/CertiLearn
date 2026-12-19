<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { fetchSysPermissionPage } from '@/api/system'
import type { SysPermissionAdminVO } from '@/types/system'

/**
 * 权限查看页（只读）。
 *
 * <h3>为什么这个页面没有增删改</h3>
 * <p>权限码是开发时写在代码里的：</p>
 * <pre>
 * &#64;PreAuthorize("hasAuthority('exam:project:add')")
 * </pre>
 *
 * <p>如果让运营在界面上新增一个 {@code exam:project:export}，代码里没有任何注解
 * 引用它，这个权限就是「死的」——授给角色也不会产生任何效果。</p>
 *
 * <p>反过来，如果运营删掉 {@code exam:project:add}，代码里的注解还在，
 * 结果是<b>所有接口都 403</b>——因为没人能拥有这个权限了。</p>
 *
 * <p>所以权限必须与代码同步发布，界面只提供「查看」和「授给角色」（在角色页操作）。</p>
 *
 * <h3>本页的价值</h3>
 * <ul>
 *   <li>让管理员知道系统里有哪些权限可用</li>
 *   <li>看到每个权限被多少角色使用（{@code roleCount}），判断是否可安全调整</li>
 *   <li>按模块分组，理解权限的组织结构</li>
 * </ul>
 */

const loading = ref(false)
const list = ref<SysPermissionAdminVO[]>([])
const total = ref(0)

const query = reactive({
  pageNum: 1,
  pageSize: 200,
  keyword: '',
  type: '',
})

/**
 * 按模块分组的权限。
 *
 * <p>用 {@code code} 的第一段作为模块名（{@code exam}、{@code system}），
 * 比平铺列表更容易看出「系统一共管几块业务」。</p>
 */
const groups = computed(() => {
  const map = new Map<string, SysPermissionAdminVO[]>()
  for (const p of list.value) {
    const module = p.code.split(':')[0] || '其他'
    const arr = map.get(module)
    if (arr) {
      arr.push(p)
    } else {
      map.set(module, [p])
    }
  }
  return Array.from(map.entries()).map(([module, items]) => ({ module, items }))
})

/** 模块中文名，用于分组标题 */
const MODULE_LABELS: Record<string, string> = {
  exam: '考试体系',
  system: '系统管理',
}

function moduleLabel(module: string): string {
  return MODULE_LABELS[module] ?? module
}

/** 类型标签的中文名 */
const TYPE_LABELS: Record<string, string> = {
  MENU: '菜单',
  BUTTON: '按钮',
  API: '接口',
}

function typeLabel(type: string): string {
  return TYPE_LABELS[type] ?? type
}

async function loadList() {
  loading.value = true
  try {
    const data = await fetchSysPermissionPage({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: query.keyword || undefined,
      type: query.type || undefined,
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
  query.type = ''
  query.pageNum = 1
  loadList()
}

onMounted(loadList)
</script>

<template>
  <div class="page-container">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <span class="card-title">权限列表</span>
          <el-tag type="info" size="small" disable-transitions>只读</el-tag>
        </div>
      </template>

      <!--
        只读说明。放在显眼位置，避免管理员找半天「为什么没有新建按钮」。
      -->
      <el-alert type="info" :closable="false" show-icon class="readonly-tip">
        权限码由代码定义，随版本发布变更。如需新增或调整，请联系开发人员修改
        <code>@PreAuthorize</code> 注解与数据库种子脚本。
      </el-alert>

      <!-- 筛选区 -->
      <el-form :inline="true" class="filter-form" @submit.prevent="handleSearch">
        <el-form-item label="关键字">
          <el-input
            v-model="query.keyword"
            placeholder="权限名称或编码"
            clearable
            style="width: 220px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>

        <el-form-item label="类型">
          <el-select
            v-model="query.type"
            placeholder="全部"
            clearable
            style="width: 130px"
            @change="handleSearch"
          >
            <el-option label="菜单" value="MENU" />
            <el-option label="按钮" value="BUTTON" />
            <el-option label="接口" value="API" />
          </el-select>
        </el-form-item>

        <el-form-item>
          <el-button type="primary" native-type="submit">查询</el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>

      <!-- 按模块分组展示 -->
      <div v-loading="loading">
        <div v-for="group in groups" :key="group.module" class="module-block">
          <div class="module-header">
            <span class="module-title">{{ moduleLabel(group.module) }}</span>
            <span class="module-count">{{ group.items.length }} 项</span>
          </div>

          <el-table :data="group.items" border stripe size="small">
            <el-table-column prop="name" label="权限名称" min-width="140" show-overflow-tooltip />
            <el-table-column prop="code" label="权限编码" min-width="220">
              <template #default="{ row }">
                <code class="code-text">{{ row.code }}</code>
              </template>
            </el-table-column>
            <el-table-column prop="type" label="类型" width="80" align="center">
              <template #default="{ row }">
                <el-tag size="small" disable-transitions>{{ typeLabel(row.type) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="path" label="路径" min-width="160" show-overflow-tooltip>
              <template #default="{ row }">{{ row.path || '-' }}</template>
            </el-table-column>
            <el-table-column prop="sort" label="排序" width="70" align="center" />
            <el-table-column prop="roleCount" label="被引用" width="90" align="center">
              <template #default="{ row }">
                <span :class="{ 'text-muted': row.roleCount === 0 }">
                  {{ row.roleCount }} 个角色
                </span>
              </template>
            </el-table-column>
            <el-table-column label="创建人" width="110" show-overflow-tooltip>
              <template #default="{ row }">{{ row.createdByName || '-' }}</template>
            </el-table-column>
            <el-table-column label="更新人" width="110" show-overflow-tooltip>
              <template #default="{ row }">{{ row.updatedByName || '-' }}</template>
            </el-table-column>
          </el-table>
        </div>

        <el-empty v-if="!loading && groups.length === 0" description="暂无权限数据" />
      </div>

      <!-- 分页 -->
      <div class="pagination-wrap">
        <el-pagination
          :current-page="query.pageNum"
          :page-size="query.pageSize"
          :page-sizes="[50, 100, 200]"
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

.readonly-tip {
  margin-bottom: 16px;
}

.readonly-tip code {
  padding: 1px 4px;
  border-radius: 2px;
  background-color: var(--el-fill-color);
}

.filter-form {
  margin-bottom: 8px;
}

/* 每个模块一块，模块之间留较大间距 */
.module-block {
  margin-bottom: 24px;
}

.module-block:last-of-type {
  margin-bottom: 0;
}

.module-header {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin-bottom: 8px;
}

.module-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.module-count {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.code-text {
  font-size: 12px;
  padding: 2px 6px;
  border-radius: 3px;
  background-color: var(--el-fill-color);
}

.text-muted {
  color: var(--el-text-color-placeholder);
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
