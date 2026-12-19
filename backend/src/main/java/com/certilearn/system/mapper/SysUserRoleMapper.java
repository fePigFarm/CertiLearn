package com.certilearn.system.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 用户-角色关联的数据访问。
 *
 * <p>与 {@link SysRolePermissionMapper} 同样的设计：不建实体类，用注解 SQL 直写。</p>
 *
 * <h3>为什么没有实体</h3>
 * <p>{@code sys_user_role} 只有 id、user_id、role_id 三个字段，无业务属性。
 * 建实体类只会多一个空壳。</p>
 */
@Mapper
public interface SysUserRoleMapper {

    /**
     * 查询某用户拥有的角色ID列表。
     *
     * <p>用于用户编辑弹窗回显角色多选框。</p>
     *
     * @param userId 用户ID
     * @return 角色ID列表；无角色时返回空列表
     */
    @Select("SELECT role_id FROM sys_user_role WHERE user_id = #{userId}")
    List<Long> selectRoleIdsByUserId(@Param("userId") Long userId);

    /**
     * 删除某用户的全部角色关联。
     *
     * <p>用于「覆盖式更新」：先全删，再按新列表插入。</p>
     *
     * @param userId 用户ID
     * @return 删除的行数
     */
    @Delete("DELETE FROM sys_user_role WHERE user_id = #{userId}")
    int deleteByUserId(@Param("userId") Long userId);

    /**
     * 建立用户与角色的关联。
     *
     * @param id     关联记录主键（雪花ID，由调用方生成）
     * @param userId 用户ID
     * @param roleId 角色ID
     * @return 插入的行数
     */
    @Insert("INSERT INTO sys_user_role (id, user_id, role_id) VALUES (#{id}, #{userId}, #{roleId})")
    int insert(@Param("id") Long id, @Param("userId") Long userId, @Param("roleId") Long roleId);

    /**
     * 统计某角色被多少个用户使用。
     *
     * <p><b>删除角色前的必查项</b>：角色下有用户时删除，会导致这些用户
     * 静默失去对应权限，而管理员可能不知道受影响的是谁。</p>
     *
     * <p>所以 Service 层的 delete 会先调本方法，有用户则拒绝（409），
     * 提示「该角色下有 N 个用户，请先解除关联」。</p>
     *
     * @param roleId 角色ID
     * @return 关联的用户数
     */
    @Select("SELECT COUNT(*) FROM sys_user_role WHERE role_id = #{roleId}")
    long countByRoleId(@Param("roleId") Long roleId);

    /**
     * 批量统计多个角色分别被多少用户使用。
     *
     * <p>用于角色列表页：每行显示「用户数」。逐个查会产生 N+1 查询
     * （10 个角色 = 10 次往返），这里用一条 {@code GROUP BY} 查完。</p>
     *
     * @param roleIds 角色ID列表
     * @return 每个角色的使用数；未在结果中出现的角色表示使用数为 0
     */
    @Select("""
            <script>
            SELECT role_id AS roleId, COUNT(*) AS usageCount
            FROM sys_user_role
            WHERE role_id IN
            <foreach item="id" collection="roleIds" open="(" separator="," close=")">
                #{id}
            </foreach>
            GROUP BY role_id
            </script>
            """)
    List<RoleUsage> countByRoleIds(@Param("roleIds") List<Long> roleIds);

    /**
     * 批量统计的结果行。
     */
    class RoleUsage {
        /** 角色ID */
        private Long roleId;

        /** 被多少用户使用 */
        private Long usageCount;

        public Long getRoleId() {
            return roleId;
        }

        public void setRoleId(Long roleId) {
            this.roleId = roleId;
        }

        public Long getUsageCount() {
            return usageCount;
        }

        public void setUsageCount(Long usageCount) {
            this.usageCount = usageCount;
        }
    }
}
