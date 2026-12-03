package com.certilearn.common.result;

import com.baomidou.mybatisplus.core.metadata.IPage;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/**
 * 分页响应数据，作为 {@link Result} 的 data 部分返回。
 *
 * <p>完整响应示例：</p>
 * <pre>
 * {
 *   "code": 200,
 *   "message": "success",
 *   "data": {
 *     "list": [],
 *     "total": 0,
 *     "pageNum": 1,
 *     "pageSize": 10
 *   }
 * }
 * </pre>
 *
 * <p>为什么分页信息要四件套而不是只给 list + total：</p>
 * <ul>
 *   <li>{@code pageNum} / {@code pageSize} 由服务端回传，前端才能确认"我请求的第 3 页，
 *       你确实返回的是第 3 页"，避免请求乱序时页面数据错位</li>
 *   <li>服务端可能对 pageSize 做上限截断（如请求 1000 但只允许 100），
 *       回传真实值前端才能正确计算总页数</li>
 * </ul>
 *
 * <p>与 MyBatis-Plus 的关系：{@code IPage} 是 MP 分页插件的返回类型，
 * 不应直接暴露给前端（它包含 `pages`、`orders`、`optimizeCountSql` 等内部字段）。
 * 用 {@link #of(IPage)} 转成本类，完成"内部模型 → 对外模型"的隔离。</p>
 *
 * @param <T> 列表元素类型
 */
public class PageResult<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 当前页数据 */
    private final List<T> list;

    /** 总记录数 */
    private final long total;

    /** 当前页码，从 1 开始 */
    private final long pageNum;

    /** 每页条数（服务端实际生效值，可能已被上限截断） */
    private final long pageSize;

    private PageResult(List<T> list, long total, long pageNum, long pageSize) {
        this.list = list == null ? Collections.emptyList() : list;
        this.total = total;
        this.pageNum = pageNum;
        this.pageSize = pageSize;
    }

    /**
     * 由已转换好的列表构造。
     *
     * @param list     当前页数据（null 会被替换为空列表，前端无需判空）
     * @param total    总记录数
     * @param pageNum  当前页码
     * @param pageSize 每页条数
     */
    public static <T> PageResult<T> of(List<T> list, long total, long pageNum, long pageSize) {
        return new PageResult<>(list, total, pageNum, pageSize);
    }

    /**
     * 空分页，用于"查询条件不成立时直接返回空页"的情况，省去调用方构造空集合。
     *
     * @param pageNum  当前页码
     * @param pageSize 每页条数
     */
    public static <T> PageResult<T> empty(long pageNum, long pageSize) {
        return new PageResult<>(Collections.emptyList(), 0L, pageNum, pageSize);
    }

    /**
     * 由 MyBatis-Plus 的 {@code IPage} 直接转换，元素类型不变。
     */
    public static <T> PageResult<T> of(IPage<T> page) {
        return new PageResult<>(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }

    /**
     * 由 MyBatis-Plus 的 {@code IPage} 转换，并把每条记录映射成另一种类型。
     *
     * <p>典型用法：{@code PageResult.of(entityPage, this::toVO)}，
     * 一步完成"entity 分页 → VO 分页"，避免在 Service 里手写 stream 循环。</p>
     *
     * @param page      数据库查询结果
     * @param converter 单条记录的转换函数，通常是 {@code 类名::toVO}
     * @param <E>       源类型（通常是 entity）
     * @param <T>       目标类型（通常是 vo）
     */
    public static <E, T> PageResult<T> of(IPage<E> page, Function<E, T> converter) {
        List<T> list = page.getRecords().stream().map(converter).toList();
        return new PageResult<>(list, page.getTotal(), page.getCurrent(), page.getSize());
    }

    public List<T> getList() {
        return list;
    }

    public long getTotal() {
        return total;
    }

    public long getPageNum() {
        return pageNum;
    }

    public long getPageSize() {
        return pageSize;
    }
}
