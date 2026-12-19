package com.certilearn.system.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 角色-权限关联的数据访问。
 *
 * <h3>为什么没有实体类</h3>
 * <p>{@code sys_role_permission} 只有三个字段（id、role_id、permission_id），
 * 没有任何业务属性。为它建实体类只会多一个空壳。</p>
 *
 * <h3>为什么不用 BaseMapper</h3>
 * <p>关联表的操作模式很固定：「按角色查出权限ID列表」、「删除某角色的所有关联」、
 * 「批量插入」。这些用几行注解 SQL 就能表达，引入实体和 BaseMapper 反而绕远。</p>
 *
 * <h3>为什么用注解 SQL 而不是 XML</h3>
 * <p>SQL 都只有一两行，写在注解里能就近看到。XML 适合长 SQL 和动态条件，
 * 这里两者都不需要。</p>
 */
@Mapper
public interface SysRolePermissionMapper {

    /**
     * 查询某角色拥有的权限ID列表。
     *
     * @param roleId 角色ID
     * @return 权限ID列表；无权限时返回空列表
     */
    @Select("SELECT permission_id FROM sys_role_permission WHERE role_id = #{roleId}")
    List<Long> selectPermissionIdsByRoleId(@Param("roleId") Long roleId);

    /**
     * 删除某角色的全部权限关联。
     *
     * <p>用于「覆盖式更新」：先全删，再按新列表插入。</p>
     *
     * <p><b>为什么全删重建而不是算差集</b>：</p>
     * <ul>
     *   <li>差集逻辑要「查出旧列表 → 算新增 → 算删除 → 分别执行」，代码复杂</li>
     *   <li>关联表数据量小（一个角色最多几十条），全删重建的代价可忽略</li>
     *   <li>全删重建是幂等的：同样的输入执行两次，结果一致</li>
     * </ul>
     *
     * @param roleId 角色ID
     * @return 删除的行数
     */
    @Delete("DELETE FROM sys_role_permission WHERE role_id = #{roleId}")
    int deleteByRoleId(@Param("roleId") Long roleId);

    /**
     * 建立角色与权限的关联。
     *
     * @param id           关联记录主键（雪花ID，由调用方生成）
     * @param roleId       角色ID
     * @param permissionId 权限ID
     * @return 插入的行数
     */
    @Insert("""
            INSERT INTO sys_role_permission (id, role_id, permission_id, created_by)
            VALUES (#{id}, #{roleId}, #{permissionId}, #{createdBy})
            """)
    int insert(@Param("id") Long id,
               @Param("roleId") Long roleId,
               @Param("permissionId") Long permissionId);

    /**
     * 查询拥有指定角色的所有用户ID。
     *
     * <p><b>用于「改角色权限后清理会话」</b>：权限码存在 Redis 会话里，
     * 改完 {@code sys_role_permission} 后，已有会话中的权限码仍是旧的。
     * 必须删掉这些用户的会话，让他们下次请求时重新登录以获取新权限。</p>
     *
     * <pre>
     * ① 更新 sys_role_permission
     * ② 用本方法查出该角色下所有 userId
     * ③ 逐个删除 Redis 会话 auth:session:{userId}
     * ④ 这些用户下次请求 → 查不到会话 → 401 → 重新登录 → 拿到新权限
     * </pre>
     *
     * <p>漏掉第 ③ 步的后果：用户继续用旧权限操作，最长持续 2 小时（会话 TTL）。</p>
     *
     * @param roleId 角色ID
     * @return 用户ID列表；该角色无人使用时返回空列表
     */
    @Select("""
            SELECT user_id FROM sys_user_role WHERE role_id = #{roleId}
            """)
    List<Long> selectUserIdsByRoleId(@Param("roleId") Long roleId);

    /**
     * 批量查询多个角色的权限ID列表。
     *
     * <p>用于角色列表页：每行要显示「已分配的权限ID」，用于回显勾选状态。
     * 逐个查会产生 N+1 查询（10 个角色 = 10 次往返），这里用一条 SQL 查完。</p>
     *
     * @param roleIds 角色ID列表
     * @return 每条记录含 roleId 和 permissionId
     */
    @Select("""
            <script>
            SELECT role_id AS roleId, permission_id AS permissionId
            FROM sys_role_permission
            WHERE role_id IN
            <foreach item="id" collection="roleIds" open="(" separator="," close=")">
                #{id}
            </foreach>
            </script>
            """)
    List<RolePermissionPair> selectByRoleIds(@Param("roleIds") List<Long> roleIds);

    /**
     * 角色-权限对。用于 {@link #selectByRoleIds} 的结果映射。
     */
    class RolePermissionPair {
        /** 角色ID */
        private Long roleId;

        /** 权限ID */
        private Long permissionId;

        public Long getRoleId() {
            return roleId;
        }

        public void setRoleId(Long roleId) {
            this.roleId = roleId;
        }

        public Long getPermissionId() {
            return permissionId;
        }

        public void setPermissionId(Long permissionId) {
            this.permissionId = permissionId;
        }
    }

    /**
     * 统计某权限被多少个角色使用。
     *
     * <p>用于权限列表展示「这个权限授给了几个角色」。管理员据此判断
     * 「改动这个权限会影响多少角色」——数字越大，改动越要谨慎。</p>
     *
     * @param permissionId 权限ID
     * @return 关联的角色数
     */
    @Select("SELECT COUNT(*) FROM sys_role_permission WHERE permission_id = #{permissionId}")
    long countByPermissionId(@Param("permissionId") Long permissionId);

    /**
     * 批量统计多个权限分别被多少角色使用。
     *
     * <p><b>为什么需要批量版本</b>：列表页有 29 个权限，逐个调 {@code countByPermissionId}
     * 会产生 29 次数据库往返（N+1 查询问题）。这里用一条 {@code GROUP BY} 一次查完。</p>
     *
     * <p>返回的是 {@code roleId, count} 对，由调用方组装成 Map。
     * 之所以不直接返回 Map，是因为 MyBatis 对 Map 结果类型的映射规则不够直观，
     * 用简单的结果对象更稳妥。</p>
     *
     * @param permissionIds 权限ID列表
     * @return 每个权限的使用数；未在结果中出现的权限表示使用数为 0
     */
    @Select("""
            <script>
            SELECT permission_id AS permissionId, COUNT(*) AS usageCount
            FROM sys_role_permission
            WHERE permission_id IN
            <foreach item="id" collection="permissionIds" open="(" separator="," close=")">
                #{id}
            </foreach>
            GROUP BY permission_id
            </script>
            """)
    List<PermissionUsage> countByPermissionIds(@Param("permissionIds") List<Long> permissionIds);

    /**
     * 批量统计的结果行。
     *
     * <p>作为嵌套接口定义在这里，因为它只服务于 {@link #countByPermissionIds}，
     * 没有独立的业务含义。</p>
     */
    class PermissionUsage {
        /** 权限ID */
        private Long permissionId;

        /** 被多少角色使用 */
        private Long usageCount;

        public Long getPermissionId() {
            return permissionId;
        }

        public void setPermissionId(Long permissionId) {
            this.permissionId = permissionId;
        }

        public Long getUsageCount() {
            return usageCount;
        }

        public void setUsageCount(Long usageCount) {
            this.usageCount = usageCount;
        }
    }
}
