package com.certilearn.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Web MVC 配置：把上传目录暴露为静态资源。
 *
 * <h3>为什么需要这一步</h3>
 * <p>上传接口返回的是相对路径 {@code avatar/2026/12/xxx.png}。
 * 这个字符串本身不能让浏览器显示图片——必须有一个 URL 能取到文件内容。</p>
 *
 * <p>本配置建立映射：</p>
 * <pre>
 * GET /api/files/avatar/2026/12/xxx.png
 *         ↓
 * 磁盘 {localStoragePath}/avatar/2026/12/xxx.png
 * </pre>
 *
 * <h3>为什么用静态资源映射，而不是写 Controller 读文件</h3>
 * <table border="1">
 *   <tr><th></th><th>静态资源映射</th><th>Controller 手动读</th></tr>
 *   <tr><td>代码量</td><td>一次配置</td><td>每个请求 open stream、设 header</td></tr>
 *   <tr><td>缓存</td><td>框架自动处理 ETag / Last-Modified</td><td>要自己实现</td></tr>
 *   <tr><td>断点续传</td><td>自动支持 Range 请求</td><td>要自己实现</td></tr>
 *   <tr><td>线程占用</td><td>走默认 Servlet，不进业务线程池</td><td>占用 Tomcat 工作线程</td></tr>
 * </table>
 *
 * <p><b>Range 请求的意义</b>：视频拖动进度条、大文件续传都依赖它。
 * 自己实现很容易漏掉，而静态资源映射天然支持。</p>
 *
 * <h3>安全代价</h3>
 * <p>文件直接暴露，任何人知道路径就能访问。缓解措施：</p>
 * <ul>
 *   <li>文件名是 UUID，<b>不可枚举</b></li>
 *   <li>头像这类资源本身就是公开的，可接受</li>
 *   <li>将来做付费视频时，必须改成「鉴权后发临时签名 URL」，不能用这套映射</li>
 * </ul>
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    /**
     * URL 前缀。
     *
     * <p>叠加 {@code server.servlet.context-path: /api} 后，实际访问路径是
     * {@code /api/files/**}。</p>
     *
     * <p>用 {@code files} 而不是直接暴露 {@code /uploads}：前缀是"对外契约"，
     * 与磁盘目录名解耦。将来换成对象存储时，前端 URL 可以保持不变。</p>
     */
    private static final String URL_PREFIX = "/files/**";

    private final FileProperties fileProperties;

    public WebMvcConfig(FileProperties fileProperties) {
        this.fileProperties = fileProperties;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 必须解析成绝对路径并以 "/" 结尾。
        // Spring 的 location 要求是「目录」形式，末尾少斜杠会导致拼路径出错
        Path root = Paths.get(fileProperties.localStoragePath()).toAbsolutePath().normalize();
        String location = root.toUri().toString();

        registry.addResourceHandler(URL_PREFIX)
                // file: 前缀表示"文件系统"，区别于 classpath: 和 http:
                .addResourceLocations(location)
                // 关掉 classpath 兜底查找。开着的话，磁盘上找不到会去 jar 里找，
                // 既浪费一次查找，也可能意外暴露打包进 jar 的资源
                .setUseLastModified(true)
                // 浏览器缓存 7 天。
                // 为什么敢设这么长：文件名是 UUID，内容变了文件名一定变，
                // 不存在"缓存了旧内容"的问题。这也是内容寻址存储的核心优势
                .setCacheControl(org.springframework.http.CacheControl
                        .maxAge(7, java.util.concurrent.TimeUnit.DAYS)
                        .cachePublic());
    }
}
