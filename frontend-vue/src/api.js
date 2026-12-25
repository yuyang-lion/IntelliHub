import { reactive } from "vue";
import { getAcceptLanguage, t } from "./i18n.js";

export const toastState = reactive({ list: [] });

export function toast(msg, type = "info") {
  const id = Date.now() + Math.random();
  toastState.list.push({ id, msg, type });
  setTimeout(() => {
    const idx = toastState.list.findIndex((t) => t.id === id);
    if (idx >= 0) toastState.list.splice(idx, 1);
  }, 3000);
}

let redirectingToLogin = false;

export async function api(url, opts = {}) {
  const token = localStorage.getItem("mcp_vue_token");
  const authHeaders = token ? { Authorization: `Bearer ${token}` } : {};
  const res = await fetch(url, {
    headers: {
      "Content-Type": "application/json",
      "Accept-Language": getAcceptLanguage(),
      ...authHeaders,
      ...(opts.headers || {}),
    },
    method: opts.method || "GET",
    body: opts.body ? JSON.stringify(opts.body) : undefined,
  });
  const ct = res.headers.get("content-type") || "";
  if (!ct.includes("application/json")) {
    throw new Error(t("apiBackendNotReady"));
  }
  const data = await res.json();
  if (res.status === 401 && !url.includes("/api/v1/auth/login")) {
    localStorage.removeItem("mcp_vue_token");
    if (window.location.pathname !== "/login" && !redirectingToLogin) {
      redirectingToLogin = true;
      toast(data.message || t("apiSessionExpired"));
      setTimeout(() => {
        redirectingToLogin = false;
        window.location.href = "/login";
      }, 300);
    }
    throw new Error(data.message || t("apiSessionExpired"));
  }
  if (!res.ok) {
    const err = new Error(data.message || data.error || t("apiRequestFailed"));
    err.status = res.status;
    err.data = data;
    throw err;
  }
  return data;
}
