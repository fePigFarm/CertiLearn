package com.certilearn.common.logging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * 参数脱敏与序列化。把方法参数转成可入库的 JSON 字符串，并把敏感字段替换为掩码。
 *
 * <h3>为什么脱敏必须在写入前</h3>
 * <p>明文一旦落库，数据库备份、只读从库、运维导出、慢查询日志里都会有副本，
 * 事后擦不干净。<b>敏感数据不落盘，而不是落盘后再遮。</b></p>
 *
 * <h3>为什么按字段名匹配，而不是按类型</h3>
 * <p>密码在 DTO 里就是一个普通 {@code String}，和用户名没有类型区别。
 * 唯一能识别它的信息是<b>字段名</b>，所以只能按名字判断。</p>
 *
 * <p>代价是：字段名改了（如 {@code pwd}）就会漏。因此字段名清单必须集中维护在这里，
 * 新增登录/注册类 DTO 时回来看一眼。</p>
 */
@Component
public class ParamMasker {

    private static final Logger log = LoggerFactory.getLogger(ParamMasker.class);

    /**
     * 需要脱敏的字段名（小写比较）。
     *
     * <p>宁多勿少：多遮一个不影响排查，漏遮一个就是安全事故。</p>
     */
    private static final Set<String> SENSITIVE_KEYS = Set.of(
            "password", "oldpassword", "newpassword", "confirmpassword", "passwordhash",
            "token", "accesstoken", "refreshtoken", "authorization",
            "captchacode", "captchakey", "secret", "privatekey", "idcard", "bankcard"
    );

    /** 替换后的掩码。固定长度，不暴露原值长度 */
    private static final String MASK = "******";

    /** 单个参数序列化后的长度上限。超出截断，防止一个大对象把日志表撑爆 */
    private static final int MAX_LENGTH = 2000;

    private final ObjectMapper objectMapper;

    public ParamMasker(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * 把方法参数序列化成脱敏后的 JSON 字符串。
     *
     * @param args 方法入参
     * @return JSON 字符串；没有可记录的参数时返回 {@code null}
     */
    public String toMaskedJson(Object[] args) {
        if (args == null || args.length == 0) {
            return null;
        }

        // 过滤掉不能/不该序列化的参数
        Object[] usable = java.util.Arrays.stream(args)
                .filter(this::isSerializable)
                .toArray();
        if (usable.length == 0) {
            return null;
        }

        try {
            // 单参数时直接序列化该对象，多参数时包成数组。
            // 目的是让日志里看到的是 {"username":"x"} 而不是 [{"username":"x"}]
            Object target = usable.length == 1 ? usable[0] : usable;
            JsonNode node = objectMapper.valueToTree(target);
            mask(node);
            String json = objectMapper.writeValueAsString(node);
            return json.length() > MAX_LENGTH ? json.substring(0, MAX_LENGTH) + "...(truncated)" : json;
        } catch (Exception e) {
            // 序列化失败不能影响业务。退化为只记录类型名
            log.debug("参数序列化失败，退化为类型名", e);
            return "[序列化失败] " + usable[0].getClass().getSimpleName();
        }
    }

    /**
     * 判断某个参数是否值得记录。
     *
     * <p>以下类型会被排除：</p>
     * <ul>
     *   <li>{@link ServletRequest} / {@link ServletResponse}：容器对象，序列化会递归爆炸</li>
     *   <li>{@link MultipartFile}：文件流，序列化无意义且可能极大</li>
     *   <li>Spring Security 的 Authentication：里面是权限码列表，日志里已有 userId，不需要</li>
     * </ul>
     */
    private boolean isSerializable(Object arg) {
        if (arg == null) {
            return false;
        }
        return !(arg instanceof ServletRequest)
                && !(arg instanceof ServletResponse)
                && !(arg instanceof MultipartFile)
                && !(arg instanceof org.springframework.security.core.Authentication);
    }

    /**
     * 递归遍历 JSON 树，把敏感字段的值替换为掩码。
     *
     * <p>必须递归：密码可能藏在嵌套对象里，如 {@code {"user":{"password":"x"}}}。</p>
     */
    private void mask(JsonNode node) {
        if (node instanceof ObjectNode objectNode) {
            Iterator<Map.Entry<String, JsonNode>> fields = objectNode.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> entry = fields.next();
                if (SENSITIVE_KEYS.contains(entry.getKey().toLowerCase())) {
                    objectNode.put(entry.getKey(), MASK);
                } else {
                    mask(entry.getValue());
                }
            }
        } else if (node.isArray()) {
            node.forEach(this::mask);
        }
    }
}
