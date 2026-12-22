package com.certilearn.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.certilearn.common.audit.UserNameResolver;
import com.certilearn.common.exception.BizException;
import com.certilearn.common.logging.OperationLog;
import com.certilearn.common.result.PageResult;
import com.certilearn.common.result.ResultCode;
import com.certilearn.common.storage.FileStorageService;
import com.certilearn.common.storage.FileValidator;
import com.certilearn.security.SessionStore;
import com.certilearn.system.dto.SysUserQuery;
import com.certilearn.system.dto.SysUserSaveDTO;
import com.certilearn.system.entity.SysRole;
import com.certilearn.system.entity.SysUser;
import com.certilearn.system.mapper.SysRoleMapper;
import com.certilearn.system.mapper.SysUserMapper;
import com.certilearn.system.mapper.SysUserRoleMapper;
import com.certilearn.system.service.SysUserService;
import com.certilearn.system.vo.SysUserAdminVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 后台用户管理服务实现。
 *
 * <h3>三个特殊规则的实现</h3>
 *
 * <h4>① 密码可选</h4>
 * <pre>
 * 新增：password 为空 → 抛 400（必须提供）
 * 修改：password 为空 → 保留原哈希（不修改密码）
 * </pre>
 *
 * <h4>② 不能删除自己</h4>
 * <pre>
 * if (id.equals(currentUserId)) throw new BizException(BAD_REQUEST, "不能删除自己");
 * </pre>
 * <p>理由：删掉自己会立刻失去权限，而系统里可能没有其他人能恢复。</p>
 *
 * <h4>③ 改角色/禁用要清会话</h4>
 * <p>与角色模块同样用 {@code TransactionSynchronization.afterCommit}，
 * 确保数据库提交后才清 Redis。</p>
 *
 * <p>触发清会话的两种情况：</p>
 * <ul>
 *   <li>角色有变化（{@code roleIds} 非 null）</li>
 *   <li>状态改为 DISABLED（用户应该立刻被踢下线）</li>
 * </ul>
 */
@Service
public class SysUserServiceImpl implements SysUserService {

    private static final Logger log = LoggerFactory.getLogger(SysUserServiceImpl.class);

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final PasswordEncoder passwordEncoder;
    private final SessionStore sessionStore;
    private final UserNameResolver userNameResolver;
    private final FileStorageService fileStorageService;

