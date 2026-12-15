package com.certilearn.exam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.certilearn.exam.entity.ExamYearSubject;
import org.apache.ibatis.annotations.Mapper;

/**
 * 年度科目数据访问接口。
 *
 * <p>当前只继承 {@link BaseMapper}，因为常规 CRUD 和「按年度查科目列表」都能用
 * Wrapper 表达（条件全在本表）。后续会补两类手写 SQL：</p>
 * <ul>
 *   <li>列表联查：要显示科目名与年度信息（跨表）</li>
 *   <li>引用检查：删除前看是否被 {@code exam_specialty} 引用（跨表）</li>
 * </ul>
 *
 * <p>标 {@code @Mapper} 的原因：启动类上没有 {@code @MapperScan}，
 * 靠这个注解让 MyBatis 扫描到并注册成 Bean。漏标不会启动报错，
 * 只会在注入时提示找不到 Bean。</p>
 */
@Mapper
public interface ExamYearSubjectMapper extends BaseMapper<ExamYearSubject> {
}
