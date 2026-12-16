<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import {
  createExamYearSubject,
  fetchExamSubjectPage,
  fetchExamYearPage,
  updateExamYearSubject,
} from '@/api/exam'
import type {
  ExamProjectYearVO,
  ExamSubjectVO,
  ExamYearSubjectSaveBody,
  ExamYearSubjectVO,
} from '@/api/exam'
import {
  DISPLAY_STATUS,
  DISPLAY_STATUS_OPTIONS,
  SUBJECT_CATEGORY,
  SUBJECT_CATEGORY_OPTIONS,
} from '@/utils/dict'

/**
 * 年度科目新增 / 编辑弹窗（原型 T05）。
 *
 * <h3>本模块最核心的约束：年度和科目必须属于同一项目</h3>
 * <p>后端在 {@code ExamYearSubjectServiceImpl#checkSameProject} 里校验，
 * 不一致返回 409。这条规则<b>数据库拦不住</b> —— 要比较的是两张表的
 * {@code project_id}，没有任何外键或 CHECK 能表达这种跨表相等性。</p>
 *
 * <p>所以这里用<b>级联筛选从源头避免</b>：</p>
 * <pre>
 * 选中年度 → 该年度自带 projectId → 科目下拉只列这个项目的科目
 * </pre>
 *
 * <p>这样运营在交互上就选不出跨项目组合，而不是提交后才收到报错。
 * 但后端校验<b>不能因此省略</b>，因为它还要防绕过前端的直接调用。</p>
 *
 * <h3>为什么表单里没有「项目」字段</h3>
 * <p>项目是选定年度和科目后<b>推导</b>出来的。独立填一个项目字段会造出
 * 「选了项目 A，却挑了项目 B 的科目」这种三方矛盾 —— 三个值里必有一个是错的。</p>
 *
 * <h3>{@code nameSnapshot} 为什么要单独一个输入框</h3>
 * <p>它不是 {@code subject.name} 的冗余副本，而是「当年叫法」的独立快照。
 * 选中科目后自动预填当前名称方便操作，但<b>允许改</b>：运营可能想让
 * 2026 年显示「建设工程经济（2026版）」，而不影响科目主表和其他年度。</p>
 */

/** 弹窗显示状态，由父组件 v-model 控制 */
const visible = defineModel<boolean>('visible', { required: true })

const props = defineProps<{
  /** 编辑时传入当前行数据；新增时为 null */
  row: ExamYearSubjectVO | null
  /**
   * 预锁定的年度ID。
   *
   * <p>从年度页「查看科目」下钻进来时传入：年度范围已由入口确定，
   * 新增时直接预选，省去运营再选一次。为空时由用户自由选择。</p>
   *
   * <p>注意这里只做<b>预填</b>不做锁定：修改时仍允许改年度
   * （后端会校验换了年度后科目是否还在同一项目）。</p>
   */
  presetProjectYearId?: string | null
}>()

const emit = defineEmits<{
  /** 保存成功，父组件据此刷新列表 */
  success: []
}>()

const formRef = ref<FormInstance>()
const submitting = ref(false)

/** 年度候选（含 projectId，用于级联筛选科目） */
const yearOptions = ref<ExamProjectYearVO[]>([])
const yearLoading = ref(false)

/** 科目候选。选定年度后才加载，且只含该年度所属项目的科目 */
const subjectOptions = ref<ExamSubjectVO[]>([])
const subjectLoading = ref(false)

const isEdit = computed(() => props.row !== null)
const title = computed(() => (isEdit.value ? '编辑年度科目' : '添加科目到年度'))

/**
 * 表单数据。
 *
 * <p>ID 类字段用 {@code ''} 而不是 {@code null}：Element Plus 的 {@code el-select}
 * 在 v-model 为 null 时可能显示原始值，空字符串才能稳定显示 placeholder。</p>
 *
 * <p>{@code isSpecialty} 默认公共科目：一个项目里公共课通常只有两三门，
 * 而专业课要按专业方向铺开。先设为公共课，运营改错的概率更低。</p>
 */
const form = reactive<ExamYearSubjectSaveBody>({
  projectYearId: '',
  subjectId: '',
  nameSnapshot: '',
  sort: 0,
  isSpecialty: SUBJECT_CATEGORY.PUBLIC,
  description: '',
  status: DISPLAY_STATUS.ENABLED,
})

