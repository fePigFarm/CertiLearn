package com.certilearn.exam.converter.admin;

import com.certilearn.exam.dto.ExamSubjectSaveDTO;
import com.certilearn.exam.entity.ExamSubject;
import com.certilearn.exam.vo.admin.ExamSubjectAdminVO;

/**
 * 考试科目转换器 —— <b>管理端</b>（原型 T04）。
 *
 * <h3>两个 toVO 重载的区别</h3>
 * <table border="1">
 *   <caption>为什么需要两个</caption>
 *   <tr><th>方法</th><th>用在哪</th><th>项目信息怎么来</th></tr>
 *   <tr><td>{@link #toVO(ExamSubject, String, String)}</td>
 *       <td><b>列表</b></td><td>Service 批量查好后传进来</td></tr>
 *   <tr><td>{@link #toVO(ExamSubject)}</td>
 *       <td>详情 / 新建后回显</td><td>不需要，或者调用方自己补</td></tr>
 * </table>
 *
 * <h3>为什么列表要「批量补查」而不是逐条查</h3>
 * <p>列表查出 10 条科目后，如果循环里对每条都 {@code selectById(projectId)}，
 * 就是 10 次额外查询 —— 这就是 N+1。正确做法是：</p>
 *
 * <pre>
 * ① 分页查出 10 条科目            → 2 次 SQL（COUNT + 带 LIMIT 的取数）
 * ② 收集去重后的 projectId         → 内存操作（通常只有 1~2 个）
 * ③ selectByIds 一次查回这些项目   → 1 次 SQL
 * ④ 在内存里按 projectId 建映射填充 → 内存操作
 * </pre>
 *
 * <p><b>合计 3 次固定开销，不随页大小变化</b>；而循环里逐条查是 N+1，
 * 10 条要 12 次、100 条要 102 次。</p>
 *
 * <h3>为什么这次不用 JOIN（和年度模块不同）</h3>
 * <p>年度模块必须用 JOIN，因为它的关键字是搜<b>项目名</b>——
 * 筛选条件落在另一张表上，Wrapper 表达不了。</p>
 *
 * <p>科目的关键字只搜<b>本表的名称和编码</b>，{@code projectId} 也是本表的列。
 * 筛选完全在单表内完成，项目名只是为了<b>展示</b>。这种情况用「分页 + 批量补查」
 * 不需要 XML、不需要额外的查询结果类，代码更少也更好懂。</p>
 *
 * <p><b>判断口诀：</b>筛选条件跨表 → 只能 JOIN；仅展示字段跨表 → 批量补查就够。</p>
 */
public final class ExamSubjectAdminConverter {

    private ExamSubjectAdminConverter() {
    }

    /**
     * entity → VO，<b>带上所属项目信息</b>（列表用）。
     *
     * @param entity      科目实体
     * @param projectName 所属项目名称；项目已被删除时传 null
     * @param projectCode 所属项目编码；项目已被删除时传 null
     */
    public static ExamSubjectAdminVO toVO(ExamSubject entity, String projectName, String projectCode) {
        if (entity == null) {
            return null;
        }
        ExamSubjectAdminVO vo = baseVO(entity);
        vo.setProjectName(projectName);
        vo.setProjectCode(projectCode);
        return vo;
    }

    /**
     * entity → VO，<b>不含项目名称</b>。
     *
     * <p>用于详情（Service 会自己补一次项目查询）或新建后直接回显场景。
     * 注意此时 {@code projectName}/{@code projectCode} 为 null，
     * 前端不能假设它们一定有值。</p>
     */
    public static ExamSubjectAdminVO toVO(ExamSubject entity) {
        return entity == null ? null : baseVO(entity);
    }

    /**
     * DTO → entity，用于新增与修改。
     *
     * <p>只做字段搬运，不处理业务规则：</p>
     * <ul>
     *   <li>{@code projectId} 对应的项目是否存在 → Service 校验（需查库）</li>
     *   <li>{@code code} 是否重复 → Service 预检 + 数据库唯一索引兜底</li>
     *   <li>{@code status} 是否是合法枚举 → Service 用 {@code DisplayStatus.isValid} 校验</li>
     * </ul>
     *
     * <p>{@code id} 会被复制：新增时 DTO 里通常是 null，Service 会再强制置空；
     * 修改时 Service 用路径 ID 覆盖，防止请求体伪造 ID 去改别的记录。</p>
     */
    public static ExamSubject toEntity(ExamSubjectSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        ExamSubject entity = new ExamSubject();
        entity.setId(dto.getId());
        entity.setProjectId(dto.getProjectId());
        entity.setName(dto.getName());
        entity.setCode(dto.getCode());
        entity.setDescription(dto.getDescription());
        entity.setStatus(dto.getStatus());
        return entity;
    }

    /**
     * 抽取列表和详情共用的字段。
     *
     * <p>有意<b>不</b>复制 {@code deleted} —— 内部字段不对外暴露。</p>
     */
    private static ExamSubjectAdminVO baseVO(ExamSubject entity) {
        ExamSubjectAdminVO vo = new ExamSubjectAdminVO();
        vo.setId(entity.getId());
        vo.setProjectId(entity.getProjectId());
        vo.setName(entity.getName());
        vo.setCode(entity.getCode());
        vo.setDescription(entity.getDescription());
        vo.setStatus(entity.getStatus());
        vo.setCreatedBy(entity.getCreatedBy());
        vo.setUpdatedBy(entity.getUpdatedBy());
        vo.setCreatedAt(entity.getCreatedAt());
        vo.setUpdatedAt(entity.getUpdatedAt());
        return vo;
    }
}
