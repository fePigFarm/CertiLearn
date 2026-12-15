/**
 * 学员端转换器（C 端）。
 *
 * <p>与管理端转换器对应，负责 entity → {@code vo.portal} 下各视图对象的转换。</p>
 *
 * <h3>与管理端转换器的关键差异</h3>
 *
 * <p><b>管理端是「纯字段搬运」，学员端会有「编排」。</b></p>
 * <table border="1">
 *   <caption>两类转换的差别</caption>
 *   <tr><th>维度</th><th>管理端（{@code converter.admin}）</th><th>学员端（本包）</th></tr>
 *   <tr><td>输入</td><td>单个 entity</td><td>entity + 多个关联集合</td></tr>
 *   <tr><td>是否需要查库</td><td>否</td><td>是（年度列表、科目、商品、价格）</td></tr>
 *   <tr><td>实现形态</td><td>{@code final} 类 + 静态方法</td><td>{@code @Component} + 注入 Service</td></tr>
 *   <tr><td>计算字段</td><td>无</td><td>有（{@code yearLabel}、{@code minPrice}、{@code productCount}）</td></tr>
 * </table>
 *
 * <p>因此本包的转换器<b>不再是工具类</b>，需要注册为 Spring Bean，以便注入
 * {@code ProductService}、{@code ExamYearSubjectService} 等依赖。</p>
 *
 * <h3>边界提醒</h3>
 * <p>如果转换器里的逻辑开始出现「判断当前用户有没有买过」「按权益状态过滤」这类<b>业务规则</b>，
 * 说明它已经越界成了 Service。此时应把这些逻辑移回 Service 层，转换器只保留"把已准备好的数据
 * 组装成 VO"的职责。</p>
 *
 * <p>规划中的转换器（按需创建）：{@code ExamProjectPortalConverter}、
 * {@code ExamProjectCardConverter}。</p>
 */
package com.certilearn.exam.converter.portal;
