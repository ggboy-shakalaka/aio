/**
 * 业务前端接入 aio-sso 的流程封装（原生 ES Module，无构建依赖）。
 *
 * 服务端对应的三个环节（见 aio-sso 的 SsoClient）：
 *   GET  /sso/bs/auth?redirect=业务回调地址
 *        业务服务端生成 sso_tx_id 与 sid，写 HttpOnly 事务 Cookie 后 302 到 SSO 的 /sso/auth。
 *   GET  /sso/bs/ticket?ticket=&sid=
 *        业务服务端校验事务 Cookie 与票据，调用 SSO /openapi/sso/ticket 换票并落地本地会话。
 *   GET  /sso/logout?redirect=业务页面
 *        SSO 中心注销会话并清 Cookie；redirect 可省略，缺省回登录页。
 *
 * 迁移到 React/Vue 时可直接复用本文件，只需替换页面里的 DOM 渲染。
 */

export const ENDPOINTS = {
  /** 业务登录态探针：未登录时返回匿名用户（id 为空），也可换成返回 401 的接口。 */
  session: '/system/user/info',
  /** 业务服务端授权入口，参数为 redirect。 */
  auth: '/sso/bs/auth',
  /** 业务服务端回调换票入口。 */
  ticket: '/sso/bs/ticket',
  /** 业务会话退出。 */
  logout: '/system/user/logout',
  /** SSO 中心会话退出，参数为 redirect。 */
  ssoLogout: '/sso/logout',
  /** 票据落地页，须登记到项目 redirect_uris。 */
  callback: '/sso-callback.html',
  /** 业务首页。 */
  home: '/sso-client.html'
};

const RETURN_KEY = 'aio.sso.returnTo';
const ATTEMPT_KEY = 'aio.sso.attemptAt';
const REQUEST_TIMEOUT = 8000;

export class SsoFlowError extends Error {
  constructor(message, detail) {
    super(message);
    this.name = 'SsoFlowError';
    this.detail = detail;
  }
}

/** 统一请求：带 Cookie、禁止缓存、8 秒超时，返回解析后的 JSON 体。 */
export async function call(path, init = {}) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), REQUEST_TIMEOUT);
  try {
    const response = await fetch(path, {
      credentials: 'same-origin',
      cache: 'no-store',
      ...init,
      signal: controller.signal,
      headers: { Accept: 'application/json', ...(init.headers || {}) }
    });
    const raw = await response.text();
    let body = null;
    try {
      body = raw ? JSON.parse(raw) : null;
    } catch {
      body = raw;
    }
    return { status: response.status, ok: response.ok, body };
  } catch (error) {
    if (error.name === 'AbortError') throw new SsoFlowError('请求超时：' + path);
    throw new SsoFlowError('网络异常：' + path, error);
  } finally {
    clearTimeout(timer);
  }
}

/**
 * 读取业务登录态。
 * 以 HTTP 401 或业务码 401 判定未登录；本 Demo 的 /system/user/info 对未登录请求返回匿名用户，
 * 因此 id 为空同样视为未登录。
 */
export async function sessionUser() {
  const { status, body } = await call(ENDPOINTS.session);
  if (status === 401) return null;
  if (status !== 200) throw new SsoFlowError('业务会话查询失败：HTTP ' + status);
  if (!body || typeof body !== 'object') throw new SsoFlowError('业务会话响应不是 JSON');
  if (body.code === 401) return null;
  if (body.code !== 200) throw new SsoFlowError(body.msg || '业务码 ' + body.code);
  return body.data && body.data.id != null ? body.data : null;
}

/** 顶层导航到业务授权入口，事务 Cookie 必须由服务端写入，前端不参与。 */
export function beginLogin(returnTo = location.href) {
  const back = localPath(returnTo) || ENDPOINTS.home;
  try {
    sessionStorage.setItem(RETURN_KEY, back);
    sessionStorage.setItem(ATTEMPT_KEY, String(Date.now()));
  } catch {
    /* 隐私模式下忽略，退化为回首页 */
  }
  const callback = location.origin + ENDPOINTS.callback;
  location.assign(ENDPOINTS.auth + '?redirect=' + encodeURIComponent(callback));
}

/** 票据只能换一次且 60 秒内有效，失败后必须重新走 beginLogin。 */
export async function exchangeTicket(ticket, sid) {
  const query = new URLSearchParams({ ticket, sid });
  const { status, body } = await call(ENDPOINTS.ticket + '?' + query);
  if (status === 401) {
    throw new SsoFlowError((body && body.msg) || '登录事务已过期或与当前浏览器不匹配');
  }
  if (status !== 200) throw new SsoFlowError('换票失败：HTTP ' + status);
  if (!body || typeof body !== 'object') throw new SsoFlowError('换票响应不是 JSON');
  if (body.code !== 200) throw new SsoFlowError(body.msg || '换票失败：业务码 ' + body.code);
  return body;
}

/** 先清业务会话，再跳 SSO 中心退出，最后回业务首页并停在已退出状态。 */
export async function logout() {
  try {
    await call(ENDPOINTS.logout, { method: 'POST' });
  } catch (error) {
    console.warn('业务会话清理失败，继续退出 SSO', error);
  }
  clearAttempt();
  const back = ENDPOINTS.home + '?logout=1';
  location.assign(ENDPOINTS.ssoLogout + '?redirect=' + encodeURIComponent(location.origin + back));
}

/** 只接受同源地址，避免把回跳目标变成开放重定向。 */
export function localPath(target) {
  if (!target) return null;
  try {
    const url = new URL(target, location.origin);
    if (url.origin !== location.origin) return null;
    return url.pathname + url.search + url.hash;
  } catch {
    return null;
  }
}

/** 防止业务会话没建立时在两个地址之间反复重定向。 */
export function attemptedRecently(milliseconds = 20000) {
  try {
    const value = Number(sessionStorage.getItem(ATTEMPT_KEY) || 0);
    return value > 0 && Date.now() - value < milliseconds;
  } catch {
    return false;
  }
}

export function consumeReturn() {
  try {
    const value = localPath(sessionStorage.getItem(RETURN_KEY));
    sessionStorage.removeItem(RETURN_KEY);
    return value;
  } catch {
    return null;
  }
}

export function clearAttempt() {
  try {
    sessionStorage.removeItem(ATTEMPT_KEY);
  } catch {
    /* 忽略 */
  }
}
