package com.certilearn.exam.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.certilearn.common.audit.UserNameResolver;
import com.certilearn.common.exception.BizException;
import com.certilearn.common.logging.OperationLog;
import com.certilearn.common.result.PageResult;
import com.certilearn.common.result.ResultCode;
import com.certilearn.exam.converter.admin.ExamProjectYearAdminConverter;
import com.certilearn.exam.dto.ExamProjectYearQuery;
import com.certilearn.exam.dto.ExamProjectYearSaveDTO;
import com.certilearn.exam.entity.ExamProject;
import com.certilearn.exam.entity.ExamProjectYear;
import com.certilearn.exam.enums.DisplayStatus;
import com.certilearn.exam.enums.EnrollmentStatus;
import com.certilearn.exam.mapper.ExamProjectMapper;
import com.certilearn.exam.mapper.ExamProjectYearMapper;
import com.certilearn.exam.mapper.result.ExamProjectYearWithProject;
import com.certilearn.exam.service.ExamProjectYearService;
import com.certilearn.exam.vo.admin.ExamProjectYearAdminVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Objects;

/**
 * 年度业务编排：关联存在、组合唯一、引用保护。
 * 参数放在路径还是请求体不等于鉴权；本模块尚未接入用户数据权限。
 */
@Service
public class ExamProjectYearServiceImpl implements ExamProjectYearService {

    private static final Logger log = LoggerFactory.getLogger(ExamProjectYearServiceImpl.class);

    private final ExamProjectYearMapper examProjectYearMapper;
    private final ExamProjectMapper examProjectMapper;
    private final UserNameResolver userNameResolver;

    public ExamProjectYearServiceImpl(ExamProjectYearMapper examProjectYearMapper,
                                      ExamProjectMapper examProjectMapper,
                                 UserNameResolver userNameResolver) {
        this.examProjectYearMapper = examProjectYearMapper;
        this.examProjectMapper = examProjectMapper;
        this.userNameResolver = userNameResolver;
    }

    @Override
    public PageResult<ExamProjectYearAdminVO> page(ExamProjectYearQuery query) {
        // HTTP 已经通过 @Valid 验证；同时给内部调用保留无筛选的默认查询。
        ExamProjectYearQuery criteria = query == null ? new ExamProjectYearQuery() : query;
        criteria.setEnrollmentStatus(normalizeFilter(criteria.getEnrollmentStatus()));
        criteria.setDisplayStatus(normalizeFilter(criteria.getDisplayStatus()));
        if (criteria.getEnrollmentStatus() != null) {
            checkEnrollmentStatus(criteria.getEnrollmentStatus());
        }
        if (criteria.getDisplayStatus() != null) {
            checkDisplayStatus(criteria.getDisplayStatus());
        }
        if (criteria.getKeyword() != null) {
            criteria.setKeyword(criteria.getKeyword().trim());
        }
        IPage<ExamProjectYearWithProject> page = examProjectYearMapper.selectPageWithProject(
                new Page<>(criteria.getPageNum(), criteria.getPageSize()), criteria);
        PageResult<ExamProjectYearAdminVO> result = PageResult.of(page, ExamProjectYearAdminConverter::toVOFromJoin);
        userNameResolver.fill(result.getList(),
                ExamProjectYearAdminVO::getCreatedBy, ExamProjectYearAdminVO::setCreatedByName,
                ExamProjectYearAdminVO::getUpdatedBy, ExamProjectYearAdminVO::setUpdatedByName);
        return result;
    }

    @Override
    public ExamProjectYearAdminVO detail(Long id) {
        ExamProjectYear entity = requireYear(id, false);
        ExamProject project = examProjectMapper.selectById(entity.getProjectId());
        // 历史数据的项目可能已被删除；保留年度记录，项目展示字段返回 null。
        ExamProjectYearAdminVO vo = ExamProjectYearAdminConverter.toVO(entity,
                project == null ? null : project.getName(),
                project == null ? null : project.getCode(),
                project == null ? null : project.getMainYear());
        userNameResolver.fill(List.of(vo),
                ExamProjectYearAdminVO::getCreatedBy, ExamProjectYearAdminVO::setCreatedByName,
                ExamProjectYearAdminVO::getUpdatedBy, ExamProjectYearAdminVO::setUpdatedByName);
        return vo;
    }