/**
 * 校验规则，与后端 {@code ExamYearSubjectSaveDTO} 的注解保持一致。
 *
 * <p>前端校验给即时反馈，后端校验保证数据正确性 —— 两者不能互相替代。</p>
 */
const rules: FormRules<ExamYearSubjectSaveBody> = {
  projectYearId: [{ required: true, message: '请选择所属年度', trigger: 'change' }],
  subjectId: [{ required: true, message: '请选择关联科目', trigger: 'change' }],
  nameSnapshot: [
    { required: true, message: '请填写年度科目名称', trigger: 'blur' },
    { max: 100, message: '名称不能超过 100 个字符', trigger: 'blur' },
  ],
  isSpecialty: [{ required: true, message: '请选择科目分类', trigger: 'change' }],
  description: [{ max: 500, message: '说明不能超过 500 个字符', trigger: 'blur' }],
  status: [{ required: true, message: '请选择展示状态', trigger: 'change' }],
}

/** 加载年度候选。同一会话内复用，避免每次开弹窗都请求 */
async function loadYears() {
  if (yearOptions.value.length > 0) return
  yearLoading.value = true
  try {
    // pageSize 取后端上限 100：年度是低频维护数据，通常不会超过这个量。
    // 真超过时要改成远程搜索，属于「先按当前数据量实现，不提前造复杂结构」
    const data = await fetchExamYearPage({ pageNum: 1, pageSize: 100 })
    yearOptions.value = data.list
  } catch (err) {
    ElMessage.error(err instanceof Error ? err.message : '加载年度列表失败')
  } finally {
    yearLoading.value = false
  }
}

/**
 * 当前选中年度所属的项目ID。
 *
 * <p>这是级联的枢纽：年度 VO 自带 {@code projectId}，
 * 所以不需要额外查一次项目，也不需要让用户先选项目。</p>
 */
const selectedProjectId = computed<string | null>(() => {
  const year = yearOptions.value.find((y) => y.id === form.projectYearId)
  return year?.projectId ?? null
})

/**
 * 加载科目候选，只取当前年度所属项目下的科目。
 *
 * <p>这是「同项目」约束在前端的落点：候选列表里根本不存在跨项目的科目，
 * 运营就无从选错。</p>
 */
async function loadSubjects(projectId: string | null) {
  subjectOptions.value = []
  if (!projectId) return
  subjectLoading.value = true
  try {
    const data = await fetchExamSubjectPage({
      pageNum: 1,
      pageSize: 100,
      projectId,
      // 停用的科目仍要在下拉里出现：运营可能想为历史年度补录一门已停用的课。
      // 若这里传 status: ENABLED，已停用科目就会「消失」，看起来像数据丢了
    })
    subjectOptions.value = data.list
  } catch (err) {
    ElMessage.error(err instanceof Error ? err.message : '加载科目列表失败')
  } finally {
    subjectLoading.value = false
  }
}

/**
 * 用户主动切换年度时，重置科目与名称快照并按新项目重新加载候选。
 *
 * <p>用 {@code el-select} 的 {@code @change} 而不是 {@code watch(form.projectYearId)}：
 * watch 在「弹窗回填」时也会触发，导致打开弹窗就多发一次请求，
 * 还会和回填逻辑竞争 —— 后返回的响应可能把刚填好的科目冲掉。
 * {@code @change} 只响应用户操作，语义更准确。</p>
 *
 * <p>两件事必须清空：</p>
 * <ul>
 *   <li>{@code subjectId} —— 换了年度通常也换了项目，原科目可能不属于新项目，
 *       留着它等于埋一个必然 409 的提交</li>
 *   <li>{@code nameSnapshot} —— 它是上一门课的名字，留着会错得很隐蔽
 *       （看起来有值、校验也过，但存进去的是另一门课的名字）</li>
 * </ul>
 */
async function handleYearChange(newId: string) {
  form.subjectId = ''
  form.nameSnapshot = ''

  const projectId = yearOptions.value.find((y) => y.id === newId)?.projectId ?? null
  await loadSubjects(projectId)

  // 清掉「关联科目」上的旧校验红字：用户刚换了年度，之前的报错已经无意义
  formRef.value?.clearValidate(['subjectId', 'nameSnapshot'])
}

