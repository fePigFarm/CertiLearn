package com.certilearn.common.jackson;

import com.fasterxml.jackson.annotation.JacksonAnnotationsInside;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 把 {@code Long} 类型的字段序列化为 JSON 字符串。
 *
 * <p>解决的问题：MyBatis-Plus 的 {@code IdType.ASSIGN_ID} 使用雪花算法生成长整型主键，
 * 实际值形如 {@code 1837462910384762883}，共 19 位数字。而 JavaScript 的
 * {@code Number.MAX_SAFE_INTEGER} 只有 {@code 9007199254740991}（16 位），
 * 超出部分会被静默截断——前端拿到的 ID 末几位是错的，而且不会有任何报错提示。</p>
 *
 * <p>典型表现：前端请求 {@code /api/exam/projects/1837462910384762900}（末位已被改写），
 * 后端查不到数据返回 404，开发者误以为是接口或 SQL 问题。</p>
 *
 * <h3>为什么封装成注解</h3>
 * <p>直接写 {@code @JsonSerialize(using = ToStringSerializer.class)} 也能达到同样效果，
 * 但每次要敲 50 多个字符，容易漏标。封装后只需 {@code @JsonLongToString}。</p>
 *
 * <p>更重要的是<b>收敛修改点</b>：将来如果序列化策略要变（例如只对超过
 * {@code 2^53} 的值转字符串），只需改这一个注解的实现，所有标注处自动生效，
 * 不必全局搜索替换。</p>
 *
 * <h3>使用方式</h3>
 * <pre>
 * public class ExamProjectAdminVO {
 *     &#64;JsonLongToString
 *     private Long id;
 *
 *     // 主推年度是 int，不是 ID，不需要标注
 *     private Integer mainYear;
 *
 *     // sort、total 等数值字段不加，保持数字类型
 *     private Integer sort;
 * }
 * </pre>
 *
 * <h3>注意事项</h3>
 * <ul>
 *   <li>只用于<b>主键、外键</b>这类"标识符"，不要用于需要做数值运算的字段。
 *       {@code total}、{@code sort}、{@code amount} 必须保持数字。</li>
 *   <li>前端对应的 TypeScript 类型应声明为 {@code string}，不要声明为 {@code number}，
 *       否则类型系统会认为可以直接做算术运算。</li>
 *   <li>反序列化方向没有对应处理：如果某个接口的请求体里有 ID 字段，前端传字符串时
 *       Jackson 能自动转回 {@code Long}（因为是全数字字符串），无需额外注解。</li>
 * </ul>
 */
@Target({ElementType.FIELD, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@JacksonAnnotationsInside
@JsonSerialize(using = ToStringSerializer.class)
public @interface JsonLongToString {
}
