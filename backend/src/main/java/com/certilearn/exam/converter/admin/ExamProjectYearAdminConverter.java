package com.certilearn.exam.converter.admin;

import com.certilearn.exam.dto.ExamProjectYearSaveDTO;
import com.certilearn.exam.entity.ExamProjectYear;
import com.certilearn.exam.enums.EnrollmentStatus;
import com.certilearn.exam.mapper.result.ExamProjectYearWithProject;
import com.certilearn.exam.vo.admin.ExamProjectYearAdminVO;

import java.util.Objects;

/**
 * 项目考试年度转换器 —— <b>管理端</b>。
 *
 * <h3>三个转换方向（比前两张表多一个）</h3>
 * <table border="1">
 *   <caption>输入输出</caption>
 *   <tr><th>方法</th><th>输入</th><th>输出</th><th>用在哪</th></tr>
 *   <tr><td>{@link #toVO}</td><td>entity</td><td>VO</td><td>详情查询（单表）</td></tr>
 *   <tr><td>{@link #toVOFromJoin}</td><td>JOIN 结果</td><td>VO</td><td><b>平铺列表（联查）</b></td></tr>
 *   <tr><td>{@link #toEntity}</td><td>DTO</td><td>entity</td><td>新增 / 修改</td></tr>
 * </table>
 *
 * <p>列表和详情走两个方法，是因为数据来源不同：列表来自 JOIN（带项目名），
 * 详情来自单表（项目名要单独查）。强行合并成一个方法会引入大量 null 判断。</p>
 *
 * <h3>{@code Objects.equals} 而不是 {@code ==}</h3>
 * <p>{@code examYear} 和 {@code mainYear} 都是 {@code Integer}。
 * {@code ==} 比较引用地址，不能依赖 Integer 缓存或对象复用。
 * 这里要比较数值，使用支持 null 的 {@code Objects.equals}。</p>
 */
public final class ExamProjectYearAdminConverter {

    private ExamProjectYearAdminConverter() {
    }

    /**
     * entity → VO，用于详情。
     *
     * @param entity     年度实体
     * @param projectName 所属项目名称，由 Service 单独查询后传入
     * @param projectCode 所属项目编码
     * @param mainYear    所属项目的主推年度，用于计算 {@code isMainYear}
     */
    public static ExamProjectYearAdminVO toVO(ExamProjectYear entity,
                                              String projectName,
                                              String projectCode,
                                              Integer mainYear) {
        if (entity == null) {
            return null;
        }
        ExamProjectYearAdminVO vo = baseVO(entity);
        vo.setProjectName(projectName);
        vo.setProjectCode(projectCode);
        vo.setIsMainYear(Objects.equals(entity.getExamYear(), mainYear));
        return vo;
    }

    /**
     * JOIN 结果 → VO，用于平铺列表。
     *
     * <p>这里不需要额外查询：项目名、编码、主推年度都已经在 SQL 里 JOIN 出来了。
     * 列表数据不需要逐行补查项目；通常还会执行一条分页 COUNT SQL。</p>
     */
    public static ExamProjectYearAdminVO toVOFromJoin(ExamProjectYearWithProject row) {
        if (row == null) {
            return null;
        }
        ExamProjectYearAdminVO vo = new ExamProjectYearAdminVO();
        vo.setId(row.getId());
        vo.setProjectId(row.getProjectId());
        vo.setProjectName(row.getProjectName());
        vo.setProjectCode(row.getProjectCode());
        vo.setExamYear(row.getExamYear());
        vo.setEnrollmentStatus(row.getEnrollmentStatus());
        vo.setEnrollmentStatusLabel(enrollmentStatusLabel(row.getEnrollmentStatus()));
        vo.setDisplayStatus(row.getDisplayStatus());
        vo.setIsMainYear(Objects.equals(row.getExamYear(), row.getProjectMainYear()));
        vo.setDescription(row.getDescription());
        vo.setCreatedBy(row.getCreatedBy());
        vo.setUpdatedBy(row.getUpdatedBy());
        vo.setCreatedAt(row.getCreatedAt());
        vo.setUpdatedAt(row.getUpdatedAt());
        return vo;
    }

    /**
     * DTO → entity，用于新增与修改。
     *
     * <p>不复制 {@code id}：新增时由 MP 生成，修改时用路径参数覆盖。
     * {@code projectId} <b>会</b>从 DTO 取——平铺列表页支持选择所属项目，
     * 所以它是正常的表单字段。</p>
     */
    public static ExamProjectYear toEntity(ExamProjectYearSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        ExamProjectYear entity = new ExamProjectYear();
        entity.setProjectId(dto.getProjectId());
        entity.setExamYear(dto.getExamYear());
        entity.setEnrollmentStatus(dto.getEnrollmentStatus());
        entity.setDescription(dto.getDescription());
        entity.setDisplayStatus(dto.getDisplayStatus());
        return entity;
    }

    /**
     * 抽取 VO 中与项目无关的公共字段，供两个 toVO 复用。
     */
    private static ExamProjectYearAdminVO baseVO(ExamProjectYear entity) {
        ExamProjectYearAdminVO vo = new ExamProjectYearAdminVO();
        vo.setId(entity.getId());
        vo.setProjectId(entity.getProjectId());
        vo.setExamYear(entity.getExamYear());
        vo.setEnrollmentStatus(entity.getEnrollmentStatus());
        vo.setEnrollmentStatusLabel(enrollmentStatusLabel(entity.getEnrollmentStatus()));
        vo.setDisplayStatus(entity.getDisplayStatus());
        vo.setDescription(entity.getDescription());
        vo.setCreatedBy(entity.getCreatedBy());
        vo.setUpdatedBy(entity.getUpdatedBy());
        vo.setCreatedAt(entity.getCreatedAt());
        vo.setUpdatedAt(entity.getUpdatedAt());
        return vo;
    }

    /**
     * 状态码翻译成中文。未知值原样返回——显示 {@code UNKNOWN} 能让运营反馈问题，
     * 显示空白会被误认为数据丢失。
     */
    private static String enrollmentStatusLabel(String status) {
        if (status == null) {
            return null;
        }
        for (EnrollmentStatus item : EnrollmentStatus.values()) {
            if (item.name().equals(status)) {
                return item.getLabel();
            }
        }
        return status;
    }
}
