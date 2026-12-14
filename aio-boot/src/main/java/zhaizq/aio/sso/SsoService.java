package zhaizq.aio.sso;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import zhaizq.aio.common.BusinessException;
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
import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
public class SsoService {
    static final Duration SESSION_TTL = Duration.ofDays(7);
    private static final String SESSION_KEY = "SSO:SESSION:%s";
    private static final String USER_SESSION_KEY = "SSO:USER_SESSION:%s";
    private static final String TICKET_KEY = "SSO:TICKET:%s:%s:%s";
    private static final String TOKEN_KEY = "SSO:PROJECT_TOKEN:%s:%s";
    /** 用户、项目、用户项目关联的 Redis 读缓存，数据变更最迟 1 秒生效。 */
    private static final Duration CACHE_TTL = Duration.ofSeconds(1);
    private static final String CACHE_USER_KEY = "SSO:CACHE:USER:%s";
    private static final String CACHE_USERNAME_KEY = "SSO:CACHE:USERNAME:%s";
    private static final String CACHE_PROJECT_KEY = "SSO:CACHE:PROJECT:KEY:%s";
    private static final String CACHE_PROJECT_ID_KEY = "SSO:CACHE:PROJECT:ID:%s";
    private static final String CACHE_LINK_KEY = "SSO:CACHE:LINK:%s:%s";
    /** 空结果占位，避免不存在的数据反复回源。 */
    private static final String CACHE_NULL = "null";

    private final SsoUserMapper ssoUserMapper;
    private final SsoProjectMapper ssoProjectMapper;
    private final SsoUserProjectLinkMapper ssoUserProjectLinkMapper;
    private final StringRedisTemplate redisTemplate;

    public void login(String username, String password, HttpServletRequest request, HttpServletResponse response) {
        SsoUserEntity user = findUser(username);
        // 仅用于本地 Demo，直接比较明文密码。
        if (user == null || !Objects.equals(user.getPassword(), password)) {
            throw new BusinessException(401, "用户名或密码错误");
        }
        if (!user.getEnabled()) throw new BusinessException(403, "用户已禁用");
        setLoginUser(user.getId(), request, response);
    }

    /** 项目存在且启用后返回，供浏览器授权入口使用。 */
    public SsoProjectEntity enabledProject(String appKey) {
        SsoProjectEntity project = findProject(appKey);
        if (project == null) throw new BusinessException(404, "项目不存在");
        if (!project.getEnabled()) throw new BusinessException(403, "项目已禁用");
        return project;
    }

    /** 回调地址须与项目登记值完全一致（忽略片段），避免被用作开放重定向。 */
    public void verifyRedirectUri(SsoProjectEntity project, String redirectUri) {
        List<String> allowed = project.getRedirectUris();
        String target = stripFragment(redirectUri);
        if (allowed == null || allowed.stream().noneMatch(uri -> uri != null && target.startsWith(uri))) {
            throw new BusinessException(403, "回调地址未授权");
        }
    }

    /** 生成 60 秒内可换票一次的事务票据。 */
    public String createTicket(Long projectId, String sid, LoginUser loginUser) {
        String ticket = UUID.randomUUID().toString();
        redisTemplate.opsForValue().set(TICKET_KEY.formatted(projectId, sid, ticket),
                loginUserJson(loginUser), Duration.ofSeconds(60));
        return ticket;
    }

    public SsoUser checkTicket(String appKey, String appSecret, String ticket, String sid) {
        SsoProjectEntity project = verifyProject(appKey, appSecret);
        if (!project.getEnabled()) throw new BusinessException(403, "项目已禁用");
        Long projectId = project.getId();
        LoginUser loginUser = parseLoginUser(redisTemplate.opsForValue().getAndDelete(TICKET_KEY.formatted(projectId, sid, ticket)));
        SsoUserEntity user = loginUser == null ? null : currentUser(loginUser.token());
        if (user == null) throw new BusinessException(401, "票据或会话无效，请重新登录");

        SsoUserProjectLinkEntity link = allowedLink(user.getId(), project);
        if (link == null) link = createLink(user.getId(), projectId);
        String token = UUID.randomUUID().toString();
        JSONObject grant = JSONObject.of("session", loginUser.token(), "openId", link.getId());
        redisTemplate.opsForValue().set(TOKEN_KEY.formatted(projectId, token), grant.toJSONString(), SESSION_TTL);
        return new SsoUser(link.getId(), user.getNickname(), token);
    }

