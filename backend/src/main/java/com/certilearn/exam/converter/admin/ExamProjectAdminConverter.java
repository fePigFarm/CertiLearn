package com.certilearn.exam.converter.admin;

import com.certilearn.exam.dto.ExamProjectSaveDTO;
import com.certilearn.exam.entity.ExamProject;
import com.certilearn.exam.vo.admin.ExamProjectAdminVO;

/**
 * 考试项目转换器 —— <b>管理端</b>。
 *
 * <p>与 VO 包对应，转换器也按 API 面拆分：{@code converter.admin} / {@code converter.portal} /
 * {@code converter.system}。这样"某个端能看到哪些字段"在目录结构上就能看出来。</p>
 *
 * <h3>为什么转换逻辑不放在 Service 里</h3>
 * <ul>
 *   <li>Service 的职责是业务规则，转换是纯数据搬运，混在一起会让 Service 变长且难以定位</li>
 *   <li>转换逻辑集中后，"哪些字段对外可见"只有一处定义，便于安全审查</li>
 *   <li>单元测试转换器不需要 Spring 容器，毫秒级完成</li>
 * </ul>
 *
 * <h3>为什么不用 BeanUtils / MapStruct</h3>
 * <ul>
 *   <li>{@code BeanUtils.copyProperties} 靠反射，字段名不一致时<b>静默跳过</b>。
 *       例如 entity 叫 {@code mainYear} 而 VO 写成 {@code year}，运行时不会报错，
 *       {@code year} 永远是 {@code null}，只有到页面上发现数据缺失才会察觉</li>
 *   <li>MapStruct 需额外依赖与编译期配置，当前转换规则简单，手写更直观</li>
 *   <li>手写能明确看到"哪些字段没有复制"，例如 {@code deleted} 是有意排除的</li>
 * </ul>
 *
 * <h3>何时从静态工具类改为 {@code @Component}</h3>
 * <p>当转换过程需要<b>查库或调用其他 Service</b> 时（例如学员端 VO 需要查商品数量、最低价），
 * 转换器不再是"纯字段搬运"，应改为 Spring Bean 注入依赖。管理端目前都是纯搬运，保持静态方法。</p>
 */
public final class ExamProjectAdminConverter {

    private ExamProjectAdminConverter() {
    }

    /**
     * entity → 管理端 VO。
     *
     * <p>有意<b>不</b>复制 {@code deleted}：这是内部字段，不该出现在响应里。</p>
     *
     * @param entity 数据库实体，为 null 时返回 null
     * @return 管理端视图对象
     */
    public static ExamProjectAdminVO toVO(ExamProject entity) {
        if (entity == null) {
            return null;
        }
        ExamProjectAdminVO vo = new ExamProjectAdminVO();
        vo.setId(entity.getId());
        vo.setName(entity.getName());
        vo.setCode(entity.getCode());
        vo.setDescription(entity.getDescription());
        vo.setMainYear(entity.getMainYear());
        vo.setSort(entity.getSort());
        vo.setStatus(entity.getStatus());
        vo.setCreatedBy(entity.getCreatedBy());
        vo.setUpdatedBy(entity.getUpdatedBy());
        vo.setCreatedAt(entity.getCreatedAt());
        vo.setUpdatedAt(entity.getUpdatedAt());
        return vo;
    }

    /**
     * DTO → entity，用于新增与修改。
     *
     * <p>只复制前端可以决定的字段。{@code mainYear} 的合法性（必须是本项目已有年度）
     * 需查库校验，不在此处处理。</p>
     *
     * <p>{@code id} 也会被复制：新增时 DTO 的 id 为 null，复制后 entity 的 id 也是 null，
     * MyBatis-Plus 的 {@code IdType.ASSIGN_ID} 会自动生成；修改时 DTO 带了 id，
     * entity 也就带上了，正好用于 {@code updateById}。</p>
     *
     * @param dto 请求参数
     * @return 实体对象
     */
    public static ExamProject toEntity(ExamProjectSaveDTO dto) {
        if (dto == null) {
            return null;
        }
        ExamProject entity = new ExamProject();
        entity.setId(dto.getId());
        entity.setName(dto.getName());
        entity.setCode(dto.getCode());
        entity.setDescription(dto.getDescription());
        entity.setMainYear(dto.getMainYear());
        entity.setSort(dto.getSort());
        entity.setStatus(dto.getStatus());
        return entity;
    }
}
