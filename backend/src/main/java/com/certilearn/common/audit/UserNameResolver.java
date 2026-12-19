package com.certilearn.common.audit;

import com.certilearn.system.mapper.SysUserMapper;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 审计字段的姓名解析器。
 *
 * <h3>解决什么问题</h3>
 * <p>列表 VO 里的 {@code createdBy} / {@code updatedBy} 只存用户ID。
 * 前端要显示「张三创建」就得把 ID 换成姓名。</p>
 *
 * <h3>为什么抽成公共类</h3>
 * <p>8 个管理模块（5 个 exam + 3 个 system）都要做同一件事：
 * 收集当前页所有非空的 userId → 批量查姓名 → 回填到 VO。
 * 不抽出来的话这段逻辑要复制 8 遍。</p>
 *
 * <h3>为什么用批量查询而不是逐个</h3>
 * <p>列表页每页 10 条，每条有 createdBy 和 updatedBy 两个字段。
 * 逐个查就是 20 次数据库往返；批量查是 1 次。这是典型的 N+1 问题。</p>
 *
 * <h3>为什么返回 Map 而不是直接改 VO</h3>
 * <p>各模块的 VO 类型不同，本类无法知道怎么 set。
 * 返回 Map 后由调用方回填，保持本类与具体 VO 解耦。</p>
 *
 * <h3>用户被删除时怎么办</h3>
 * <p>查询带 {@code deleted = 0}，已删除的用户不会出现在 Map 里。
 * 调用方回填时取不到就留 {@code null}，界面显示 {@code '-'}。
 * 这是对的——用户已删除，姓名不该再展示。</p>
 */
@Component
public class UserNameResolver {

    private final SysUserMapper sysUserMapper;

    public UserNameResolver(SysUserMapper sysUserMapper) {
        this.sysUserMapper = sysUserMapper;
    }

    /**
     * 按用户ID批量查显示名。
     *
     * @param userIds 用户ID集合，允许含 {@code null}（会被自动过滤）
     * @return ID → 显示名；传入空集合时返回空 Map
     */
    public Map<Long, String> resolve(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Map.of();
        }

        // 过滤 null 与重复。
        // 列表里很多记录的 createdBy 可能相同（同一个运营建的），去重能减少 IN 的元素个数
        List<Long> distinctIds = userIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        if (distinctIds.isEmpty()) {
            return Map.of();
        }

        return sysUserMapper.selectDisplayNamesByIds(distinctIds).stream()
                .collect(Collectors.toMap(
                        SysUserMapper.UserDisplayName::getId,
                        SysUserMapper.UserDisplayName::getDisplayName));
    }

    /**
     * 便捷方法：一次性解析 createdBy 和 updatedBy 两批ID。
     *
     * <p>两个集合合并后去重再查，避免调用方拼两次。</p>
     *
     * @param createdByIds 创建人ID集合
     * @param updatedByIds 更新人ID集合
     * @return 合并后的 ID → 显示名
     */
    public Map<Long, String> resolveBoth(Collection<Long> createdByIds,
                                         Collection<Long> updatedByIds) {
        return resolve(Stream.concat(
                        createdByIds == null ? Stream.empty() : createdByIds.stream(),
                        updatedByIds == null ? Stream.empty() : updatedByIds.stream())
                .toList());
    }

    /**
     * 给一批 VO 回填创建人与更新人姓名。
     *
     * <h3>为什么用函数式参数</h3>
     * <p>各模块的 VO 类型不同（{@code ExamProjectAdminVO}、{@code SysUserAdminVO} 等），
     * 本类无法直接知道怎么读写它们的字段。所以由调用方传入四个函数：</p>
     * <ul>
     *   <li>{@code idOfCreatedBy}：从 VO 取创建人ID</li>
     *   <li>{@code nameOfCreatedBy}：往 VO 写创建人姓名</li>
     *   <li>{@code idOfUpdatedBy}：从 VO 取更新人ID</li>
     *   <li>{@code nameOfUpdatedBy}：往 VO 写更新人姓名</li>
     * </ul>
     *
     * <h3>用法</h3>
     * <pre>{@code
     * List<ExamProjectAdminVO> vos = ...;
     * userNameResolver.fill(vos,
     *         ExamProjectAdminVO::getCreatedBy, ExamProjectAdminVO::setCreatedByName,
     *         ExamProjectAdminVO::getUpdatedBy, ExamProjectAdminVO::setUpdatedByName);
     * }</pre>
     *
     * <h3>性能</h3>
     * <p>无论传入多少条 VO，只查一次数据库。这是本方法存在的核心价值——
     * 8 个模块的列表页都靠它避免 N+1。</p>
     *
     * @param vos             待回填的 VO 列表，原地修改
     * @param createdById     取创建人ID
     * @param setCreatedByName 写创建人姓名
     * @param updatedById     取更新人ID
     * @param setUpdatedByName 写更新人姓名
     * @param <T>             VO 类型
     */
    public <T> void fill(List<T> vos,
                         Function<T, Long> createdById,
                         BiConsumer<T, String> setCreatedByName,
                         Function<T, Long> updatedById,
                         BiConsumer<T, String> setUpdatedByName) {
        if (vos == null || vos.isEmpty()) {
            return;
        }

        // 一次收集两批ID，合并去重后查一次库
        Map<Long, String> nameMap = resolveBoth(
                vos.stream().map(createdById).toList(),
                vos.stream().map(updatedById).toList());

        if (nameMap.isEmpty()) {
            return;
        }

        for (T vo : vos) {
            Long createdBy = createdById.apply(vo);
            if (createdBy != null) {
                setCreatedByName.accept(vo, nameMap.get(createdBy));
            }
            Long updatedBy = updatedById.apply(vo);
            if (updatedBy != null) {
                setUpdatedByName.accept(vo, nameMap.get(updatedBy));
            }
        }
    }
}
