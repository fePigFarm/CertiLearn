<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { createExamYear, fetchExamProjectPage, updateExamYear } from '@/api/exam'
import type { ExamProjectVO, ExamProjectYearSaveBody, ExamProjectYearVO } from '@/api/exam'
import {
  DISPLAY_STATUS_OPTIONS,
  ENROLLMENT_STATUS,
  ENROLLMENT_STATUS_OPTIONS,
  DISPLAY_STATUS,
} from '@/utils/dict'
import { YEAR_MAX, YEAR_MIN, dateToYear, isDisabledYear, yearToDate } from '@/utils/year'

/**
 * 考试年度新增 / 编辑弹窗。
 *
 * <h3>职责边界</h3>
 * <p>只做「收集表单 → 调接口 → 通知父组件刷新」。列表查询、分页、删除留在列表页。</p>
 *
 * <h3>为什么项目下拉要单独查一次</h3>
 * <p>后端 {@code ExamProjectYearAdminVO} 返回的是 {@code projectName}（展示用文本），
 * 不是可直接塞进下拉框的选项列表。表单需要「可选项目全集」，
 * 所以这里调一次 {@code /exam/projects} 拿候选。</p>
 *
 * <p>取 {@code pageSize: 100}（后端单页上限）：项目是低频维护的主数据，
 * 通常不会超过 100 个。真超过时这里的做法需要改成远程搜索，
 * 属于「先按当前数据量实现，不提前造复杂结构」。</p>
 *
 * <h3>为什么编辑时允许换项目，但要给出提示</h3>
 * <p>后端规则：已有有效年度科目引用时禁止换项目（返回 409）。
 * 前端不做这个判断——判断需要查年度科目，前端拿不到准确状态；
 * 让后端拒绝并提示，比前端写一份可能过期的规则更可靠。</p>
 */

const visible = defineModel<boolean>('visible', { required: true })

const props = defineProps<{
  /** 编辑时传入当前行数据；新增时为 null */
  row: ExamProjectYearVO | null
  /**
   * 锁定的项目ID。
   *
   * <p>从「某个项目的年度页」进入时传入：项目范围已由路由确定，
   * 表单不允许改成别的项目，直接显示为只读文本。
   * 从平铺列表进入时为 null，由用户自由选择。</p>
   */
  lockedProjectId?: string | null
  /** 锁定项目的显示名称，仅在 {@code lockedProjectId} 有值时使用 */
  lockedProjectLabel?: string | null
}>()

const emit = defineEmits<{
  /** 保存成功，父组件据此刷新列表 */
  success: []
}>()

const formRef = ref<FormInstance>()
const submitting = ref(false)

/** 项目候选列表 */
const projectOptions = ref<ExamProjectVO[]>([])
const projectLoading = ref(false)

const isEdit = computed(() => props.row !== null)
const title = computed(() => (isEdit.value ? '编辑考试年度' : '新建考试年度'))

/**
 * 表单数据。
 *
 * <p>注意 {@code projectId} 用 {@code ''} 而不是 {@code null} 作为初始值：
 * Element Plus 的 {@code el-select} 在 {@code v-model} 为 {@code null} 时
 * 显示的是 value 而不是 placeholder，用空字符串才能正确显示「请选择」。</p>
 */
const form = reactive<ExamProjectYearSaveBody>({
  projectId: '',
  examYear: new Date().getFullYear(),
  enrollmentStatus: ENROLLMENT_STATUS.NOT_STARTED,
  displayStatus: DISPLAY_STATUS.ENABLED,
  description: '',
})

/**
 * 考试年度输入框的双向桥接。
 *
 * <p>{@code el-date-picker} 的值是 {@code Date}，而表单模型和后端都用数字年份。
 * 用带 setter 的 computed 转换，保证 {@code form.examYear} <b>始终是 {@code number}</b> ——
 * 下面的校验规则、提交体、回填逻辑都不用改。</p>
 *
 * <p>转换放在 setter 而不是提交前统一转：这样「字段校验」看到的就是最终要发出去的值，
 * 不会出现「校验通过但提交时转出了别的东西」。</p>
 *
 * <p>setter 里保留 {@code ?? 当前年} 的兜底：模板上已设 {@code :clearable="false"}，
 * 正常交互下不会收到 null，但如果将来有人放开 clearable，
 * 这里退回当前年比留下 {@code null} 塞进 {@code number} 字段更安全。</p>
 */
