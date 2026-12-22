package com.certilearn.common.storage;

import org.springframework.web.multipart.MultipartFile;

/**
 * 文件存储抽象。
 *
 * <h3>为什么需要这层接口</h3>
 * <p>不抽象也能跑——直接在 Service 里 {@code new FileOutputStream} 写盘。
 * 但那样会有两个后果：</p>
 * <ol>
 *   <li><b>将来换对象存储要改遍所有调用点</b>：每个上传接口里都有一份"怎么存"的逻辑</li>
 *   <li><b>无法替换测试实现</b>：单元测试会真的往磁盘写文件</li>
 * </ol>
 *
 * <p>抽象之后，业务代码只知道「存进去、拿到一个路径」，
 * 具体是本地磁盘、MinIO 还是 OSS，由实现类决定。</p>
 *
 * <h3>为什么返回相对路径而不是绝对路径</h3>
 * <p>数据库里存的必须是相对路径（见 {@code docs/architecture/file-storage-design.md}）。
 * 换服务器、换域名、换存储时，绝对路径全部失效。</p>
 *
 * <h3>为什么接口只有两个方法</h3>
 * <p>{@link #store} 和 {@link #delete}。没有 {@code get}：
 * 读取由静态资源映射或对象存储的 HTTP 地址完成，不经过应用层——
 * 走应用层读文件会占用 Tomcat 线程，且要自己实现 ETag、Range 等缓存头。</p>
 */
public interface FileStorageService {

    /**
     * 保存文件。
     *
     * <p>实现方负责：生成唯一文件名、创建目录、写入内容。
     * 调用方不需要关心文件最终落在哪里。</p>
     *
     * @param file      上传的文件
     * @param subDir    业务子目录，如 {@code avatar}。用于隔离不同业务，便于清理
     * @return 相对路径，如 {@code avatar/2026/12/7f3a9c1e2b4d.jpg}。
     *         直接存入数据库，对外访问时由后端拼前缀
     * @throws FileStorageException 写入失败时抛出，调用方应转成业务异常
     */
    String store(MultipartFile file, String subDir);

    /**
     * 删除文件。
     *
     * <p><b>删除不存在的文件不抛异常</b>：调用方通常在"替换"场景下删除旧文件，
     * 旧文件可能因为人工清理、迁移等原因已经不存在。此时应该继续往下走，
     * 而不是让用户的替换操作失败。</p>
     *
     * @param relativePath {@link #store} 返回的相对路径
     * @return true 表示确实删除了文件；false 表示文件本来就不存在
     */
    boolean delete(String relativePath);
}
