const $ = (id) => document.getElementById(id);
const B32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
const enc = new TextEncoder();
const dec = new TextDecoder();

function status(msg, bad) {
  $("status").textContent = msg;
  $("status").style.color = bad ? "#FF8A8A" : "#E8EAF0";
}

function b32decode(text) {
  const s = text.replace(/[^A-Za-z2-7]/g, "").toUpperCase();
  let bits = 0, val = 0;
  const out = [];
  for (const c of s) {
    val = (val << 5) | B32.indexOf(c);
    bits += 5;
    if (bits >= 8) {
      out.push((val >> (bits - 8)) & 255);
      bits -= 8;
      val &= (1 << bits) - 1;
    }
  }
  return new Uint8Array(out);
}

const toB64 = (bytes) => btoa(String.fromCharCode(...bytes));
const fromB64 = (s) => Uint8Array.from(atob(s), (c) => c.charCodeAt(0));

async function deriveKey(code) {
  const secret = b32decode(code);
  if (secret.length !== 16) throw new Error("Código inválido");
  const base = await crypto.subtle.importKey("raw", secret, "HKDF", false, ["deriveKey"]);
  return crypto.subtle.deriveKey(
    { name: "HKDF", hash: "SHA-256", salt: new Uint8Array(0), info: enc.encode("quackguard-pc-v1") },
    base, { name: "AES-GCM", length: 256 }, false, ["encrypt", "decrypt"]
  );
}

async function encrypt(key, text, aad) {
  const iv = crypto.getRandomValues(new Uint8Array(12));
  const ct = new Uint8Array(await crypto.subtle.encrypt(
    { name: "AES-GCM", iv, additionalData: enc.encode(aad) }, key, enc.encode(text)));
  const all = new Uint8Array(iv.length + ct.length);
  all.set(iv); all.set(ct, iv.length);
  return toB64(all);
}

async function decrypt(key, b64, aad) {
  const all = fromB64(b64);
  const pt = await crypto.subtle.decrypt(
    { name: "AES-GCM", iv: all.slice(0, 12), additionalData: enc.encode(aad) }, key, all.slice(12));
  return dec.decode(pt);
}

async function load() {
  const { addr, code } = await chrome.storage.local.get(["addr", "code"]);
  if (addr) $("addr").value = addr;
  if (code) $("code").value = code;
}

$("save").addEventListener("click", async () => {
  const addr = $("addr").value.trim();
  const code = $("code").value.trim();
  try {
    await deriveKey(code);
    const host = addr.split(":")[0];
    const ok = await chrome.permissions.request({ origins: [`http://${host}/*`] });
    if (!ok) return status("Permissão negada.", true);
    await chrome.storage.local.set({ addr, code });
    status("Pareado. Pode preencher.");
  } catch (e) {
    status("Código ou endereço inválido.", true);
  }
});

function fillPage(user, pass) {
  const setValue = (el, v) => {
    const setter = Object.getOwnPropertyDescriptor(Object.getPrototypeOf(el), "value").set;
    setter.call(el, v);
    el.dispatchEvent(new Event("input", { bubbles: true }));
    el.dispatchEvent(new Event("change", { bubbles: true }));
  };
  const visible = (e) => e.offsetParent !== null;
  const pw = [...document.querySelectorAll("input[type=password]")].find(visible);
  const users = [...document.querySelectorAll("input")]
    .filter((e) => visible(e) && ["text", "email", "tel", ""].includes(e.type));
  let userField = null;
  if (pw) {
    userField = users.filter((e) => e.compareDocumentPosition(pw) & Node.DOCUMENT_POSITION_FOLLOWING).pop();
    setValue(pw, pass);
  } else {
    userField = users[0];
  }
  if (userField && user) setValue(userField, user);
  return !!(pw || userField);
}

$("fill").addEventListener("click", async () => {
  try {
    const { addr, code } = await chrome.storage.local.get(["addr", "code"]);
    if (!addr || !code) return status("Faça o pareamento primeiro.", true);
    const [tab] = await chrome.tabs.query({ active: true, currentWindow: true });
    const host = new URL(tab.url).hostname;
    const key = await deriveKey(code);
    const nonce = toB64(crypto.getRandomValues(new Uint8Array(12))).replace(/[^A-Za-z0-9]/g, "x");
    const payload = JSON.stringify({ t: Date.now(), n: nonce, host });
    status("Confirme com a digital no celular...");
    const res = await fetch(`http://${addr}/v1/request`, {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: JSON.stringify({ d: await encrypt(key, payload, "qg-req") }),
    });
    const data = await res.json();
    if (data.e) return status("O celular recusou o pedido (código errado ou desligado).", true);
    const answer = JSON.parse(await decrypt(key, data.d, "qg-res:" + nonce));
    if (!answer.ok) return status(answer.reason || "Negado.", true);
    await chrome.scripting.executeScript({
      target: { tabId: tab.id }, func: fillPage, args: [answer.user, answer.pass],
    });
    status("Preenchido.");
  } catch (e) {
    status("Não consegui falar com o celular. Mesmo Wi-Fi? Servidor ligado?", true);
  }
});

load();