    public SysUserServiceImpl(SysUserMapper userMapper,
                              SysRoleMapper roleMapper,
                              SysUserRoleMapper userRoleMapper,
                              PasswordEncoder passwordEncoder,
                              SessionStore sessionStore,
                                 UserNameResolver userNameResolver,
                              FileStorageService fileStorageService) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.userRoleMapper = userRoleMapper;
        this.passwordEncoder = passwordEncoder;
        this.sessionStore = sessionStore;
        this.userNameResolver = userNameResolver;
        this.fileStorageService = fileStorageService;
    }

    // ========================================================================
    // 查询
    // ========================================================================

    @Override
    public PageResult<SysUserAdminVO> page(SysUserQuery query) {
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();

        // 关键字匹配账号或昵称。必须用 and() 包起来——
        // 不加括号时 AND 优先级高于 OR，编码匹配那条会绕过其他筛选条件
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(SysUser::getUsername, kw)
                    .or()
                    .like(SysUser::getNickname, kw));
        }

        if (StringUtils.hasText(query.getStatus())) {
            wrapper.eq(SysUser::getStatus, query.getStatus());
        }

        wrapper.orderByAsc(SysUser::getId);

        Page<SysUser> page = userMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), wrapper);

        return PageResult.of(
                toVOsWithRoles(page.getRecords()),
                page.getTotal(),
                query.getPageNum(),
                query.getPageSize());
    }

    @Override
    public SysUserAdminVO detail(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException(ResultCode.NOT_FOUND, "用户不存在");
        }
        return toVOsWithRoles(List.of(user)).get(0);
    }

    // ========================================================================
    // 写入
    // ========================================================================

    @Override
    @OperationLog(module = "system", operation = "新增用户",
            type = OperationLog.OperationType.CREATE, targetType = "sys_user")
    @Transactional(rollbackFor = Exception.class)
    public Long create(SysUserSaveDTO dto) {
        // ① 新增时密码必填
        if (!StringUtils.hasText(dto.getPassword())) {
            throw new BizException(ResultCode.BAD_REQUEST, "密码不能为空");
        }

        // ② 账号查重。数据库有 uk_username 兜底，这里先查一次给出友好提示
        Long count = userMapper.selectCount(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, dto.getUsername()));
        if (count != null && count > 0) {
            throw new BizException(ResultCode.CONFLICT, "账号已存在");
        }

        // ③ 写用户表。密码必须 encode 后存，不能存明文
        SysUser user = new SysUser();
        user.setUsername(dto.getUsername());
        user.setPasswordHash(passwordEncoder.encode(dto.getPassword()));
        // 昵称为空时回退用账号，避免界面显示空白
        user.setNickname(StringUtils.hasText(dto.getNickname())
                ? dto.getNickname() : dto.getUsername());
        user.setPhone(dto.getPhone());
        user.setEmail(dto.getEmail());
        user.setStatus(dto.getStatus());
        userMapper.insert(user);

        // ④ 写角色关联
        if (dto.getRoleIds() != null && !dto.getRoleIds().isEmpty()) {
            insertRoles(user.getId(), dto.getRoleIds());
        }

        log.info("新建用户 id={} username={} 角色数={}",
                user.getId(), user.getUsername(),
                dto.getRoleIds() == null ? 0 : dto.getRoleIds().size());

        return user.getId();
    }

    @Override
    @OperationLog(module = "system", operation = "修改用户",
            type = OperationLog.OperationType.UPDATE, targetType = "sys_user")
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, SysUserSaveDTO dto) {
        SysUser existing = userMapper.selectById(id);
        if (existing == null) {
            throw new BizException(ResultCode.NOT_FOUND, "用户不存在");
        }

        // 判断是否需要清会话：
        //   ① 角色有变化（roleIds 非 null）
        //   ② 状态从 ENABLED 改为 DISABLED（用户应立刻被踢下线）
        boolean rolesChanged = dto.getRoleIds() != null;
        boolean disabled = "DISABLED".equals(dto.getStatus())
                && !"DISABLED".equals(existing.getStatus());
        boolean needClearSession = rolesChanged || disabled;

        // ---- 数据库操作（在事务内）----
        SysUser update = new SysUser();
        update.setId(id);
        // 不设置 username —— 账号不可变
        update.setNickname(dto.getNickname());
        update.setPhone(dto.getPhone());
        update.setEmail(dto.getEmail());
        update.setStatus(dto.getStatus());

        // 密码为空表示不修改。有值时 encode 后覆盖
        if (StringUtils.hasText(dto.getPassword())) {
            update.setPasswordHash(passwordEncoder.encode(dto.getPassword()));
        }

        userMapper.updateById(update);

        // 角色覆盖式更新
        if (rolesChanged) {
            userRoleMapper.deleteByUserId(id);
            if (!dto.getRoleIds().isEmpty()) {
                insertRoles(id, dto.getRoleIds());
            }
        }

        // ---- 清会话（事务提交后）----
        if (needClearSession) {
            registerClearSessionAfterCommit(id, disabled ? "账号被禁用" : "角色变更");
        }
    }

    @Override
    @OperationLog(module = "system", operation = "删除用户",
            type = OperationLog.OperationType.DELETE, targetType = "sys_user")
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id, Long currentUserId) {
        // 不能删除自己：删掉会立刻失去权限，而系统里可能没有其他人能恢复
        if (id.equals(currentUserId)) {
            throw new BizException(ResultCode.BAD_REQUEST, "不能删除当前登录的账号");
        }

        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException(ResultCode.NOT_FOUND, "用户不存在");
        }

        // 逻辑删除
        userMapper.deleteById(id);

        // 角色关联是真删除（关联表没有 deleted 字段）
        userRoleMapper.deleteByUserId(id);

        // 清会话：账号已删除，会话不应继续存在
        registerClearSessionAfterCommit(id, "账号被删除");

        log.info("删除用户 id={} username={}", id, user.getUsername());
    }

    @Override
    @OperationLog(module = "system", operation = "给用户分配角色",
            type = OperationLog.OperationType.GRANT, targetType = "sys_user")
    @Transactional(rollbackFor = Exception.class)
    public void assignRoles(Long id, List<Long> roleIds) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException(ResultCode.NOT_FOUND, "用户不存在");
        }

        userRoleMapper.deleteByUserId(id);
        if (roleIds != null && !roleIds.isEmpty()) {
            insertRoles(id, roleIds);
        }

        // 角色变了，权限也变了，必须清会话
        registerClearSessionAfterCommit(id, "角色变更");
    }

    // ========================================================================
    // 私有工具
    // ========================================================================

    /**
     * 注册「事务提交后清理会话」的回调。
     *
     * <p>用 {@link TransactionSynchronization#afterCommit()} 而不是直接清：
     * 事务回滚时如果会话已删，用户会被无意义踢下线，而权限没变。</p>
     *
     * @param userId 用户ID
     * @param reason 清理原因，仅用于日志
     */
    private void registerClearSessionAfterCommit(Long userId, String reason) {
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        try {
                            sessionStore.delete(userId);
                            log.info("已清理用户会话 userId={} 原因={}", userId, reason);
                        } catch (Exception e) {
                            // 清会话失败不回滚数据库。用户会在会话过期后生效
                            log.error("清理用户会话失败 userId={}", userId, e);
                        }
                    }
                });
    }

    /**
     * 批量插入用户-角色关联。
     *
     * <p>主键用 {@code IdWorker.getId()} 生成雪花ID，
     * 与项目全局配置（{@code id-type: assign_id}）一致。</p>
     */
    private void insertRoles(Long userId, List<Long> roleIds) {
        for (Long roleId : roleIds) {
            userRoleMapper.insert(IdWorker.getId(), userId, roleId);
        }
    }

    /**
     * 批量转 VO，填充 {@code roleIds} 和 {@code roleNames}。
     *
     * <p>{@code roleIds} 来自 {@code sys_user_role}，{@code roleNames} 需要再查
     * {@code sys_role}。</p>
     *
     * <p>两次查询都按「当前页的 userId 集合」批量进行，避免 N+1。</p>
     */
    private List<SysUserAdminVO> toVOsWithRoles(List<SysUser> users) {
        if (users.isEmpty()) {
            return List.of();
        }

        List<Long> userIds = users.stream().map(SysUser::getId).toList();

        // ① 批量查每个用户的角色ID
        Map<Long, List<Long>> roleIdMap = userIds.stream()
                .collect(Collectors.toMap(
                        uid -> uid,
                        uid -> userRoleMapper.selectRoleIdsByUserId(uid)));

        // ② 收集所有涉及的角色ID，一次查出角色名称
        List<Long> allRoleIds = roleIdMap.values().stream()
                .flatMap(List::stream)
                .distinct()
                .toList();

        Map<Long, String> roleNameMap = allRoleIds.isEmpty()
                ? Map.of()
                : roleMapper.selectBatchIds(allRoleIds).stream()
                        .collect(Collectors.toMap(SysRole::getId, SysRole::getName));

        List<SysUserAdminVO> vos = users.stream().map(user -> {
            SysUserAdminVO vo = toVO(user);
            List<Long> roleIds = roleIdMap.getOrDefault(user.getId(), List.of());
            vo.setRoleIds(roleIds);
            // 角色可能已被删除，查不到名称时跳过
            vo.setRoleNames(roleIds.stream()
                    .map(roleNameMap::get)
                    .filter(java.util.Objects::nonNull)
                    .toList());
            return vo;
        }).toList();
        userNameResolver.fill(vos,
                SysUserAdminVO::getCreatedBy, SysUserAdminVO::setCreatedByName,
                SysUserAdminVO::getUpdatedBy, SysUserAdminVO::setUpdatedByName);
        return vos;
    }

    /**
     * 实体转 VO。
     *
     * <p><b>不包含 {@code passwordHash}</b>：即使是管理端也没有任何场景需要看到密码哈希，
     * 返回它只会增加泄露风险。</p>
     */
    private SysUserAdminVO toVO(SysUser user) {
        SysUserAdminVO vo = new SysUserAdminVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setPhone(user.getPhone());
        vo.setEmail(user.getEmail());
        vo.setStatus(user.getStatus());
        vo.setLastLoginAt(user.getLastLoginAt());
        vo.setCreatedAt(user.getCreatedAt());
        return vo;
    }

    // ========================================================================
    // 头像
    // ========================================================================

    /**
     * 更新当前登录人的头像。
     *
     * <h3>执行顺序为什么是这个顺序</h3>
     * <pre>
     * ① 校验文件        → 不通过直接抛，磁盘无变化
     * ② 存新文件        → 失败则抛，数据库无变化（可能留一个半截文件，实现里已清理）
     * ③ 更新数据库      → 失败则抛，磁盘多一个孤儿文件（可接受）
     * ④ 删旧文件        → 失败只记日志（可接受）
     * </pre>
     *
     * <p>把"删旧文件"放在最后，是因为它的失败代价最小：
     * 磁盘多一个没人引用的文件，浪费几十 KB，远好于"用户头像丢了"。</p>
     *
     * <h3>为什么这里不加 {@code @Transactional}</h3>
     * <p>事务只能保证数据库操作的原子性，管不了文件系统。这里只有一条 UPDATE，
     * 本身就是一个原子操作。加事务反而会让"删旧文件"这个 IO 操作被卷进事务，
     * 拉长事务持有时间。</p>
     */
    @Override
    @OperationLog(module = "system", operation = "更新头像",
            type = OperationLog.OperationType.UPDATE, targetType = "sys_user")
    public String updateAvatar(Long userId, MultipartFile file) {
        // ① 校验：大小、扩展名、MIME、文件头。任一不通过直接抛，不产生副作用
        FileValidator.validateImage(file);

        // 查旧值，用于更新后删文件
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ResultCode.NOT_FOUND, "用户不存在");
        }
        String oldAvatar = user.getAvatar();

        // ② 存新文件。subDir 固定为 avatar，便于按业务清理
        String newAvatar = fileStorageService.store(file, "avatar");

        // ③ 只更新 avatar 一列。
        //    用 LambdaUpdateWrapper 而不是 updateById(entity)：
        //    后者会把实体里所有非 null 字段都写一遍，
        //    而这里只想改头像，不想碰 nickname/phone 等字段
        int rows = userMapper.update(null,
                new LambdaUpdateWrapper<SysUser>()
                        .eq(SysUser::getId, userId)
                        .set(SysUser::getAvatar, newAvatar));
        if (rows == 0) {
            // 极端情况：查到之后、更新之前被删了。清理刚存的文件，避免孤儿
            fileStorageService.delete(newAvatar);
            throw new BizException(ResultCode.NOT_FOUND, "用户不存在");
        }

        // ④ 删旧文件。失败不影响结果——delete 内部已捕获异常并只记日志
        if (oldAvatar != null && !oldAvatar.isBlank()) {
            fileStorageService.delete(oldAvatar);
        }

        log.info("头像已更新 userId={} old={} new={}", userId, oldAvatar, newAvatar);
        return newAvatar;
    }
}