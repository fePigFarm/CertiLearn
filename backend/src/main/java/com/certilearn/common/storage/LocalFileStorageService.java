package com.certilearn.common.storage;

import com.certilearn.common.config.FileProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * 本地磁盘存储实现。
 *
 * <h3>目录结构</h3>
 * <pre>
 * {localStoragePath}/
 *   └── avatar/
 *       └── 2026/
 *           └── 12/
 *               └── 7f3a9c1e2b4d4e8f9a1b2c3d4e5f6a7b.jpg
 * </pre>
 *
 * <p><b>为什么按年月分目录</b>：单目录文件超过几千个后，文件系统查找和 {@code ls}
 * 都会明显变慢。按年月分片是成本最低的分层方式，且便于按时间归档清理。</p>
 *
 * <h3>为什么文件名完全由服务端生成</h3>
 * <p>原始文件名一个字符都不参与，避免三个独立问题：</p>
 * <ol>
 *   <li><b>重名覆盖</b>：两个用户都传 {@code avatar.jpg}，后者覆盖前者</li>
 *   <li><b>路径穿越</b>：原始名可能是 {@code ../../../../etc/passwd}</li>
 *   <li><b>编码问题</b>：中文、空格、{@code #}、{@code ?} 在 URL 里需要转义</li>
 * </ol>
 *
 * <h3>为什么用 {@code Files.copy} 而不是先读成 byte[]</h3>
 * <p>{@code MultipartFile.getBytes()} 会把整个文件读进堆内存。上传 20MB 文件时
 * 每个并发请求占 20MB 堆，十几个并发就可能 OOM。{@code Files.copy} 直接
 * 从输入流拷贝到输出流，缓冲区只有几 KB。</p>
 */
@Service
public class LocalFileStorageService implements FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(LocalFileStorageService.class);

    /** 目录分片的日期格式。年月两级，够用且不会太深 */
    private static final DateTimeFormatter DIR_FORMATTER = DateTimeFormatter.ofPattern("yyyy/MM");

    private final Path rootPath;

    public LocalFileStorageService(FileProperties properties) {
        // 启动时把相对路径解析成绝对路径并规范化。
        // 规范化会消掉 ".." 和多余的斜杠，后续拼路径时更安全
        this.rootPath = Paths.get(properties.localStoragePath()).toAbsolutePath().normalize();
        try {
            // 提前创建根目录。不创建的话，第一次上传时才发现权限问题
            Files.createDirectories(rootPath);
        } catch (IOException e) {
            // 启动阶段就失败，比运行时第一个用户上传时才失败要好
            throw new FileStorageException("无法创建文件存储根目录: " + rootPath, e);
        }
        log.info("本地文件存储根目录: {}", rootPath);
    }

    @Override
    public String store(MultipartFile file, String subDir) {
        // ① 生成相对路径：subDir/yyyy/MM/uuid.ext
        String relativePath = buildRelativePath(file, subDir);

        // ② 解析成绝对路径，并校验没有逃出根目录
        Path targetPath = resolveSafely(relativePath);

        try {
            // ③ 创建父目录（含年月层级）
            Files.createDirectories(targetPath.getParent());

            // ④ 流式写入。用 try-with-resources 保证流一定关闭，
            //    否则 Windows 下会因文件句柄未释放而无法删除
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, targetPath, StandardCopyOption.REPLACE_EXISTING);
            }

            log.info("文件已保存 path={} size={}B", relativePath, file.getSize());
            return relativePath;
        } catch (IOException e) {
            // 清理可能残留的半截文件。磁盘满等场景下会写出 0 字节文件
            deleteQuietly(targetPath);
            throw new FileStorageException("文件写入失败: " + relativePath, e);
        }
    }

    @Override
    public boolean delete(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            return false;
        }
        Path targetPath;
        try {
            targetPath = resolveSafely(relativePath);
        } catch (FileStorageException e) {
            // 路径非法（可能被人为篡改过数据库）。不抛异常，只记警告。
            // 删除是"尽力而为"的操作，不该因为一条脏数据让业务失败
            log.warn("拒绝删除非法路径 path={}", relativePath);
            return false;
        }

        try {
            boolean deleted = Files.deleteIfExists(targetPath);
            if (deleted) {
                log.info("文件已删除 path={}", relativePath);
            }
            return deleted;
        } catch (IOException e) {
            // 删除失败不影响主流程（新文件已经写好、数据库已更新）。
            // 只留下日志，由后续的孤儿文件清理任务处理
            log.warn("文件删除失败 path={}", relativePath, e);
            return false;
        }
    }

    /**
     * 构造相对路径。
     *
     * <p>格式：{@code subDir/yyyy/MM/{uuid}.{ext}}</p>
     */
    private String buildRelativePath(MultipartFile file, String subDir) {
        String extension = extractExtension(file.getOriginalFilename());
        String filename = UUID.randomUUID().toString().replace("-", "") + extension;
        String datePath = LocalDate.now().format(DIR_FORMATTER);
        // 用 "/" 拼而不是 File.separator：数据库里存的是 URL 风格路径，
        // 换成 Windows 部署时不该变成反斜杠
        return subDir + "/" + datePath + "/" + filename;
    }

    /**
     * 从原始文件名提取扩展名（含点）。
     *
     * <p>提取失败时返回空串——不带扩展名也能存，只是浏览器打开时
     * 依赖响应头的 Content-Type 判断类型。</p>
     *
     * <p><b>只取最后一个点之后的部分</b>：{@code a.b.jpg} 得到 {@code .jpg}，
     * 不会得到 {@code .b.jpg}。</p>
     */
    private String extractExtension(String originalFilename) {
        if (originalFilename == null) {
            return "";
        }
        int dot = originalFilename.lastIndexOf('.');
        if (dot < 0 || dot == originalFilename.length() - 1) {
            return "";
        }
        String ext = originalFilename.substring(dot);
        // 扩展名长度限制，防止构造超长文件名把路径撑爆
        return ext.length() > 10 ? "" : ext.toLowerCase();
    }

    /**
     * 把相对路径解析成绝对路径，并确保结果在根目录之内。
     *
     * <h3>为什么要做这个校验</h3>
     * <p>即使文件名由服务端生成，数据库里的路径仍可能被人工改过、
     * 或来自历史脏数据。如果路径含 {@code ../}，删除操作就可能删到
     * 存储目录之外的文件。</p>
     *
     * <p>这是<b>纵深防御</b>：第一道防线是不让用户输入参与路径拼接，
     * 第二道是解析后再确认一次边界。</p>
     *
     * @throws FileStorageException 路径越界时
     */
    private Path resolveSafely(String relativePath) {
        Path target = rootPath.resolve(relativePath).normalize();
        if (!target.startsWith(rootPath)) {
            throw new FileStorageException("非法路径，超出存储根目录: " + relativePath);
        }
        return target;
    }

    /** 尽力删除，失败只记 debug。用于异常清理场景，不干扰主异常的抛出 */
    private void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // 清理失败无所谓：这个文件本身就是写坏的残留
            log.debug("清理残留文件失败 path={}", path);
        }
    }
}
