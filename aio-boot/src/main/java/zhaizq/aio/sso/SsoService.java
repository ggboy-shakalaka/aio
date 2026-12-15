package zhaizq.aio.sso;

import com.alibaba.fastjson.JSON;
import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.util.WebUtils;
import zhaizq.aio.common.BusinessException;
import zhaizq.aio.new_common.utils.SystemAssert;
import zhaizq.aio.sso.entity.SsoProjectEntity;
import zhaizq.aio.sso.entity.SsoUserEntity;
import zhaizq.aio.sso.entity.SsoUserProjectLinkEntity;
import zhaizq.aio.sso.mapper.SsoProjectMapper;
import zhaizq.aio.sso.mapper.SsoUserMapper;
import zhaizq.aio.sso.mapper.SsoUserProjectLinkMapper;
import zhaizq.aio.sso.sdk.SsoUser;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SsoService {
    private static final String SESSION_COOKIE = "SSO_TOKEN";
    private static final Duration SESSION_TTL = Duration.ofDays(7);
    private static final Duration TICKET_TTL = Duration.ofSeconds(60);
    private static final String SESSION_KEY = "SSO:SESSION:%s";
    private static final String USER_SESSION_KEY = "SSO:USER_SESSION:%s";
    private static final String TICKET_KEY = "SSO:TICKET:%s:%s:%s";

    private final HttpServletRequest request;
    private final HttpServletResponse response;
    private final SsoUserMapper ssoUserMapper;
    private final SsoProjectMapper ssoProjectMapper;
    private final SsoUserProjectLinkMapper ssoUserProjectLinkMapper;
    private final StringRedisTemplate redisTemplate;

    @PostConstruct
    public void action() {
        redisTemplate.delete("*");
    }

    public void login(String username, String password) {
        SsoUserEntity user = ssoUserMapper.lambdaQuery().eq(SsoUserEntity::getUsername, username).one();
        // 仅用于本地 Demo，直接比较明文密码。
        if (user == null || !Objects.equals(user.getPassword(), password)) {
            throw new BusinessException(401, "用户名或密码错误");
        }
        if (!user.getEnabled()) throw new BusinessException(403, "用户已禁用");

        setSessionUser(user);
    }

    public void logout() {
        String sessionToken = getSessionToken();
        SsoSessionUser sessionUser = getSessionUser();
        if (sessionUser == null)
            return;

        redisTemplate.delete(List.of(
                SESSION_KEY.formatted(sessionToken),
                USER_SESSION_KEY.formatted(sessionUser.userid())));
        removeSessionToken();
    }

    public SsoProjectEntity verifyAndGetProject(String appKey) {
        SsoProjectEntity project = getProject(appKey);
        SystemAssert.isNotNull(project, "项目不存在");
        SystemAssert.isTrue(project.getEnabled(), "项目未启用");
        return project;
    }

    public SsoProjectEntity verifyAndGetProject(String appKey, String appSecret) {
        SsoProjectEntity project = verifyAndGetProject(appKey);

        boolean projectAuth = Objects.equals(project.getAppSecret(), appSecret);
        SystemAssert.isTrue(projectAuth, "项目凭证无效");

        return project;
    }

    /** 校验项目和回调地址。未登录时返回 null，由控制器引导用户登录。 */
    public SsoProjectEntity verifyProjectRedirect(String appKey, String redirect) {
        SsoProjectEntity project = getProject(appKey);
        requireEnabled(project);
        List<String> allowed = project.getRedirectUris();
        if (allowed == null || allowed.stream().noneMatch(redirect::startsWith)) {
            throw new BusinessException(403, "回调地址未授权");
        }

        return project;
    }

    public String createTicket(long projectId, String sid, long userid) {
        String ticket = UUID.randomUUID().toString();
        String redisKey = TICKET_KEY.formatted(projectId, sid, ticket);
        redisTemplate.opsForValue().set(redisKey, Long.toString(userid), TICKET_TTL);
        return ticket;
    }

    public SsoUser checkTicket(long projectId, String sid, String ticket) {
        String redisKey = TICKET_KEY.formatted(projectId, sid, ticket);
        String userId = redisTemplate.opsForValue().getAndDelete(redisKey);
        if (userId == null)
            throw new BusinessException("票据或会话无效，请重新登录");

        SsoUserEntity user = ssoUserMapper.selectById(Long.parseLong(userId));

        SsoUserProjectLinkEntity link = getOrCreateLink(user.getId(), projectId);
        return new SsoUser(link.getId(), user.getUsername(), user.getNickname());
    }

    private SsoProjectEntity getProject(String appKey) {
        return ssoProjectMapper.lambdaQuery().eq(SsoProjectEntity::getAppKey, appKey).one();
    }

    private static void requireEnabled(SsoProjectEntity project) {
        if (!project.getEnabled()) throw new BusinessException(403, "项目已禁用");
    }

    private SsoUserProjectLinkEntity getOrCreateLink(Long userId, Long projectId) {
        SsoUserProjectLinkEntity link = ssoUserProjectLinkMapper.find(userId, projectId);
        if (link != null) return link;

        link = new SsoUserProjectLinkEntity();
        link.setUserId(userId);
        link.setProjectId(projectId);
        link.setCreateUid(userId);
        try {
            ssoUserProjectLinkMapper.insert(link);
            return link;
        } catch (DuplicateKeyException e) {
            // 并发首登时，复用已插入的关联，确保同一用户在同一项目的 openId 稳定。
            link = ssoUserProjectLinkMapper.find(userId, projectId);
            if (link == null) throw e;
            return link;
        }
    }

    public SsoSessionUser getSessionUser() {
        try {
            String token = getSessionToken();
            if (token == null)
                return null;

            String ssoSessionUserStr = redisTemplate.opsForValue().get(SESSION_KEY.formatted(token));
            SsoSessionUser ssoSessionUser = JSON.parseObject(ssoSessionUserStr, SsoSessionUser.class);
            if (ssoSessionUser == null)
                return null;

            String sessionToken = redisTemplate.opsForValue().get(USER_SESSION_KEY.formatted(ssoSessionUser.userid()));
            if (Objects.equals(token, sessionToken)) {
                return ssoSessionUser;
            }
        } catch (Exception ignore) {
        }

        return null;
    }

    public void setSessionUser(SsoUserEntity ssoUser) {
        // TODO 将UserId加密进token
        String token = UUID.randomUUID().toString();

        SsoSessionUser ssoSessionUser = new SsoSessionUser(ssoUser.getId(), ssoUser.getUsername(), ssoUser.getNickname());
        String ssoSessionUserStr = JSON.toJSONString(ssoSessionUser);

        String userid = ssoUser.getId().toString();
        redisTemplate.opsForValue().set(SESSION_KEY.formatted(token), ssoSessionUserStr, SESSION_TTL);
        String oldToken = redisTemplate.opsForValue().setGet(USER_SESSION_KEY.formatted(userid), token, SESSION_TTL);
        if (oldToken != null) {
            redisTemplate.delete(SESSION_KEY.formatted(oldToken));
        }

        setSessionToken(token);
    }

    private String getSessionToken() {
        Cookie tokenCookie = WebUtils.getCookie(request, SESSION_COOKIE);
        if (tokenCookie != null) {
            return tokenCookie.getValue();
        }

        return request.getHeader(SESSION_COOKIE);
    }

    private void setSessionToken(String token) {
        Cookie cookie = new Cookie(SESSION_COOKIE, token);
        cookie.setPath(request.getContextPath() + "/sso");
        cookie.setHttpOnly(true);
        cookie.setAttribute("SameSite", "Lax");
        cookie.setSecure(request.isSecure());
        cookie.setMaxAge((int) SESSION_TTL.toSeconds());
        response.addCookie(cookie);
    }

    private void removeSessionToken() {
        Cookie cookie = new Cookie(SESSION_COOKIE, "");
        cookie.setPath(request.getContextPath() + "/sso");
        cookie.setHttpOnly(true);
        cookie.setAttribute("SameSite", "Lax");
        cookie.setSecure(request.isSecure());
        cookie.setMaxAge(0);
        response.addCookie(cookie);
    }
}
