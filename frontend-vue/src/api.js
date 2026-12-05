import { reactive } from "vue";

export const toastState = reactive({ list: [] });

export function toast(msg, type = "info") {
  const id = Date.now() + Math.random();
  toastState.list.push({ id, msg, type });
  setTimeout(() => {
    const idx = toastState.list.findIndex((t) => t.id === id);
    if (idx >= 0) toastState.list.splice(idx, 1);
  }, 3000);
}

export async function api(url, opts = {}) {
  const res = await fetch(url, {
    headers: { "Content-Type": "application/json", ...(opts.headers || {}) },
    method: opts.method || "GET",
    body: opts.body ? JSON.stringify(opts.body) : undefined,
  });
  const ct = res.headers.get("content-type") || "";
  if (!ct.includes("application/json")) {
    throw new Error("Java 后端服务未就绪（请确认 Spring Boot 8080 已启动）");
  }
  const data = await res.json();
  if (!res.ok) throw new Error(data.message || data.error || "请求失败");
  return data;
}
