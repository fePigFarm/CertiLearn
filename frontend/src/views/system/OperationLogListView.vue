<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { fetchSysOperationLogDetail, fetchSysOperationLogPage } from '@/api/system'
import type { SysOperationLogVO } from '@/types/system'

/**
 * 操作日志列表页（只读）。
 *
 * <h3>为什么没有新增、编辑、删除按钮</h3>
 * <p>操作日志由后端 AOP 切面自动写入，不由人工创建；写入后不可修改、
 * 不可删除——能改的审计记录就失去了证据价值。清理历史数据由独立归档脚本负责。</p>
 *
 * <h3>为什么时间范围默认「最近 7 天」</h3>
 * <p>这张表随时间线性增长且永不删除。不带时间条件的分页查询，
 * 翻到后面几页时 {@code LIMIT offset, size} 要扫描并丢弃 offset 行，
 * 数据量到千万级时单次查询可能要几十秒。</p>
 *
 * <p>默认值让用户在「不填」的情况下也不会触发全表扫描。</p>
 *
 * <h3>为什么列表不显示请求参数</h3>
 * <p>{@code requestParams} 最长 2000 字符。一页 10 条就是 20KB，
 * 而列表页没人会逐条看参数。点「详情」再加载，是更合理的交互。</p>
 */

const loading = ref(false)
const list = ref<SysOperationLogVO[]>([])
const total = ref(0)

/**
 * 时间范围，绑定 el-date-picker 的数组形式。
 *
 * <p>单独一个变量而不是塞进 query：el-date-picker 需要 {@code [start, end]}
 * 数组，而后端要的是两个独立字段。在这里转换，query 里保持后端格式。</p>
 */
const dateRange = ref<[string, string] | null>(null)

