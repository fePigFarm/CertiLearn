package com.certilearn;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * CertiLearn 后端启动类。
 *
 * <p>模块化单体：按业务领域分包（exam / teaching / product / order / learning / system / security），
 * 暂不拆分微服务。</p>
 *
 * <p>Mapper 扫描方式：在各模块的 mapper 接口上标注 {@code @org.apache.ibatis.annotations.Mapper}，
 * 或后续在配置类中按模块使用 {@code @MapperScan} 显式声明包路径。</p>
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class CertiLearnApplication {

    public static void main(String[] args) {
        SpringApplication.run(CertiLearnApplication.class, args);
    }
}
