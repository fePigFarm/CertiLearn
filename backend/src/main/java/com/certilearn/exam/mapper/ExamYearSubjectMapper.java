package com.certilearn.exam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.certilearn.exam.dto.ExamYearSubjectQuery;
import com.certilearn.exam.entity.ExamYearSubject;
import com.certilearn.exam.mapper.result.ExamYearSubjectWithDetail;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 年度科目数据访问接口。
 *
 * <h3>什么时候用 BaseMapper，什么时候写 XML</h3>
 * <table border="1">
 *   <caption>本接口的方法分工</caption>
 *   <tr><th>方法</th><th>来源</th><th>为什么</th></tr>
 *   <tr><td>insert / updateById / deleteById / selectById / selectCount</td>
 *       <td>{@link BaseMapper}</td><td>单表操作，无需 SQL</td></tr>
 *   <tr><td>{@link #selectPageWithDetail}</td><td><b>XML</b></td>
 *       <td>要显示「项目与年度」「基础科目名」，跨 4 张表</td></tr>
 *   <tr><td>{@link #selectActiveForUpdate}</td><td><b>XML</b></td>
 *       <td>需要 {@code FOR UPDATE} 行锁</td></tr>
 *   <tr><td>{@link #existsActiveSpecialty}</td><td><b>XML</b></td>
 *       <td>查另一张表 {@code exam_specialty}，判断能否删除</td></tr>
 * </table>
 *
 * <p>注意：BaseMapper 的方法会自动追加 {@code deleted = 0}，
 * 但 XML 里的手写 SQL <b>完全不受管辖</b>，每张表都要自己写条件。</p>
 */
@Mapper
public interface ExamYearSubjectMapper extends BaseMapper<ExamYearSubject> {

    /**
     * 分页查询年度科目，并联查年度、项目、基础科目。
     *
     * <p>分页插件会自动生成 COUNT 并追加 LIMIT，XML 里不要手写。</p>
     */
    IPage<ExamYearSubjectWithDetail> selectPageWithDetail(IPage<?> page,
                                                          @Param("q") ExamYearSubjectQuery query);

    /**
     * 按主键查详情，联查年度、项目、基础科目。
     *
     * <p>为什么详情也走联查而不是「单表 + 补查」：
     * 联查 SQL 已经写好了，复用它比再写一段「查年度 → 查项目 → 查科目」
     * 的三次补查代码更简单。少三段代码就少三处出错机会。</p>
     */
    ExamYearSubjectWithDetail selectDetailById(@Param("id") Long id);

    /**
     * 按主键查并加行锁，必须在事务内调用。
     *
     * <p>用途：修改/删除前锁住这一行，让「同项目校验」和「写入」之间不被插队。</p>
     */
    ExamYearSubject selectActiveForUpdate(@Param("id") Long id);

    /**
     * 该年度科目是否被有效的专业方向引用。
     *
     * <p>专业（{@code exam_specialty}）从属于年度科目，所以删年度科目之前
     * 必须先确认没有专业挂在它下面，否则会留下指向不存在记录的孤儿子行。</p>
     *
     * <p>普通查询，不加锁 —— 正确性依赖调用方先执行 {@link #selectActiveForUpdate}。</p>
     */
    boolean existsActiveSpecialty(@Param("id") Long id);
}
