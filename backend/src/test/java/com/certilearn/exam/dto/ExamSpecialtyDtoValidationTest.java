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
 * {@link ExamSpecialtySaveDTO} / {@link ExamSpecialtyQuery} 的校验测试。
 *
 * <p>不启动 Spring：Bean Validation 是独立规范，直接用
 * {@link Validation#buildDefaultValidatorFactory()} 即可，毫秒级完成。</p>
 *
 * <p>DTO 只管格式（非空、范围、长度）。「父级是否专业科目」「编码是否重复」
 * 这些要查库的规则在 Service，不在这里。</p>
 */
class ExamSpecialtyDtoValidationTest {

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
    @DisplayName("yearSubjectId 缺失报「所属年度科目不能为空」")
    void yearSubjectIdRequired() {
        ExamSpecialtySaveDTO form = validForm();
        form.setYearSubjectId(null);

        assertSingleMessage(form, "所属年度科目不能为空");
    }

    @Test
    @DisplayName("yearSubjectId 为 0 或负数被拦下")
    void yearSubjectIdMustBePositive() {
        ExamSpecialtySaveDTO form = validForm();
        form.setYearSubjectId(0L);

        assertSingleMessage(form, "年度科目ID必须大于 0");
    }

    @Test
    @DisplayName("专业名称全空白被 @NotBlank 拦下")
    void nameNotBlank() {
        ExamSpecialtySaveDTO form = validForm();
        form.setName("   ");

        assertSingleMessage(form, "专业名称不能为空");
    }

    @Test
    @DisplayName("专业名称超过 100 字符报错")
    void nameTooLong() {
        ExamSpecialtySaveDTO form = validForm();
        form.setName("专".repeat(101));

        assertSingleMessage(form, "专业名称不能超过 100 个字符");
    }

    @Test
    @DisplayName("code 可以为空")
    void codeOptional() {
        ExamSpecialtySaveDTO form = validForm();
        form.setCode(null);

        assertTrue(validator.validate(form).isEmpty(), "专业编码是可选字段");
    }

    @Test
    @DisplayName("code 超过 50 字符报错")
    void codeTooLong() {
        ExamSpecialtySaveDTO form = validForm();
        form.setCode("C".repeat(51));

        assertSingleMessage(form, "专业编码不能超过 50 个字符");
    }

    @Test
    @DisplayName("状态为空白字符串报错")
    void statusNotBlank() {
        ExamSpecialtySaveDTO form = validForm();
        form.setStatus(" ");

        assertSingleMessage(form, "展示状态不能为空");
    }

    @Test
    @DisplayName("注意：状态取值非法（如 VIEWABLE）DTO 不拦，交给 Service 用枚举校验")
    void invalidStatusValuePassesDtoValidation() {
        ExamSpecialtySaveDTO form = validForm();
        form.setStatus("VIEWABLE");

        assertTrue(validator.validate(form).isEmpty(),
                "DTO 只校验非空与长度；枚举合法性由 Service 的 DisplayStatus.isValid 负责");
    }

    @Test
    @DisplayName("查询条件：默认分页值合法")
    void queryDefaultsAreValid() {
        assertTrue(validator.validate(new ExamSpecialtyQuery()).isEmpty());
    }

    @Test
    @DisplayName("查询条件：pageSize 超 100 报错")
    void queryPageSizeLimit() {
        ExamSpecialtyQuery query = new ExamSpecialtyQuery();
        query.setPageSize(101L);

        Set<ConstraintViolation<ExamSpecialtyQuery>> violations = validator.validate(query);
        assertEquals(1, violations.size());
        assertEquals("每页条数不能超过 100", violations.iterator().next().getMessage());
    }

    @Test
    @DisplayName("查询条件：yearSubjectId 非正数报错，留空则不校验")
    void queryYearSubjectIdOptionalButPositive() {
        ExamSpecialtyQuery query = new ExamSpecialtyQuery();
        assertTrue(validator.validate(query).isEmpty(), "不传表示不限");

        query.setYearSubjectId(-1L);
        assertEquals(1, validator.validate(query).size());
    }

    @Test
    @DisplayName("查询条件：keyword 超过 100 字符报错")
    void queryKeywordTooLong() {
        ExamSpecialtyQuery query = new ExamSpecialtyQuery();
        query.setKeyword("k".repeat(101));

        assertEquals(1, validator.validate(query).size());
    }

    // ================= 工具方法 =================

    private ExamSpecialtySaveDTO validForm() {
        ExamSpecialtySaveDTO form = new ExamSpecialtySaveDTO();
        form.setYearSubjectId(9001L);
        form.setName("建筑工程");
        form.setCode("BUILDING");
        form.setStatus("ENABLED");
        return form;
    }

    private <T> void assertSingleMessage(T target, String expected) {
        Set<ConstraintViolation<T>> violations = validator.validate(target);
        assertFalse(violations.isEmpty(), "应当产生校验错误");
        assertEquals(1, violations.size(), "本场景应只有一条校验错误");
        assertEquals(expected, violations.iterator().next().getMessage());
    }
}
