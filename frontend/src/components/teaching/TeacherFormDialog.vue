<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { createTeacher, updateTeacher } from '@/api/teaching'
import type { TeachingTeacherAdminVO, TeachingTeacherSaveDTO } from '@/types/teaching'
import { DISPLAY_STATUS } from '@/utils/dict'

/**
 * 讲师新增 / 编辑弹窗。
 *
 * <h3>校验分工</h3>
 * <table border="1">
 *   <tr><th>规则</th><th>谁校验</th><th>为什么</th></tr>
 *   <tr><td>姓名非空、长度</td><td>前端 + 后端 DTO</td><td>前端给即时反馈，后端兜底</td></tr>
 *   <tr><td>合作类型取值</td><td>前端下拉限制 + 后端枚举</td>
 *       <td>下拉框本身就限定了取值，但接口可以被直接调用</td></tr>
 *   <tr><td>姓名不重复</td><td><b>不校验</b></td><td>现实中确实有同名讲师</td></tr>
 * </table>
 *
 * <h3>为什么没有头像上传</h3>
 * <p>表里没有讲师头像字段。头像能力做在 {@code sys_user} 上，两者是不同实体。</p>
 *
 * <h3>为什么状态叫「上线 / 下线」而不是「启用 / 停用」</h3>
 * <p>后端存的是 {@code ENABLED} / {@code DISABLED}，但界面上用业务语言表达。
 * 讲师是内容供给方，"上线 / 下线"更贴近运营的实际说法；
 * 而且讲师没有删除操作，下线就是唯一的"下架"手段。</p>
 */

/** 弹窗显示状态，由父组件 v-model 控制 */
const visible = defineModel<boolean>('visible', { required: true })

const props = defineProps<{
  /** 编辑时传入当前行数据；新增时为 null */
  row: TeachingTeacherAdminVO | null
}>()

const emit = defineEmits<{
  /** 保存成功，父组件据此刷新列表 */
  success: []
}>()

const formRef = ref<FormInstance>()
const submitting = ref(false)

const isEdit = computed(() => props.row !== null)
const title = computed(() => (isEdit.value ? '编辑讲师' : '新增讲师'))

/** 合作类型选项。与后端 {@code CooperationType} 枚举一一对应 */
const COOPERATION_TYPE_OPTIONS = [
  { label: '自营', value: 'INTERNAL' },
  { label: '外部合作', value: 'EXTERNAL' },
]

/**
 * 表单数据。
 *
 * <p>用 {@code reactive} 而不是 {@code ref}：字段较多，用 reactive 后
 * 模板里可以直接写 {@code form.name}，不用 {@code form.value.name}。</p>
 */
const form = reactive<TeachingTeacherSaveDTO>({
  name: '',
  cooperationType: 'INTERNAL',
  introduction: '',
  expertise: '',
  status: DISPLAY_STATUS.ENABLED,
})

/**
 * 表单校验规则。
 *
 * <p>只做「格式」校验，不做「业务」校验。业务校验（如引用检查）需要查库，
 * 放在后端。</p>
 */
const rules: FormRules = {
  name: [
    { required: true, message: '请输入讲师姓名', trigger: 'blur' },
    { max: 50, message: '姓名不能超过 50 个字符', trigger: 'blur' },
  ],
  cooperationType: [{ required: true, message: '请选择合作类型', trigger: 'change' }],
  status: [{ required: true, message: '请选择状态', trigger: 'change' }],
  introduction: [{ max: 1000, message: '简介不能超过 1000 个字符', trigger: 'blur' }],
  expertise: [{ max: 200, message: '擅长领域不能超过 200 个字符', trigger: 'blur' }],
}

/**
 * 弹窗打开时填充表单。
 *
 * <p>用 {@code watch} 监听 {@code visible} 而不是监听 {@code row}：
 * 关闭再打开同一个行时，{@code row} 引用没变，watch 不会触发。</p>
 */
watch(visible, (open) => {
  if (!open) return
  // 先清空校验状态，否则上一次的红色提示会残留到这次
  formRef.value?.clearValidate()

  if (props.row) {
    form.name = props.row.name
    form.cooperationType = props.row.cooperationType
    form.introduction = props.row.introduction ?? ''
    form.expertise = props.row.expertise ?? ''
    form.status = props.row.status
  } else {
    form.name = ''
    form.cooperationType = 'INTERNAL'
    form.introduction = ''
    form.expertise = ''
    form.status = DISPLAY_STATUS.ENABLED
  }
})

/**
 * 提交。
 *
 * <p>先 {@code validate()} 让 Element Plus 校验必填与长度，
 * 通过后再调接口。校验不通过时 validate 会 reject，直接 return。</p>
 */
async function handleSubmit() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    // 校验失败，Element Plus 已在界面上标红，这里不需要额外提示
    return
  }

  submitting.value = true
  try {
    if (isEdit.value && props.row) {
      await updateTeacher(props.row.id, { ...form })
      ElMessage.success('已保存')
    } else {
      await createTeacher({ ...form })
      ElMessage.success('已新增')
    }
    visible.value = false
    emit('success')
  } catch (e) {
    // 后端返回的业务错误（如枚举非法）直接展示
    ElMessage.error(e instanceof Error ? e.message : '保存失败')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <el-dialog v-model="visible" :title="title" width="600px" destroy-on-close>
    <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
      <el-form-item label="讲师姓名" prop="name">
        <el-input v-model="form.name" placeholder="请输入讲师姓名" maxlength="50" show-word-limit />
      </el-form-item>

      <el-form-item label="合作类型" prop="cooperationType">
        <el-radio-group v-model="form.cooperationType">
          <el-radio
            v-for="opt in COOPERATION_TYPE_OPTIONS"
            :key="opt.value"
            :value="opt.value"
          >
            {{ opt.label }}
          </el-radio>
        </el-radio-group>
      </el-form-item>

      <el-form-item label="擅长领域" prop="expertise">
        <el-input
          v-model="form.expertise"
          placeholder="如：一级建造师·建筑工程"
          maxlength="200"
          show-word-limit
        />
      </el-form-item>

      <el-form-item label="讲师简介" prop="introduction">
        <el-input
          v-model="form.introduction"
          type="textarea"
          :rows="4"
          placeholder="讲师背景、教学经历等"
          maxlength="1000"
          show-word-limit
        />
      </el-form-item>

      <el-form-item label="状态" prop="status">
        <el-radio-group v-model="form.status">
          <el-radio :value="DISPLAY_STATUS.ENABLED">上线</el-radio>
          <el-radio :value="DISPLAY_STATUS.DISABLED">下线</el-radio>
        </el-radio-group>
        <div class="form-tip">下线后不能再被新课程选用，已关联的课程不受影响</div>
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="submitting" @click="handleSubmit">确定</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.form-tip {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 1.6;
}
</style>
