package com.certilearn.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.certilearn.common.config.JwtProperties;
import com.certilearn.common.exception.BizException;
import com.certilearn.common.logging.OperationLog;
import com.certilearn.common.result.ResultCode;
import com.certilearn.security.CaptchaService;
import com.certilearn.security.JwtUtil;
import com.certilearn.security.LoginSession;
import com.certilearn.security.SessionStore;
import com.certilearn.system.dto.LoginDTO;
import com.certilearn.system.dto.RegisterDTO;
import com.certilearn.system.entity.SysUser;
import com.certilearn.system.mapper.SysUserMapper;
import com.certilearn.system.service.AuthService;
import com.certilearn.system.vo.LoginVO;
import com.certilearn.system.vo.MeVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 认证服务实现。
 *
 * <p>登录流程：查用户 → 校验密码 → 校验状态 → 查权限 → 签发 token → 写会话。</p>
 */
@Service
public class AuthServiceImpl implements AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

    /**
     * 统一的登录失败提示。
     *
     * <p><b>为什么"用户不存在"和"密码错误"用同一句话</b>：
     * 如果分开提示，攻击者可以拿一份用户名字典逐个尝试，
     * 根据返回信息判断哪些账号真实存在（这叫<b>用户枚举</b>），
     * 再针对有效账号集中爆破。</p>
     *
     * <p>统一提示后，攻击者无法区分这两种失败，枚举失效。</p>
     */
    private static final String LOGIN_FAILED = "账号或密码错误";

    /** 账号被禁用时的提示。这个可以明确告知，因为用户确实需要知道该找管理员 */
    private static final String ACCOUNT_DISABLED = "账号已被禁用，请联系管理员";

    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final SessionStore sessionStore;
    private final JwtProperties jwtProperties;
    private final CaptchaService captchaService;

    public AuthServiceImpl(SysUserMapper sysUserMapper,
                           PasswordEncoder passwordEncoder,
                           JwtUtil jwtUtil,
                           SessionStore sessionStore,
                           JwtProperties jwtProperties,
                           CaptchaService captchaService) {
        this.sysUserMapper = sysUserMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.sessionStore = sessionStore;
        this.jwtProperties = jwtProperties;
        this.captchaService = captchaService;
    }

    @Override
    @OperationLog(module = "system", operation = "账号登录",
            type = OperationLog.OperationType.LOGIN)
    public LoginVO login(LoginDTO dto) {
        // ① 按用户名查用户。selectOne 查不到返回 null，不抛异常
        SysUser user = sysUserMapper.selectOne(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, dto.getUsername()));

        // ② 用户不存在时，也要走一次密码校验再抛异常。
        //    原因是：若直接返回，响应时间明显短于"用户存在但密码错"的情况，
        //    攻击者能靠计时差异判断账号是否存在（时序攻击）。
        //    这里用一个固定哈希做一次无意义的比对，把两条路径的耗时拉平。
        if (user == null) {
            passwordEncoder.matches(dto.getPassword(), DUMMY_HASH);
            throw new BizException(ResultCode.UNAUTHORIZED, LOGIN_FAILED);
        }

        // ③ 校验密码。必须用 matches，不能用 encode 后再 equals——
        //    每次 encode 的盐不同，结果永远不相等
        if (!passwordEncoder.matches(dto.getPassword(), user.getPasswordHash())) {
            throw new BizException(ResultCode.UNAUTHORIZED, LOGIN_FAILED);
        }

        // ④ 校验账号状态。放在密码校验之后，避免"未登录就能探测账号是否被禁用"
        if (!"ENABLED".equals(user.getStatus())) {
            throw new BizException(ResultCode.UNAUTHORIZED, ACCOUNT_DISABLED);
        }

        // ⑤ 查权限码（五表联查）。无权限时返回空列表，仍允许登录——
        //    能进系统但什么都不能做，比直接拒绝更符合后台管理的实际场景
        List<String> permissions = sysUserMapper.selectPermissionCodesByUserId(user.getId());

        // ⑥ 生成 jti、签发 token
        String jti = jwtUtil.newJti();
        String token = jwtUtil.generate(user.getId(), jti);

        // ⑦ 写入 Redis 会话。同一用户重复登录会覆盖，
        //    旧 token 的 jti 随即不匹配，实现「顶替下线」
        sessionStore.save(user.getId(), new LoginSession(jti, permissions));

        log.info("登录成功 userId={} username={} 权限数={}",
                user.getId(), user.getUsername(), permissions.size());

        // ⑧ 组装响应。不返回 passwordHash、status 等内部字段
        LoginVO vo = new LoginVO();
        vo.setToken(token);
        vo.setExpiresIn(jwtProperties.expireSeconds());
        // userId 和 avatar 在登录时就能拿到（user 对象已查过），
        // 返回后前端无需再调 /auth/me 才能显示头像
        vo.setUserId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setAvatar(user.getAvatar());
        vo.setPermissions(permissions);
        return vo;
    }

    /**
     * 用于拉平"用户不存在"分支耗时的假哈希。
     *
     * <p>它对应一个随机生成的字符串（已丢弃），永远不会匹配成功。
     * 选它是为了走完 BCrypt 的完整计算，让两条失败路径的响应时间接近。</p>
     *
     * <p><b>为什么不能用真实用户的哈希</b>：若这里填了 admin 的哈希，
     * 一旦有人猜到"假哈希对应的密码就是 admin 的密码"，就等于泄露了凭据。
     * 必须用与任何真实账号无关的独立值。</p>
     */
    private static final String DUMMY_HASH =
            "$2y$10$GGjEz25PLPEHzIrnE/421eqa/nYfKGxaNqNvqABVPtZ3loLUzRTmW";

    @Override
    public void register(RegisterDTO dto) {
        // ① 校验验证码。放在最前面，因为它是最便宜的检查（一次 Redis 查询），
        //    能在花任何数据库或 CPU 成本之前拦掉脚本请求。
        //    若先查库、先算 BCrypt，脚本仍能消耗连接池和 CPU，验证码就失去意义。
        if (!captchaService.verify(dto.getCaptchaKey(), dto.getCaptchaCode())) {
            throw new BizException(ResultCode.BAD_REQUEST, "验证码错误或已过期");
        }

        // ② 查重。应用层先查一次是为了给出友好提示（409「用户名已存在」）；
        //    并发下仍可能两个请求同时通过这一步，最终由数据库唯一索引 uk_username 兜底，
        //    冲突时抛 DuplicateKeyException，被 GlobalExceptionHandler 转成 409。
        Long count = sysUserMapper.selectCount(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, dto.getUsername()));
        if (count != null && count > 0) {
            throw new BizException(ResultCode.CONFLICT, "用户名已存在");
        }

        // ③ 生成密码哈希并写入。这是全系统唯一把密码哈希持久化的地方——
        //    登录时的 matches 也会算出哈希，但只用于比对，随即丢弃。
        //    明文密码在此之后不再被任何代码引用，随 DTO 一起被回收。
        String passwordHash = passwordEncoder.encode(dto.getPassword());

        // ④ 写入。不设置角色：新用户能登录但无任何权限，需管理员授权。
        //    若这里自动分配 ROLE_ADMIN，任何人注册都能获得最高权限。
        SysUser user = new SysUser();
        user.setUsername(dto.getUsername());
        user.setPasswordHash(passwordHash);
        // 昵称为空时回退用 username，避免前端显示空白
        user.setNickname(dto.getNickname() == null || dto.getNickname().isBlank()
                ? dto.getUsername() : dto.getNickname());
        user.setStatus("ENABLED");
        sysUserMapper.insert(user);

        log.info("注册成功 userId={} username={}", user.getId(), user.getUsername());
    }

    @Override
    public MeVO me(Long userId, List<String> permissions) {
        // 只查一次库拿 username / nickname。
        // 这两个字段没有放进 SecurityContext，也没有放进 Redis 会话——
        // 它们是「展示信息」，不是「鉴权信息」，没必要为了省一次查询而扩大会话体积。
        // 且本接口只在页面刷新时调用，不属于高频路径。
        SysUser user = sysUserMapper.selectById(userId);

        MeVO vo = new MeVO();
        vo.setUserId(userId);
        vo.setPermissions(permissions);

        if (user != null) {
            vo.setUsername(user.getUsername());
            vo.setNickname(user.getNickname());
            // 头像与 nickname 同属「展示信息」，一起回填
            vo.setAvatar(user.getAvatar());
        }
        // user 为 null 时（账号刚被物理删除但会话还在），
        // 只返回 userId 和权限，前端会因缺少用户名而判定为异常状态。
        // 正常情况下过滤器的会话校验会先拦掉这种情况。

        return vo;
    }

    @Override
    public void logout(Long userId) {
        // 只删 Redis 会话。JWT 本身不处理——它无法被服务端收回，
        // 但会话没了之后，过滤器查不到记录，token 就失去了作用。
        //
        // delete 对不存在的 key 是幂等的（Redis DEL 返回 0，不报错），
        // 所以重复登出、或会话已过期后再登出，都不会抛异常。
        sessionStore.delete(userId);

        log.info("登出 userId={}", userId);
    }
}
