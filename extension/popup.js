const box = document.getElementById("enabled");

// 저장값이 없으면 켜짐 — background.js 의 기본값과 같아야 한다
chrome.storage.local.get({ enabled: true }).then(({ enabled }) => {
  box.checked = enabled;
  box.disabled = false;
});

box.addEventListener("change", () => chrome.storage.local.set({ enabled: box.checked }));
