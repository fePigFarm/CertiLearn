<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { createExamProject, updateExamProject } from '@/api/exam'
import type { ExamProjectSaveBody, ExamProjectVO } from '@/api/exam'
import { PROJECT_STATUS, PROJECT_STATUS_OPTIONS } from '@/utils/dict'
import { YEAR_MAX, YEAR_MIN, dateToYear, isDisabledYear, yearToDate } from '@/utils/year'

/**
 * 考试项目新增 / 编辑弹窗。
 *
 * <h3>组件职责</h3>
 * <p>只负责「收集表单数据 + 调接口 + 通知父组件刷新」。
 * 不负责列表查询、分页、删除——那些留在列表页。</p>
 *
 * <h3>为什么用 defineModel 而不是 props + emit</h3>
 * <p>{@code defineModel} 是 Vue 3.4+ 的内置宏，让 {@code v-model:visible} 双向绑定
 * 不用手写 {@code props.visible} + {@code emit('update:visible')} 那一套样板。
 * 父组件的用法不变：{@code <ExamProjectFormDialog v-model:visible="visible" />}。</p>
 */

/** 弹窗显示状态，由父组件 v-model 控制 */
const visible = defineModel<boolean>('visible', { required: true })

const props = defineProps<{
  /** 编辑时传入当前行数据；新增时为 null */
  row: ExamProjectVO | null
}>()

const emit = defineEmits<{
  /** 保存成功，父组件据此刷新列表 */
  success: []
}>()

const formRef = ref<FormInstance>()
const submitting = ref(false)

/** 是否编辑态。编辑态下编码不建议改（已被订单快照引用），这里仍开放但给出提示 */
const isEdit = computed(() => props.row !== null)
const title = computed(() => (isEdit.value ? '编辑考试项目' : '新建考试项目'))

/**
 * 表单数据。
 *
 * <p>用 reactive 而不是 ref：表单是多个字段的整体，reactive 可以直接
 * 通过 {@code form.name} 访问，不用写 {@code form.value.name}。</p>
 */
const form = reactive<ExamProjectSaveBody>({
  name: '',
  code: '',
  description: '',
  mainYear: null,
  sort: 0,
  status: PROJECT_STATUS.ENABLED,
})

/**
 * 主推年度输入框的双向桥接。
 *
 * <p>{@code el-date-picker} 的值是 {@code Date | null}，表单模型是 {@code number | null}。
 * 用带 setter 的 computed 转换，保证 {@code form.mainYear} 保持数字类型 ——
 * 提交体的 {@code mainYear: form.mainYear} 与回填逻辑都不用改。</p>
 *
 * <p>主推年度是<b>可空</b>字段（留空表示不指定），所以 setter 里保留 null，
 * 不像考试年度那样兜底成当前年。</p>
 */
const mainYearPicker = computed<Date | null>({
  get: () => yearToDate(form.mainYear),
  set: (date) => {
    form.mainYear = dateToYear(date)
  },
})

/**
 * 校验规则。
 *
 * <h3>为什么前端校验了后端还要校验</h3>
 * <p>前端校验是为了**即时反馈**（不用等请求往返），后端校验是为了**数据正确性**
 * （绕过前端直接调接口也能被拦）。两者不能互相替代。</p>
 *
 * <p>这里的规则与后端 {@code ExamProjectSaveDTO} 上的注解保持一致，
 * 改动时两边要同步。</p>
 *
 * <p>{@code mainYear} 的区间规则不能省：{@code disabled-date} 只作用于年面板的<b>点击</b>，
 * 运营仍可在输入框里手打 1999，由这条 validator 兜底。留空时不触发
 * （区间规则不校验空值）。</p>
 */