    /** 校验用户在当前项目是否可用；任一环节缺失或被禁用都拒绝。 */
    private void checkUserProject(long userid, long projectId) {
        SsoProjectEntity project = findProject(projectId);
        if (project == null) throw new BusinessException(404, "项目不存在");
        if (!project.getEnabled()) throw new BusinessException(403, "项目已禁用");

        SsoUserEntity user = findUser(userid);
        if (user == null) throw new BusinessException(404, "用户不存在");
        if (!user.getEnabled()) throw new BusinessException(403, "用户已禁用");

        SsoUserProjectLinkEntity link = findLink(userid, projectId);
        if (link == null || !link.getEnabled()) throw new BusinessException(403, "用户无权登录此项目");
    }

    private static String stripFragment(String uri) {
        int hash = uri.indexOf('#');
        return hash < 0 ? uri : uri.substring(0, hash);
    }

    private SsoProjectEntity findProject(String appKey) {
        return cached(CACHE_PROJECT_KEY.formatted(appKey), SsoProjectEntity.class,
                () -> ssoProjectMapper.lambdaQuery().eq(SsoProjectEntity::getAppKey, appKey).one());
    }

    private SsoProjectEntity findProject(long projectId) {
        return cached(CACHE_PROJECT_ID_KEY.formatted(projectId), SsoProjectEntity.class,
                () -> ssoProjectMapper.selectById(projectId));
    }

    private SsoUserEntity findUser(String username) {
        return cached(CACHE_USERNAME_KEY.formatted(username), SsoUserEntity.class,
                () -> ssoUserMapper.lambdaQuery().eq(SsoUserEntity::getUsername, username).one());
    }

    private SsoUserEntity findUser(Long userId) {
        return cached(CACHE_USER_KEY.formatted(userId), SsoUserEntity.class,
                () -> ssoUserMapper.selectById(userId));
    }

    private SsoUserProjectLinkEntity findLink(Long userId, Long projectId) {
        return cached(CACHE_LINK_KEY.formatted(userId, projectId), SsoUserProjectLinkEntity.class,
                () -> ssoUserProjectLinkMapper.find(userId, projectId));
    }

    /** 读 Redis 缓存：命中直接返回，未命中回源并写入 1 秒，空结果用占位值缓存。 */
    private <V> V cached(String key, Class<V> type, Supplier<V> loader) {
        String value = redisTemplate.opsForValue().get(key);
        if (value != null) return CACHE_NULL.equals(value) ? null : JSON.parseObject(value, type);
        V loaded = loader.get();
        redisTemplate.opsForValue().set(key, loaded == null ? CACHE_NULL : JSON.toJSONString(loaded), CACHE_TTL);
        return loaded;
    }

    private SsoProjectEntity verifyProject(String appKey, String appSecret) {
        SsoProjectEntity project = findProject(appKey);
        if (project == null) throw new BusinessException(404, "项目不存在");
        if (!Objects.equals(project.getAppSecret(), appSecret)) {
            throw new BusinessException(401, "项目凭证无效");
        }
        return project;
    }

    public SsoUserProjectLinkEntity allowedLink(Long userId, SsoProjectEntity project) {
        SsoUserProjectLinkEntity link = findLink(userId, project.getId());
        boolean allowed = link == null ? project.getDefaultAllowLogin() : link.getEnabled();
        if (!allowed) {
            throw new BusinessException(403, "用户无权登录此项目");
        }
        return link;
    }

    private SsoUserProjectLinkEntity createLink(Long userId, Long projectId) {
        SsoUserProjectLinkEntity link = new SsoUserProjectLinkEntity();
        link.setUserId(userId);
        link.setProjectId(projectId);
        link.setEnabled(true);
        link.setCreateUid(userId);
        try {
            ssoUserProjectLinkMapper.insert(link);
            return link;
        } catch (DuplicateKeyException e) {
            // 并发首次登录时复用唯一索引对应的记录，不能覆盖管理员的禁用设置。
            link = ssoUserProjectLinkMapper.find(userId, projectId);
            if (link == null) throw e;
            if (!link.getEnabled()) throw new BusinessException(403, "用户无权登录此项目");
            return link;
        }
    }

