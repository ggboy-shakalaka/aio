package zhaizq.aio.sso;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/sso")
public class SsoController {
    /*
        sequenceDiagram
            participant A as 浏览器
            participant B as 服务端
            participant C as SSO

            A->>B: 发起请求
            B-->>A: 响应业务码401未登录
            A->>B: 顶层导航 http://xxx.com/sso/auth?redrict=/callback
            B->B: 生成随机，sso_tx_id=UUID，sid=digest(sso_tx_id)
            B-->>A: set-cookie：sso_tx_{sid}={sso_tx_id}，302重定向 http://sso.com/auth?redrict=http://xxx.com/callback&sid={sid}
            A->>C: 跟随重定向
            C->>C: 若未登录则登录页登录，获取当前登录用户生成ticket
            C-->>A: 重定向 http://xxx.com/callback?ticket={ticket}&sid={sid}
            A->>B: 请求落地登录状态 http://xxx.com/sso/ticket?ticket={ticket}&sid={sid}
            B->>B: 校验Cookie，sso_tx_id = cookie.get('sso_tx_{sid}'); {sid} ==? digest(sso_tx_id);
            B->>C: 获取登录token和账号信息 http://sso.com/ticket?ticket={ticket}&sid={sid}
            C-->>B: 校验事务ID、票据是否一致，获取票据用户，返回用户唯一标识
            B-->>A: 获取用户唯一标识，进行登录，返回登录信息
            A-->>A: 存储登录信息并重定向到业务系统
            A->>B: 退出业务系统 http://xxx.com/sso/logout
            B->>B: 退出业务系统
            B->>C: 退出sso http://sso.com/logout
            C-->>B: 退出成功
            B-->>A: 退出成功
     */
}
