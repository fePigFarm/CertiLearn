package com.certilearn.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.certilearn.common.exception.BizException;
import com.certilearn.common.result.PageResult;
import com.certilearn.common.result.ResultCode;
import com.certilearn.system.dto.SysOperationLogQuery;
import com.certilearn.system.entity.SysOperationLog;
import com.certilearn.system.mapper.SysOperationLogMapper;
import com.certilearn.system.service.SysOperationLogService;
import com.certilearn.system.vo.SysOperationLogVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 操作日志查询实现。
 *
 * <h3>查询性能的两个关键点</h3>
 * <table border="1">
 *   <tr><th>做法</th><th>原因</th></tr>
 *   <tr><td>默认按 {@code created_at} 倒序</td>
 *       <td>用户永远关心「最近发生了什么」。倒序能直接走索引，
 *       正序则要扫描全部数据再取尾部</td></tr>
 *   <tr><td>时间范围条件用 {@code ge} / {@code le} 而不是 {@code between}</td>
 *       <td>两者生成的 SQL 相同，但分开写可以只传一端（只要开始或只要结束）</td></tr>
 * </table>
 *
 * <h3>为什么列表页不返回 requestParams</h3>
 * <p>该字段最长 2000 字符，一页 10 条就是 20KB。列表页没人会逐条看参数，
 * 点开详情再看才合理。</p>
 */
@Service
public class SysOperationLogServiceImpl implements SysOperationLogService {

    private final SysOperationLogMapper operationLogMapper;

    public SysOperationLogServiceImpl(SysOperationLogMapper operationLogMapper) {
        this.operationLogMapper = operationLogMapper;
    }

    @Override
    public PageResult<SysOperationLogVO> page(SysOperationLogQuery query) {
        LambdaQueryWrapper<SysOperationLog> wrapper = new LambdaQueryWrapper<>();

        // 关键字：操作描述或操作人账号模糊匹配。
        // 必须用 and(...) 包起来：不加括号时 AND 优先级高于 OR，
        // 条件会变成「(其他条件 AND 描述匹配) OR 账号匹配」，
        // 账号匹配那条会绕过其他所有筛选条件
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(SysOperationLog::getOperation, kw)
                    .or()
                    .like(SysOperationLog::getUsername, kw));
        }

        if (StringUtils.hasText(query.getModule())) {
            wrapper.eq(SysOperationLog::getModule, query.getModule());
        }

        if (StringUtils.hasText(query.getOperationType())) {
            wrapper.eq(SysOperationLog::getOperationType, query.getOperationType());
        }

        if (query.getUserId() != null) {
            wrapper.eq(SysOperationLog::getUserId, query.getUserId());
        }

        if (StringUtils.hasText(query.getResult())) {
            wrapper.eq(SysOperationLog::getResult, query.getResult());
        }

        if (StringUtils.hasText(query.getTargetType())) {
            wrapper.eq(SysOperationLog::getTargetType, query.getTargetType());
        }

        if (StringUtils.hasText(query.getTargetId())) {
            wrapper.eq(SysOperationLog::getTargetId, query.getTargetId());
        }

        if (StringUtils.hasText(query.getTraceId())) {
            wrapper.eq(SysOperationLog::getTraceId, query.getTraceId());
        }

        // 时间范围：分开判断，允许只传一端
        if (query.getStartTime() != null) {
            wrapper.ge(SysOperationLog::getCreatedAt, query.getStartTime());
        }
        if (query.getEndTime() != null) {
            wrapper.le(SysOperationLog::getCreatedAt, query.getEndTime());
        }

        // 按时间倒序。加 id 作为第二排序字段保证结果稳定：
        // 同一毫秒内可能有多条记录，只按时间排序时翻页会重复或遗漏
        wrapper.orderByDesc(SysOperationLog::getCreatedAt)
                .orderByDesc(SysOperationLog::getId);

        Page<SysOperationLog> page = operationLogMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), wrapper);

        // 列表页不返回 requestParams 和 userAgent
        List<SysOperationLogVO> vos = page.getRecords().stream()
                .map(entity -> toVO(entity, false))
                .toList();

        return PageResult.of(vos, page.getTotal(), query.getPageNum(), query.getPageSize());
    }

    @Override
    public SysOperationLogVO detail(Long id) {
        SysOperationLog entity = operationLogMapper.selectById(id);
        if (entity == null) {
            throw new BizException(ResultCode.NOT_FOUND, "操作日志不存在");
        }
        // 详情返回完整字段
        return toVO(entity, true);
    }

    /**
     * 实体转 VO。
     *
     * @param entity       数据库记录
     * @param withDetails  是否包含 requestParams / userAgent 这两个大字段
     */
    private SysOperationLogVO toVO(SysOperationLog entity, boolean withDetails) {
        SysOperationLogVO vo = new SysOperationLogVO();
        vo.setId(entity.getId());
        vo.setTraceId(entity.getTraceId());
        vo.setUserId(entity.getUserId());
        vo.setUsername(entity.getUsername());
        vo.setModule(entity.getModule());
        vo.setOperation(entity.getOperation());
        vo.setOperationType(entity.getOperationType());
        vo.setTargetType(entity.getTargetType());
        vo.setTargetId(entity.getTargetId());
        vo.setHttpMethod(entity.getHttpMethod());
        vo.setRequestUri(entity.getRequestUri());
        vo.setResult(entity.getResult());
        vo.setErrorMsg(entity.getErrorMsg());
        vo.setIp(entity.getIp());
        vo.setCostMs(entity.getCostMs());
        vo.setCreatedAt(entity.getCreatedAt());

        if (withDetails) {
            vo.setRequestParams(entity.getRequestParams());
            vo.setUserAgent(entity.getUserAgent());
        }
        return vo;
    }
}