/**
 * 选中科目后，把科目当前名预填进名称快照。
 *
 * <p>只在「用户主动选科目」时预填（@change 触发），不在回填编辑数据时覆盖 ——
 * 编辑时 {@code nameSnapshot} 可能已经改过，覆盖会丢掉运营的历史修改。</p>
 *
 * <p>预填只发生在快照为空时：如果运营已经手动写了「建设工程经济（2026版）」，
 * 又回头重新选了同一门课，不该把他写的修饰冲掉。</p>
 */
function handleSubjectChange(subjectId: string) {
  const subject = subjectOptions.value.find((s) => s.id === subjectId)
  if (!subject) return
  if (!form.nameSnapshot) {
    form.nameSnapshot = subject.name
  }
}

/**
 * 编辑的记录所属年度已被逻辑删除。
 *
 * <p>年度下拉来自 {@code /exam/years}，该接口受 {@code @TableLogic} 影响
 * 会自动排除已删除年度，所以这里拿不到原年度，下拉框显示为空。
 * 而后端 {@code create/update} 都会先校验年度存在，直接提交必然 404。</p>
 *
 * <p>所以显式识别并提示重新选择，而不是让运营提交后收到莫名其妙的报错。</p>
 */
const yearDeleted = computed(
  () => props.row !== null && !yearOptions.value.some((y) => y.id === props.row?.projectYearId),
)

/**
 * 编辑的记录关联科目已被删除。
 *
 * <p>{@code subjectName} 为 null 说明基础科目被逻辑删除了。
 * 此时 {@code nameSnapshot} 仍在（这正是快照的意义），
 * 但科目候选中已经没有它 —— 提交会 404「考试科目不存在」。</p>
 *
 * <p>所以提示运营：可以改名保留这条记录，但必须重新选一个科目。</p>
 */
const subjectDeleted = computed(() => props.row !== null && !props.row.subjectName)

