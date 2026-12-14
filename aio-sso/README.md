# aio-sso 接入

仅供本地 Demo。服务端直接比较明文密码和项目凭证。浏览器授权只传 `appKey`，换票、校验和退出由业务服务通过 JSON 提交 `appKey` 和 `appSecret`。请勿将 `appSecret` 放在浏览器或 URL 中。

SDK 适用于 Java 21、Jakarta Servlet 6 及以上的业务服务，不注册 Controller 或拦截器。业务服务自行定义路由和本地会话。

## 初始化认证服务

`aio-boot` 使用 MySQL 的 [schema.sql](../aio-boot/src/main/resources/schema.sql) 和 Redis（换票使用 GETDEL，需 Redis 6.2 及以上）。首次接入需准备以下数据。

- `sso_user` 填写用户名、明文密码和昵称。仅限本地 Demo，请使用虚构账号。已有密码哈希不会自动转换，需为演示账号重新设置明文密码。
- `sso_project` 填写名称、唯一的 `app_key` 和对应的 `app_secret`，两者都区分大小写。`redirect_uris` 为允许的回调地址 JSON 数组，按完整地址精确匹配并忽略 `#` 片段；为空时拒绝授权请求并返回业务码 403，避免被用作开放重定向。
- `default_allow_login` 默认关闭。关闭时需预先写入 `sso_user_project_link(user_id, project_id)`。开启时允许在首次换票时自动建立关联。已有关联的 `enabled` 优先，禁用用户或项目则始终拒绝。关联主键即 `openId`，停用请更新 `enabled`，删除重建会更换身份。
- 用户、项目和用户项目关联使用 1 秒 Redis 读缓存，停用、改密或调整回调地址最迟 1 秒生效；多实例共享同一份缓存。

登录页由接入方提供。设置 `SSO_LOGIN_URL` 指向认证服务同源的登录页，例如 `/login`。未登录时，授权入口会附加 `returnUrl`，页面应只接受本站授权路径，登录成功后导航回该地址。未配置登录页时，未登录请求返回业务码 401，登录后重新访问原授权地址即可。

已有项目表且尚无 `app_key`、`app_secret` 两列时，先执行一次以下 MySQL 升级脚本。它为各项目生成独立的凭证，保留原项目主键和用户关联。接入时从数据库读取对应项目的两列配置 SDK。全新建表可直接跳到演示数据。

```sql
ALTER TABLE sso_project
    ADD COLUMN app_key VARCHAR(128) COLLATE utf8mb4_bin,
    ADD COLUMN app_secret VARCHAR(255);
UPDATE sso_project
SET app_key = CONCAT('app-', id), app_secret = HEX(RANDOM_BYTES(32))
WHERE app_key IS NULL AND app_secret IS NULL;
ALTER TABLE sso_project
    MODIFY app_key VARCHAR(128) COLLATE utf8mb4_bin NOT NULL,
    MODIFY app_secret VARCHAR(255) NOT NULL,
    ADD UNIQUE KEY uk_sso_project_app_key (app_key);
```

本地演示数据示例。更早的表若仍有必填的 `secret` 列，先将该列改为可空。已存在的项目需在 `redirect_uris` 中补充允许的回调地址，否则 `/sso/auth` 会以业务码 403 拒绝授权。

```sql
INSERT INTO sso_user (username, password, nickname) VALUES ('demo', 'demo123', '演示用户');
INSERT INTO sso_project (name, app_key, app_secret, redirect_uris, default_allow_login)
VALUES ('演示项目', 'demo-app', 'demo-secret', JSON_ARRAY('http://127.0.0.1:8080/callback'), 1);
```

## 本地多端口联调

`aio-boot` 自带登录页 `aio-boot/src/main/resources/static/sso-login.html` 和联调测试页 `static/sso-test.html`，都不需要登录即可访问。用 `start-multi-port.ps1` 让一个进程同时监听多个端口：

```powershell
./start-multi-port.ps1
# 若提示禁止运行脚本：
# powershell -ExecutionPolicy Bypass -File .\start-multi-port.ps1
# 等价于
java -jar aio-boot/target/aio-boot-0.0.1-SNAPSHOT.jar `
  --server.port=8888 `
  --aio.server.additional-ports=8889 `
  --aio.sso.login-url=/sso-login.html
```

`aio.server.additional-ports` 由 `MultiPortConfig` 追加 Tomcat Connector，多个端口共享同一个 Spring 上下文；SSO 会话仍存放在 Redis，因此跨端口共用。项目 `redirect_uris` 需要登记每个要访问的端口：

```sql
INSERT INTO sso_user (username, password, nickname) VALUES ('demo', 'demo123', '演示用户');
INSERT INTO sso_project (name, app_key, app_secret, redirect_uris, enabled, default_allow_login)
VALUES ('演示项目', 'demo-app', 'demo-secret',
        JSON_ARRAY('http://127.0.0.1:8888/sso-test.html',
                   'http://127.0.0.1:8889/sso-test.html'), 1, 1);