const examYearPicker = computed<Date | null>({
  get: () => yearToDate(form.examYear),
  set: (date) => {
    form.examYear = dateToYear(date) ?? new Date().getFullYear()
  },
})

/**
 * 校验规则，与后端 {@code ExamProjectYearSaveDTO} 的注解保持一致。
 *
 * <p>前端校验给即时反馈，后端校验保证数据正确性——两者不能互相替代，
 * 改动时两边要同步。</p>
 *
 * <p>{@code examYear} 的区间规则不能省：{@code disabled-date} 只作用于
 * 年面板的<b>点击</b>，运营仍可在输入框里手打 1999 或 99999，
 * 由这条 validator 兜底。</p>
 */
const rules: FormRules<ExamProjectYearSaveBody> = {
  projectId: [{ required: true, message: '请选择所属项目', trigger: 'change' }],
  examYear: [
    { required: true, message: '请选择考试年度', trigger: 'change' },
    {
      type: 'number',
      min: YEAR_MIN,
      max: YEAR_MAX,
      message: `考试年度需在 ${YEAR_MIN} ~ ${YEAR_MAX} 之间`,
      trigger: 'change',
    },
  ],
  enrollmentStatus: [{ required: true, message: '请选择报名状态', trigger: 'change' }],
  displayStatus: [{ required: true, message: '请选择展示状态', trigger: 'change' }],
  description: [{ max: 500, message: '年度说明不能超过 500 个字符', trigger: 'blur' }],
}

/** 加载项目候选 */
async function loadProjects() {
  if (projectOptions.value.length > 0) return // 同一会话内复用，避免每次开弹窗都请求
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

/**
 * 编辑的记录所属项目已被逻辑删除。
 *
 * <p>项目下拉来自 {@code /exam/projects}，该接口受 {@code @TableLogic} 影响
 * 会自动排除已删除项目，因此这里拿不到原项目。表现为下拉框显示为空，
 * 而后端 {@code create/update} 都会先 {@code requireProject} 校验项目存在——
 * 直接提交必然返回 404「考试项目不存在」。</p>
 *
 * <p>所以这里显式识别该情况：提示用户重新选择所属项目，而不是让他提交后
 * 收到一个看起来莫名其妙的报错。</p>
 */
const projectDeleted = computed(() => props.row !== null && !props.row.projectName)

/** 项目是否锁定（从某个项目的年度页进入） */
const projectLocked = computed(() => Boolean(props.lockedProjectId))

/**
 * 弹窗打开时同步数据。
 *
 * <p>监听 visible 而非 props.row：语义是「一打开就重置」。
 * 父组件在弹窗已打开时切换 row 属于异常用法，不为此增加复杂度。</p>
 */
watch(visible, (open) => {
  if (!open) return

  // 项目锁定时不需要候选列表，省一次请求
  if (!projectLocked.value) loadProjects()

  if (props.row) {
    // 编辑：逐字段赋值。不整体 Object.assign，因为 row 里含 id / createdAt
    // / enrollmentStatusLabel 等表单不需要的字段，塞进来会污染提交体
    //
    // projectId 一律用记录自身的值，而不是路由上的——
    // 万一两者不一致，用路由值会把这条记录挪到别的项目。
    // 项目已删除时下拉框里没有它，非锁定态清空强制重选（见 projectDeleted）；
    // 锁定态没有下拉框可选，保留原值让后端的 404「考试项目不存在」成为出口。
    form.projectId = projectDeleted.value && !projectLocked.value ? '' : props.row.projectId
    form.examYear = props.row.examYear
    form.enrollmentStatus = props.row.enrollmentStatus
    form.displayStatus = props.row.displayStatus
    form.description = props.row.description ?? ''
  } else {
    // 锁定时用路由上的项目；未锁定时留空由用户选
    form.projectId = props.lockedProjectId ?? ''
    form.examYear = new Date().getFullYear()
    form.enrollmentStatus = ENROLLMENT_STATUS.NOT_STARTED
    form.displayStatus = DISPLAY_STATUS.ENABLED
    form.description = ''
  }

  // 清除上次的校验红字
  formRef.value?.clearValidate()
})

/** 提交 */
async function handleSubmit() {
  if (!formRef.value) return

  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    // 逐字段构造请求体，不用 { ...form } 直接展开：
    // 显式列出来能防止将来给 form 加了纯前端字段（如临时变量）被误发给后端
    const body: ExamProjectYearSaveBody = {
      projectId: form.projectId,
      examYear: form.examYear,
      enrollmentStatus: form.enrollmentStatus,
      displayStatus: form.displayStatus,
      // 空字符串转 null：后端把 null 解释为「清空」，而不是存一个空串
      description: form.description?.trim() ? form.description.trim() : null,
    }

    if (isEdit.value && props.row) {
      await updateExamYear(props.row.id, body)
      ElMessage.success('修改成功')
    } else {
      await createExamYear(body)
      ElMessage.success('新建成功')
    }
    visible.value = false
    emit('success')
  } catch (err) {
    // 后端业务错误（年度重复、有科目无法换项目等）已被拦截器转成 Error
    ElMessage.error(err instanceof Error ? err.message : '保存失败')
  } finally {
    submitting.value = false
  }
}

