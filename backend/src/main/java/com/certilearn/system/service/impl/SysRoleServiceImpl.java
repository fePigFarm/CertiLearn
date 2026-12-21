package com.certilearn.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.certilearn.common.audit.UserNameResolver;
import com.certilearn.common.exception.BizException;
import com.certilearn.common.logging.OperationLog;
import com.certilearn.common.result.PageResult;
import com.certilearn.common.result.ResultCode;
import com.certilearn.security.SessionStore;
import com.certilearn.system.dto.SysRoleQuery;
import com.certilearn.system.dto.SysRoleSaveDTO;
import com.certilearn.system.entity.SysRole;
import com.certilearn.system.mapper.SysRoleMapper;
import com.certilearn.system.mapper.SysRolePermissionMapper;
import com.certilearn.system.mapper.SysUserRoleMapper;
import com.certilearn.system.service.SysRoleService;
import com.certilearn.system.vo.SysRoleAdminVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 角色管理服务实现。
 *
 * <h3>本类最特殊的地方：改权限要清 Redis 会话</h3>
 * <p>权限码存在 Redis 会话里（{@code auth:session:{userId}}），不在 JWT 里。
 * 改了 {@code sys_role_permission} 之后，已有会话中的权限码仍是旧的。</p>
 *
 * <p>所以 {@link #update} 和 {@link #assignPermissions} 在权限有变化时，
 * 会查出该角色下所有用户，逐个删除其会话。这些用户下次请求时查不到会话，
 * 会得到 401 并重新登录，从而拿到新权限。</p>
 *
 * <p><b>为什么不能只依赖 JWT 过期</b>：JWT 有效期 2 小时。如果只等它过期，
 * 撤销权限后用户还能继续操作 2 小时——这在实际业务中不可接受。</p>
 *
 * <h3>事务边界</h3>
 * <p>写数据库的操作都在 {@code @Transactional} 内。但<b>清 Redis 会话放在事务外</b>：</p>
 * <ul>
 *   <li>Redis 操作不参与数据库事务，放进去也不会回滚</li>
 *   <li>如果事务回滚了但会话已删，用户被迫重新登录却拿到旧权限——更糟</li>
 * </ul>
 * <p>所以顺序是：先提交数据库，再清会话。</p>
 */
@Service
public class SysRoleServiceImpl implements SysRoleService {

    private static final Logger log = LoggerFactory.getLogger(SysRoleServiceImpl.class);

    private final SysRoleMapper roleMapper;
    private final SysRolePermissionMapper rolePermissionMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SessionStore sessionStore;
    private final UserNameResolver userNameResolver;

    public SysRoleServiceImpl(SysRoleMapper roleMapper,
                              SysRolePermissionMapper rolePermissionMapper,
                              SysUserRoleMapper userRoleMapper,
                              SessionStore sessionStore,
                                 UserNameResolver userNameResolver) {
        this.roleMapper = roleMapper;
        this.rolePermissionMapper = rolePermissionMapper;
        this.userRoleMapper = userRoleMapper;
        this.sessionStore = sessionStore;
        this.userNameResolver = userNameResolver;
    }

    // ========================================================================
    // 查询
    // ========================================================================

    @Override
    public PageResult<SysRoleAdminVO> page(SysRoleQuery query) {
        LambdaQueryWrapper<SysRole> wrapper = new LambdaQueryWrapper<>();

        // 关键字匹配名称或编码。必须用 and() 包起来——
        // 不加括号时 AND 优先级高于 OR，条件会变成
        // 「(其他条件 AND 名称匹配) OR 编码匹配」，后者会绕过其他筛选
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(SysRole::getName, kw)
                    .or()
                    .like(SysRole::getCode, kw));
        }

        if (StringUtils.hasText(query.getStatus())) {
            wrapper.eq(SysRole::getStatus, query.getStatus());
        }

        // 按 id 升序保证结果稳定。不加排序时，翻页可能重复或遗漏
        wrapper.orderByAsc(SysRole::getId);

        Page<SysRole> page = roleMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), wrapper);

        return PageResult.of(
                toVOsWithRelations(page.getRecords()),
                page.getTotal(),
                query.getPageNum(),
                query.getPageSize());
    }

    @Override
    public List<SysRoleAdminVO> listAll() {
        // 只返回启用的角色——停用的角色不应分配给新用户
        List<SysRole> roles = roleMapper.selectList(
                new LambdaQueryWrapper<SysRole>()
                        .eq(SysRole::getStatus, "ENABLED")
                        .orderByAsc(SysRole::getId));

        return toVOsWithRelations(roles);
    }

    @Override
    public SysRoleAdminVO detail(Long id) {
        SysRole role = roleMapper.selectById(id);
        if (role == null) {
            throw new BizException(ResultCode.NOT_FOUND, "角色不存在");
        }

        SysRoleAdminVO vo = toVO(role);
        // 详情只有一条，单独查即可
        vo.setPermissionIds(rolePermissionMapper.selectPermissionIdsByRoleId(id));
        vo.setUserCount(userRoleMapper.countByRoleId(id));
        return vo;
    }

    // ========================================================================
    // 写入
    // ========================================================================

    @Override
    @OperationLog(module = "system", operation = "新增角色",
            type = OperationLog.OperationType.CREATE, targetType = "sys_role")
    @Transactional(rollbackFor = Exception.class)
    public Long create(SysRoleSaveDTO dto) {
        // ① 编码查重。数据库有 uk_code 兜底，这里先查一次是为了给出友好提示
        Long count = roleMapper.selectCount(
                new LambdaQueryWrapper<SysRole>().eq(SysRole::getCode, dto.getCode()));
        if (count != null && count > 0) {
            throw new BizException(ResultCode.CONFLICT, "角色编码已存在");
        }

        // ② 写角色表
        SysRole role = new SysRole();
        role.setName(dto.getName());
        role.setCode(dto.getCode());
        role.setDescription(dto.getDescription());
        role.setStatus(dto.getStatus());
        roleMapper.insert(role);

        // ③ 写权限关联。空列表时不写任何记录
        if (dto.getPermissionIds() != null && !dto.getPermissionIds().isEmpty()) {
            insertPermissions(role.getId(), dto.getPermissionIds());
        }

        log.info("新建角色 id={} code={} 权限数={}",
                role.getId(), role.getCode(),
                dto.getPermissionIds() == null ? 0 : dto.getPermissionIds().size());

        return role.getId();
    }

    @Override
    @OperationLog(module = "system", operation = "修改角色",
            type = OperationLog.OperationType.UPDATE, targetType = "sys_role")
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, SysRoleSaveDTO dto) {
        SysRole role = roleMapper.selectById(id);
        if (role == null) {
            throw new BizException(ResultCode.NOT_FOUND, "角色不存在");
        }

        // permissionIds 为 null 表示「不改权限」；非 null（含空数组）表示覆盖式更新
        boolean permissionChanged = dto.getPermissionIds() != null;

        // ---- 数据库操作（在事务内）----
        SysRole update = new SysRole();
        update.setId(id);
        update.setName(dto.getName());
        update.setDescription(dto.getDescription());
        update.setStatus(dto.getStatus());
        // 不设置 code —— 编码创建后不可变
        roleMapper.updateById(update);

        if (permissionChanged) {
            rolePermissionMapper.deleteByRoleId(id);
            if (!dto.getPermissionIds().isEmpty()) {
                insertPermissions(id, dto.getPermissionIds());
            }
        }

        // ---- 清会话（在事务提交后执行）----
        // 用 TransactionSynchronization 注册回调，确保数据库已提交才清 Redis。
        // 若直接在这里清，事务回滚时会话已被删除，用户会重新登录却拿到旧权限
        if (permissionChanged) {
            registerClearSessionsAfterCommit(id);
        }
    }

    @Override
    @OperationLog(module = "system", operation = "删除角色",
            type = OperationLog.OperationType.DELETE, targetType = "sys_role")
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        SysRole role = roleMapper.selectById(id);
        if (role == null) {
            throw new BizException(ResultCode.NOT_FOUND, "角色不存在");
        }

        // 删除前检查：有用户在用则拒绝。
        // 直接删会让这些用户静默失去权限，而管理员不知道受影响的是谁
        long userCount = userRoleMapper.countByRoleId(id);
        if (userCount > 0) {
            throw new BizException(ResultCode.CONFLICT,
                    "该角色下有 " + userCount + " 个用户，请先解除关联再删除");
        }

        // 逻辑删除角色
        roleMapper.deleteById(id);

        // 权限关联是真删除（关联表没有 deleted 字段）。
        // 角色已逻辑删除，其权限关联不应继续存在
        rolePermissionMapper.deleteByRoleId(id);

        log.info("删除角色 id={} code={}", id, role.getCode());
    }

    @Override
    @OperationLog(module = "system", operation = "给角色分配权限",
            type = OperationLog.OperationType.GRANT, targetType = "sys_role")
    @Transactional(rollbackFor = Exception.class)
    public void assignPermissions(Long id, List<Long> permissionIds) {
        SysRole role = roleMapper.selectById(id);
        if (role == null) {
            throw new BizException(ResultCode.NOT_FOUND, "角色不存在");
        }

        // ---- 数据库操作（在事务内）----
        rolePermissionMapper.deleteByRoleId(id);
        if (permissionIds != null && !permissionIds.isEmpty()) {
            insertPermissions(id, permissionIds);
        }

        // ---- 清会话（在事务提交后执行）----
        registerClearSessionsAfterCommit(id);
    }

    // ========================================================================
    // 私有工具
    // ========================================================================

    /**
     * 批量插入角色-权限关联。
     *
     * <p>每条记录的主键由数据库生成（MyBatis-Plus 的雪花ID）不可行——
     * 这里用的是原生 {@code insert} 而非 {@code BaseMapper.insert}，
     * 需要手动生成主键。</p>
     *
     * <p>用 {@code IdWorker.getId()} 生成雪花ID，与项目全局配置一致。</p>
     */
    private void insertPermissions(Long roleId, List<Long> permissionIds) {
        for (Long permissionId : permissionIds) {
            rolePermissionMapper.insert(
                    com.baomidou.mybatisplus.core.toolkit.IdWorker.getId(),
                    roleId,
                    permissionId);
        }
    }

    /**
     * 注册「事务提交后清理会话」的回调。
     *
     * <h3>为什么用 TransactionSynchronization 而不是直接清</h3>
     * <p>如果直接在事务方法里调 {@code sessionStore.delete()}：</p>
     * <pre>
     * ① 删 Redis 会话
     * ② 后续数据库操作抛异常
     * ③ 事务回滚 —— 数据库回到原状
     * ④ 但会话已经删了，用户被迫重新登录
     * ⑤ 重新登录时读数据库，拿到的还是<b>旧权限</b>
     * </pre>
     * <p>结果：用户被无意义地踢下线，权限却没变。</p>
     *
     * <p>正确做法是等事务提交成功后再清会话。Spring 提供的
     * {@link TransactionSynchronization#afterCommit()} 正是为此设计。</p>
     *
     * <h3>为什么清会话失败不影响主流程</h3>
     * <p>数据库已经改对了，只是权限生效延迟到会话自然过期（最长 2 小时）。
     * 这比「因为 Redis 抖动导致角色更新失败」要好——后者会让管理员无法保存。</p>
     *
     * @param roleId 角色ID
     */
    private void registerClearSessionsAfterCommit(Long roleId) {
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        clearUserSessions(roleId);
                    }
                });
    }

    /**
     * 清理某角色下所有用户的 Redis 会话。
     *
     * <p><b>这是「权限立即生效」的核心实现。</b></p>
     *
     * <p>流程：</p>
     * <pre>
     * ① 查出该角色下所有 userId（sys_user_role）
     * ② 逐个删除 auth:session:{userId}
     * ③ 这些用户下次请求 → 过滤器查不到会话 → 401 → 重新登录 → 拿到新权限
     * </pre>
     *
     * <p>逐个删而不是批量：需要先从数据库查出 userId 列表再拼 key，
     * 且一个角色下的用户数通常不多（几十个），逐个删的代码更清晰。</p>
     *
     * @param roleId 角色ID
     */
    private void clearUserSessions(Long roleId) {
        try {
            List<Long> userIds = rolePermissionMapper.selectUserIdsByRoleId(roleId);
            if (userIds.isEmpty()) {
                return;
            }
            for (Long userId : userIds) {
                sessionStore.delete(userId);
            }
            log.info("角色权限变更，已清理 {} 个用户的会话 roleId={} userIds={}",
                    userIds.size(), roleId, userIds);
        } catch (Exception e) {
            // 清会话失败不回滚数据库改动。用户会在会话自然过期后拿到新权限
            log.error("清理用户会话失败 roleId={}，权限将在会话过期后生效", roleId, e);
        }
    }

    /**
     * 批量把实体转成 VO，并填充 {@code permissionIds} 和 {@code userCount}。
     *
     * <p>两个字段都来自关联表，用批量查询避免 N+1：</p>
     * <ul>
     *   <li>{@code selectByRoleIds}：一次查出当前页所有角色-权限对</li>
     *   <li>{@code countByRoleIds}：一次查出当前页所有角色的用户数</li>
     * </ul>
     */
    private List<SysRoleAdminVO> toVOsWithRelations(List<SysRole> roles) {
        if (roles.isEmpty()) {
            return List.of();
        }

        List<Long> roleIds = roles.stream().map(SysRole::getId).toList();

        // 权限：一次查出所有 roleId-permissionId 对，再按 roleId 分组
        Map<Long, List<Long>> permissionMap = rolePermissionMapper.selectByRoleIds(roleIds).stream()
                .collect(Collectors.groupingBy(
                        SysRolePermissionMapper.RolePermissionPair::getRoleId,
                        Collectors.mapping(
                                SysRolePermissionMapper.RolePermissionPair::getPermissionId,
                                Collectors.toList())));

        // 用户数：一次查出所有角色的使用数
        Map<Long, Long> userCountMap = userRoleMapper.countByRoleIds(roleIds).stream()
                .collect(Collectors.toMap(
                        SysUserRoleMapper.RoleUsage::getRoleId,
                        SysUserRoleMapper.RoleUsage::getUsageCount));

        List<SysRoleAdminVO> vos = roles.stream().map(role -> {
            SysRoleAdminVO vo = toVO(role);
            // 未在 Map 中的角色表示没有权限/没有用户，补空值
            vo.setPermissionIds(permissionMap.getOrDefault(role.getId(), List.of()));
            vo.setUserCount(userCountMap.getOrDefault(role.getId(), 0L));
            return vo;
        }).toList();
        userNameResolver.fill(vos,
                SysRoleAdminVO::getCreatedBy, SysRoleAdminVO::setCreatedByName,
                SysRoleAdminVO::getUpdatedBy, SysRoleAdminVO::setUpdatedByName);
        return vos;
    }

    /** 实体转 VO，不包含关联字段 */
    private SysRoleAdminVO toVO(SysRole role) {
        SysRoleAdminVO vo = new SysRoleAdminVO();
        vo.setId(role.getId());
        vo.setName(role.getName());
        vo.setCode(role.getCode());
        vo.setDescription(role.getDescription());
        vo.setStatus(role.getStatus());
        vo.setCreatedAt(role.getCreatedAt());
        return vo;
    }
}
