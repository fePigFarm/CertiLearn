package com.certilearn.common.storage;

import com.certilearn.common.exception.BizException;
import com.certilearn.common.result.ResultCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;

/**
 * 上传文件校验器。
 *
 * <h3>三层校验，缺一不可</h3>
 * <table border="1">
 *   <tr><th>层</th><th>校验什么</th><th>防什么</th><th>能否伪造</th></tr>
 *   <tr><td>① 非空</td><td>文件存在且大小 &gt; 0</td><td>空请求</td><td>—</td></tr>
 *   <tr><td>② 大小</td><td>≤ {@link #maxSizeBytes}</td><td>磁盘打满、内存耗尽</td><td>—</td></tr>
 *   <tr><td>③ MIME</td><td>{@code Content-Type}</td><td>明显的类型错误</td><td><b>能</b></td></tr>
 *   <tr><td>④ Magic Number</td><td>文件头字节</td><td>改扩展名伪装</td><td><b>不能</b></td></tr>
 * </table>
 *
 * <h3>为什么 MIME 和 Magic Number 都要查</h3>
 * <p>客户端提交的 {@code Content-Type} 来自浏览器按扩展名的猜测，攻击者可以随便改。
 * 真正的判据只有文件内容本身：JPEG 文件一定以 {@code FF D8 FF} 开头，
 * PNG 一定以 {@code 89 50 4E 47} 开头。</p>
 *
 * <pre>
 * 攻击者把 shell.jsp 改名为 shell.jpg
 *   ↓ ② 大小：正常
 *   ↓ ③ MIME：浏览器报 image/jpeg，通过
 *   ↓ ④ Magic Number：头 4 字节不是图片签名 → 拒绝
 * </pre>
 *
 * <h3>为什么禁止 SVG</h3>
 * <p>SVG 是 XML，可以内嵌 {@code <script>}。浏览器直接打开 SVG 时会执行其中的脚本，
 * 是存储型 XSS 的经典载体。它不是"图片格式"，是"可执行文档"。</p>
 *
 * <h3>为什么不校验真实尺寸、能否解码</h3>
 * <p>那需要完整解码图片（{@code ImageIO.read}），会把整个文件读进内存，
 * 而且解码本身可能被恶意构造的图片触发漏洞。头字节校验是"便宜且足够"的方案。</p>
 */
public class FileValidator {

    private static final Logger log = LoggerFactory.getLogger(FileValidator.class);

    /** 单文件大小上限：2MB。头像和封面足够，也限制了解码时的内存占用 */
    private static final long MAX_SIZE_BYTES = 2 * 1024 * 1024;

    /** 读取文件头的字节数。最长签名是 WEBP 的 12 字节 */
    private static final int HEADER_LENGTH = 12;

    /** 允许的扩展名（小写，含点） */
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".jpg", ".jpeg", ".png", ".gif", ".webp");

    /**
     * 允许的 MIME 类型。
     *
     * <p>注意 {@code image/jpg} 不是标准类型，但有些客户端会发，一并兼容。</p>
     */
    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            "image/jpeg", "image/jpg", "image/png", "image/gif", "image/webp");

    private FileValidator() {
        // 工具类不允许实例化
    }

    /**
     * 校验图片文件。任一项不通过即抛 {@link BizException}。
     *
     * @param file 上传的文件
     * @throws BizException 校验不通过时，带具体的失败原因
     */
    public static void validateImage(MultipartFile file) {
        // ① 非空
        if (file == null || file.isEmpty()) {
            throw new BizException(ResultCode.BAD_REQUEST, "请选择要上传的文件");
        }

        // ② 大小
        if (file.getSize() > MAX_SIZE_BYTES) {
            throw new BizException(ResultCode.PAYLOAD_TOO_LARGE,
                    "图片大小不能超过 " + (MAX_SIZE_BYTES / 1024 / 1024) + "MB");
        }

        // ③ 扩展名白名单。虽然最终文件名由服务端生成，但扩展名来自原始名，
        //    限制它可以避免"上传 .jsp 得到一个 .jsp 文件"这类意外
        String extension = extensionOf(file.getOriginalFilename());
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BizException(ResultCode.BAD_REQUEST,
                    "只支持 JPG / PNG / GIF / WEBP 格式");
        }

        // ④ MIME 白名单。这一层能被伪造，但能挡掉明显的错误
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_MIME_TYPES.contains(contentType.toLowerCase(Locale.ROOT))) {
            throw new BizException(ResultCode.BAD_REQUEST, "文件类型不正确");
        }

        // ⑤ Magic Number。唯一无法伪造的一层
        if (!matchesImageSignature(file)) {
            // 记 WARN：这通常意味着有人在尝试绕过校验，值得关注
            log.warn("文件头校验失败，可能是伪装文件 filename={} contentType={}",
                    file.getOriginalFilename(), contentType);
            throw new BizException(ResultCode.BAD_REQUEST,
                    "文件内容不是有效的图片");
        }
    }

    /**
     * 读取文件头，与已知的图片签名比对。
     *
     * @return true 表示文件头匹配某一种支持的图片格式
     */
    private static boolean matchesImageSignature(MultipartFile file) {
        byte[] header = new byte[HEADER_LENGTH];
        int read;
        try (InputStream in = file.getInputStream()) {
            // read 可能少于 HEADER_LENGTH（文件比 12 字节还小），以实际读到的为准
            read = in.readNBytes(header, 0, HEADER_LENGTH);
        } catch (IOException e) {
            log.warn("读取文件头失败", e);
            return false;
        }
        if (read < 3) {
            // 连 3 字节都读不到，不可能是有效图片
            return false;
        }
        byte[] actual = Arrays.copyOf(header, read);
        return isJpeg(actual) || isPng(actual) || isGif(actual) || isWebp(actual);
    }

    /** JPEG: FF D8 FF */
    private static boolean isJpeg(byte[] h) {
        return (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF;
    }

    /** PNG: 89 50 4E 47 0D 0A 1A 0A */
    private static boolean isPng(byte[] h) {
        return h.length >= 8
                && (h[0] & 0xFF) == 0x89 && h[1] == 0x50 && h[2] == 0x4E && h[3] == 0x47
                && h[4] == 0x0D && h[5] == 0x0A && h[6] == 0x1A && h[7] == 0x0A;
    }

    /** GIF: 47 49 46 38（"GIF8"） */
    private static boolean isGif(byte[] h) {
        return h.length >= 4
                && h[0] == 0x47 && h[1] == 0x49 && h[2] == 0x46 && h[3] == 0x38;
    }

    /**
     * WEBP: 52 49 46 46（"RIFF"）+ 第 4-7 字节是文件长度 + 第 8-11 字节是 "WEBP"。
     *
     * <p>只查前 4 字节 "RIFF" 不够——AVI、WAV 也是 RIFF 容器。
     * 必须再确认第 8-11 字节是 "WEBP"。</p>
     */
    private static boolean isWebp(byte[] h) {
        return h.length >= 12
                && h[0] == 0x52 && h[1] == 0x49 && h[2] == 0x46 && h[3] == 0x46
                && h[8] == 0x57 && h[9] == 0x45 && h[10] == 0x42 && h[11] == 0x50;
    }

    /** 提取小写扩展名（含点）。无扩展名时返回空串 */
    private static String extensionOf(String filename) {
        if (filename == null) {
            return "";
        }
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "";
        }
        String ext = filename.substring(dot).toLowerCase(Locale.ROOT);
        return ext.length() > 10 ? "" : ext;
    }
}
