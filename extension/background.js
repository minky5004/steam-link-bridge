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
// 탭 → 메인 프레임 커밋 횟수. 호스트 응답을 기다리는 동안 탭이 다른 페이지로 갔는지 본다
const commits = new Map();
let recordQueue = Promise.resolve();

// 직전 페이지는 모든 사이트의 이동에서 기록해야 해서 필터 없이 받는다
chrome.webNavigation.onCommitted.addListener(async (details) => {
  if (details.frameId !== 0) return;
  const commitCount = (commits.get(details.tabId) ?? 0) + 1;
  commits.set(details.tabId, commitCount);
  const previousBlank = await swapBlankRecord(details.tabId, BLANK_PAGE.test(details.url));
  if (STEAM_HOSTS.has(new URL(details.url).hostname)) {
    await onSteamCommitted(details, previousBlank, commitCount);
  }
});

// 켜고 끌 때 중복 기록을 비운다 — 다시 켠 직후 같은 주소가 중복으로 걸리지 않게
chrome.storage.onChanged.addListener((changes, area) => {
  if (area === "local" && "enabled" in changes) recent.clear();
});

chrome.tabs.onRemoved.addListener((tabId) => {
  commits.delete(tabId);
  chrome.storage.session.remove(String(tabId));
});

// 탭마다 "직전 페이지가 빈 화면이었나" 만 남긴다 — 방문 URL 은 저장하지 않는다
// storage.session — 워커 재시작 뒤에도 남는다 · 읽고 쓰기를 줄 세워 연속 커밋이 서로의 값을 읽지 않게
function swapBlankRecord(tabId, blank) {
  const key = String(tabId);
  const swap = recordQueue.then(async () => {
    const { [key]: previous } = await chrome.storage.session.get(key);
    await chrome.storage.session.set({ [key]: blank });
    return previous;
  });
  recordQueue = swap.catch(() => {});
  return swap;
}

// 호스트 이름만 본다 — https 만 받는 최종 검증은 호스트 몫
async function onSteamCommitted({ tabId, url, transitionType, transitionQualifiers }, previousBlank, commitCount) {
  if (
    !(await isEnabled()) ||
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
  // 기다리는 사이 탭이 다른 페이지로 갔거나 사용자가 껐으면 탭은 그대로
  if (!(await isEnabled()) || commits.get(tabId) !== commitCount) return;
  await cleanUpTab(tabId, previousBlank);
}

// 직전이 빈 화면이면 닫고 · 그 밖은 직전 페이지로 — 검색 결과 탭을 통째로 잃지 않게
// 기록이 없으면(새 탭 · 확장 재로드 전부터 있던 탭) 뒤로 가 보고 갈 곳이 없을 때만 닫는다
async function cleanUpTab(tabId, previousBlank) {
  try {
    if (previousBlank === true) {
      await chrome.tabs.remove(tabId);
      return;
    }
    try {
      await chrome.tabs.goBack(tabId);
    } catch (e) {
      if (previousBlank !== undefined) throw e;
      await chrome.tabs.remove(tabId);
    }
  } catch (e) {
    console.warn("탭 정리 실패", tabId, e.message);
  }
}

// 저장값이 없으면 켜짐 — popup.js 의 기본값과 같아야 한다
async function isEnabled() {
  const { enabled } = await chrome.storage.local.get({ enabled: true });
  return enabled;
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
