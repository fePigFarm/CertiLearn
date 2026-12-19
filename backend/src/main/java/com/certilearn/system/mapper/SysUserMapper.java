package com.certilearn.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.certilearn.system.entity.SysUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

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

    /**
     * 批量查询用户ID与显示名。
     *
     * <h3>为什么需要这个方法</h3>
     * <p>列表页的 {@code createdBy} / {@code updatedBy} 只存了用户ID。
     * 要显示「张三创建」需要把 ID 换成姓名。逐个查会产生 N+1（10 条记录 = 20 次查询），
     * 这里用一条 {@code IN} 查完。</p>
     *
     * <h3>为什么用 {@code IFNULL} 处理昵称</h3>
     * <p>昵称可能为空（早期数据或用户没填）。为空时回退到账号，
     * 避免界面上出现「NULL 创建」这种无法阅读的内容。</p>
     *
     * @param userIds 用户ID列表
     * @return 每条含 id 与显示名；未在结果中出现的ID表示用户已被删除
     */
    @Select("""
            <script>
            SELECT id, IFNULL(NULLIF(nickname, ''), username) AS displayName
            FROM sys_user
            WHERE deleted = 0 AND id IN
            <foreach item="id" collection="userIds" open="(" separator="," close=")">
                #{id}
            </foreach>
            </script>
            """)
    List<UserDisplayName> selectDisplayNamesByIds(@Param("userIds") List<Long> userIds);

    /**
     * 用户ID与显示名的对应关系。
     *
     * <p>作为 {@link #selectDisplayNamesByIds} 的结果映射，只服务于审计字段回填。</p>
     */
    class UserDisplayName {
        /** 用户ID */
        private Long id;

        /** 显示名：昵称优先，为空时用账号 */
        private String displayName;

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public String getDisplayName() {
            return displayName;
        }

        public void setDisplayName(String displayName) {
            this.displayName = displayName;
        }
    }
}
