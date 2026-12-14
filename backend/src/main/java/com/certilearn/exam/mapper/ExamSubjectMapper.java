package com.certilearn.exam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.certilearn.exam.entity.ExamSubject;
import org.apache.ibatis.annotations.Mapper;

/**
 * 考试科目数据访问接口。
 *
 * <h3>为什么又是空接口（没有 XML）</h3>
 * <p>科目列表需要按名称/编码搜索、按项目筛选，这些条件<b>全部落在本表内部</b>，
 * 用 {@code LambdaQueryWrapper} 就能表达，不需要 JOIN：</p>
 *
 * <pre>
 * // Service 里大概长这样，不需要任何 XML
 * new LambdaQueryWrapper&lt;ExamSubject&gt;()
 *     .eq(ExamSubject::getProjectId, projectId)          // 按项目筛选
 *     .and(w -&gt; w.like(ExamSubject::getName, keyword)     // 名称
 *              .or()                                      // 或
 *              .like(ExamSubject::getCode, keyword))       // 编码
 * </pre>
 *
 * <p>对比一下三张表的差异，正好说明判断标准：</p>
 *
 * <table border="1">
 *   <caption>什么时候需要 XML</caption>
 *   <tr><th>Mapper</th><th>要写 XML 吗</th><th>原因</th></tr>
 *   <tr><td>{@link ExamProjectMapper}</td><td>否</td><td>列表只查本表，条件是名称/编码/状态</td></tr>
 *   <tr><td>{@link ExamProjectYearMapper}</td><td><b>是</b></td><td>列表要显示项目名，还要按项目名搜索 → 跨表</td></tr>
 *   <tr><td><b>本接口</b></td><td><b>暂不需要</b></td><td>CRUD 和按项目/名称/编码筛选都在本表内</td></tr>
 * </table>
 *
 * <p><b>但要说清楚一件事：</b>原型 T04 的科目列表要显示「所属项目」名称，
 * 而 {@code exam_subject} 表里只有 {@code project_id}。所以等做列表查询那一步时，
 * 本接口大概率会和 {@link ExamProjectYearMapper} 一样补一个联查方法 + 一段 XML。</p>
 *
 * <p>现在保持空接口的理由是「一次只做一件事」：先把实体映射和基础 CRUD 跑通，
 * 列表联查属于下一步的问题，届时再根据真实字段需求写 SQL，而不是现在猜。</p>
 *
 * <h3>为什么标 {@code @Mapper}</h3>
 * <p>启动类上没有 {@code @MapperScan}，靠这个注解让 MyBatis 的
 * {@code ClassPathMapperScanner} 扫到并注册成 Bean。漏标不会在启动时报错，
 * 只会在注入时提示找不到 Bean。</p>
 */
@Mapper
public interface ExamSubjectMapper extends BaseMapper<ExamSubject> {
}
