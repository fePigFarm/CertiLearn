package com.certilearn.exam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.certilearn.exam.dto.ExamProjectYearQuery;
import com.certilearn.exam.entity.ExamProjectYear;
import com.certilearn.exam.mapper.result.ExamProjectYearWithProject;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 普通 CRUD 复用 BaseMapper；联查、锁定和引用查询定义在同名 XML。
 * 选择 JOIN 是为了集中处理关联筛选与展示，并非只能用 JOIN。
 */
@Mapper
public interface ExamProjectYearMapper extends BaseMapper<ExamProjectYear> {

    /** 分页插件生成 COUNT 和 LIMIT；XML 不手写分页。 */
    IPage<ExamProjectYearWithProject> selectPageWithProject(IPage<?> page,
                                                          @Param("q") ExamProjectYearQuery query);

    /** 必须在事务内调用；串行化同一年度的修改和删除。 */
    ExamProjectYear selectActiveForUpdate(@Param("id") Long id);

    /** 不需要先实现科目 CRUD，也能查询已有数据库中的引用。 */
    boolean existsActiveSubject(@Param("id") Long id);
}
