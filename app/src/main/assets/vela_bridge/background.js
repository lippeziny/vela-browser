// Vela Bridge background script.
// Content scripts own their own native port; the background only keeps the
// extension alive and exposes a minimal handshake for diagnostics.
browser.runtime.onMessage.addListener((message, sender) => {
  if (message && message.type === "vela-ping") {
    return Promise.resolve({ ok: true, version: "1.0.0" });
  }
  return undefined;
});
