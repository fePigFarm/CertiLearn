package com.certilearn.teaching.converter.admin;

import com.certilearn.teaching.dto.TeachingTeacherSaveDTO;
import com.certilearn.teaching.entity.TeachingTeacher;
import com.certilearn.teaching.vo.admin.TeachingTeacherAdminVO;

/**
 * 讲师转换器 —— <b>管理端</b>。
 *
 * <h3>为什么单独一个类而不是写在 Service 里</h3>
 * <p>转换逻辑（字段搬运）和业务规则（校验、事务）是两件事。
 * 分开后：</p>
 * <ul>
 *   <li>Service 只表达"做什么"，不被一堆 {@code set} 淹没</li>
 *   <li>转换可以独立测试，不需要构造 Service 的依赖</li>
 * </ul>
 *
 * <h3>为什么 {@code courseCount} 不在 toVO 里赋值</h3>
 * <p>它来自另一张表的统计，需要额外查询。转换器只做纯内存映射，
 * 不查库——否则它就不再是"转换器"，而是"半个 Service"。</p>
 */
public final class TeachingTeacherAdminConverter {

    private TeachingTeacherAdminConverter() {
        // 工具类不允许实例化
    }

    /**
     * 实体 → 管理端 VO。
     *
     * <p>有意<b>不</b>复制 {@code deleted} —— 内部字段不对外暴露。</p>
     *
     * @param entity 实体，为 null 时返回 null
     * @return VO，{@code courseCount} 未赋值（由调用方填充）
     */
    public static TeachingTeacherAdminVO toVO(TeachingTeacher entity) {
        if (entity == null) {
            return null;
        }
        TeachingTeacherAdminVO vo = new TeachingTeacherAdminVO();
        vo.setId(entity.getId());
        vo.setName(entity.getName());
        vo.setCooperationType(entity.getCooperationType());
        vo.setIntroduction(entity.getIntroduction());
        vo.setExpertise(entity.getExpertise());
        vo.setStatus(entity.getStatus());
        vo.setCreatedBy(entity.getCreatedBy());
        vo.setUpdatedBy(entity.getUpdatedBy());
        vo.setCreatedAt(entity.getCreatedAt());
        vo.setUpdatedAt(entity.getUpdatedAt());
        return vo;
    }

    /**
     * DTO → 实体，用于新增与修改。
     *
     * <p>只做字段搬运，不处理业务规则：</p>
     * <ul>
     *   <li>合作类型、状态是否合法 → Service 用枚举校验</li>
     *   <li>是否被课程引用（删除时）→ Service 查库</li>
     * </ul>
     *
     * @param dto 请求参数
     * @return 实体
     */
    public static TeachingTeacher toEntity(TeachingTeacherSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        TeachingTeacher entity = new TeachingTeacher();
        entity.setId(dto.getId());
        entity.setName(dto.getName());
        entity.setCooperationType(dto.getCooperationType());
        entity.setIntroduction(dto.getIntroduction());
        entity.setExpertise(dto.getExpertise());
        entity.setStatus(dto.getStatus());
        return entity;
    }
}
