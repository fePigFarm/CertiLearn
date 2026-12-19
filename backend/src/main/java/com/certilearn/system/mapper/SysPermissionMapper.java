package com.certilearn.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.certilearn.system.entity.SysPermission;
import org.apache.ibatis.annotations.Mapper;

/**
 * 权限数据访问。
 *
 * <p>继承 {@link BaseMapper} 即获得常用 CRUD 方法，无需写 SQL：</p>
 * <ul>
 *   <li>{@code selectPage(page, wrapper)}：分页查询，自动追加 {@code deleted = 0}</li>
 *   <li>{@code selectList(wrapper)}：条件查询</li>
 *   <li>{@code selectById(id)}：按主键查</li>
 *   <li>{@code selectCount(wrapper)}：统计</li>
 *   <li>{@code insert(entity)} / {@code updateById(entity)} / {@code deleteById(id)}</li>
 * </ul>
 *
 * <p><b>为什么这里是空接口</b>：权限模块只需要单表查询，没有跨表需求。
 * 「查询某权限被多少个角色使用」这类统计走 {@code SysRolePermissionMapper}
 * 的 {@code countByPermissionId}，不属于本接口的职责。</p>
 */
@Mapper
public interface SysPermissionMapper extends BaseMapper<SysPermission> {
}
