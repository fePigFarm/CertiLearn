<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { createExamSpecialty, fetchExamYearSubjectPage, updateExamSpecialty } from '@/api/exam'
import type { ExamSpecialtySaveBody, ExamSpecialtyVO, ExamYearSubjectVO } from '@/api/exam'
import { DISPLAY_STATUS, DISPLAY_STATUS_OPTIONS } from '@/utils/dict'

/**
 * 专业方向新增 / 编辑弹窗（原型 T06）。
 *
 * <h3>本模块唯一的硬规则：只能挂在专业科目下</h3>
 * <p>公共科目（建设工程经济、法规）所有考生都要考，不存在「选哪个方向」的问题。
 * 挂上去会产生「建设工程经济 · 建筑工程」这种荒谬数据。</p>
 *
 * <p>所以这里的年度科目下拉<b>只列专业科目</b>：调 {@code /exam/year-subjects}
 * 时带 {@code isSpecialty: true}，候选里根本不存在公共科目。</p>
 *
 * <p>但后端校验<b>不能因此省略</b> —— 前端过滤只是「方便」，
 * 直接调接口就能绕过。后端 {@code requireSpecialtyYearSubject} 会再查一次
 * {@code is_specialty}，不满足返回 409。</p>
 *
 * <h3>为什么没有「说明」字段</h3>
 * <p>表里没有这一列。原型 T06 里的「引用说明」是<b>只读展示</b>
 * （该专业被哪些课程版本使用），不是可编辑字段。</p>
 */

/** 弹窗显示状态，由父组件 v-model 控制 */
const visible = defineModel<boolean>('visible', { required: true })

const props = defineProps<{
  /** 编辑时传入当前行数据；新增时为 null */
  row: ExamSpecialtyVO | null
  /**
   * 预锁定的年度科目ID。
   *
   * <p>从年度科目页「专业」按钮下钻进来时传入，新增时直接预选，
   * 省去运营在几十个科目里再找一次。</p>
   */
  presetYearSubjectId?: string | null
}>()

const emit = defineEmits<{
  /** 保存成功，父组件据此刷新列表 */
  success: []
}>()

const formRef = ref<FormInstance>()
const submitting = ref(false)

/** 年度科目候选。只含专业科目 */
const yearSubjectOptions = ref<ExamYearSubjectVO[]>([])
const yearSubjectLoading = ref(false)

const isEdit = computed(() => props.row !== null)
const title = computed(() => (isEdit.value ? '编辑专业方向' : '新增专业方向'))

/**
 * 表单数据。
 *
 * <p>{@code yearSubjectId} 用 {@code ''} 而不是 {@code null}：
 * Element Plus 的 {@code el-select} 在 v-model 为 null 时可能显示原始值，
 * 空字符串才能稳定显示 placeholder。</p>
 */
const form = reactive<ExamSpecialtySaveBody>({
  yearSubjectId: '',
  name: '',
  code: '',
  status: DISPLAY_STATUS.ENABLED,
})

/**
 * 校验规则，与后端 {@code ExamSpecialtySaveDTO} 的注解保持一致。
 *
 * <p>前端校验给即时反馈，后端校验保证数据正确性 —— 两者不能互相替代。</p>
 */
const rules: FormRules<ExamSpecialtySaveBody> = {
  yearSubjectId: [{ required: true, message: '请选择所属年度科目', trigger: 'change' }],
  name: [
    { required: true, message: '请输入专业名称', trigger: 'blur' },
    { max: 100, message: '专业名称不能超过 100 个字符', trigger: 'blur' },
  ],
  code: [{ max: 50, message: '专业编码不能超过 50 个字符', trigger: 'blur' }],
  status: [{ required: true, message: '请选择展示状态', trigger: 'change' }],
}

/**
 * 加载年度科目候选，<b>只取专业科目</b>。
 *
 * <p>{@code isSpecialty: true} 是这里的关键。注意这个参数是三态布尔：
 * 传 {@code true} 才是「只要专业科目」，不传是「不限」。
 * 后端不会因为我们传了 true 就省略自己的校验，它还会再查一次。</p>
 *
 * <p>{@code pageSize: 100} 取后端上限。年度科目数量 = 项目数 × 年度数 × 每项目科目数，
 * 真实业务里可能超过 100 —— 那时这里要改成远程搜索。当前按数据量实现，
 * 不提前造复杂结构。</p>
 */
async function loadYearSubjects() {
  if (yearSubjectOptions.value.length > 0) return
  yearSubjectLoading.value = true
  try {
    const data = await fetchExamYearSubjectPage({
      pageNum: 1,
      pageSize: 100,
      isSpecialty: true,
    })
    yearSubjectOptions.value = data.list
  } catch (err) {
    ElMessage.error(err instanceof Error ? err.message : '加载专业科目列表失败')
  } finally {
    yearSubjectLoading.value = false
  }
}

/**
 * 编辑的记录所属年度科目已被删除。
 *
 * <p>下拉来自 {@code /exam/year-subjects}，受 {@code @TableLogic} 影响会排除
 * 已删除记录，所以拿不到原科目，下拉框显示为空。而后端 {@code create/update}
 * 都会先校验年度科目存在，直接提交必然 404。</p>
 */
const yearSubjectDeleted = computed(
  () =>
    props.row !== null && !yearSubjectOptions.value.some((y) => y.id === props.row?.yearSubjectId),
)

