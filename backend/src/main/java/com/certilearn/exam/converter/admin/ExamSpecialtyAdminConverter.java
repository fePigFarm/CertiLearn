package com.certilearn.exam.converter.admin;

import com.certilearn.exam.dto.ExamSpecialtySaveDTO;
import com.certilearn.exam.entity.ExamSpecialty;
import com.certilearn.exam.mapper.result.ExamSpecialtyWithDetail;
import com.certilearn.exam.vo.admin.ExamSpecialtyAdminVO;

/**
 * 专业方向转换器 —— <b>管理端</b>（原型 T06）。
 *
 * <h3>只有一个 toVO</h3>
 * <p>列表和详情共用同一次联查（{@link ExamSpecialtyWithDetail}），
 * 所以不需要两个重载。少一个分支就少一处可能写错的地方。</p>
 *
 * <h3>为什么没有 specialtyLabel 之类的派生字段</h3>
 * <p>年度科目模块有「公共科目 / 专业科目」的标签，是因为那个布尔值
 * 对运营不直观。而这里没有类似的枚举措：{@code status} 只有
 * 启用/停用两个值，前端一个三元表达式就够，不值得再加一个字段。</p>
 */
public final class ExamSpecialtyAdminConverter {

    private ExamSpecialtyAdminConverter() {
    }

    /**
     * 联查结果 → 管理端 VO。
     *
     * <p>有意<b>不</b>复制 {@code deleted} —— 内部字段不对外暴露。</p>
     *
     * @param row 联查结果，为 null 时返回 null
     */
    public static ExamSpecialtyAdminVO toVO(ExamSpecialtyWithDetail row) {
        if (row == null) {
            return null;
        }
        ExamSpecialtyAdminVO vo = new ExamSpecialtyAdminVO();
        vo.setId(row.getId());
        vo.setYearSubjectId(row.getYearSubjectId());
        vo.setName(row.getName());
        vo.setCode(row.getCode());
        vo.setYearSubjectName(row.getYearSubjectName());
        vo.setYearSubjectIsSpecialty(row.getYearSubjectIsSpecialty());
        vo.setProjectId(row.getProjectId());
        vo.setProjectName(row.getProjectName());
        vo.setExamYear(row.getExamYear());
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
     *   <li>年度科目是否存在、是否为「专业科目」→ Service（需查库）</li>
     *   <li>同科目下编码是否重复 → Service 预检 + 唯一索引兜底</li>
     *   <li>{@code status} 是否是合法枚举 → Service 用 {@code DisplayStatus.isValid}</li>
     * </ul>
     */
    public static ExamSpecialty toEntity(ExamSpecialtySaveDTO dto) {
        if (dto == null) {
            return null;
        }
        ExamSpecialty entity = new ExamSpecialty();
        entity.setId(dto.getId());
        entity.setYearSubjectId(dto.getYearSubjectId());
        entity.setName(dto.getName());
        entity.setCode(dto.getCode());
        entity.setStatus(dto.getStatus());
        return entity;
    }
}
