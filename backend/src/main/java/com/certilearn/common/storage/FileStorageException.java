package com.certilearn.common.storage;

/**
 * 文件存储异常。
 *
 * <p>为什么单独定义而不复用 {@code BizException}：
 * {@code BizException} 属于业务异常，由全局异常处理器转成带业务码的响应；
 * 而存储失败是<b>基础设施故障</b>，应该转成 500 并打 ERROR 日志。
 * 两者混在一起会让"磁盘满了"和"文件名重复"看起来一样。</p>
 *
 * <p>继承 {@code RuntimeException} 而非受检异常：文件写入失败在业务上无法补救，
 * 调用方不该被迫写 try-catch，应由全局异常处理器统一兜底。</p>
 */
public class FileStorageException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public FileStorageException(String message) {
        super(message);
    }

    public FileStorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