```

打开 `http://127.0.0.1:8889/sso-test.html`，SSO 服务地址填 `http://127.0.0.1:8888`，依次点击登录、授权、换票、校验、退出。Cookie `AIO_SSO` 不区分端口，登录一次两个端口都能直接授权；退出项目会让中心会话失效。票据 60 秒内只能换一次，刷新回调页后重新授权即可。

`sso-login.html` 用于 `/sso/auth` 未登录时的登录：接收 `appKey`、`sid`、`redirectUri`（或同源 `returnUrl`），调用 `/sso/login` 成功后自动回到 `/sso/auth`，再由 SSO 签发 ticket。`sso-test.html` 保留为逐接口调试台。

`sso-console.html` 是联调台：左侧列出 8888 / 8889 / 8890 三个端口的业务页 tab，右侧用 iframe 加载对应端口，便于观察一次登录能否跨端口授权、退出是否联动。端口列表可用 `?ports=8888,8889` 覆盖；每个端口都要把 `http://127.0.0.1:<port>/sso-callback.html` 登记到项目 `redirect_uris`。三个端口启动示例：

```powershell
./start-multi-port.ps1 -AdditionalPorts 8889,8890
```

## 引入客户端

将父 POM 和 `aio-sso` 发布到业务服务可访问的 Maven 仓库。单机开发可在项目根目录执行 `mvn -pl aio-sso -am -Dmaven.test.skip=true install`。

```xml
<dependency>
    <groupId>zhaizq</groupId>
    <artifactId>aio-sso</artifactId>
    <version>0.0.1-SNAPSHOT</version>
</dependency>
```

```java
import zhaizq.aio.sso.sdk.SsoClient;
import zhaizq.aio.sso.sdk.SsoConfig;
import zhaizq.aio.sso.sdk.SsoUser;

// 每个项目复用一个客户端，以下凭证对应上面的本地演示数据
SsoClient client = new SsoClient(new SsoConfig("http://127.0.0.1:8888", "demo-app", "demo-secret"));
```

1. 业务服务在浏览器顶层导航请求中调用 `client.auth("http://127.0.0.1:8080/callback", response)`，然后结束响应。SDK 写入 10 分钟的事务 Cookie 并返回 302。
2. 回调携带 `ticket` 和 `sid`。业务服务从回调请求中取出两者，调用 `SsoUser user = client.ticket(ticket, sid, request, response);`。发起登录和换票的业务请求须能携带同一主机的事务 Cookie。票据有效期 60 秒，仅能消费一次，失败后重新发起授权。
3. 用 `user.getOpenId()` 关联业务账号，`user.getNickname()` 作为展示名。建立业务会话时将 `user.getToken()` 存在服务端。不要将整个 `SsoUser` 返回给浏览器。
4. 调用 `client.check(user.getOpenId(), user.getToken())`。SDK 自动传入项目凭证。缺少 openId、身份不匹配、会话过期或授权被禁用时返回 false。项目凭证错误时抛出业务码为 401 的 `SsoException`。
5. 退出时先取出 Token 并清除本地会话，再调用 `client.logout(token)`。对应的 SSO 浏览器会话失效，其他项目下次 check 会返回 false。业务系统自行处理本地会话，不接收主动下线通知。

同一账号再次使用密码登录成功后，旧 SSO 会话失效，旧会话的项目 Token 在下次 `check` 时返回 false。使用同一 SSO 会话进入其他项目不会挤掉已登录的项目。

## 服务端接口

请求示例见 [sso.http](../api-doc/sso.http)。JSON 响应使用 `code`、`data`、`msg`，成功业务码为 200。

| 方法及地址 | 调用方 | 说明 |
| --- | --- | --- |
| POST /sso/login | 登录页 | JSON 提交 username 和 password，服务端直接比较明文密码，成功后设置 7 天的 AIO_SSO Cookie |
| GET /sso/info | 登录页 | 返回 username、nickname |
| GET /sso/auth | 浏览器 | 参数 appKey、redirectUri、sid，redirectUri 须与项目登记的 redirect_uris 一致，成功后重定向并附加 ticket 和 sid |
| GET /sso/logout | 浏览器 | 注销中心会话并清除 AIO_SSO Cookie；redirect 可选，缺省回登录页并带 logout=1 |
| POST /openapi/sso/ticket | SDK | 校验事务并换取 openId、nickname、token |
| POST /openapi/sso/check | SDK | 校验项目凭证、中心会话和用户授权 |
| POST /openapi/sso/logout | SDK | 注销凭证对应的中心会话 |

后三个接口的 JSON 都包含 `appKey` 和 `appSecret`。换票另传 `ticket`、`sid`，校验另传 `openId`、`token`，退出另传 `token`。
