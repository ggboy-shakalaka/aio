# aio-sso 接入

仅供本地 Demo。服务端直接比较明文密码和项目凭证。浏览器授权只需提供项目的 `appKey`，换票由业务服务通过 JSON 提交 `appKey` 和 `appSecret`。请勿将 `appSecret` 放在浏览器或 URL 中。

SDK 适用于 Java 21、Jakarta Servlet 6 及以上的业务服务，不注册 Controller 或拦截器。业务服务自行定义路由和本地会话。

## 初始化认证服务

`aio-boot` 使用 MySQL 的 [schema.sql](../aio-boot/src/main/resources/schema.sql) 和 Redis（换票使用 GETDEL，需 Redis 6.2 及以上）。首次接入需准备以下数据。

- `sso_user` 填写用户名、明文密码和昵称。仅限本地 Demo，请使用虚构账号。已有密码哈希不会自动转换，需为演示账号重新设置明文密码。
- `sso_project` 填写名称、唯一的 `app_key` 和对应的 `app_secret`，两者都区分大小写。`redirect_uris` 为允许的回调地址 JSON 数组，按完整地址精确匹配并忽略 `#` 片段；为空时拒绝授权请求并返回业务码 403，避免被用作开放重定向。
- 只有启用的用户和项目才能完成授权和换票。首次换票时自动创建 `sso_user_project_link`，后续按 `(user_id, project_id)` 复用关联主键作为 `openId`。业务系统根据 `openId` 决定准入，删除关联会导致下次换票生成新身份。
- 用户、项目和用户项目关联直接查询 MySQL。Redis 保存登录会话和一次性票据。

登录页由接入方提供。设置 `SSO_LOGIN_URL` 指向认证服务同源的登录页，例如 `/sso-login.html`。未登录时，授权入口会附加 `appKey`、`sid` 和 `redirectUri`，登录成功后携带这三个参数返回本站 `/sso/auth`。登录页配置置空时，未登录请求返回业务码 401。

旧库升级前，先把需要保留的用户准入限制移到业务系统。停止旧版服务后，仅对仍存在的旧列执行以下语句。关联记录及其主键保持不变。Redis 中的用户会话索引和票据改为直接保存会话标识，旧版中心会话需要重新登录，未换取的旧票据需要重新申请。

```sql
ALTER TABLE sso_user_project_link DROP COLUMN enabled;
ALTER TABLE sso_project DROP COLUMN default_allow_login;
```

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
INSERT INTO sso_project (name, app_key, app_secret, redirect_uris)
VALUES ('演示项目', 'demo-app', 'demo-secret',
        JSON_ARRAY('http://127.0.0.1:8888/sso-callback.html',
                   'http://localhost:8888/sso-callback.html'));
```

## 本地单端口联调

启动 `aio-boot` 后打开 [业务系统 A](http://127.0.0.1:8888/sso-console.html) 或 [业务系统 B](http://localhost:8888/sso-console.html)。服务只监听 8888。两个入口共用同一个进程和 `demo-app`，浏览器按主机名分别保存业务 Cookie `X-Token`。认证中心统一使用 `http://127.0.0.1:8888`。

当前演示的业务登录只将 `openId = 101` 映射到 `system_user.id = 1`。请确认业务用户存在。全新演示库可在首次换票前为演示账号预留该身份。已有映射请保留原主键，按实际 `openId` 配置业务端。

```sql
INSERT INTO sso_user_project_link (id, user_id, project_id)
SELECT 101, u.id, p.id FROM sso_user u CROSS JOIN sso_project p
WHERE u.username = 'demo' AND p.app_key = 'demo-app';
```

1. 先打开业务系统 A。右侧 `sso-client.html` 读取业务会话，未登录时通过 `/sso/biz/auth` 发起授权。中心需要密码时显示 `sso-login.html`。
2. 登录后，`sso-callback.html` 通过 `/sso/biz/ticket` 完成换票，确认会话后返回展示页。校验台默认勾选“每步等待 3 秒”。取消勾选会结束当前倒计时并跳过后续弹窗，切换入口时保留选择。
3. 切换到业务系统 B。首次进入时，B 应通过认证中心跳过密码输入并单独换票。已有业务会话时可点击“验证免登录”再次授权。
4. 在 B 点击“退出登录”。B 的业务会话和中心会话会被清理。切回 A 仍可读取 A 的业务会话，此时点击“验证免登录”应要求重新输入密码。

切换入口、授权、回调和退出都在右侧 iframe 内完成。请从同一个校验台切换 A、B，外层地址保持不变。

`local` 配置下，`SsoConsoleCookieFilter` 为本机 iframe 的业务会话、登录事务和中心会话设置带 `AIO_FRAME_` 前缀的分区 Cookie。请使用支持 [分区 Cookie](https://developer.mozilla.org/zh-CN/docs/Web/HTTP/Reference/Headers/Set-Cookie#partitioned) 的浏览器。切换校验台本身的主机名会使用另一组分区。直接打开业务页面仍使用原有 Cookie，首次进入校验台需要单独登录。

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

1. 业务服务在浏览器顶层导航请求中调用 `client.auth("http://localhost:8888/sso-callback.html", response)`，然后结束响应。SDK 写入 10 分钟的事务 Cookie 并返回 302。
2. 回调携带 `ticket` 和 `sid`。业务服务从回调请求中取出两者，调用 `SsoUser user = client.ticket(ticket, sid, request, response);`。发起登录和换票的业务请求须能携带同一主机的事务 Cookie。票据有效期 60 秒，仅能消费一次，失败后重新发起授权。
3. 用 `user.getOpenId()` 关联业务账号，`user.getNickname()` 作为展示名。业务系统自行建立并校验本地会话。
4. 退出时先清除本地会话，再让浏览器访问认证中心的 `GET /sso/logout`，由认证中心根据 Cookie 注销 SSO 会话。其他业务系统已建立的本地会话仍由各自维护。

同一账号再次使用密码登录成功后，旧 SSO 会话失效。使用现有 SSO 会话进入其他项目时，换票不会替换中心会话。

## 服务端接口

请求示例见 [sso.http](../api-doc/sso.http)。JSON 响应使用 `code`、`data`、`msg`，成功业务码为 200。

| 方法及地址 | 调用方 | 说明 |
| --- | --- | --- |
| POST /sso/login | 登录页 | JSON 提交 username 和 password，服务端直接比较明文密码，成功后设置 7 天的 SSO_TOKEN Cookie |
| GET /sso/auth | 浏览器 | 参数 appKey、redirectUri、sid，redirectUri 须与项目登记的 redirect_uris 一致，成功后重定向并附加 ticket 和 sid |
| GET /sso/logout | 浏览器 | 注销中心会话并清除 SSO_TOKEN Cookie；redirect 可选，缺省回登录页并带 logout=1 |
| POST /sso/checkTicket | SDK | JSON 提交 appKey、appSecret、ticket、sid，成功后返回 openId、nickname |
