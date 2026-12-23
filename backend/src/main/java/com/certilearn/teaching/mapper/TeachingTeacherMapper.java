package com.certilearn.teaching.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.certilearn.teaching.entity.TeachingTeacher;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 讲师数据访问。
 *
 * <p>继承 {@link BaseMapper} 获得单表 CRUD。</p>
 *
 * <h3>为什么需要自定义方法</h3>
 * <p>删除前要检查「有没有课程引用这个讲师」。这个检查虽然只查
 * {@code teaching_course} 一张表，但用 {@code BaseMapper} 做不到——
 * 它是别的表的 Mapper。所以在这里写一条计数 SQL，
 * 避免 Service 层为了一个 count 去注入 {@code TeachingCourseMapper}。</p>
 *
 * <p><b>取舍</b>：Service 注入第二个 Mapper 也不算错，但那样会让
 * 「讲师模块」依赖「课程模块」的表结构。用一个方法封装起来，
 * 依赖关系更内聚——将来课程表改名，只改这里的 SQL。</p>
 */
@Mapper
public interface TeachingTeacherMapper extends BaseMapper<TeachingTeacher> {

    /**
     * 统计引用该讲师的课程数（未删除的）。
     *
     * <p>用于删除前的引用保护。<b>只查直接引用</b>，不递归检查下游的
     * 课程版本、章节、课时：</p>
     *
     * <ul>
     *   <li>课程本身有删除保护（被课程版本引用时删不掉）</li>
     *   <li>所以「讲师 → 课程」这一层拦住了，整条链就断不了</li>
     * </ul>
     *
     * <p>逐层递归检查会让删除一个讲师产生 N 次跨表查询，而收益是零——
     * 中间任何一层有数据，第一层就一定拦住了。</p>
     *
     * @param teacherId 讲师ID
     * @return 引用该讲师的课程数量；0 表示可以安全删除
     */
    long countCoursesByTeacherId(@Param("teacherId") Long teacherId);

    /**
     * 批量统计多个讲师被课程引用的数量。
     *
     * <h3>为什么需要批量版本</h3>
     * <p>列表页每页 10 条讲师。逐个调用 {@link #countCoursesByTeacherId} 就是
     * 10 次数据库往返（N+1 问题）。批量版用一条 {@code GROUP BY} 拿到全部，
     * 再在内存里按 ID 匹配。</p>
     *
     * <p>返回的列表<b>只包含有课程引用的讲师</b>。没有课程引用的讲师不会
     * 出现在结果里，调用方需要自己兜底为 0——这是 SQL {@code GROUP BY}
     * 的固有行为，不是缺陷。</p>
     *
     * @param teacherIds 讲师ID列表，不能为空
     * @return 讲师ID → 课程数
     */
    java.util.List<TeacherCourseCount> countCoursesByTeacherIds(
            @Param("teacherIds") java.util.Collection<Long> teacherIds);

    /**
     * 批量统计的返回行。
     *
     * @param teacherId 讲师ID
     * @param courseCount 课程数量
     */
    record TeacherCourseCount(Long teacherId, Long courseCount) {
    }
}
