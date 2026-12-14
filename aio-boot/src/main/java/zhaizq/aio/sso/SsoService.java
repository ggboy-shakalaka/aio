package zhaizq.aio.sso;

import com.alibaba.fastjson2.JSONObject;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import zhaizq.aio.common.BusinessException;
import zhaizq.aio.new_common.utils.SystemAssert;
import zhaizq.aio.sso.entity.SsoProjectEntity;
import zhaizq.aio.sso.entity.SsoUserEntity;
import zhaizq.aio.sso.entity.SsoUserProjectLinkEntity;
import zhaizq.aio.sso.mapper.SsoProjectMapper;
import zhaizq.aio.sso.mapper.SsoUserMapper;
import zhaizq.aio.sso.mapper.SsoUserProjectLinkMapper;
import zhaizq.aio.sso.sdk.SsoUser;

import java.net.URLEncoder;
import java.time.Duration;
import java.util.Objects;
import java.util.UUID;

import static java.nio.charset.StandardCharsets.UTF_8;

@Service
@RequiredArgsConstructor
public class SsoService {
    static final Duration SESSION_TTL = Duration.ofDays(7);
    private static final String SESSION_KEY = "SSO:SESSION:%s";
    private static final String USER_SESSION_KEY = "SSO:USER_SESSION:%s";
    private static final String TICKET_KEY = "SSO:TICKET:%s:%s:%s";
    private static final String TOKEN_KEY = "SSO:PROJECT_TOKEN:%s:%s";

    private final SsoProjectMapper projects;
    private final SsoUserMapper users;
    private final SsoUserProjectLinkMapper links;
    private final StringRedisTemplate redis;

    public String login(String username, String password) {
        SsoUserEntity user = users.lambdaQuery().eq(SsoUserEntity::getUsername, username).one();
        // 仅用于本地 Demo，直接比较明文密码。
        if (user == null || !user.getPassword().equals(password)) {
            throw new BusinessException(401, "用户名或密码错误");
        }
        if (!user.getEnabled()) throw new BusinessException(403, "用户已禁用");
        String session = UUID.randomUUID().toString();
        redis.opsForValue().set(SESSION_KEY.formatted(session), user.getId().toString(), SESSION_TTL);
        // 仅账号密码登录时替换当前会话，同一会话下的项目换票互不影响。
        String oldSession = redis.opsForValue().setGet(USER_SESSION_KEY.formatted(user.getId()), session, SESSION_TTL);
        if (oldSession != null) redis.delete(SESSION_KEY.formatted(oldSession));
        return session;
    }

    public SsoUserEntity currentUser(String session) {
        String userId = redis.opsForValue().get(SESSION_KEY.formatted(session));
        if (userId == null) return null;
        String latest = redis.opsForValue().get(USER_SESSION_KEY.formatted(userId));
        if (latest != null && !latest.equals(session)) return null;
        SsoUserEntity user = users.selectById(Long.valueOf(userId));
        return user != null && user.getEnabled() ? user : null;
    }

    /** 未登录时返回 null，已登录时直接使用本次请求的回调地址。 */
    public String authorize(String appKey, String redirectUri, String sid, String session) {
        SsoProjectEntity project = findProject(appKey);
        if (!project.getEnabled()) throw new BusinessException(403, "项目已禁用");
        SsoUserEntity user = currentUser(session);
        if (user == null) return null;
        allowedLink(user.getId(), project);
        String ticket = UUID.randomUUID().toString();
        redis.opsForValue().set(TICKET_KEY.formatted(project.getId(), sid, ticket), session, Duration.ofSeconds(60));
        // 查询参数放在片段之前，保留回调地址原有的查询串和路由。
        int hash = redirectUri.indexOf('#');
        String base = hash < 0 ? redirectUri : redirectUri.substring(0, hash);
        String fragment = hash < 0 ? "" : redirectUri.substring(hash);
        return base + (base.contains("?") ? "&" : "?") + "ticket=" + ticket + "&sid=" + URLEncoder.encode(sid, UTF_8) + fragment;
    }

    private SsoProjectEntity findProject(String appKey) {
        SsoProjectEntity project = projects.lambdaQuery().eq(SsoProjectEntity::getAppKey, appKey).one();
        SystemAssert.isNotNull(project, "项目不存在");
        return project;
    }

    private SsoProjectEntity verifyProject(String appKey, String appSecret) {
        SsoProjectEntity project = findProject(appKey);
        if (!project.getAppSecret().equals(appSecret)) {
            throw new BusinessException(401, "项目凭证无效");
        }
        return project;
    }

    private SsoUserProjectLinkEntity allowedLink(Long userId, SsoProjectEntity project) {
        SsoUserProjectLinkEntity link = links.find(userId, project.getId());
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
            links.insert(link);
            return link;
        } catch (DuplicateKeyException e) {
            // 并发首次登录时复用唯一索引对应的记录，不能覆盖管理员的禁用设置。
            link = links.find(userId, projectId);
            if (link == null) throw e;
            if (!link.getEnabled()) throw new BusinessException(403, "用户无权登录此项目");
            return link;
        }
    }



    public SsoUser ticket(String appKey, String appSecret, String ticket, String sid) {
        SsoProjectEntity project = verifyProject(appKey, appSecret);
        if (!project.getEnabled()) throw new BusinessException(403, "项目已禁用");
        Long projectId = project.getId();
        String session = redis.opsForValue().getAndDelete(TICKET_KEY.formatted(projectId, sid, ticket));
        SsoUserEntity user = currentUser(session);
        if (user == null) throw new BusinessException(401, "票据或会话无效，请重新登录");

        SsoUserProjectLinkEntity link = allowedLink(user.getId(), project);
        if (link == null) link = createLink(user.getId(), projectId);
        String token = UUID.randomUUID().toString();
        JSONObject grant = JSONObject.of("session", session, "openId", link.getId());
        redis.opsForValue().set(TOKEN_KEY.formatted(projectId, token), grant.toJSONString(), SESSION_TTL);
        return new SsoUser(link.getId(), user.getNickname(), token);
    }

    public boolean check(String appKey, String appSecret, Long openId, String token) {
        /*
        只传入projectAppKey、projectOpenid、projectToken
        通过缓存projectAppKey获取projectInfo
        判断项目是否启用
        通过缓存projectOpenid获取userProjectLinkInfo
        判断用户是否启用
        通过缓存projectid和openid获取项目userLoginInfo
        通过缓存userid获取userinfo
        判断用户是否启用
        判断token是否一致


         */

        SsoProjectEntity project = verifyProject(appKey, appSecret);
        if (!project.getEnabled()) return false;
        Long projectId = project.getId();
        String value = redis.opsForValue().get(TOKEN_KEY.formatted(projectId, token));
        if (value == null) return false;
        JSONObject grant = JSONObject.parseObject(value);
        if (!Objects.equals(openId, grant.getLong("openId"))) return false;
        SsoUserEntity user = currentUser(grant.getString("session"));
        if (user == null) return false;
        SsoUserProjectLinkEntity link = links.find(user.getId(), projectId);
        return link != null && link.getEnabled() && link.getId().equals(openId);
    }

    public void logout(String appKey, String appSecret, String token) {
        SsoProjectEntity project = verifyProject(appKey, appSecret);
        String key = TOKEN_KEY.formatted(project.getId(), token);
        String value = redis.opsForValue().get(key);
        if (value == null) return;
        String session = JSONObject.parseObject(value).getString("session");
        redis.delete(SESSION_KEY.formatted(session));
        redis.delete(key);
    }
}
