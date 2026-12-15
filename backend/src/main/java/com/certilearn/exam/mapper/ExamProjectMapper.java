package com.certilearn.exam.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.certilearn.exam.entity.ExamProject;
import org.apache.ibatis.annotations.Mapper;

/**
 * 考试项目数据访问接口。
 *
 * <p>继承 {@link BaseMapper} 即可获得 17 个常用方法，无需写任何 SQL：</p>
 * <ul>
 *   <li>{@code insert(entity)}：插入一条</li>
 *   <li>{@code deleteById(id)}：按主键"删除"，逻辑删除字段会被自动改写为 UPDATE</li>
 *   <li>{@code updateById(entity)}：按主键更新非 null 字段</li>
 *   <li>{@code selectById(id)}：按主键查询，自动追加 {@code deleted = 0}</li>
 *   <li>{@code selectList(wrapper)}：按条件查列表</li>
 *   <li>{@code selectPage(page, wrapper)}：分页查询，需分页插件</li>
 *   <li>{@code selectCount(wrapper)}：统计条数</li>
 * </ul>
 *
 * <p>为什么这里只有一个空接口：BaseMapper 的方法是在 Spring 启动时由 MP 动态注入到
 * MyBatis 的 Configuration 中的，不存在对应的 XML 文件。只有"BaseMapper 无法表达"的
 * 复杂 SQL（多表联查、聚合统计）才需要自己写方法并在 {@code resources/mapper/} 下配 XML。</p>
 *
 * <p>标 {@link Mapper} 的原因：启动类上没有 {@code @MapperScan}，
 * 靠这个注解让 MyBatis 的 {@code ClassPathMapperScanner} 发现本接口并注册为 Bean。
 * 若忘了标，应用启动不会报错，但注入时会提示找不到 Bean。</p>
 */
@Mapper
public interface ExamProjectMapper extends BaseMapper<ExamProject> {
}
