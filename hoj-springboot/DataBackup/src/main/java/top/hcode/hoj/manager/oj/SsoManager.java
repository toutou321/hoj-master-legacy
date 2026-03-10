package top.hcode.hoj.manager.oj;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.SecureUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.apache.shiro.SecurityUtils;
import org.springframework.context.ApplicationContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;
import top.hcode.hoj.common.exception.StatusFailException;
import top.hcode.hoj.config.SsoConfig;
import top.hcode.hoj.dao.user.SessionEntityService;
import top.hcode.hoj.dao.user.SsoUserBindingEntityService;
import top.hcode.hoj.dao.user.UserInfoEntityService;
import top.hcode.hoj.dao.user.UserRecordEntityService;
import top.hcode.hoj.dao.user.UserRoleEntityService;
import top.hcode.hoj.manager.msg.NoticeManager;
import top.hcode.hoj.pojo.entity.user.Role;
import top.hcode.hoj.pojo.entity.user.Session;
import top.hcode.hoj.pojo.entity.user.SsoUserBinding;
import top.hcode.hoj.pojo.entity.user.UserInfo;
import top.hcode.hoj.pojo.entity.user.UserRecord;
import top.hcode.hoj.pojo.entity.user.UserRole;
import top.hcode.hoj.pojo.vo.UserInfoVO;
import top.hcode.hoj.pojo.vo.UserRolesVO;
import top.hcode.hoj.shiro.AccountProfile;
import top.hcode.hoj.utils.IpUtils;
import top.hcode.hoj.utils.JwtUtils;
import top.hcode.hoj.utils.RedisUtils;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * @Author: Himit_ZH
 * @Date: 2026/2/12
 * @Description: SSO对接管理器
 */
@Component
@Slf4j(topic = "hoj")
public class SsoManager {

    private static final String STATE_CACHE_PREFIX = "sso:state:";

    private static final Pattern CAS_USER_PATTERN = Pattern.compile("<(?:\\w+:)?user>([^<]+)</(?:\\w+:)?user>");

    private static final Pattern CAS_FAILURE_PATTERN = Pattern
            .compile("<(?:\\w+:)?authenticationFailure[^>]*>([\\s\\S]*?)</(?:\\w+:)?authenticationFailure>");

    @Resource
    private SsoConfig ssoConfig;

    @Resource
    private RestTemplate restTemplate;

    @Resource
    private RedisUtils redisUtils;

    @Resource
    private UserInfoEntityService userInfoEntityService;

    @Resource
    private UserRoleEntityService userRoleEntityService;

    @Resource
    private UserRecordEntityService userRecordEntityService;

    @Resource
    private SsoUserBindingEntityService ssoUserBindingEntityService;

    @Resource
    private SessionEntityService sessionEntityService;

    @Resource
    private JwtUtils jwtUtils;

    @Resource
    private NoticeManager noticeManager;

    @Resource
    private ObjectMapper objectMapper;

    @Resource
    private ApplicationContext applicationContext;

    public void redirectToSsoLogin(String redirect,
                                   HttpServletRequest request,
                                   HttpServletResponse response) throws IOException {
        try {
            validateSsoEnabled();
            String normalizedRedirect = normalizeRedirect(redirect);
            String state = IdUtil.simpleUUID();
            String serviceUrl = buildServiceUrl(state, normalizedRedirect, request);
            redisUtils.set(getStateCacheKey(state), serviceUrl, getStateExpireSeconds());

            String casLoginUrl = UriComponentsBuilder
                    .fromHttpUrl(buildCasUrl("/login"))
                    .queryParam("service", serviceUrl)
                    .build(true)
                    .toUriString();
            response.sendRedirect(casLoginUrl);
        } catch (StatusFailException e) {
            log.warn("SSO登录跳转失败：{}", e.getMessage());
            renderErrorPage(response, e.getMessage(), normalizeRedirect(redirect));
        } catch (Exception e) {
            log.error("SSO登录跳转异常", e);
            renderErrorPage(response, "SSO登录暂不可用，请稍后再试。", normalizeRedirect(redirect));
        }
    }

