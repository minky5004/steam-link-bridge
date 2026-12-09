const HOST = "io.github.minky5004.steam_link_bridge";
const TIMEOUT_MS = 3000;
const DEDUP_MS = 5000;
const STEAM_HOSTS = new Set(["store.steampowered.com", "steamcommunity.com", "help.steampowered.com"]);
// 다른 사이트의 "Steam 으로 로그인" 흐름 — 앱으로 넘기면 로그인이 끊긴다
const SIGN_IN_PATH = /^\/(openid|login)(\/|$)/i;
// 돌아가 봐야 빈 화면인 직전 페이지 — 새 탭 페이지 · 빈 탭
const BLANK_PAGE = /^(chrome|chrome-search):\/\/(newtab|new-tab-page|local-ntp)|^about:blank/;

// 탭 → 마지막 전송 { url, at }. 서비스 워커가 재시작되면 비지만 최악은 한 번 더 여는 것뿐
const recent = new Map();

// 직전 URL 은 모든 사이트의 이동에서 기록해야 해서 필터 없이 받는다
// 기록은 storage.session — 워커 재시작으로 잃으면 기록 있는 탭을 닫게 된다
chrome.webNavigation.onCommitted.addListener(async (details) => {
  if (details.frameId !== 0) return;
  const key = String(details.tabId);
  const { [key]: previousUrl } = await chrome.storage.session.get(key);
  await chrome.storage.session.set({ [key]: details.url });
  if (STEAM_HOSTS.has(new URL(details.url).hostname)) {
    await onSteamCommitted(details, previousUrl);
  }
});

chrome.tabs.onRemoved.addListener((tabId) => chrome.storage.session.remove(String(tabId)));

// 호스트 이름만 본다 — https 만 받는 최종 검증은 호스트 몫
async function onSteamCommitted({ tabId, url, transitionType, transitionQualifiers }, previousUrl) {
  if (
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
    return;
  }
  await cleanUpTab(tabId, previousUrl);
}

// 새 탭이면 닫고 · 링크로 온 탭이면 직전 페이지로 — 검색 결과 탭을 통째로 잃지 않게
async function cleanUpTab(tabId, previousUrl) {
  try {
    if (!previousUrl || BLANK_PAGE.test(previousUrl)) {
      await chrome.tabs.remove(tabId);
    } else {
      await chrome.tabs.goBack(tabId);
    }
  } catch (e) {
    console.warn("탭 정리 실패", tabId, e.message);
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
