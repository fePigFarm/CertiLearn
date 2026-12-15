package com.certilearn.exam.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link ExamSubjectSaveDTO} / {@link ExamSubjectQuery} 的校验测试。
 *
 * <p>为什么不启动 Spring：Bean Validation 是独立规范，用
 * {@link Validation#buildDefaultValidatorFactory()} 就能拿到 {@link Validator}。
 * 这样测试快、不依赖数据库，也不需要 MockMvc。</p>
 *
 * <p>要注意 DTO 校验<b>只管格式</b>（非空、长度、范围）。
 * 「项目是否存在」「编码是否重复」这类需要查库的规则不在这里，由 Service 负责。</p>
 */
class ExamSubjectDtoValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    @Test
    @DisplayName("合法表单没有校验错误")
    void validFormPasses() {
        assertTrue(validator.validate(validForm()).isEmpty());
    }

    @Test
    @DisplayName("缺少 projectId 时报「所属项目不能为空」")
    void projectIdRequired() {
        ExamSubjectSaveDTO form = validForm();
        form.setProjectId(null);

        assertSingleMessage(form, "所属项目不能为空");
    }

    @Test
    @DisplayName("projectId 为 0 或负数被拦下")
    void projectIdMustBePositive() {
        ExamSubjectSaveDTO form = validForm();
        form.setProjectId(0L);

        assertSingleMessage(form, "所属项目ID必须大于 0");
    }

    @Test
    @DisplayName("科目名称为空白字符串时报错——@NotBlank 会先 trim")
    void nameNotBlank() {
        ExamSubjectSaveDTO form = validForm();
        form.setName("   ");

        assertSingleMessage(form, "科目名称不能为空");
    }

    @Test
    @DisplayName("科目名称超过 100 字符报错")
    void nameTooLong() {
        ExamSubjectSaveDTO form = validForm();
        form.setName("课".repeat(101));

        assertSingleMessage(form, "科目名称不能超过 100 个字符");
    }

    @Test
    @DisplayName("code 和 description 可以为空")
    void codeAndDescriptionOptional() {
        ExamSubjectSaveDTO form = validForm();
        form.setCode(null);
        form.setDescription(null);

        assertTrue(validator.validate(form).isEmpty(),
                "编码和描述都是可选项，null 不应报错");
    }

    @Test
    @DisplayName("code 超过 50 字符报错")
    void codeTooLong() {
        ExamSubjectSaveDTO form = validForm();
        form.setCode("C".repeat(51));

        assertSingleMessage(form, "科目编码不能超过 50 个字符");
    }

    @Test
    @DisplayName("展示状态为空字符串报错")
    void statusNotBlank() {
        ExamSubjectSaveDTO form = validForm();
        form.setStatus(" ");

        assertSingleMessage(form, "展示状态不能为空");
    }

    @Test
    @DisplayName("注意：状态取值非法（如 VIEWABLE）DTO 不拦，交给 Service 用枚举校验")
    void invalidStatusValuePassesDtoValidation() {
        ExamSubjectSaveDTO form = validForm();
        form.setStatus("VIEWABLE");

        assertTrue(validator.validate(form).isEmpty(),
                "DTO 只校验非空与长度；枚举合法性由 Service 的 DisplayStatus.isValid 负责");
    }

    @Test
    @DisplayName("查询条件：pageSize 超过 100 报错")
    void queryPageSizeLimit() {
        ExamSubjectQuery query = new ExamSubjectQuery();
        query.setPageSize(101L);

        Set<ConstraintViolation<ExamSubjectQuery>> violations = validator.validate(query);
        assertEquals(1, violations.size());
        assertEquals("每页条数不能超过 100", firstMessage(violations));
    }

    @Test
    @DisplayName("查询条件：默认分页值合法")
    void queryDefaultsAreValid() {
        assertTrue(validator.validate(new ExamSubjectQuery()).isEmpty(),
                "pageNum/pageSize 的默认值应能通过校验");
    }

    @Test
    @DisplayName("查询条件：projectId 非正数报错，留空则不校验")
    void queryProjectIdOptionalButPositive() {
        ExamSubjectQuery query = new ExamSubjectQuery();

        assertTrue(validator.validate(query).isEmpty(), "不传 projectId 表示不限项目");

        query.setProjectId(-1L);
        assertEquals(1, validator.validate(query).size());
    }

    @Test
    @DisplayName("查询条件：keyword 超过 100 字符报错")
    void queryKeywordTooLong() {
        ExamSubjectQuery query = new ExamSubjectQuery();
        query.setKeyword("k".repeat(101));

        assertEquals(1, validator.validate(query).size());
    }

    // ================= 工具方法 =================

    private ExamSubjectSaveDTO validForm() {
        ExamSubjectSaveDTO form = new ExamSubjectSaveDTO();
        form.setProjectId(1001L);
        form.setName("建设工程经济");
        form.setCode("JZJJ");
        form.setStatus("ENABLED");
        return form;
    }

    private <T> void assertSingleMessage(T target, String expected) {
        Set<ConstraintViolation<T>> violations = validator.validate(target);
        assertFalse(violations.isEmpty(), "应当产生校验错误");
        assertEquals(1, violations.size(), "本场景应只有一条校验错误");
        assertEquals(expected, firstMessage(violations));
    }

    private String firstMessage(Set<? extends ConstraintViolation<?>> violations) {
        return violations.iterator().next().getMessage();
    }
}