/**
 * 编辑的记录所属年度科目不是专业科目（脏数据）。
 *
 * <p>正常数据不会出现 —— 后端新增时就拦了。但历史数据或直接改库可能产生。
 * 后端 VO 特意返回了 {@code yearSubjectIsSpecialty} 就是为了让这种数据可见。</p>
 *
 * <p>此时必须提示运营重新选择：这份脏数据不能原样提交，
 * 后端 {@code requireSpecialtyYearSubject} 会返回 409。</p>
 */
const yearSubjectNotSpecialty = computed(
  () => props.row !== null && props.row.yearSubjectIsSpecialty === false,
)

/** 弹窗打开时同步数据 */
watch(visible, async (open) => {
  if (!open) return

  await loadYearSubjects()

  if (props.row) {
    // 编辑：逐字段赋值。不整体 Object.assign —— row 里含 id / createdAt /
    // yearSubjectName / projectName 等表单不需要的字段，塞进来会污染提交体
    //
    // 父级不是专业科目时清空，强制重新选择（见 yearSubjectNotSpecialty）
    form.yearSubjectId = yearSubjectNotSpecialty.value ? '' : props.row.yearSubjectId
    form.name = props.row.name
    form.code = props.row.code ?? ''
    form.status = props.row.status
  } else {
    // 新增：从年度科目页下钻进来时预选，否则留空由用户选
    form.yearSubjectId = props.presetYearSubjectId ?? ''
    form.name = ''
    form.code = ''
    form.status = DISPLAY_STATUS.ENABLED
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
    // 逐字段构造请求体，不用 { ...form } 展开：
    // 显式列出来能防止将来给 form 加了纯前端字段被误发给后端
    const body: ExamSpecialtySaveBody = {
      yearSubjectId: form.yearSubjectId,
      name: form.name.trim(),
      // 空字符串转 null：后端把 null 解释为「不填」，而不是存一个空串。
      // 编码为 null 时唯一索引允许多条，符合「编码可为空」的设计
      code: form.code?.trim() ? form.code.trim() : null,
      status: form.status,
    }

    if (isEdit.value && props.row) {
      await updateExamSpecialty(props.row.id, body)
      ElMessage.success('修改成功')
    } else {
      await createExamSpecialty(body)
      ElMessage.success('新增成功')
    }
    visible.value = false
    emit('success')
  } catch (err) {
    // 后端业务错误（父级不是专业科目、编码重复等）已被拦截器转成 Error，
    // message 是后端给的具体原因，原样透出
    ElMessage.error(err instanceof Error ? err.message : '保存失败')
  } finally {
    submitting.value = false
  }
}

function handleCancel() {
  visible.value = false
}

/**
 * 年度科目下拉的展示文案。
 *
 * <p>带上「项目 · 年度」两层前缀：「专业工程管理与实务」在多个项目下都有，
 * 只显示科目名会让运营选错。这与列表页的父级展示保持同一套说法。</p>
 */
function yearSubjectLabel(item: ExamYearSubjectVO): string {
  const project = item.projectName ?? '已删除项目'
  const year =
    item.examYear === null || item.examYear === undefined ? '未知年度' : `${item.examYear} 年`
  return `${project} · ${year} · ${item.nameSnapshot}`
}
</script>

<template>
  <el-dialog
    v-model="visible"
    :title="title"
    width="600px"
    :close-on-click-modal="false"
    destroy-on-close
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
      <el-form-item label="所属年度科目" prop="yearSubjectId">
        <el-select
          v-model="form.yearSubjectId"
          filterable
          :loading="yearSubjectLoading"
          placeholder="请选择专业科目"
          style="width: 100%"
        >
          <el-option
            v-for="item in yearSubjectOptions"
            :key="item.id"
            :label="yearSubjectLabel(item)"
            :value="item.id"
          />
        </el-select>
        <el-alert
          v-if="yearSubjectNotSpecialty"
          type="error"
          :closable="false"
          show-icon
          class="deleted-tip"
          title="原关联科目不是专业科目"
          description="公共科目不能设置专业方向。这条记录属于异常数据，请重新选择一个专业科目后再保存。"
        />
        <el-alert
          v-else-if="yearSubjectDeleted"
          type="warning"
          :closable="false"
          show-icon
          class="deleted-tip"
          title="原所属年度科目已被删除"
          description="该年度科目已不在列表中，无法继续归属。请重新选择一个专业科目后再保存。"
        />
        <div v-else class="field-hint">
          下拉只列「专业科目」。公共科目（如建设工程经济、法规）没有专业方向
        </div>
      </el-form-item>

      <el-form-item label="专业名称" prop="name">
        <el-input
          v-model="form.name"
          placeholder="如：建筑工程、市政公用工程"
          maxlength="100"
          show-word-limit
        />
      </el-form-item>

      <el-form-item label="专业编码" prop="code">
        <el-input
          v-model="form.code"
          placeholder="选填。同一科目内不可重复"
          maxlength="50"
          show-word-limit
        />
        <div class="field-hint">编码可为空；留空时不受唯一性约束</div>
      </el-form-item>

      <el-form-item label="展示状态" prop="status">
        <el-radio-group v-model="form.status">
          <el-radio v-for="opt in DISPLAY_STATUS_OPTIONS" :key="opt.value" :value="opt.value">
            {{ opt.label }}
          </el-radio>
        </el-radio-group>
        <div class="field-hint">停用后学员端不展示该专业，数据仍保留</div>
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
</style>
