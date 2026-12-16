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
 * {@link ExamYearSubjectSaveDTO} / {@link ExamYearSubjectQuery} 的校验测试。
 *
 * <p>不启动 Spring：Bean Validation 是独立规范，直接用
 * {@link Validation#buildDefaultValidatorFactory()} 即可，毫秒级完成。</p>
 *
 * <p>DTO 只管格式（非空、范围、长度）。「年度和科目是否同项目」
 * 「同一关联是否重复」这些要查库的规则在 Service，不在这里。</p>
 */
class ExamYearSubjectDtoValidationTest {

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
    @DisplayName("projectYearId 缺失报「所属年度不能为空」")
    void projectYearIdRequired() {
        ExamYearSubjectSaveDTO form = validForm();
        form.setProjectYearId(null);

        assertSingleMessage(form, "所属年度不能为空");
    }

    @Test
    @DisplayName("subjectId 缺失报「关联科目不能为空」")
    void subjectIdRequired() {
        ExamYearSubjectSaveDTO form = validForm();
        form.setSubjectId(null);

        assertSingleMessage(form, "关联科目不能为空");
    }

    @Test
    @DisplayName("subjectId 为 0 或负数被拦下")
    void subjectIdMustBePositive() {
        ExamYearSubjectSaveDTO form = validForm();
        form.setSubjectId(0L);

        assertSingleMessage(form, "科目ID必须大于 0");
    }

    @Test
    @DisplayName("nameSnapshot 全空白被 @NotBlank 拦下")
    void nameSnapshotNotBlank() {
        ExamYearSubjectSaveDTO form = validForm();
        form.setNameSnapshot("   ");

        assertSingleMessage(form, "年度科目名称不能为空");
    }

    @Test
    @DisplayName("nameSnapshot 超过 100 字符报错")
    void nameSnapshotTooLong() {
        ExamYearSubjectSaveDTO form = validForm();
        form.setNameSnapshot("课".repeat(101));

        assertSingleMessage(form, "年度科目名称不能超过 100 个字符");
    }

    @Test
    @DisplayName("isSpecialty 缺失报错——分类不能靠推断，必须显式选")
    void isSpecialtyRequired() {
        ExamYearSubjectSaveDTO form = validForm();
        form.setIsSpecialty(null);

        assertSingleMessage(form, "科目分类不能为空");
    }

    @Test
    @DisplayName("isSpecialty 传 false 是合法值，不能被当成「没填」")
    void isSpecialtyFalseIsValid() {
        ExamYearSubjectSaveDTO form = validForm();
        form.setIsSpecialty(false);

        assertTrue(validator.validate(form).isEmpty(),
                "公共科目（false）是合法取值，包装类型才能区分它与 null");
    }

    @Test
    @DisplayName("status 为空白字符串报错")
    void statusNotBlank() {
        ExamYearSubjectSaveDTO form = validForm();
        form.setStatus(" ");

        assertSingleMessage(form, "展示状态不能为空");
    }

    @Test
    @DisplayName("注意：状态取值非法（如 VIEWABLE）DTO 不拦，交给 Service 用枚举校验")
    void invalidStatusValuePassesDtoValidation() {
        ExamYearSubjectSaveDTO form = validForm();
        form.setStatus("VIEWABLE");

        assertTrue(validator.validate(form).isEmpty(),
                "DTO 只校验非空与长度；枚举合法性由 Service 的 DisplayStatus.isValid 负责");
    }

    @Test
    @DisplayName("sort 为负数报错，为空则不校验")
    void sortOptionalButNonNegative() {
        ExamYearSubjectSaveDTO form = validForm();
        form.setSort(null);
        assertTrue(validator.validate(form).isEmpty(), "排序值可以为空，由数据库默认值兜底");

        form.setSort(-1);
        assertSingleMessage(form, "排序值不能为负数");
    }

    @Test
    @DisplayName("description 可以为空（用于清空语义）")
    void descriptionOptional() {
        ExamYearSubjectSaveDTO form = validForm();
        form.setDescription(null);

        assertTrue(validator.validate(form).isEmpty());
    }

    @Test
    @DisplayName("查询条件：默认分页值合法")
    void queryDefaultsAreValid() {
        assertTrue(validator.validate(new ExamYearSubjectQuery()).isEmpty());
    }

    @Test
    @DisplayName("查询条件：pageSize 超 100 报错")
    void queryPageSizeLimit() {
        ExamYearSubjectQuery query = new ExamYearSubjectQuery();
        query.setPageSize(101L);

        Set<ConstraintViolation<ExamYearSubjectQuery>> violations = validator.validate(query);
        assertEquals(1, violations.size());
        assertEquals("每页条数不能超过 100", violations.iterator().next().getMessage());
    }

    @Test
    @DisplayName("查询条件：isSpecialty 三种状态都合法（true/false/null）")
    void queryIsSpecialtyTriState() {
        ExamYearSubjectQuery query = new ExamYearSubjectQuery();

        assertTrue(validator.validate(query).isEmpty(), "null = 不筛选");

        query.setIsSpecialty(true);
        assertTrue(validator.validate(query).isEmpty(), "true = 只要专业科目");

        query.setIsSpecialty(false);
        assertTrue(validator.validate(query).isEmpty(),
                "false = 只要公共科目，不能被当成「没填」");
    }

    @Test
    @DisplayName("查询条件：ID 筛选非正数报错，留空则不校验")
    void queryIdsOptionalButPositive() {
        ExamYearSubjectQuery query = new ExamYearSubjectQuery();
        assertTrue(validator.validate(query).isEmpty(), "不传表示不限");

        query.setProjectYearId(-1L);
        assertEquals(1, validator.validate(query).size());

        query.setProjectYearId(null);
        query.setSubjectId(0L);
        assertEquals(1, validator.validate(query).size());
    }

    // ================= 工具方法 =================

    private ExamYearSubjectSaveDTO validForm() {
        ExamYearSubjectSaveDTO form = new ExamYearSubjectSaveDTO();
        form.setProjectYearId(9001L);
        form.setSubjectId(8001L);
        form.setNameSnapshot("建设工程经济");
        form.setIsSpecialty(false);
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