/** 弹窗打开时同步数据 */
watch(visible, async (open) => {
  if (!open) return

  await loadYears()

  if (props.row) {
    // 编辑：逐字段赋值。不整体 Object.assign —— row 里含 id / createdAt /
    // projectName / specialtyLabel 等表单不需要的字段，塞进来会污染提交体
    form.projectYearId = props.row.projectYearId
    form.subjectId = props.row.subjectId
    form.nameSnapshot = props.row.nameSnapshot
    form.sort = props.row.sort
    form.isSpecialty = props.row.isSpecialty ?? SUBJECT_CATEGORY.PUBLIC
    form.description = props.row.description ?? ''
    form.status = props.row.status

    // 回填后手动加载科目候选：上面的 watch 监听的是 projectYearId 的「变化」，
    // 回填时值是从空变成有，watch 会异步触发；这里再显式调一次，
    // 保证打开弹窗时下拉立刻有数据（loadSubjects 内部幂等，重复调用只是多一次请求）
    await loadSubjects(selectedProjectId.value)
  } else {
    // 新增：从年度页下钻进来时预选年度，否则留空由用户选
    form.projectYearId = props.presetProjectYearId ?? ''
    form.subjectId = ''
    form.nameSnapshot = ''
    form.sort = 0
    form.isSpecialty = SUBJECT_CATEGORY.PUBLIC
    form.description = ''
    form.status = DISPLAY_STATUS.ENABLED

    // preset 分支同样需要加载科目：watch 只在值变化时触发，
    // 打开弹窗时从 '' 变成 preset 算变化，但如果上次遗留的值恰好相同就不会触发
    await loadSubjects(selectedProjectId.value)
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
    const body: ExamYearSubjectSaveBody = {
      projectYearId: form.projectYearId,
      subjectId: form.subjectId,
      nameSnapshot: form.nameSnapshot.trim(),
      sort: form.sort ?? 0,
      isSpecialty: form.isSpecialty,
      // 空字符串转 null：后端把 null 解释为「清空」，而不是存一个空串
      description: form.description?.trim() ? form.description.trim() : null,
      status: form.status,
    }

    if (isEdit.value && props.row) {
      await updateExamYearSubject(props.row.id, body)
      ElMessage.success('修改成功')
    } else {
      await createExamYearSubject(body)
      ElMessage.success('添加成功')
    }
    visible.value = false
    emit('success')
  } catch (err) {
    // 后端业务错误（跨项目、重复关联等）已被拦截器转成 Error，
    // message 是后端给的具体原因，原样透出
    ElMessage.error(err instanceof Error ? err.message : '保存失败')
  } finally {
    submitting.value = false
  }
}

function handleCancel() {
  visible.value = false
}

/** 年度下拉的展示文案：项目名 + 年份，跨项目时也不会混 */
function yearLabel(year: ExamProjectYearVO): string {
  const project = year.projectName ?? '已删除项目'
  return `${project} · ${year.examYear} 年`
}
</script>

<template>
  <el-dialog
    v-model="visible"
    :title="title"
    width="580px"
    :close-on-click-modal="false"
    destroy-on-close
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
      <el-form-item label="所属年度" prop="projectYearId">
        <el-select
          v-model="form.projectYearId"
          filterable
          :loading="yearLoading"
          placeholder="请选择项目与年度"
          style="width: 100%"
          @change="handleYearChange"
        >
          <el-option
            v-for="item in yearOptions"
            :key="item.id"
            :label="yearLabel(item)"
            :value="item.id"
          />
        </el-select>
        <el-alert
          v-if="yearDeleted"
          type="warning"
          :closable="false"
          show-icon
          class="deleted-tip"
          title="原所属年度已被删除"
          description="该年度已不在年度列表中，无法继续归属。请重新选择一个年度后再保存。"
        />
        <div v-else class="field-hint">年度决定项目归属，下方科目只列同一项目下的课程</div>
      </el-form-item>

      <el-form-item label="关联科目" prop="subjectId">
        <el-select
          v-model="form.subjectId"
          filterable
          :loading="subjectLoading"
          :disabled="!form.projectYearId"
          :placeholder="form.projectYearId ? '请选择考试科目' : '请先选择所属年度'"
          style="width: 100%"
          @change="handleSubjectChange"
        >
          <el-option
            v-for="item in subjectOptions"
            :key="item.id"
            :label="item.code ? `${item.name}（${item.code}）` : item.name"
            :value="item.id"
          />
        </el-select>
        <el-alert
          v-if="subjectDeleted"
          type="warning"
          :closable="false"
          show-icon
          class="deleted-tip"
          title="原关联科目已被删除"
          description="基础科目已不在科目列表中。年度名称快照仍保留，请重新选择一个科目后再保存。"
        />
        <div v-else class="field-hint">
          换科目等于换了一门课，语义上更接近「删除后重新添加」，请谨慎操作
        </div>
      </el-form-item>

      <el-form-item label="年度科目名称" prop="nameSnapshot">
        <el-input
          v-model="form.nameSnapshot"
          placeholder="选中科目后自动带入当前名称，可修改"
          maxlength="100"
          show-word-limit
        />
        <div class="field-hint">这是当年的独立快照。之后科目主表改名，这里的名字不会跟着变</div>
      </el-form-item>

      <el-form-item label="科目分类" prop="isSpecialty">
        <el-radio-group v-model="form.isSpecialty">
          <el-radio
            v-for="opt in SUBJECT_CATEGORY_OPTIONS"
            :key="String(opt.value)"
            :value="opt.value"
          >
            {{ opt.label }}
          </el-radio>
        </el-radio-group>
        <div class="field-hint">专业科目还需在下一层配置专业方向（如建筑、市政、机电）</div>
      </el-form-item>

      <el-form-item label="排序值" prop="sort">
        <el-input-number v-model="form.sort" :min="0" :controls="false" style="width: 100%" />
        <div class="field-hint">越小越靠前，只影响展示顺序</div>
      </el-form-item>

      <el-form-item label="展示状态" prop="status">
        <el-radio-group v-model="form.status">
          <el-radio v-for="opt in DISPLAY_STATUS_OPTIONS" :key="opt.value" :value="opt.value">
            {{ opt.label }}
          </el-radio>
        </el-radio-group>
        <div class="field-hint">停用后学员端不展示该年度科目，数据仍保留</div>
      </el-form-item>

      <el-form-item label="科目说明" prop="description">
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
