#!/usr/bin/env node
import fs from "node:fs";

const LOCALES = ["zh", "en", "ru", "ja", "ko", "de"];

// 1. Validate frontend-vue/src/i18n.js (MESSAGES across 6 locales)
const i18nSrc = fs.readFileSync("frontend-vue/src/i18n.js", "utf8");
const messagesMatch = i18nSrc.match(/const MESSAGES = (\{[\s\S]*?\n\});/);
if (!messagesMatch) throw new Error("Could not parse MESSAGES from frontend-vue/src/i18n.js");
const MESSAGES = new Function("return " + messagesMatch[1])();
const baseKeys = Object.keys(MESSAGES.zh);
for (const lang of LOCALES) {
  if (!MESSAGES[lang]) throw new Error(`Missing locale '${lang}' in i18n.js`);
  for (const key of baseKeys) {
    if (typeof MESSAGES[lang][key] !== "string" || !MESSAGES[lang][key].trim()) {
      throw new Error(`Missing or empty i18n.js key '${key}' in locale '${lang}'`);
    }
  }
}

// 2. Validate frontend-vue/src/i18n-controls.js (DICT tuples of length 5)
const ctrlSrc = fs.readFileSync("frontend-vue/src/i18n-controls.js", "utf8");
const dictMatch = ctrlSrc.match(/const DICT = (\{[\s\S]*?\n\});/);
if (!dictMatch) throw new Error("Could not parse DICT from frontend-vue/src/i18n-controls.js");
const DICT = new Function("return " + dictMatch[1])();
const dictEntries = Object.entries(DICT);
for (const [zh, arr] of dictEntries) {
  if (!Array.isArray(arr) || arr.length !== 5 || arr.some((v) => typeof v !== "string" || !v.trim())) {
    throw new Error(`Invalid 5-locale tuple in i18n-controls.js for key: ${zh}`);
  }
}

// 3. Validate docs/index.html (script syntax + 6-locale data-i18n coverage)
const html = fs.readFileSync("docs/index.html", "utf8");
const scriptMatch = html.match(/<script>([\s\S]*?)<\/script>/);
if (!scriptMatch) throw new Error("Missing <script> in docs/index.html");
new Function(scriptMatch[1]);
const siteI18nMatch = scriptMatch[1].match(/const I18N = (\{[\s\S]*?\n    \});/);
if (!siteI18nMatch) throw new Error("Could not parse I18N from docs/index.html");
const SITE_I18N = new Function("return " + siteI18nMatch[1])();
const siteKeys = [...new Set([...html.matchAll(/data-i18n="([^"]+)"/g)].map((m) => m[1]))];
for (const lang of LOCALES) {
  for (const key of siteKeys) {
    if (!SITE_I18N[lang] || !SITE_I18N[lang][key]) {
      throw new Error(`Missing docs/index.html key '${key}' in locale '${lang}'`);
    }
  }
}

console.log(
  `i18n check PASSED: i18n.js (${baseKeys.length} keys x 6), i18n-controls.js (${dictEntries.length} entries x 5), docs/index.html (${siteKeys.length} keys x 6)`
);

// 4. Validate backend-java/src/main/resources/i18n/messages*.properties across 6 locales
function parseProps(filePath) {
  const map = {};
  for (const line of fs.readFileSync(filePath, "utf8").split(/\r?\n/)) {
    const t = line.trim();
    if (!t || t.startsWith("#") || t.startsWith("!")) continue;
    const idx = t.indexOf("=");
    if (idx > 0) map[t.slice(0, idx).trim()] = t.slice(idx + 1).trim();
  }
  return map;
}
const backendBase = parseProps("backend-java/src/main/resources/i18n/messages.properties");
const backendKeys = Object.keys(backendBase);
if (!backendKeys.length) throw new Error("Empty backend messages.properties");
for (const lang of LOCALES) {
  const f = `backend-java/src/main/resources/i18n/messages_${lang}.properties`;
  if (!fs.existsSync(f)) throw new Error(`Missing backend i18n file: ${f}`);
  const props = parseProps(f);
  for (const k of backendKeys) {
    if (!props[k]) throw new Error(`Missing backend i18n key '${k}' in ${f}`);
  }
}
console.log(`backend i18n check PASSED: messages*.properties (${backendKeys.length} keys x 6)`);