    public void handleSsoCallback(String ticket,
                                  String state,
                                  String redirect,
                                  HttpServletRequest request,
                                  HttpServletResponse response) throws IOException {
        try {
            validateSsoEnabled();
            if (StrUtil.isBlank(ticket) || StrUtil.isBlank(state)) {
                throw new StatusFailException("SSO回调参数缺失，请重新登录。");
            }

            String stateCacheKey = getStateCacheKey(state);
            Object serviceObj = redisUtils.get(stateCacheKey);
            redisUtils.del(stateCacheKey);
            if (serviceObj == null) {
                throw new StatusFailException("SSO状态已过期，请重新发起登录。");
            }

            String serviceUrl = serviceObj.toString();
            String ssoUsername = validateCasTicket(ticket, serviceUrl);

            SsoLoginResult loginResult = applicationContext.getBean(SsoManager.class)
                    .processSsoLogin(ssoUsername, request, response);

            renderSuccessPage(response, loginResult.getToken(), loginResult.getUserInfo(),
                    normalizeRedirect(redirect));
        } catch (StatusFailException e) {
            log.warn("SSO回调失败：{}", e.getMessage());
            renderErrorPage(response, e.getMessage(), normalizeRedirect(redirect));
        } catch (Exception e) {
            log.error("SSO回调异常", e);
            renderErrorPage(response, "SSO回调处理失败，请稍后重试。", normalizeRedirect(redirect));
        }
    }