const rules: FormRules<ExamProjectSaveBody> = {
  name: [
    { required: true, message: '请输入项目名称', trigger: 'blur' },
    { max: 100, message: '名称不能超过 100 个字符', trigger: 'blur' },
  ],
  code: [{ max: 50, message: '编码不能超过 50 个字符', trigger: 'blur' }],
  description: [{ max: 500, message: '描述不能超过 500 个字符', trigger: 'blur' }],
  mainYear: [
    {
      type: 'number',
      min: YEAR_MIN,
      max: YEAR_MAX,
      message: `主推年度需在 ${YEAR_MIN} ~ ${YEAR_MAX} 之间`,
      trigger: 'change',
    },
  ],
  status: [{ required: true, message: '请选择展示状态', trigger: 'change' }],
}

/**
 * 弹窗打开时同步数据。
 *
 * <p>用 watch 监听 visible 而不是 watch props.row：父组件可能在弹窗已打开时
 * 切换了 row（虽然不常见），监听 visible 更直观——「一打开就重置」。</p>
 */
watch(visible, (open) => {
  if (!open) return

  if (props.row) {
    // 编辑：逐字段赋值，不用 Object.assign(form, props.row)
    // 因为 row 里有 createdAt、id 等表单不需要的字段，整对象塞进来会污染表单
    form.name = props.row.name
    form.code = props.row.code ?? ''
    form.description = props.row.description ?? ''
    form.mainYear = props.row.mainYear
    form.sort = props.row.sort
    form.status = props.row.status
  } else {
    // 新增：重置为默认值
    form.name = ''
    form.code = ''
    form.description = ''
    form.mainYear = null
    form.sort = 0
    form.status = PROJECT_STATUS.ENABLED
  }

  // 清除上一次的校验错误提示，否则打开就是一片红
  formRef.value?.clearValidate()
})

/** 提交 */
async function handleSubmit() {
  if (!formRef.value) return

  // validate 失败时返回 false 并自动在字段下方显示错误
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    if (isEdit.value && props.row) {
      await updateExamProject(props.row.id, { ...form })
      ElMessage.success('修改成功')
    } else {
      await createExamProject({ ...form })
      ElMessage.success('新建成功')
    }
    visible.value = false
    emit('success')
  } catch (err) {
    // 后端返回的业务错误（如编码重复）会被拦截器转成 Error，message 是后端给的提示
    ElMessage.error(err instanceof Error ? err.message : '保存失败')
  } finally {
    submitting.value = false
  }
}

/** 取消 */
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
      <el-form-item label="项目名称" prop="name">
        <el-input
          v-model="form.name"
          placeholder="如：一级建造师"
          maxlength="100"
          show-word-limit
        />
      </el-form-item>

      <el-form-item label="项目编码" prop="code">
        <el-input
          v-model="form.code"
          placeholder="业务唯一，可留空"
          maxlength="50"
          show-word-limit
        />
      </el-form-item>

      <el-form-item label="主推年度" prop="mainYear">
        <!-- 只能选到「年」，超范围年份置灰；可清空（留空表示不指定主推年度） -->
        <el-date-picker
          v-model="mainYearPicker"
          type="year"
          format="YYYY 年"
          placeholder="如：2026，可留空"
          :clearable="true"
          :disabled-date="isDisabledYear"
          style="width: 100%"
        />
        <div class="field-hint">决定默认向学员展示哪一年的内容，留空则不指定</div>
      </el-form-item>

      <el-form-item label="排序值" prop="sort">
        <el-input-number v-model="form.sort" :min="0" :controls="false" style="width: 100%" />
        <div class="field-hint">越小越靠前</div>
      </el-form-item>

      <el-form-item label="展示状态" prop="status">
        <el-radio-group v-model="form.status">
          <el-radio v-for="opt in PROJECT_STATUS_OPTIONS" :key="opt.value" :value="opt.value">
            {{ opt.label }}
          </el-radio>
        </el-radio-group>
      </el-form-item>

      <el-form-item label="项目描述" prop="description">
        <el-input
          v-model="form.description"
          type="textarea"
          :rows="3"
          placeholder="选填"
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
</style>
