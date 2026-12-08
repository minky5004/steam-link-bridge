const HOST = "io.github.minky5004.steam_link_bridge";
const TIMEOUT_MS = 3000;
const DEDUP_MS = 5000;

// 탭+URL → 마지막 전송 시각. 서비스 워커가 재시작되면 비지만 최악은 한 번 더 여는 것뿐
const recent = new Map();

chrome.webNavigation.onCommitted.addListener(onCommitted, {
  url: [
    { hostEquals: "store.steampowered.com" },
    { hostEquals: "steamcommunity.com" },
    { hostEquals: "help.steampowered.com" },
  ],
});

async function onCommitted({ frameId, tabId, url, transitionType }) {
  if (frameId !== 0 || transitionType === "reload" || isDuplicate(tabId, url)) {
    return;
  }
  // 스킴·호스트 최종 검증은 호스트가 한다 — 여기서 거르는 것은 불필요한 프로세스 기동뿐
  const response = await askHost(url);
  if (!response?.ok) {
    console.warn("리다이렉트 안 함 — 탭 유지", url, response);
  }
}

function isDuplicate(tabId, url) {
  const now = Date.now();
  for (const [key, at] of recent) {
    if (now - at > DEDUP_MS) recent.delete(key);
  }
  const key = `${tabId} ${url}`;
  if (recent.has(key)) return true;
  recent.set(key, now);
  return false;
}

// 호스트 미설치 · 응답 없음 · 거절은 전부 ok 가 아닌 값으로 — 호출부는 탭에 손대지 않는다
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
