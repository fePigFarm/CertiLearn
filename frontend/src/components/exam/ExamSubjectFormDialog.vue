<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { createExamSubject, fetchExamProjectPage, updateExamSubject } from '@/api/exam'
import type { ExamProjectVO, ExamSubjectSaveBody, ExamSubjectVO } from '@/api/exam'
import { DISPLAY_STATUS, DISPLAY_STATUS_OPTIONS } from '@/utils/dict'

/**
 * 考试科目新增 / 编辑弹窗（原型 T04）。
 *
 * <h3>职责边界</h3>
 * <p>只做「收集表单 → 调接口 → 通知父组件刷新」。
 * 列表查询、分页、删除留在列表页 {@code SubjectListView}。</p>
 *
 * <h3>为什么项目下拉要单独查一次</h3>
 * <p>后端 {@code ExamSubjectAdminVO} 返回的是 {@code projectName}（展示文本），
 * 不是可直接塞进下拉框的选项。表单需要「可选项目全集」，
 * 所以调一次 {@code /exam/projects} 拿候选。</p>
 *
 * <p>取 {@code pageSize: 100}（后端单页上限）。项目是低频维护的主数据，
 * 通常不会超过 100 个；真超过时这里要改成远程搜索，
 * 属于「先按当前数据量实现，不提前造复杂结构」。</p>
 *
 * <h3>为什么编辑时允许换项目，但不自己判断能不能换</h3>
 * <p>后端规则：科目被有效年度科目引用时禁止换项目（返回 409）。
 * 判断需要查 {@code exam_year_subject}，前端拿不到准确状态 ——
 * 让后端拒绝并给出原因，比前端写一份可能过期的规则更可靠。</p>
 *
 * <h3>为什么科目改名会影响历史年度？</h3>
 * <p>年度科目保存的是 {@code name_snapshot} 名称快照，
 * 所以这里改名<b>不会</b>改动历史年度展示的名字。
 * 这条规则不需要前端做什么，但值得在提示里写清楚，
 * 免得运营以为「改名会连带改掉往年数据」而不敢改。</p>
 */

/** 弹窗显示状态，由父组件 v-model 控制 */
const visible = defineModel<boolean>('visible', { required: true })

const props = defineProps<{
  /** 编辑时传入当前行数据；新增时为 null */
  row: ExamSubjectVO | null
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
const title = computed(() => (isEdit.value ? '编辑考试科目' : '新建考试科目'))

/**
 * 表单数据。
 *
 * <p>{@code projectId} 初始值用 {@code ''} 而不是 {@code null}：
 * Element Plus 的 {@code el-select} 在 v-model 为 null 时可能显示原始值，
 * 用空字符串才能稳定显示 placeholder。</p>
 */
const form = reactive<ExamSubjectSaveBody>({
  projectId: '',
  name: '',
  code: '',
  description: '',
  status: DISPLAY_STATUS.ENABLED,
})

/**
 * 校验规则，与后端 {@code ExamSubjectSaveDTO} 的注解保持一致。
 *
 * <p>前端校验给即时反馈，后端校验保证数据正确性 —— 两者不能互相替代，
 * 改动时两边要同步（长度上限、必填项、状态取值）。</p>
 */
const rules: FormRules<ExamSubjectSaveBody> = {
  projectId: [{ required: true, message: '请选择所属项目', trigger: 'change' }],
  name: [
    { required: true, message: '请输入科目名称', trigger: 'blur' },
    { max: 100, message: '科目名称不能超过 100 个字符', trigger: 'blur' },
  ],
  code: [{ max: 50, message: '科目编码不能超过 50 个字符', trigger: 'blur' }],
  description: [{ max: 500, message: '科目描述不能超过 500 个字符', trigger: 'blur' }],
  status: [{ required: true, message: '请选择展示状态', trigger: 'change' }],
}

/** 加载项目候选。同一会话内复用，避免每次开弹窗都请求 */
async function loadProjects() {
  if (projectOptions.value.length > 0) return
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
 * 会自动排除已删除项目，因此这里拿不到原项目，下拉框会显示为空。
 * 而后端 {@code create / update} 都会先校验项目存在，直接提交必然返回
 * 404「考试项目不存在」。</p>
 *
 * <p>所以显式识别该情况：提示运营重新选择项目，
 * 而不是让他提交后收到一个看起来莫名其妙的报错。</p>
 */
const projectDeleted = computed(() => props.row !== null && !props.row.projectName)

/**
 * 弹窗打开时同步数据。
 *
 * <p>监听 visible 而非 props.row：语义是「一打开就重置」。
 * 父组件在弹窗已打开时切换 row 属于异常用法，不为此增加复杂度。</p>
 */
watch(visible, (open) => {
  if (!open) return

  loadProjects()

  if (props.row) {
    // 编辑：逐字段赋值。不整体 Object.assign —— row 里含 id / createdAt /
    // projectName 等表单不需要的字段，塞进来会污染提交体
    //
    // 项目已删除时清空，强制重新选择（见 projectDeleted）
    form.projectId = projectDeleted.value ? '' : props.row.projectId
    form.name = props.row.name
    form.code = props.row.code ?? ''
    form.description = props.row.description ?? ''
    form.status = props.row.status
  } else {
    form.projectId = ''
    form.name = ''
    form.code = ''
    form.description = ''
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
    const body: ExamSubjectSaveBody = {
      projectId: form.projectId,
      name: form.name.trim(),
      // 空字符串转 null：后端把 null 解释为「不填 / 清空」，而不是存一个空串。
      // 编码为 null 时数据库唯一索引允许多条，符合「编码可为空」的设计
      code: form.code?.trim() ? form.code.trim() : null,
      description: form.description?.trim() ? form.description.trim() : null,
      status: form.status,
    }

    if (isEdit.value && props.row) {
      await updateExamSubject(props.row.id, body)
      ElMessage.success('修改成功')
    } else {
      await createExamSubject(body)
      ElMessage.success('新建成功')
    }
    visible.value = false
    emit('success')
  } catch (err) {
    // 后端业务错误（同项目编码重复、被年度科目引用无法换项目等）
    // 已被拦截器转成 Error，message 是后端给的具体原因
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
          已被年度科目引用时不能更换项目，后端会拦下并提示
        </div>
      </el-form-item>

      <el-form-item label="科目名称" prop="name">
        <el-input
          v-model="form.name"
          placeholder="如：建设工程经济"
          maxlength="100"
          show-word-limit
        />
        <div class="field-hint">改名只影响基础档案，历史年度沿用保存时的名称快照</div>
      </el-form-item>

      <el-form-item label="科目编码" prop="code">
        <el-input
          v-model="form.code"
          placeholder="如：JZJJ，可留空。同一项目内不可重复"
          maxlength="50"
          show-word-limit
        />
      </el-form-item>

      <el-form-item label="展示状态" prop="status">
        <el-radio-group v-model="form.status">
          <el-radio v-for="opt in DISPLAY_STATUS_OPTIONS" :key="opt.value" :value="opt.value">
            {{ opt.label }}
          </el-radio>
        </el-radio-group>
        <div class="field-hint">停用后学员端不展示该科目，数据仍保留</div>
      </el-form-item>

      <el-form-item label="科目描述" prop="description">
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
</style>
