package com.certilearn.exam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.certilearn.exam.dto.ExamSpecialtyQuery;
import com.certilearn.exam.entity.ExamSpecialty;
import com.certilearn.exam.mapper.result.ExamSpecialtyWithDetail;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 专业方向数据访问接口。
 *
 * <h3>方法分工</h3>
 * <table border="1">
 *   <caption>什么时候用 BaseMapper，什么时候写 XML</caption>
 *   <tr><th>方法</th><th>来源</th><th>原因</th></tr>
 *   <tr><td>insert / updateById / deleteById / selectById / selectCount</td>
 *       <td>{@link BaseMapper}</td><td>单表操作</td></tr>
 *   <tr><td>{@link #selectPageWithDetail}</td><td><b>XML</b></td>
 *       <td>列表要显示「年度科目」与「项目·年度」，跨 3 张表</td></tr>
 *   <tr><td>{@link #selectDetailById}</td><td><b>XML</b></td><td>同上，详情也需展示父级信息</td></tr>
 *   <tr><td>{@link #selectActiveForUpdate}</td><td><b>XML</b></td>
 *       <td>需要 {@code FOR UPDATE} 行锁</td></tr>
 * </table>
 *
 * <h3>为什么没有 existsxxx 引用检查</h3>
 * <p>专业是业务链的<b>叶子节点</b>：课程版本关联的是「年度科目」，不是专业。
 * 没有下游表引用它，所以删除时不需要检查孤儿数据。</p>
 *
 * <p>如果将来要做「按专业区分课程版本」，这里就必须补一个
 * {@code existsActiveCourseVersion} 之类的方法。</p>
 */
@Mapper
public interface ExamSpecialtyMapper extends BaseMapper<ExamSpecialty> {

    /**
     * 分页查询专业，并联查所属年度科目、年度与项目。
     *
     * <p>分页插件会自动生成 COUNT 并追加 LIMIT，XML 里不要手写。</p>
     */
    IPage<ExamSpecialtyWithDetail> selectPageWithDetail(IPage<?> page,
                                                        @Param("q") ExamSpecialtyQuery query);

    /** 按主键查详情，联查父级信息 */
    ExamSpecialtyWithDetail selectDetailById(@Param("id") Long id);

    /**
     * 按主键查并加行锁，必须在事务内调用。
     *
     * <p>用途：修改/删除前锁住这条专业。虽然它没有下游引用，
     * 但仍需保护「父级是否专业科目」的判断不被并发改变。</p>
     */
    ExamSpecialty selectActiveForUpdate(@Param("id") Long id);
}
