const HOST = "io.github.minky5004.steam_link_bridge";
const TIMEOUT_MS = 3000;
const DEDUP_MS = 5000;
// 다른 사이트의 "Steam 으로 로그인" 흐름 — 앱으로 넘기면 로그인이 끊긴다
const SIGN_IN_PATH = /^\/(openid|login)(\/|$)/i;

// 탭 → 마지막 전송 { url, at }. 서비스 워커가 재시작되면 비지만 최악은 한 번 더 여는 것뿐
const recent = new Map();

// 이벤트 필터는 스킴·포트를 거르지 못한다 — https 만 받는 최종 검증은 호스트 몫
chrome.webNavigation.onCommitted.addListener(onCommitted, {
  url: [
    { hostEquals: "store.steampowered.com" },
    { hostEquals: "steamcommunity.com" },
    { hostEquals: "help.steampowered.com" },
  ],
});

async function onCommitted({ frameId, tabId, url, transitionType, transitionQualifiers }) {
  if (
    frameId !== 0 ||
    transitionType === "reload" ||
    transitionType === "form_submit" ||
    transitionQualifiers.includes("forward_back") ||
    SIGN_IN_PATH.test(new URL(url).pathname) ||
    isDuplicate(tabId, url, transitionQualifiers.includes("client_redirect"))
  ) {
    return;
  }
  const response = await askHost(url);
  if (!response?.ok) {
    console.warn("탭 유지 — 스팀 실행 확인 못 함", url, response);
  }
}

// 같은 주소 재진입 · 방금 보낸 페이지의 JS 리다이렉트는 한 번으로 친다
function isDuplicate(tabId, url, clientRedirect) {
  const now = Date.now();
  for (const [key, sent] of recent) {
    if (now - sent.at > DEDUP_MS) recent.delete(key);
  }
  const last = recent.get(tabId);
  if (last && (last.url === url || clientRedirect)) return true;
  recent.set(tabId, { url, at: now });
  return false;
}

// 호스트 미설치 · 응답 없음 · 거절은 전부 ok 가 아닌 값으로 — 호출부는 탭에 손대지 않는다
// 타임아웃은 결과 불명 — 호스트가 늦게라도 스팀을 띄울 수 있다
async function askHost(url) {
  let timer;
  const timeout = new Promise((resolve) => {
    timer = setTimeout(() => resolve({ ok: false, reason: "timeout" }), TIMEOUT_MS);
  });
  try {
    return await Promise.race([chrome.runtime.sendNativeMessage(HOST, { url }), timeout]);
  } catch (e) {
    return { ok: false, reason: e.message };
  } finally {
    clearTimeout(timer);
  }
}
