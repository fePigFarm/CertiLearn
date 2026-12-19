package com.certilearn.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.certilearn.common.audit.UserNameResolver;
import com.certilearn.common.exception.BizException;
import com.certilearn.common.result.PageResult;
import com.certilearn.common.result.ResultCode;
import com.certilearn.system.dto.SysPermissionQuery;
import com.certilearn.system.entity.SysPermission;
import com.certilearn.system.mapper.SysPermissionMapper;
import com.certilearn.system.mapper.SysRolePermissionMapper;
import com.certilearn.system.service.SysPermissionService;
import com.certilearn.system.vo.SysPermissionAdminVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 权限查询服务实现。
 *
 * <h3>核心难点：组装 roleCount</h3>
 * <p>权限数据在 {@code sys_permission}，使用数在 {@code sys_role_permission}。
 * 两个表分开查，然后在内存里组装。</p>
 *
 * <p><b>为什么不用 JOIN 一次查完</b>：</p>
 * <ul>
 *   <li>JOIN + GROUP BY 后，分页的 COUNT 语句会变得复杂（要 DISTINCT 或子查询）</li>
 *   <li>权限表数据量小（29 条），两次查询的代价可忽略</li>
 *   <li>分页逻辑交给 MyBatis-Plus 的插件处理，不用手写 LIMIT 和 COUNT</li>
 * </ul>
 *
 * <p>但如果权限增长到上千条，「两次查询 + 内存组装」仍然成立——
 * 因为第二次查询只查当前页的 20-200 条，不是全表。</p>
 *
 * <h3>避免 N+1 查询</h3>
 * <p>错误做法：遍历当前页的每个权限，逐个调 {@code countByPermissionId}。
 * 20 条权限就是 20 次数据库往返。</p>
 *
 * <p>正确做法：收集当前页所有权限ID，用一条 {@code IN (...)} 查完，
 * 组装成 Map 再回填。这是 2 次查询，与页大小无关。</p>
 */
@Service
public class SysPermissionServiceImpl implements SysPermissionService {

    private final SysPermissionMapper permissionMapper;
    private final SysRolePermissionMapper rolePermissionMapper;
    private final UserNameResolver userNameResolver;

    public SysPermissionServiceImpl(SysPermissionMapper permissionMapper,
                                    SysRolePermissionMapper rolePermissionMapper,
                                 UserNameResolver userNameResolver) {
        this.permissionMapper = permissionMapper;
        this.rolePermissionMapper = rolePermissionMapper;
        this.userNameResolver = userNameResolver;
    }

    @Override
    public PageResult<SysPermissionAdminVO> page(SysPermissionQuery query) {
        // ① 构造查询条件
        LambdaQueryWrapper<SysPermission> wrapper = new LambdaQueryWrapper<>();

        // 关键字：名称或编码模糊匹配。
        // 必须用括号包起来——不加括号时，AND 的优先级高于 OR，
        // 条件会变成「(其他条件 AND 名称匹配) OR 编码匹配」，
        // 编码匹配那条会绕过其他所有筛选条件
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(SysPermission::getName, kw)
                    .or()
                    .like(SysPermission::getCode, kw));
        }

        if (StringUtils.hasText(query.getType())) {
            wrapper.eq(SysPermission::getType, query.getType());
        }

        if (StringUtils.hasText(query.getStatus())) {
            wrapper.eq(SysPermission::getStatus, query.getStatus());
        }

        // 按 sort 升序，同 sort 按 id 升序保证结果稳定。
        // 不加第二排序字段时，翻页可能重复或遗漏记录
        wrapper.orderByAsc(SysPermission::getSort).orderByAsc(SysPermission::getId);

        // ② 分页查询。MyBatis-Plus 的分页插件自动追加 LIMIT 和 COUNT，
        //    并自动追加 deleted = 0（@TableLogic 对 BaseMapper 生效）
        Page<SysPermission> page = permissionMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), wrapper);

        // ③ 组装 roleCount
        List<SysPermissionAdminVO> vos = toVOsWithUsage(page.getRecords());

        return PageResult.of(vos, page.getTotal(), query.getPageNum(), query.getPageSize());
    }

    @Override
    public SysPermissionAdminVO detail(Long id) {
        SysPermission entity = permissionMapper.selectById(id);
        if (entity == null) {
            throw new BizException(ResultCode.NOT_FOUND, "权限不存在");
        }

        // 详情只有一条，用单个统计即可，不需要批量
        SysPermissionAdminVO vo = toVO(entity);
        vo.setRoleCount(rolePermissionMapper.countByPermissionId(id));
        return vo;
    }

    /**
     * 把实体列表转成 VO 列表，并批量填充 {@code roleCount}。
     *
     * @param entities 当前页的权限实体
     * @return VO 列表
     */
    private List<SysPermissionAdminVO> toVOsWithUsage(List<SysPermission> entities) {
        if (entities.isEmpty()) {
            return List.of();
        }

        // 收集当前页的权限ID
        List<Long> ids = entities.stream().map(SysPermission::getId).toList();

        // 一条 SQL 查出所有权限的使用数，避免 N+1
        Map<Long, Long> usageMap = rolePermissionMapper.countByPermissionIds(ids).stream()
                .collect(Collectors.toMap(
                        SysRolePermissionMapper.PermissionUsage::getPermissionId,
                        SysRolePermissionMapper.PermissionUsage::getUsageCount));

        List<SysPermissionAdminVO> vos = entities.stream().map(entity -> {
            SysPermissionAdminVO vo = toVO(entity);
            // 未在 Map 中的权限表示没有任何角色使用，补 0
            vo.setRoleCount(usageMap.getOrDefault(entity.getId(), 0L));
            return vo;
        }).toList();
        userNameResolver.fill(vos,
                SysPermissionAdminVO::getCreatedBy, SysPermissionAdminVO::setCreatedByName,
                SysPermissionAdminVO::getUpdatedBy, SysPermissionAdminVO::setUpdatedByName);
        return vos;
    }

    /**
     * 实体转 VO。不包含 {@code roleCount}，由调用方填充。
     *
     * @param entity 权限实体
     * @return VO
     */
    private SysPermissionAdminVO toVO(SysPermission entity) {
        SysPermissionAdminVO vo = new SysPermissionAdminVO();
        vo.setId(entity.getId());
        vo.setParentId(entity.getParentId());
        vo.setName(entity.getName());
        vo.setCode(entity.getCode());
        vo.setType(entity.getType());
        vo.setPath(entity.getPath());
        vo.setSort(entity.getSort());
        vo.setStatus(entity.getStatus());
        return vo;
    }
}
