package com.certilearn.system.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.io.Serializable;

/**
 * 权限列表的查询条件。
 *
 * <h3>为什么查询 DTO 和保存 DTO 要分开</h3>
 * <p>两者的形态完全不同：</p>
 * <ul>
 *   <li>查询要分页，保存不需要</li>
 *   <li>查询用模糊匹配（{@code keyword}），保存用精确字段</li>
 *   <li>查询条件全部可选，保存有必填项</li>
 * </ul>
 * <p>合并会导致「保存时也要传分页参数」这种荒谬的约束。</p>
 *
 * <h3>为什么分页校验放在 DTO 而不是 Controller 方法参数</h3>
 * <p>放这里时，校验失败走 {@code MethodArgumentNotValidException}，
 * 错误信息会带上字段名（如 {@code pageSize: 每页条数不能超过 200}）。</p>
 *
 * <p>如果写在 Controller 参数上（{@code @RequestParam @Max(200) Long pageSize}），
 * 走的是 {@code HandlerMethodValidationException}，错误信息里没有字段名，
 * 前端无法定位是哪个参数错了。</p>
 *
 * <h3>为什么 pageSize 默认 200 而不是 10</h3>
 * <p>权限数量不多（当前 29 个），且<b>角色分配界面需要一次拉全量</b>——
 * 分页会让管理员翻页勾选，体验很差。默认给大值，需要分页时显式传小值。</p>
 */
@Data
public class SysPermissionQuery implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 页码，从 1 开始 */
    @Min(value = 1, message = "页码不能小于 1")
    private Long pageNum = 1L;

    /** 每页条数。上限 200，够覆盖当前所有权限 */
    @Min(value = 1, message = "每页条数不能小于 1")
    @Max(value = 200, message = "每页条数不能超过 200")
    private Long pageSize = 200L;

    /**
     * 关键字，同时匹配权限名称与编码（模糊查询）。
     *
     * <p>支持两种搜法：</p>
     * <ul>
     *   <li>搜「考试」→ 匹配名称，找到所有考试相关的权限</li>
     *   <li>搜「exam:project」→ 匹配编码，找到某个资源的全部操作</li>
     * </ul>
     */
    private String keyword;

    /**
     * 权限类型：MENU / BUTTON / API。
     *
     * <p>空值表示不筛选。当前所有权限都是 API 类型，
     * 将来做菜单管理时会用到 MENU 和 BUTTON。</p>
     */
    private String type;

    /** 状态：ENABLED / DISABLED。空值表示不筛选 */
    private String status;
}
