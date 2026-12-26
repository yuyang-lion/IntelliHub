import { createApp } from "vue";
import "bpmn-js/dist/assets/diagram-js.css";
import "bpmn-js/dist/assets/bpmn-js.css";
import "bpmn-js/dist/assets/bpmn-font/css/bpmn.css";
import "./styles.css";
import App from "./App.vue";
import router from "./router.js";
import { i18nPlugin } from "./i18n.js";
import { installTableEnhancer } from "./table-enhancer.js";

// Handle Vite preload errors when a running tab references outdated chunk hashes after a rebuild
window.addEventListener("vite:preloadError", (event) => {
  const key = "mcp_chunk_reload_ts";
  const last = Number(sessionStorage.getItem(key) || "0");
  if (Date.now() - last > 15000) {
    sessionStorage.setItem(key, String(Date.now()));
    event.preventDefault();
    window.location.reload();
  }
});

createApp(App).use(router).use(i18nPlugin).mount("#app");
installTableEnhancer();