function handleCancel() {
  visible.value = false
}
</script>

<template>
  <el-dialog
    v-model="visible"
    :title="title"
    width="560px"
    :close-on-click-modal="false"
    destroy-on-close
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
      <el-form-item label="所属项目" prop="projectId">
        <!-- 锁定态：项目由路由确定，只读展示，不允许改成别的项目 -->
        <template v-if="projectLocked">
          <span class="locked-project">{{ lockedProjectLabel ?? '当前项目' }}</span>
          <div class="field-hint">从该项目年度页进入，所属项目不可更改</div>
        </template>

        <template v-else>
          <el-select
            v-model="form.projectId"
            filterable
            :loading="projectLoading"
            placeholder="请选择考试项目"
            style="width: 100%"
          >
            <el-option
              v-for="item in projectOptions"
              :key="item.id"
              :label="item.code ? `${item.name}（${item.code}）` : item.name"
              :value="item.id"
            />
          </el-select>
          <el-alert
            v-if="projectDeleted"
            type="warning"
            :closable="false"
            show-icon
            class="deleted-tip"
            title="原所属项目已被删除"
            description="该项目已不在项目列表中，无法继续归属。请重新选择一个项目后再保存。"
          />
          <div v-else-if="isEdit" class="field-hint">
            已有年度科目引用时不能更换项目，后端会拦下并提示
          </div>
        </template>
      </el-form-item>

      <el-form-item label="考试年度" prop="examYear">
        <!--
          年份用日期面板：只能选到「年」，超范围的年份在面板里直接置灰。
          disabled-date 只拦点击，手输仍会被解析，所以上面还配了区间 validator 兜底。
        -->
        <el-date-picker
          v-model="examYearPicker"
          type="year"
          format="YYYY 年"
          placeholder="请选择考试年度"
          :clearable="false"
          :disabled-date="isDisabledYear"
          style="width: 100%"
        />
        <div class="field-hint">与所属项目组合唯一，同一项目同一年度只能有一条有效记录</div>
      </el-form-item>

      <el-form-item label="报名状态" prop="enrollmentStatus">
        <el-radio-group v-model="form.enrollmentStatus">
          <el-radio v-for="opt in ENROLLMENT_STATUS_OPTIONS" :key="opt.value" :value="opt.value">
            {{ opt.label }}
          </el-radio>
        </el-radio-group>
      </el-form-item>

      <el-form-item label="展示状态" prop="displayStatus">
        <el-radio-group v-model="form.displayStatus">
          <el-radio v-for="opt in DISPLAY_STATUS_OPTIONS" :key="opt.value" :value="opt.value">
            {{ opt.label }}
          </el-radio>
        </el-radio-group>
        <div class="field-hint">停用后学员端不展示该年度，数据仍保留</div>
      </el-form-item>

      <el-form-item label="年度说明" prop="description">
        <el-input
          v-model="form.description"
          type="textarea"
          :rows="3"
          placeholder="选填，留空表示不填写；编辑时清空会真正删掉原内容"
          maxlength="500"
          show-word-limit
        />
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="handleCancel">取消</el-button>
      <el-button type="primary" :loading="submitting" @click="handleSubmit">保存</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.field-hint {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 1.6;
  margin-top: 2px;
}

.deleted-tip {
  margin-top: 4px;
}

/* 锁定态的项目名：与输入框视觉对齐，但明确不可编辑 */
.locked-project {
  font-weight: 500;
  line-height: 32px;
}
</style>