    public void ssoLogout(String redirect, HttpServletRequest request, HttpServletResponse response) throws IOException {
        String normalizedRedirect = normalizeRedirect(redirect);
        try {
            AccountProfile accountProfile = (AccountProfile) SecurityUtils.getSubject().getPrincipal();
            if (accountProfile != null) {
                jwtUtils.cleanToken(accountProfile.getUid());
                SecurityUtils.getSubject().logout();
            }
        } catch (Exception e) {
            log.warn("SSO登出清理本地会话异常：{}", e.getMessage());
        }

        if (Boolean.TRUE.equals(ssoConfig.getEnabled()) && StrUtil.isNotBlank(ssoConfig.getCasServerUrl())) {
            try {
                String service = buildAbsoluteUrl(normalizedRedirect, request);
                String casLogoutUrl = UriComponentsBuilder
                        .fromHttpUrl(buildCasUrl("/logout"))
                        .queryParam("service", service)
                        .build(true)
                        .toUriString();
                response.sendRedirect(casLogoutUrl);
            } catch (StatusFailException e) {
                log.warn("SSO登出跳转CAS失败：{}", e.getMessage());
                response.sendRedirect(normalizedRedirect);
            }
        } else {
            response.sendRedirect(normalizedRedirect);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public SsoLoginResult processSsoLogin(String ssoUsername, HttpServletRequest request,
                                          HttpServletResponse response) throws StatusFailException {
        String source = getSource();
        UserInfo userInfo = resolveOrCreateUser(ssoUsername, source);
        return loginByUid(userInfo.getUuid(), request, response);
    }

    private UserInfo resolveOrCreateUser(String ssoUsername, String source) throws StatusFailException {
        String normalizedSsoUsername = normalizeSsoUsername(ssoUsername);

        QueryWrapper<SsoUserBinding> bindingBySsoQuery = new QueryWrapper<>();
        bindingBySsoQuery.eq("sso_username", normalizedSsoUsername).eq("source", source);
        SsoUserBinding binding = ssoUserBindingEntityService.getOne(bindingBySsoQuery, false);
        if (binding != null) {
            UserInfo existedUser = userInfoEntityService.getById(binding.getUid());
            if (existedUser == null) {
                throw new StatusFailException("SSO绑定的HOJ账号不存在，请联系管理员处理。");
            }
            return existedUser;
        }

        QueryWrapper<UserInfo> userInfoQueryWrapper = new QueryWrapper<>();
        userInfoQueryWrapper.eq("username", normalizedSsoUsername);
        UserInfo sameNameUser = userInfoEntityService.getOne(userInfoQueryWrapper, false);
        if (sameNameUser != null) {
            bindUser(source, normalizedSsoUsername, sameNameUser.getUuid());
            return sameNameUser;
        }

        UserInfo newUser = createSsoUser(normalizedSsoUsername);
        bindUser(source, normalizedSsoUsername, newUser.getUuid());
        return newUser;
    }

    private void bindUser(String source, String ssoUsername, String uid) throws StatusFailException {
        QueryWrapper<SsoUserBinding> bindingByUidQuery = new QueryWrapper<>();
        bindingByUidQuery.eq("uid", uid).eq("source", source);
        SsoUserBinding existedBinding = ssoUserBindingEntityService.getOne(bindingByUidQuery, false);
        if (existedBinding != null) {
            if (StrUtil.equals(existedBinding.getSsoUsername(), ssoUsername)) {
                return;
            }
            throw new StatusFailException("该HOJ账号已绑定其他SSO账号，请管理员人工处理绑定冲突。");
        }

        try {
            boolean ok = ssoUserBindingEntityService.save(new SsoUserBinding()
                    .setUid(uid)
                    .setSsoUsername(ssoUsername)
                    .setSource(source));
            if (!ok) {
                throw new StatusFailException("创建SSO绑定失败，请稍后重试。");
            }
        } catch (DuplicateKeyException e) {
            throw new StatusFailException("检测到SSO绑定冲突，请联系管理员处理。");
        }
    }

    private UserInfo createSsoUser(String ssoUsername) throws StatusFailException {
        String uid = IdUtil.simpleUUID();
        String username = generateAvailableUsername(ssoUsername);
        UserInfo userInfo = new UserInfo()
                .setUuid(uid)
                .setUsername(username)
                .setPassword(SecureUtil.md5(IdUtil.simpleUUID()))
                .setNickname(ssoUsername)
                .setStatus(0);
        boolean addUser = userInfoEntityService.save(userInfo);
        boolean addUserRole = userRoleEntityService.save(new UserRole().setUid(uid).setRoleId(1002L));
        boolean addUserRecord = userRecordEntityService.save(new UserRecord().setUid(uid));
        if (!(addUser && addUserRole && addUserRecord)) {
            throw new StatusFailException("创建HOJ账号失败，请稍后重试。");
        }
        noticeManager.syncNoticeToNewRegisterUser(uid);
        return userInfo;
    }

    private String generateAvailableUsername(String preferred) {
        String trimmed = StrUtil.trim(preferred);
        if (trimmed.length() <= 20 && !existsUsername(trimmed)) {
            return trimmed;
        }

        String base = StrUtil.isBlank(trimmed) ? "sso_user" : trimmed.replaceAll("[^a-zA-Z0-9_\\-]", "");
        if (StrUtil.isBlank(base)) {
            base = "sso_user";
        }
        if (base.length() > 12) {
            base = base.substring(0, 12);
        }

        String candidate = base;
        int retry = 0;
        while (existsUsername(candidate) || candidate.length() > 20) {
            retry++;
            String suffix = "_" + RandomUtil.randomString("0123456789abcdef", 6);
            candidate = base;
            if (candidate.length() + suffix.length() > 20) {
                candidate = candidate.substring(0, Math.max(1, 20 - suffix.length()));
            }
            candidate = candidate + suffix;
            if (retry > 20) {
                candidate = "sso_" + RandomUtil.randomString("0123456789abcdef", 8);
                break;
            }
        }
        return candidate;
    }

    private boolean existsUsername(String username) {
        QueryWrapper<UserInfo> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("username", username);
        return userInfoEntityService.count(queryWrapper) > 0;
    }

    private SsoLoginResult loginByUid(String uid,
                                      HttpServletRequest request,
                                      HttpServletResponse response) throws StatusFailException {
        UserRolesVO userRolesVo = userRoleEntityService.getUserRoles(uid, null);
        if (userRolesVo == null) {
            throw new StatusFailException("SSO关联账号不存在，登录失败。");
        }

        if (userRolesVo.getStatus() != 0) {
            throw new StatusFailException("该账户已被封禁，请联系管理员处理。");
        }

        String jwt = jwtUtils.generateToken(userRolesVo.getUid());
        response.setHeader("Authorization", jwt);
        response.setHeader("Access-Control-Expose-Headers", "Authorization");

        sessionEntityService.save(new Session()
                .setUid(userRolesVo.getUid())
                .setIp(IpUtils.getUserIpAddr(request))
                .setUserAgent(request.getHeader("User-Agent")));
        sessionEntityService.checkRemoteLogin(userRolesVo.getUid());

        UserInfoVO userInfoVo = new UserInfoVO();
        BeanUtil.copyProperties(userRolesVo, userInfoVo, "roles");
        userInfoVo.setRoleList(userRolesVo.getRoles()
                .stream()
                .map(Role::getRole)
                .collect(Collectors.toList()));

        SsoLoginResult result = new SsoLoginResult();
        result.setToken(jwt);
        result.setUserInfo(userInfoVo);
        return result;
    }

    private String validateCasTicket(String ticket, String serviceUrl) throws StatusFailException {
        String validateUrl = UriComponentsBuilder
                .fromHttpUrl(buildCasUrl("/p3/serviceValidate"))
                .queryParam("service", serviceUrl)
                .queryParam("ticket", ticket)
                .queryParam("format", "XML")
                .build(true)
                .toUriString();

        String validateResponse;
        try {
            validateResponse = restTemplate.getForObject(validateUrl, String.class);
        } catch (Exception e) {
            throw new StatusFailException("CAS验票失败，请检查SSO服务状态。");
        }

        if (StrUtil.isBlank(validateResponse)) {
            throw new StatusFailException("CAS验票返回为空。");
        }

        if (!validateResponse.contains("authenticationSuccess")) {
            Matcher failureMatcher = CAS_FAILURE_PATTERN.matcher(validateResponse);
            if (failureMatcher.find()) {
                String failure = failureMatcher.group(1).replaceAll("<[^>]+>", "").trim();
                if (StrUtil.isNotBlank(failure)) {
                    throw new StatusFailException("CAS验票失败：" + failure);
                }
            }
            throw new StatusFailException("CAS验票失败。");
        }

        Matcher userMatcher = CAS_USER_PATTERN.matcher(validateResponse);
        if (!userMatcher.find()) {
            throw new StatusFailException("CAS验票成功但未返回用户名。");
        }
        return userMatcher.group(1);
    }

    private String buildServiceUrl(String state, String redirect, HttpServletRequest request) {
        return UriComponentsBuilder
                .fromHttpUrl(getCallbackBaseUrl(request))
                .queryParam("state", state)
                .queryParam("redirect", redirect)
                .build(true)
                .toUriString();
    }

    private String getCallbackBaseUrl(HttpServletRequest request) {
        String callbackPath = ssoConfig.getCallbackPath();
        if (StrUtil.isBlank(callbackPath)) {
            callbackPath = "/api/sso/callback";
        }
        if (!callbackPath.startsWith("/")) {
            callbackPath = "/" + callbackPath;
        }

        if (StrUtil.isNotBlank(ssoConfig.getServiceBaseUrl())) {
            return StrUtil.removeSuffix(ssoConfig.getServiceBaseUrl().trim(), "/") + callbackPath;
        }

        return getRequestBaseUrl(request) + callbackPath;
    }

    private String buildCasUrl(String suffix) throws StatusFailException {
        String casServerUrl = ssoConfig.getCasServerUrl();
        if (StrUtil.isBlank(casServerUrl)) {
            throw new StatusFailException("SSO未配置CAS服务地址。");
        }
        String base = StrUtil.removeSuffix(casServerUrl.trim(), "/");
        return base + suffix;
    }

    private String normalizeRedirect(String redirect) {
        String defaultRedirect = StrUtil.isBlank(ssoConfig.getDefaultRedirect()) ? "/home"
                : ssoConfig.getDefaultRedirect().trim();
        if (!defaultRedirect.startsWith("/")) {
            defaultRedirect = "/" + defaultRedirect;
        }
        if (StrUtil.isBlank(redirect)) {
            return defaultRedirect;
        }

        String trimmed = redirect.trim();
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return defaultRedirect;
        }
        if (!trimmed.startsWith("/") || trimmed.startsWith("//")) {
            return defaultRedirect;
        }
        return trimmed;
    }

    private String getRequestBaseUrl(HttpServletRequest request) {
        String scheme = request.getScheme();
        String serverName = request.getServerName();
        int port = request.getServerPort();
        if (("http".equalsIgnoreCase(scheme) && port == 80) || ("https".equalsIgnoreCase(scheme) && port == 443)) {
            return scheme + "://" + serverName;
        }
        return scheme + "://" + serverName + ":" + port;
    }

    private String buildAbsoluteUrl(String path, HttpServletRequest request) {
        return getRequestBaseUrl(request) + path;
    }

    private String normalizeSsoUsername(String ssoUsername) throws StatusFailException {
        String result = StrUtil.trim(ssoUsername);
        if (StrUtil.isBlank(result)) {
            throw new StatusFailException("SSO返回的用户名为空。");
        }
        if (result.length() > 100) {
            throw new StatusFailException("SSO用户名长度超过系统限制。");
        }
        return result;
    }

    private long getStateExpireSeconds() {
        Long stateExpireSeconds = ssoConfig.getStateExpireSeconds();
        if (stateExpireSeconds == null || stateExpireSeconds < 60) {
            return 300L;
        }
        return stateExpireSeconds;
    }

    private String getStateCacheKey(String state) {
        return STATE_CACHE_PREFIX + state;
    }

    private String getSource() {
        String source = ssoConfig.getSource();
        return StrUtil.isBlank(source) ? "sso-lite" : source.trim();
    }

    private void validateSsoEnabled() throws StatusFailException {
        if (!Boolean.TRUE.equals(ssoConfig.getEnabled())) {
            throw new StatusFailException("SSO功能未开启。");
        }
    }

    private void renderSuccessPage(HttpServletResponse response,
                                   String token,
                                   UserInfoVO userInfoVO,
                                   String redirect) throws IOException {
        String userInfoJson;
        try {
            userInfoJson = objectMapper.writeValueAsString(userInfoVO);
        } catch (Exception e) {
            throw new IOException("序列化用户信息失败", e);
        }
        String encodedUserInfo = Base64.getEncoder()
                .encodeToString(userInfoJson.getBytes(StandardCharsets.UTF_8));
        String safeToken = escapeJs(token);
        String safeRedirect = escapeJs(redirect);

        String html = "<!doctype html><html><head><meta charset='utf-8'><title>SSO登录中</title></head><body>"
                + "<script>"
                + "try{"
                + "var token='" + safeToken + "';"
                + "var userInfo=JSON.parse(atob('" + encodedUserInfo + "'));"
                + "localStorage.setItem('token',token);"
                + "localStorage.setItem('userInfo',JSON.stringify(userInfo));"
                + "window.location.replace('" + safeRedirect + "');"
                + "}catch(e){document.body.innerHTML='SSO登录成功，但本地写入失败，请手动刷新页面。';}"
                + "</script>"
                + "</body></html>";
        writeHtml(response, html);
    }

    private void renderErrorPage(HttpServletResponse response, String message, String redirect) throws IOException {
        String safeMessage = escapeHtml(StrUtil.blankToDefault(message, "SSO登录失败"));
        String safeRedirect = escapeJs(StrUtil.blankToDefault(redirect, "/home"));
        String html = "<!doctype html><html><head><meta charset='utf-8'><title>SSO登录失败</title></head><body>"
                + "<div style='max-width:680px;margin:80px auto;font-family:Arial,sans-serif;'>"
                + "<h2>统一登录失败</h2>"
                + "<p>" + safeMessage + "</p>"
                + "<p><a href='" + escapeHtml(safeRedirect)
                + "'>返回系统</a>（3秒后自动跳转）</p>"
                + "</div>"
                + "<script>setTimeout(function(){window.location.replace('" + safeRedirect + "');},3000);</script>"
                + "</body></html>";
        writeHtml(response, html);
    }

    private void writeHtml(HttpServletResponse response, String html) throws IOException {
        response.setCharacterEncoding("UTF-8");
        response.setContentType("text/html;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0");
        response.getWriter().write(html);
    }

    private String escapeJs(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\r", "")
                .replace("\n", "");
    }

    private String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    @Data
    public static class SsoLoginResult {
        private String token;
        private UserInfoVO userInfo;
    }
}
