package com.certilearn.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 文件存储配置，绑定 {@code certilearn.file.*}。
 *
 * @param localStoragePath 本地存储根目录。dev 是相对路径 {@code ./uploads}，
 *                         prod 通过环境变量 {@code FILE_STORAGE_PATH} 指向挂载卷
 */
@ConfigurationProperties(prefix = "certilearn.file")
public record FileProperties(
        String localStoragePath
) {
}
