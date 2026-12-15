/**
 * 业务前端接入 aio-sso 的流程封装（原生 ES Module，无构建依赖）。
 *
 * 服务端对应的三个环节（见 aio-sso 的 SsoClient）：
 *   GET  /sso/biz/auth?redirect=业务回调地址
 *        业务服务端生成 sso_tx_id 与 sid，写 HttpOnly 事务 Cookie 后 302 到 SSO 的 /sso/auth。
 *   GET  /sso/biz/ticket?ticket=&sid=
 *        业务服务端校验事务 Cookie 与票据，调用 SSO /sso/checkTicket 换票并落地本地会话。
 *   GET  /sso/logout?redirect=业务页面
 *        SSO 中心注销会话并清 Cookie；redirect 可省略，缺省回登录页。
 *
 * 迁移到 React/Vue 时可直接复用本文件，只需替换页面里的 DOM 渲染。
 */

export const ENDPOINTS = {
  /** 业务登录态探针：未登录时返回匿名用户（id 为空），也可换成返回 401 的接口。 */
  session: '/system/user/info',
  /** 业务服务端授权入口，参数为 redirect。 */
  auth: '/sso/biz/auth',
  /** 业务服务端回调换票入口。 */
  ticket: '/sso/biz/ticket',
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
const REQUEST_TIMEOUT = 8000;
const STEP_SECONDS = 3;

// 与 SsoWebConfig 保持一致。localhost 的业务 Cookie 和认证中心的 Cookie 分属两个站点。
const center = new URL(location.origin);
center.hostname = '127.0.0.1';
const localhost = new URL(location.origin);
localhost.hostname = 'localhost';
const consoleOrigins = new Set([center.origin, localhost.origin]);
let waitEnabled = true;
const waitReady = new Promise(resolve => {
  if (window.parent === window) return resolve();
  const fallback = setTimeout(resolve, 500);
  window.addEventListener('message', event => {
    if (event.source !== window.parent || !consoleOrigins.has(event.origin)) return;
    if (event.data?.type !== 'aio:sso-wait' || typeof event.data.enabled !== 'boolean') return;
    waitEnabled = event.data.enabled;
    clearTimeout(fallback);
    resolve();
  });
  // 只发送页面路径，避免泄露回调参数。
  window.parent.postMessage({ type: 'aio:sso-page', path: location.pathname }, '*');
});

/** 在动作执行前倒计时，切换业务入口时随 iframe 一起销毁。 */
export async function beforeStep(title, description, endpoint) {
  await waitReady;
  if (!waitEnabled) return;
  const dialog = document.createElement('dialog');
  dialog.className = 'countdown';
  dialog.style.setProperty('--step-duration', STEP_SECONDS + 's');
  dialog.setAttribute('aria-labelledby', 'actionTitle');
  dialog.setAttribute('aria-describedby', 'actionDetail');
  dialog.innerHTML = `
    <div class="timer"><strong>${STEP_SECONDS}</strong> 秒</div>
    <div class="action">
      <h2 id="actionTitle"></h2>
      <p id="actionDetail"></p>
      <code></code>
    </div>
    <div class="progress"></div>`;
  dialog.querySelector('h2').textContent = title;
  dialog.querySelector('p').textContent = description;
  dialog.querySelector('code').textContent = endpoint;
  dialog.addEventListener('cancel', event => event.preventDefault());
  document.body.append(dialog);
  dialog.showModal();

  const seconds = dialog.querySelector('strong');
  const deadline = performance.now() + STEP_SECONDS * 1000;
  return new Promise(resolve => {
    function tick() {
      const remaining = deadline - performance.now();
      if (waitEnabled && remaining > 0) {
        seconds.textContent = Math.ceil(remaining / 1000);
        setTimeout(tick, Math.min(remaining, 100));
        return;
      }
      dialog.close();
      dialog.remove();
      resolve();
    }
    tick();
  });
}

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
      headers: {
        Accept: 'application/json',
        ...(window.parent !== window ? { 'X-Aio-Sso-Frame': '1' } : {}),
        ...init.headers
      }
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
    const endpoint = path.split('?')[0];
    if (error.name === 'AbortError') throw new SsoFlowError('请求超时：' + endpoint);
    throw new SsoFlowError('网络异常：' + endpoint, error);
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
  await beforeStep('即将检查业务会话', '读取 ' + location.host + ' 的业务登录状态。', 'GET ' + ENDPOINTS.session);
  const { status, body } = await call(ENDPOINTS.session);
  if (status === 401) return null;
  if (status !== 200) throw new SsoFlowError('业务会话查询失败：HTTP ' + status);
  if (!body || typeof body !== 'object') throw new SsoFlowError('业务会话响应不是 JSON');
  if (body.code === 401) return null;
  if (body.code !== 200) throw new SsoFlowError(body.msg || '业务码 ' + body.code);
  return body.data && body.data.id != null ? body.data : null;
}

export async function beginLogin(returnTo = location.href) {
  await beforeStep('即将发起 SSO 授权', '认证中心会检查登录状态，已有中心会话时可跳过密码登录。', 'GET ' + ENDPOINTS.auth + ' → /sso/auth');
  const back = localPath(returnTo) || ENDPOINTS.home;
  try {
    sessionStorage.setItem(RETURN_KEY, back);
  } catch {
    /* 隐私模式下忽略，退化为回首页 */
  }
  const callback = new URL(ENDPOINTS.callback, location.origin);
  location.assign(ENDPOINTS.auth + '?redirect=' + encodeURIComponent(callback.href));
}

/** 票据只能换一次且 60 秒内有效，失败后必须重新走 beginLogin。 */
export async function exchangeTicket(ticket, sid) {
  await beforeStep('即将兑换一次性票据', '业务服务将校验登录事务，并用票据建立本地会话。', 'GET ' + ENDPOINTS.ticket);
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
  await beforeStep('即将退出业务系统', '只清除 ' + location.host + ' 的业务会话。', 'POST ' + ENDPOINTS.logout);
  const { ok, body } = await call(ENDPOINTS.logout, { method: 'POST' });
  if (!ok || body?.code !== 200) throw new SsoFlowError(body?.msg || '业务会话清理失败');
  await beforeStep('即将退出 SSO', '注销认证中心会话，另一入口已有的业务会话仍然保留。', 'GET ' + center.host + ENDPOINTS.ssoLogout);
  const back = new URL(ENDPOINTS.home, location.origin);
  back.searchParams.set('logout', '1');
  const url = new URL(ENDPOINTS.ssoLogout, center);
  url.searchParams.set('redirect', back.href);
  location.assign(url.href);
}

/** 只接受同源地址，避免把回跳目标变成开放重定向。 */
export function localPath(target) {
  if (!target) return null;
  try {
    const url = new URL(target, location.origin);
    if (url.origin !== location.origin || url.pathname.startsWith('//')) return null;
    return url.pathname + url.search + url.hash;
  } catch {
    return null;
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