/** 把 Date 对象格式化成后端要的 yyyy-MM-dd HH:mm:ss */
function formatDateTime(d: Date): string {
  const pad = (n: number) => String(n).padStart(2, '0')
  return (
    `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ` +
    `${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
  )
}

/**
 * 默认时间范围：最近 7 天。
 *
 * <p>用函数生成而不是常量：页面停留过久后重新打开，范围应该跟着当前时间走。</p>
 */
function defaultRange(): [string, string] {
  const end = new Date()
  const start = new Date(end.getTime() - 7 * 24 * 60 * 60 * 1000)
  return [formatDateTime(start), formatDateTime(end)]
}

const query = reactive({
  pageNum: 1,
  pageSize: 20,
  keyword: '',
  module: '',
  operationType: '',
  result: '',
})

/** 模块选项。与后端注解里填的 module 值一致 */
const MODULE_OPTIONS = [
  { label: '考试体系', value: 'exam' },
  { label: '系统管理', value: 'system' },
]

/** 操作类型选项与中文名 */
const TYPE_OPTIONS = [
  { label: '新增', value: 'CREATE' },
  { label: '修改', value: 'UPDATE' },
  { label: '删除', value: 'DELETE' },
  { label: '授权', value: 'GRANT' },
  { label: '登录', value: 'LOGIN' },
  { label: '登出', value: 'LOGOUT' },
  { label: '导出', value: 'EXPORT' },
  { label: '其他', value: 'OTHER' },
]

const TYPE_LABELS: Record<string, string> = Object.fromEntries(
  TYPE_OPTIONS.map((o) => [o.value, o.label]),
)

function typeLabel(type: string | null): string {
  return type ? (TYPE_LABELS[type] ?? type) : '-'
}

/** 操作类型对应的标签颜色。登录/登出用中性色，增删改用语义色 */
const TYPE_TAG_TYPE: Record<string, string> = {
  CREATE: 'success',
  UPDATE: 'primary',
  DELETE: 'danger',
  GRANT: 'warning',
  LOGIN: 'info',
  LOGOUT: 'info',
  EXPORT: 'warning',
}

function typeTagType(type: string | null): string {
  return type ? (TYPE_TAG_TYPE[type] ?? 'info') : 'info'
}

async function loadList() {
  loading.value = true
  try {
    // 时间范围在请求时转换，不放进 query 对象
    const [startTime, endTime] = dateRange.value ?? [undefined, undefined]
    const data = await fetchSysOperationLogPage({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: query.keyword || undefined,
      module: query.module || undefined,
      operationType: query.operationType || undefined,
      result: query.result || undefined,
      startTime,
      endTime,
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
  query.module = ''
  query.operationType = ''
  query.result = ''
  dateRange.value = defaultRange()
  query.pageNum = 1
  loadList()
}

// ==================== 详情弹窗 ====================

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<SysOperationLogVO | null>(null)

async function openDetail(row: SysOperationLogVO) {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await fetchSysOperationLogDetail(row.id)
  } catch (e) {
    ElMessage.error(e instanceof Error ? e.message : '加载详情失败')
    detailVisible.value = false
  } finally {
    detailLoading.value = false
  }
}

/**
 * 把 {@code requestParams} 格式化成可读 JSON。
 *
 * <p>后端存的是紧凑 JSON（无缩进）。直接展示会是一整行，很难读。
 * 解析后重新序列化加缩进，解析失败时原样返回——说明存的不是合法 JSON，
 * 这时让用户看到原始内容比显示「格式错误」更有用。</p>
 */
const formattedParams = computed(() => {
  const raw = detail.value?.requestParams
  if (!raw) return ''
  try {
    return JSON.stringify(JSON.parse(raw), null, 2)
  } catch {
    return raw
  }
})

onMounted(() => {
  dateRange.value = defaultRange()
  loadList()
})
</script>

<template>
  <div class="page-container">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <span class="card-title">操作日志</span>
          <el-tag type="info" size="small" disable-transitions>只读</el-tag>
        </div>
      </template>

      <el-alert type="info" :closable="false" show-icon class="readonly-tip">
        记录谁在何时对什么做了什么。由后端切面自动写入，不可修改或删除。
        每条日志的 <code>traceId</code> 可直接到运行日志里追溯完整执行过程。
      </el-alert>

      <!-- 筛选区 -->
      <el-form :inline="true" class="filter-form" @submit.prevent="handleSearch">
        <el-form-item label="时间范围">
          <el-date-picker
            v-model="dateRange"
            type="datetimerange"
            range-separator="至"
            start-placeholder="开始时间"
            end-placeholder="结束时间"
            value-format="YYYY-MM-DD HH:mm:ss"
            style="width: 340px"
          />
        </el-form-item>

        <el-form-item label="关键字">
          <el-input
            v-model="query.keyword"
            placeholder="操作描述或操作人"
            clearable
            style="width: 180px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>

        <el-form-item label="模块">
          <el-select
            v-model="query.module"
            placeholder="全部"
            clearable
            style="width: 130px"
            @change="handleSearch"
          >
            <el-option
              v-for="opt in MODULE_OPTIONS"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="类型">
          <el-select
            v-model="query.operationType"
            placeholder="全部"
            clearable
            style="width: 110px"
            @change="handleSearch"
          >
            <el-option
              v-for="opt in TYPE_OPTIONS"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="结果">
          <el-select
            v-model="query.result"
            placeholder="全部"
            clearable
            style="width: 100px"
            @change="handleSearch"
          >
            <el-option label="成功" value="SUCCESS" />
            <el-option label="失败" value="FAIL" />
          </el-select>
        </el-form-item>

        <el-form-item>
          <el-button type="primary" native-type="submit">查询</el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>

      <!-- 列表 -->
      <el-table v-loading="loading" :data="list" border stripe size="small">
        <el-table-column prop="createdAt" label="时间" width="170">
          <template #default="{ row }">
            {{ row.createdAt ? row.createdAt.replace('T', ' ') : '-' }}
          </template>
        </el-table-column>

        <el-table-column label="操作人" width="110" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.username || '-' }}
          </template>
        </el-table-column>

        <el-table-column prop="module" label="模块" width="80" align="center" />

        <el-table-column prop="operation" label="操作" min-width="140" show-overflow-tooltip />

        <el-table-column label="类型" width="80" align="center">
          <template #default="{ row }">
            <el-tag :type="typeTagType(row.operationType)" size="small" disable-transitions>
              {{ typeLabel(row.operationType) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="对象" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.targetType">{{ row.targetType }}</span>
            <span v-if="row.targetId" class="text-muted"> #{{ row.targetId }}</span>
            <span v-if="!row.targetType && !row.targetId">-</span>
          </template>
        </el-table-column>

        <el-table-column label="结果" width="80" align="center">
          <template #default="{ row }">
            <el-tag :type="row.result === 'SUCCESS' ? 'success' : 'danger'" size="small" disable-transitions>
              {{ row.result === 'SUCCESS' ? '成功' : '失败' }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="耗时" width="80" align="center">
          <template #default="{ row }">
            {{ row.costMs != null ? `${row.costMs}ms` : '-' }}
          </template>
        </el-table-column>

        <el-table-column prop="ip" label="IP" width="130" show-overflow-tooltip />

        <el-table-column label="操作" width="80" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row)">
              详情
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!loading && list.length === 0" description="该时间范围内没有操作记录" />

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

    <!-- 详情弹窗 -->
    <el-dialog v-model="detailVisible" title="操作日志详情" width="760px" destroy-on-close>
      <div v-loading="detailLoading">
        <template v-if="detail">
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="操作时间">
              {{ detail.createdAt ? detail.createdAt.replace('T', ' ') : '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="操作人">
              {{ detail.username || '-' }}
              <span v-if="detail.userId" class="text-muted">(ID: {{ detail.userId }})</span>
            </el-descriptions-item>
            <el-descriptions-item label="模块">{{ detail.module }}</el-descriptions-item>
            <el-descriptions-item label="操作">{{ detail.operation }}</el-descriptions-item>
            <el-descriptions-item label="类型">{{ typeLabel(detail.operationType) }}</el-descriptions-item>
            <el-descriptions-item label="结果">
              <el-tag :type="detail.result === 'SUCCESS' ? 'success' : 'danger'" size="small">
                {{ detail.result === 'SUCCESS' ? '成功' : '失败' }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="对象类型">{{ detail.targetType || '-' }}</el-descriptions-item>
            <el-descriptions-item label="对象ID">{{ detail.targetId || '-' }}</el-descriptions-item>
            <el-descriptions-item label="请求">
              {{ detail.httpMethod || '-' }} {{ detail.requestUri || '' }}
            </el-descriptions-item>
            <el-descriptions-item label="耗时">
              {{ detail.costMs != null ? `${detail.costMs}ms` : '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="IP">{{ detail.ip || '-' }}</el-descriptions-item>
            <el-descriptions-item label="traceId">
              <code class="code-text">{{ detail.traceId || '-' }}</code>
            </el-descriptions-item>
            <el-descriptions-item label="User-Agent" :span="2">
              {{ detail.userAgent || '-' }}
            </el-descriptions-item>
            <el-descriptions-item v-if="detail.errorMsg" label="失败原因" :span="2">
              <span class="error-text">{{ detail.errorMsg }}</span>
            </el-descriptions-item>
          </el-descriptions>

          <div v-if="formattedParams" class="params-block">
            <div class="params-title">请求参数（已脱敏）</div>
            <pre class="params-json">{{ formattedParams }}</pre>
          </div>
        </template>
      </div>

      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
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

.text-muted {
  color: var(--el-text-color-placeholder);
}

.code-text {
  font-size: 12px;
  padding: 2px 6px;
  border-radius: 3px;
  background-color: var(--el-fill-color);
}

.error-text {
  color: var(--el-color-danger);
}

.params-block {
  margin-top: 16px;
}

.params-title {
  font-size: 13px;
  font-weight: 600;
  margin-bottom: 8px;
  color: var(--el-text-color-primary);
}

/* 参数 JSON 可能很长，限制高度并可滚动，避免弹窗撑出屏幕 */
.params-json {
  margin: 0;
  padding: 12px;
  max-height: 320px;
  overflow: auto;
  font-size: 12px;
  line-height: 1.6;
  border-radius: 4px;
  background-color: var(--el-fill-color-light);
  color: var(--el-text-color-regular);
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
