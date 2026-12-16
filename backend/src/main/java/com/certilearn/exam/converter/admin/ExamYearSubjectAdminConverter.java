package com.certilearn.exam.converter.admin;

import com.certilearn.exam.dto.ExamYearSubjectSaveDTO;
import com.certilearn.exam.entity.ExamYearSubject;
import com.certilearn.exam.mapper.result.ExamYearSubjectWithDetail;
import com.certilearn.exam.vo.admin.ExamYearSubjectAdminVO;

/**
 * 年度科目转换器 —— <b>管理端</b>（原型 T05）。
 *
 * <h3>只有一个 toVO，因为列表和详情共用同一次联查</h3>
 * <p>对比科目模块：那里列表用 JOIN、详情用单表 + 补查，所以要两个 toVO 重载。</p>
 * <p>这里统一走 {@code selectPageWithDetail} / {@code selectDetailById}，
 * 返回的都是 {@link ExamYearSubjectWithDetail}，所以一个方法就够。
 * 少一个分支就少一处可能写错的地方。</p>
 *
 * <h3>为什么 {@code specialtyLabel} 在这里算</h3>
 * <p>它由 {@code isSpecialty} 推导，纯内存计算，不需要查库。
 * 放在转换器里符合"字段搬运 + 简单派生"的定位；
 * 如果哪天要改成从字典表读取，再挪进 Service。</p>
 */
public final class ExamYearSubjectAdminConverter {

    private ExamYearSubjectAdminConverter() {
    }

    /**
     * 联查结果 → 管理端 VO。
     *
     * <p>有意<b>不</b>复制 {@code deleted} —— 内部字段不对外暴露。</p>
     *
     * @param row 联查结果，为 null 时返回 null
     */
    public static ExamYearSubjectAdminVO toVO(ExamYearSubjectWithDetail row) {
        if (row == null) {
            return null;
        }
        ExamYearSubjectAdminVO vo = new ExamYearSubjectAdminVO();
        vo.setId(row.getId());
        vo.setProjectYearId(row.getProjectYearId());
        vo.setSubjectId(row.getSubjectId());
        vo.setNameSnapshot(row.getNameSnapshot());
        vo.setSubjectName(row.getSubjectName());
        vo.setProjectId(row.getProjectId());
        vo.setProjectName(row.getProjectName());
        vo.setExamYear(row.getExamYear());
        vo.setIsSpecialty(row.getIsSpecialty());
        vo.setSpecialtyLabel(specialtyLabel(row.getIsSpecialty()));
        vo.setSort(row.getSort());
        vo.setDescription(row.getDescription());
        vo.setStatus(row.getStatus());
        vo.setCreatedBy(row.getCreatedBy());
        vo.setUpdatedBy(row.getUpdatedBy());
        vo.setCreatedAt(row.getCreatedAt());
        vo.setUpdatedAt(row.getUpdatedAt());
        return vo;
    }

    /**
     * DTO → entity，用于新增与修改。
     *
     * <p>只做字段搬运，不处理业务规则：</p>
     * <ul>
     *   <li>年度/科目是否存在 → Service（需查库）</li>
     *   <li>两者是否同项目 → Service（需查库）</li>
     *   <li>同一关联是否重复 → Service 预检 + 数据库唯一索引兜底</li>
     *   <li>{@code status} 是否是合法枚举 → Service 用 {@code DisplayStatus.isValid}</li>
     * </ul>
     *
     * <p>{@code nameSnapshot} 直接取 DTO 的值，<b>不要</b>改成从科目表复制 ——
     * 用户可能就是想给这个年度起个不同的名字（原型允许编辑该字段）。</p>
     */
    public static ExamYearSubject toEntity(ExamYearSubjectSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        ExamYearSubject entity = new ExamYearSubject();
        entity.setId(dto.getId());
        entity.setProjectYearId(dto.getProjectYearId());
        entity.setSubjectId(dto.getSubjectId());
        entity.setNameSnapshot(dto.getNameSnapshot());
        entity.setSort(dto.getSort());
        entity.setIsSpecialty(dto.getIsSpecialty());
        entity.setDescription(dto.getDescription());
        entity.setStatus(dto.getStatus());
        return entity;
    }

    /**
     * 分类码 → 中文标签。
     *
     * <p>{@code null} 返回 null（理论上不该出现，因为 DTO 上标了 {@code @NotNull}，
     * 但历史数据或直接构造的对象可能为 null）。</p>
     */
    private static String specialtyLabel(Boolean isSpecialty) {
        if (isSpecialty == null) {
            return null;
        }
        return isSpecialty ? "专业科目" : "公共科目";
    }
}
