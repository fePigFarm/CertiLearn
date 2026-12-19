package com.certilearn.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.certilearn.system.entity.SysRole;
import org.apache.ibatis.annotations.Mapper;

/**
 * 角色数据访问。
 *
 * <p>继承 {@link BaseMapper} 获得单表 CRUD，无需写 SQL。</p>
 *
 * <h3>为什么这里是空接口</h3>
 * <p>角色模块的跨表需求由另外两个 Mapper 承担：</p>
 * <ul>
 *   <li>{@link SysRolePermissionMapper}：角色-权限关联（查权限ID、批量插入、统计）</li>
 *   <li>{@link SysUserRoleMapper}：用户-角色关联（查该角色下有多少用户）</li>
 * </ul>
 *
 * <p>本接口只管 {@code sys_role} 这一张表的增删改查。</p>
 */
@Mapper
public interface SysRoleMapper extends BaseMapper<SysRole> {
}