    @Override
    @OperationLog(module = "exam", operation = "新增考试年度",
            type = OperationLog.OperationType.CREATE, targetType = "exam_project_year")
    public Long create(ExamProjectYearSaveDTO dto) {
        checkEnrollmentStatus(dto.getEnrollmentStatus());
        checkDisplayStatus(dto.getDisplayStatus());
        requireProject(dto.getProjectId());
        checkExamYearUnique(dto.getProjectId(), dto.getExamYear(), null);

        ExamProjectYear entity = ExamProjectYearAdminConverter.toEntity(dto);
        examProjectYearMapper.insert(entity);
        log.info("新建项目年度 projectId={} examYear={} id={}",
                entity.getProjectId(), entity.getExamYear(), entity.getId());
        return entity.getId();
    }

    @Override
    @OperationLog(module = "exam", operation = "修改考试年度",
            type = OperationLog.OperationType.UPDATE, targetType = "exam_project_year")
    @Transactional
    public void update(Long id, ExamProjectYearSaveDTO dto) {
        ExamProjectYear current = requireYear(id, true);
        checkEnrollmentStatus(dto.getEnrollmentStatus());
        checkDisplayStatus(dto.getDisplayStatus());
        requireProject(dto.getProjectId());
        if (!Objects.equals(current.getProjectId(), dto.getProjectId())
                && examProjectYearMapper.existsActiveSubject(id)) {
            throw new BizException(ResultCode.CONFLICT, "已有年度科目，无法更换所属项目");
        }
        checkExamYearUnique(dto.getProjectId(), dto.getExamYear(), id);

        ExamProjectYear entity = ExamProjectYearAdminConverter.toEntity(dto);
        entity.setId(id);
        int rows = examProjectYearMapper.updateById(entity);
        if (rows == 0) {
            throw new BizException(ResultCode.NOT_FOUND, "考试年度不存在或已被删除");
        }
        log.info("修改项目年度 id={} projectId={} examYear={}", id, entity.getProjectId(), entity.getExamYear());
    }

    @Override
    @OperationLog(module = "exam", operation = "删除考试年度",
            type = OperationLog.OperationType.DELETE, targetType = "exam_project_year")
    @Transactional
    public void delete(Long id) {
        requireYear(id, true);
        // 不静默级联删除科目、专业和课程引用；先解除有效科目关联。
        if (examProjectYearMapper.existsActiveSubject(id)) {
            throw new BizException(ResultCode.CONFLICT, "已有年度科目，无法删除，请先处理关联");
        }
        int rows = examProjectYearMapper.deleteById(id);
        if (rows == 0) {
            throw new BizException(ResultCode.NOT_FOUND, "考试年度不存在或已被删除");
        }
        log.info("删除项目年度 id={}", id);
    }

    private ExamProjectYear requireYear(Long id, boolean forUpdate) {
        if (id == null || id <= 0) {
            throw new BizException(ResultCode.BAD_REQUEST, "年度ID必须大于 0");
        }
        ExamProjectYear entity = forUpdate
                ? examProjectYearMapper.selectActiveForUpdate(id)
                : examProjectYearMapper.selectById(id);
        if (entity == null) {
            throw new BizException(ResultCode.NOT_FOUND, "考试年度不存在");
        }
        return entity;
    }

    private void requireProject(Long projectId) {
        if (projectId == null || projectId <= 0) {
            throw new BizException(ResultCode.BAD_REQUEST, "所属项目ID必须大于 0");
        }
        if (examProjectMapper.selectById(projectId) == null) {
            throw new BizException(ResultCode.NOT_FOUND, "考试项目不存在");
        }
    }

    /**
     * 应用查重给出友好提示；并发创建仍由数据库唯一索引兜底，
     * DuplicateKeyException 经既有全局处理器返回业务码 409。
     */
    private void checkExamYearUnique(Long projectId, Integer examYear, Long excludeId) {
        LambdaQueryWrapper<ExamProjectYear> wrapper = new LambdaQueryWrapper<ExamProjectYear>()
                .eq(ExamProjectYear::getProjectId, projectId)
                .eq(ExamProjectYear::getExamYear, examYear)
                .ne(excludeId != null, ExamProjectYear::getId, excludeId);
        if (examProjectYearMapper.selectCount(wrapper) > 0) {
            throw new BizException(ResultCode.CONFLICT, "该项目下 " + examYear + " 年度已存在");
        }
    }

    private void checkEnrollmentStatus(String status) {
        if (!EnrollmentStatus.isValid(status)) {
            throw new BizException(ResultCode.BAD_REQUEST,
                    "报名状态非法，应为 NOT_STARTED / IN_PROGRESS / FINISHED");
        }
    }

    private void checkDisplayStatus(String status) {
        if (!DisplayStatus.isValid(status)) {
            throw new BizException(ResultCode.BAD_REQUEST, "展示状态非法，应为 ENABLED / DISABLED");
        }
    }

    private String normalizeFilter(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
