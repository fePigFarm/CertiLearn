package com.certilearn.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.certilearn.system.entity.SysUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 后台用户数据访问接口。
 *
 * <p>继承 {@link BaseMapper} 获得单表 CRUD 方法，无需写 SQL。</p>
 */
@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {

    /**
     * 查询指定用户拥有的全部权限码（五表联查）。
     *
     * <p>调用链：{@code sys_user → sys_user_role → sys_role
     * → sys_role_permission → sys_permission}，最终只取 {@code sys_permission.code}。</p>
     *
     * <p>为什么必须走 XML：{@code LambdaQueryWrapper} 只能操作单表，
     * 无法表达跨 5 张表的 JOIN。这类查询必须手写 SQL。</p>
     *
     * <p>返回值是扁平字符串列表，例如：
     * {@code ["exam:project:view", "exam:project:add", ...]}。
     * 这个列表后续会存入 Redis，并在每次请求时恢复进 {@code SecurityContext}。</p>
     *
     * @param userId 用户ID
     * @return 权限码列表；用户无角色或无权限时返回空列表（不会返回 null）
     */
    List<String> selectPermissionCodesByUserId(@Param("userId") Long userId);
}
