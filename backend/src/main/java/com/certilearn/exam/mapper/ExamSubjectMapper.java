package com.certilearn.exam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.certilearn.exam.entity.ExamSubject;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 考试科目数据访问接口。
 *
 * <h3>何时用 BaseMapper，何时写 XML</h3>
 * <p>{@code ExamSubject} 的常规 CRUD 和列表筛选（按项目、名称/编码、状态）
 * <b>全部落在本表内</b>，用 {@link com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper}
 * 就能表达，这部分直接复用 {@link BaseMapper}，不写一行 SQL。</p>
 *
 * <pre>
 * // Service 里大概长这样，不需要 XML
 * new LambdaQueryWrapper&lt;ExamSubject&gt;()
 *     .eq(ExamSubject::getProjectId, projectId)          // 按项目筛选
 *     .and(w -&gt; w.like(ExamSubject::getName, keyword)     // 名称
 *              .or()                                      // 或
 *              .like(ExamSubject::getCode, keyword))       // 编码
 * </pre>
 *
 * <p>但下面两个方法<b>必须手写 SQL</b>，因为 Wrapper 表达不了：</p>
 * <ul>
 *   <li>{@link #selectActiveForUpdate(Long)}：需要 {@code FOR UPDATE} 行锁语法</li>
 *   <li>{@link #existsActiveYearSubject(Long)}：查询的是<b>另一张表</b>
 *       {@code exam_year_subject}，Wrapper 只能操作单表</li>
 * </ul>
 *
 * <p>SQL 定义在 {@code resources/mapper/ExamSubjectMapper.xml}。</p>
 *
 * <h3>为什么标 {@code @Mapper}</h3>
 * <p>启动类上没有 {@code @MapperScan}，靠这个注解让 MyBatis 的
 * {@code ClassPathMapperScanner} 扫到并注册成 Bean。漏标不会在启动时报错，
 * 只会在注入时提示找不到 Bean。</p>
 */
@Mapper
public interface ExamSubjectMapper extends BaseMapper<ExamSubject> {

    /**
     * 按主键取<b>并加行锁</b>，必须在事务内调用。
     *
     * <p>用途：修改/删除前锁住这条科目，保证「检查是否被年度科目引用」
     * 到「真正写入」之间不会被别人改变。锁持有到事务结束。</p>
     *
     * <p><b>没有事务时这条 SQL 和普通查询没区别</b>——autocommit 下语句一结束
     * 事务就提交，锁立刻释放。</p>
     */
    ExamSubject selectActiveForUpdate(@Param("id") Long id);

    /**
     * 该科目是否被<b>有效</b>的年度科目引用（{@code deleted = 0}）。
     *
     * <p>这是本模块最关键的业务约束：科目是长期档案，年度科目通过
     * {@code subject_id} 引用它。一旦被引用，就不能换项目、不能删除，
     * 否则会出现「项目 A 的年度里挂着一门属于项目 B 的科目」这种错乱数据。</p>
     *
     * <p>注意是普通查询，不加锁 —— 正确性依赖调用方先执行
     * {@link #selectActiveForUpdate(Long)} 拿到行锁。</p>
     */
    boolean existsActiveYearSubject(@Param("id") Long id);
}
