import { createApp } from "vue";
import "bpmn-js/dist/assets/diagram-js.css";
import "bpmn-js/dist/assets/bpmn-js.css";
import "bpmn-js/dist/assets/bpmn-font/css/bpmn.css";
import "./styles.css";
import App from "./App.vue";
import router from "./router.js";

createApp(App).use(router).mount("#app");
