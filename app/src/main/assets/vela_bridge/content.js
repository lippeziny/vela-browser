// Vela Bridge content script. Runs in the content-script sandbox for every
// top-level document. Commands are authorised by the Vela app side: reader
// extraction, devtools inspection, userscript injection, cosmetic rules and
// the visual element picker.
(function () {
  "use strict";

  let port = null;
  let connected = false;

  function connect() {
    try {
      port = browser.runtime.connectNative("vela");
      connected = true;
      port.onMessage.addListener(handleMessage);
      port.onDisconnect.addListener(() => {
        connected = false;
        port = null;
        setTimeout(connect, 1500);
      });
      port.postMessage({ type: "hello", url: location.href, title: document.title });
    } catch (e) {
      connected = false;
      setTimeout(connect, 2000);
    }
  }

  function safeResult(value) {
    if (value === undefined) return null;
    try {
      if (value instanceof Node) return value.outerHTML ? String(value.outerHTML).slice(0, 20000) : null;
      return JSON.parse(JSON.stringify(value));
    } catch (e) {
      return String(value);
    }
  }

  function send(id, ok, result, error) {
    if (!port) return;
    try {
      port.postMessage({ id: id, ok: ok, result: result === undefined ? null : result, error: error || null });
    } catch (e) {
      // Port closed mid-request; app side times out.
    }
  }

  function handleMessage(msg) {
    if (!msg || typeof msg !== "object") return;
    const id = msg.id;
    const cmd = msg.cmd;
    try {
      switch (cmd) {
        case "ping":
          send(id, true, { url: location.href, title: document.title });
          break;
        case "eval": {
          // Evaluate in the content-script sandbox (DOM access, isolated
          // JS world; page globals are not visible). raw=true runs statements.
          const fn = msg.raw
            ? new Function(msg.code)
            : new Function('"use strict"; return (' + msg.code + ');');
          const result = fn();
          send(id, true, safeResult(result));
          break;
        }
        case "evalAsync": {
          const fn = new Function('"use strict"; return (' + msg.code + ');');
          Promise.resolve(fn()).then(
            (r) => send(id, true, safeResult(r)),
            (e) => send(id, false, null, String(e))
          );
          return;
        }
        case "injectCss": {
          let el = document.getElementById("vela-style-" + (msg.key || "default"));
          if (!el) {
            el = document.createElement("style");
            el.id = "vela-style-" + (msg.key || "default");
            (document.head || document.documentElement).appendChild(el);
          }
          el.textContent = msg.css || "";
          send(id, true, true);
          break;
        }
        case "removeCss": {
          const el = document.getElementById("vela-style-" + (msg.key || "default"));
          if (el) el.remove();
          send(id, true, true);
          break;
        }
        case "domHtml": {
          const max = msg.max || 120000;
          send(id, true, {
            url: location.href,
            title: document.title,
            html: document.documentElement ? document.documentElement.outerHTML.slice(0, max) : ""
          });
          break;
        }
        case "domOutline": {
          const rows = [];
          const all = document.querySelectorAll("h1,h2,h3,h4,a[href],img[src],form,input,button,video,audio,iframe");
          let i = 0;
          for (const el of all) {
            if (i++ >= 250) break;
            const tag = el.tagName.toLowerCase();
            const text = (el.innerText || el.getAttribute("alt") || el.getAttribute("aria-label") || "").trim().slice(0, 80);
            rows.push({ tag: tag, id: el.id || "", cls: (el.className && typeof el.className === "string") ? el.className.slice(0, 80) : "", text: text });
          }
          send(id, true, rows);
          break;
        }
        case "find": {
          const q = String(msg.query || "");
          if (!q) { send(id, true, { count: 0 }); break; }
          const walker = document.createTreeWalker(document.body || document.documentElement, NodeFilter.SHOW_TEXT);
          let count = 0; let node;
          const lower = q.toLowerCase();
          while ((node = walker.nextNode())) {
            const t = (node.nodeValue || "").toLowerCase();
            let idx = t.indexOf(lower);
            while (idx !== -1) { count++; idx = t.indexOf(lower, idx + lower.length); }
          }
          send(id, true, { count: count });
          break;
        }
        case "readerExtract": {
          send(id, true, extractArticle());
          break;
        }
        case "setVideoRate": {
          const rate = Math.max(0.25, Math.min(4, Number(msg.rate) || 1));
          const vids = document.querySelectorAll("video");
          let applied = 0;
          vids.forEach((v) => { try { v.playbackRate = rate; applied++; } catch (e) {} });
          send(id, true, { applied: applied, rate: rate });
          break;
        }
        case "pickElementStart": {
          send(id, true, startPicker());
          break;
        }
        case "pickElementCancel": {
          stopPicker();
          send(id, true, true);
          break;
        }
        default:
          send(id, false, null, "unknown command: " + cmd);
      }
    } catch (e) {
      send(id, false, null, String(e));
    }
  }

  // ---------- Reader extraction (Readability-style scoring, own implementation) ----------
  function extractArticle() {
    const doc = document.cloneNode(true);
    const drop = doc.querySelectorAll("script,style,noscript,iframe,svg,canvas,form,nav,header,footer,aside,[role=navigation],[aria-hidden=true],.ad,.ads,.advert,.advertisement,.cookie-banner,.newsletter");
    drop.forEach((n) => n.remove());

    const candidates = [];
    const blocks = doc.querySelectorAll("article,p,div,section");
    let order = 0;
    for (const el of blocks) {
      const text = (el.textContent || "").replace(/\s+/g, " ").trim();
      if (text.length < 120) continue;
      const linkText = Array.from(el.querySelectorAll("a")).reduce((n, a) => n + (a.textContent || "").length, 0);
      const linkDensity = text.length ? linkText / text.length : 1;
      if (linkDensity > 0.5) continue;
      const paragraphs = el.querySelectorAll("p").length;
      const commas = (text.match(/[,;.:!?]/g) || []).length;
      const score = Math.min(text.length, 6000) / 25 + paragraphs * 12 + Math.min(commas, 80) * 2 - linkDensity * 300;
      candidates.push({ el: el, score: score, order: order++ });
    }
    candidates.sort((a, b) => b.score - a.score);
    let best = candidates.length ? candidates[0].el : (doc.body || doc.documentElement);

    if (best) {
      // Prefer a parent container when the best node is a single paragraph.
      if (best.tagName && best.tagName.toLowerCase() === "p" && best.parentElement) {
        const parent = best.parentElement;
        const parentText = (parent.textContent || "").trim();
        if (parentText.length < 12000) best = parent;
      }
    }

    const title = (document.querySelector("meta[property='og:title']") || {}).content
      || (document.querySelector("meta[name='twitter:title']") || {}).content
      || document.title || "";
    const byline = (document.querySelector("meta[name='author']") || {}).content
      || (document.querySelector("meta[property='article:author']") || {}).content || "";
    const siteName = (document.querySelector("meta[property='og:site_name']") || {}).content || location.hostname;
    const excerpt = (document.querySelector("meta[property='og:description']") || {}).content
      || (document.querySelector("meta[name='description']") || {}).content || "";
    const published = (document.querySelector("meta[property='article:published_time']") || {}).content || "";

    const parts = [];
    const cloned = best.cloneNode(true);
    const keep = cloned.querySelectorAll("h1,h2,h3,h4,p,li,blockquote,pre,figcaption");
    if (keep.length >= 1) {
      keep.forEach((n) => {
        const t = (n.textContent || "").replace(/\s+/g, " ").trim();
        if (t.length < 2) return;
        const tag = n.tagName.toLowerCase();
        if (tag === "p" || tag === "li" || tag === "blockquote" || tag === "pre" || tag === "figcaption") parts.push(t);
        else if (tag === "h1" || tag === "h2" || tag === "h3" || tag === "h4") parts.push("\n## " + t + "\n");
      });
    }
    let textBody = parts.join("\n\n").replace(/\n{3,}/g, "\n\n").trim();
    if (textBody.length < 100) {
      textBody = (best.textContent || "").replace(/[ \t]+/g, " ").replace(/\n\s*\n+/g, "\n\n").trim();
    }
    return {
      url: location.href,
      title: title.slice(0, 300),
      byline: byline.slice(0, 160),
      siteName: siteName.slice(0, 120),
      excerpt: excerpt.slice(0, 500),
      published: published,
      text: textBody,
      length: textBody.length,
      wordCount: textBody.split(/\s+/).filter(Boolean).length
    };
  }

  // ---------- Element picker ----------
  let picker = null;

  function cssPath(el) {
    if (!el || el.nodeType !== 1) return "";
    const parts = [];
    let cur = el;
    while (cur && cur.nodeType === 1 && cur !== document.documentElement && parts.length < 12) {
      let sel = cur.tagName.toLowerCase();
      if (cur.id) { sel += "#" + cur.id.replace(/([^a-zA-Z0-9_-])/g, "\\$1"); parts.unshift(sel); break; }
      const parent = cur.parentElement;
      if (parent) {
        const siblings = Array.from(parent.children).filter((c) => c.tagName === cur.tagName);
        if (siblings.length > 1) sel += ":nth-of-type(" + (siblings.indexOf(cur) + 1) + ")";
      }
      parts.unshift(sel);
      cur = parent;
    }
    return parts.join(" > ");
  }

  function startPicker() {
    stopPicker();
    const box = document.createElement("div");
    box.id = "vela-picker-box";
    box.style.cssText = "position:fixed;z-index:2147483647;pointer-events:none;border:2px solid #5EEAD4;background:rgba(94,234,212,0.18);border-radius:4px;transition:all 60ms linear;";
    const label = document.createElement("div");
    label.id = "vela-picker-label";
    label.style.cssText = "position:fixed;z-index:2147483647;pointer-events:none;background:#0B1020;color:#F4F7FB;font:12px monospace;padding:3px 6px;border-radius:4px;max-width:90vw;overflow:hidden;white-space:nowrap;";
    document.documentElement.appendChild(box);
    document.documentElement.appendChild(label);

    const move = (ev) => {
      const el = document.elementFromPoint(ev.clientX, ev.clientY);
      if (!el || el.id === "vela-picker-box" || el.id === "vela-picker-label") return;
      picker.current = el;
      const r = el.getBoundingClientRect();
      box.style.left = r.left + "px"; box.style.top = r.top + "px";
      box.style.width = r.width + "px"; box.style.height = r.height + "px";
      label.textContent = cssPath(el).slice(-120);
      label.style.left = Math.max(4, r.left) + "px";
      label.style.top = Math.max(4, r.top - 22) + "px";
    };
    const click = (ev) => {
      ev.preventDefault(); ev.stopPropagation();
      const el = picker.current || document.elementFromPoint(ev.clientX, ev.clientY);
      const result = { selector: cssPath(el), tag: el ? el.tagName.toLowerCase() : "", id: el ? (el.id || "") : "", className: el && typeof el.className === "string" ? el.className.slice(0, 160) : "" };
      stopPicker();
      if (port) port.postMessage({ type: "picked", result: result, url: location.href });
    };
    const key = (ev) => { if (ev.key === "Escape") { stopPicker(); if (port) port.postMessage({ type: "pickCancelled", url: location.href }); } };

    window.addEventListener("mousemove", move, true);
    window.addEventListener("click", click, true);
    window.addEventListener("keydown", key, true);
    picker = { current: null, cleanup: () => {
      window.removeEventListener("mousemove", move, true);
      window.removeEventListener("click", click, true);
      window.removeEventListener("keydown", key, true);
      box.remove(); label.remove();
    }};
    return true;
  }

  function stopPicker() {
    if (picker) { try { picker.cleanup(); } catch (e) {} picker = null; }
  }

  connect();
})();