    public SsoUserEntity currentUser(String session) {
        if (session == null) return null;
        LoginUser loginUser = findLoginUser(session);
        if (loginUser == null) return null;
        SsoUserEntity user = findUser(loginUser.userid());
        return user != null && user.getEnabled() ? user : null;
    }

    public void setLoginUser(Long userid, HttpServletRequest request, HttpServletResponse response) {
        LoginUser loginUser = new LoginUser(userid, UUID.randomUUID().toString());
        // 仅账号密码登录时替换当前会话，同一会话下的项目换票互不影响。
        String previous = redisTemplate.opsForValue().setGet(USER_SESSION_KEY.formatted(userid),
                loginUserJson(loginUser), SESSION_TTL);
        LoginUser old = parseLoginUser(previous);
        if (old != null) redisTemplate.delete(SESSION_KEY.formatted(old.token()));
        redisTemplate.opsForValue().set(SESSION_KEY.formatted(loginUser.token()), userid.toString(), SESSION_TTL);

        Cookie cookie = new Cookie(SsoController.SESSION_COOKIE, loginUser.token());
        cookie.setPath(request.getContextPath() + "/sso");
        cookie.setHttpOnly(true);
        cookie.setAttribute("SameSite", "Lax");
        cookie.setSecure(request.isSecure());
        cookie.setMaxAge((int) SESSION_TTL.toSeconds());
        response.addCookie(cookie);
    }

    public LoginUser getLoginUser(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;
        String token = null;
        for (Cookie cookie : cookies) {
            if (SsoController.SESSION_COOKIE.equals(cookie.getName())) {
                token = cookie.getValue();
                break;
            }
        }
        if (token == null) return null;
        LoginUser loginUser = findLoginUser(token);
        if (loginUser == null) {
            redisTemplate.delete(SESSION_KEY.formatted(token));
            return null;
        }
        return loginUser;
    }

    /** 会话 token 必须与用户当前登记的 token 一致，旧会话在重新登录后立即失效。 */
    private LoginUser findLoginUser(String token) {
        String userId = redisTemplate.opsForValue().get(SESSION_KEY.formatted(token));
        if (userId == null) return null;
        LoginUser latest = parseLoginUser(redisTemplate.opsForValue().get(USER_SESSION_KEY.formatted(userId)));
        return latest != null && token.equals(latest.token()) ? latest : null;
    }

    private static String loginUserJson(LoginUser loginUser) {
        return JSONObject.of("userid", loginUser.userid(), "token", loginUser.token()).toJSONString();
    }

    private static LoginUser parseLoginUser(String value) {
        if (value == null || !value.startsWith("{")) return null;
        JSONObject json = JSONObject.parseObject(value);
        Long userid = json.getLong("userid");
        String token = json.getString("token");
        return userid == null || token == null ? null : new LoginUser(userid, token);
    }

    public record LoginUser(Long userid, String token) {}





    public boolean check(String appKey, String appSecret, Long openId, String token) {
        SsoProjectEntity project = verifyProject(appKey, appSecret);
        if (!project.getEnabled()) return false;
        Long projectId = project.getId();
        String value = redisTemplate.opsForValue().get(TOKEN_KEY.formatted(projectId, token));
        if (value == null) return false;
        JSONObject grant = JSONObject.parseObject(value);
        if (!Objects.equals(openId, grant.getLong("openId"))) return false;
        SsoUserEntity user = currentUser(grant.getString("session"));
        if (user == null) return false;
        SsoUserProjectLinkEntity link = findLink(user.getId(), projectId);
        return link != null && link.getEnabled() && link.getId().equals(openId);
    }

    public void logout(HttpServletRequest request, HttpServletResponse response) {
        LoginUser loginUser = getLoginUser(request);
        if (loginUser != null) {
            redisTemplate.delete(USER_SESSION_KEY.formatted(loginUser.userid()));
            redisTemplate.delete(SESSION_KEY.formatted(loginUser.token()));
        }
        // 一并清掉浏览器里的会话 Cookie，否则地址栏退出后看起来仍然「已登录」。
        Cookie cookie = new Cookie(SsoController.SESSION_COOKIE, "");
        cookie.setPath(request.getContextPath() + "/sso");
        cookie.setHttpOnly(true);
        cookie.setAttribute("SameSite", "Lax");
        cookie.setSecure(request.isSecure());
        cookie.setMaxAge(0);
        response.addCookie(cookie);
    }
}
