<template>
  <div class="cli-dyn-wrap">
    <!-- 3 项动态联动下拉 -->
    <div class="cli-dyn-grid-3">
      <div class="form-group" style="margin:0">
        <label class="form-label cli-dyn-lbl-active">来源类型</label>
        <select :value="modelValue.sourceOrigin" class="form-select cli-dyn-select-active" @change="onOriginChange($event.target.value)">
          <option value="INTERNAL">企业自研</option>
          <option value="VENDOR">商业厂商</option>
          <option value="OPENSOURCE">开源生态</option>
        </select>
      </div>
      <div class="form-group" style="margin:0">
        <label class="form-label cli-dyn-lbl-active">分发方式</label>
        <select :value="modelValue.installType" class="form-select cli-dyn-select-active" @change="onInstallTypeChange($event.target.value)">
          <option value="ARTIFACT">内网二进制托管</option>
          <option value="PACKAGE_MIRROR">私服包管理器镜像</option>
          <option value="VENDOR_OFFICIAL">商业/官方校验源</option>
          <option value="CLOUD_IMAGE">云端沙箱镜像 (免本地安装)</option>
        </select>
      </div>
      <div class="form-group" style="margin:0">
        <label class="form-label" :class="{ 'cli-dyn-lbl-active': isCloudOnly }">
          执行模式
          <span v-if="isCloudOnly" class="badge badge-blue" style="font-size:10px;padding:1px 6px;margin-left:4px">🔒 已自动联动</span>
        </label>
        <select
          :value="modelValue.execMode"
          class="form-select"
          :class="{ 'cli-dyn-select-active': isCloudOnly }"
          @change="onExecModeChange($event.target.value)"
        >
          <option value="HYBRID">双模 (本地 ih + 云端沙箱)</option>
          <option value="LOCAL_WRAPPER">仅本地受控 (ih)</option>
          <option value="CLOUD_SANDBOX">仅云端沙箱托管</option>
        </select>
      </div>
    </div>

    <!-- 动态区块 A：随「来源类型」切换 -->
    <div v-if="modelValue.sourceOrigin === 'INTERNAL'" class="cli-dyn-card cli-dyn-card-slate">
      <div class="cli-dyn-card-hdr">
        <div class="cli-dyn-card-title">
          <strong>🏢 自研来源信息</strong>
          <span class="cli-dyn-tag">随「来源类型」动态切换</span>
        </div>
      </div>
      <div class="cli-dyn-grid-2">
        <div class="form-group" style="margin:0">
          <label class="form-label">归属研发机构 / 团队</label>
          <input v-model="modelValue.originMeta.ownerTeam" class="form-input" placeholder="如：信息技术中心 · 政企研发组" />
        </div>
        <div class="form-group" style="margin:0">
          <label class="form-label">内部代码仓 / CI 流水线（可选）</label>
          <input v-model="modelValue.originMeta.repoUrl" class="form-input cli-mono" placeholder="https://git.corp.internal/platform/cli-tool" />
        </div>
      </div>
    </div>

    <div v-else-if="modelValue.sourceOrigin === 'VENDOR'" class="cli-dyn-card cli-dyn-card-amber">
      <div class="cli-dyn-card-hdr">
        <div class="cli-dyn-card-title">
          <strong style="color:#92400e">🏷️ 商业厂商与采购合规信息</strong>
          <span class="cli-dyn-tag" style="color:#92400e;border-color:#fde68a">随「来源类型」动态切换</span>
        </div>
      </div>
      <div class="cli-dyn-grid-3">
        <div class="form-group" style="margin:0">
          <label class="form-label">* 厂商名称</label>
          <input v-model="modelValue.originMeta.vendorName" class="form-input" placeholder="如：阿里云 / 飞书开放平台" />
        </div>
        <div class="form-group" style="margin:0">
          <label class="form-label">* 官方发布页 / 文档 URL</label>
          <input v-model="modelValue.originMeta.officialDocUrl" class="form-input cli-mono" placeholder="https://help.vendor.com/cli" />
        </div>
        <div class="form-group" style="margin:0">
          <label class="form-label">采购 / 许可编号（可选）</label>
          <input v-model="modelValue.originMeta.licenseNo" class="form-input cli-mono" placeholder="如：PO-2026-ALI-088" />
        </div>
      </div>
    </div>

    <div v-else class="cli-dyn-card cli-dyn-card-violet">
      <div class="cli-dyn-card-hdr">
        <div class="cli-dyn-card-title">
          <strong style="color:#5b21b6">🌐 开源项目与许可证合规</strong>
          <span class="cli-dyn-tag" style="color:#5b21b6;border-color:#ddd6fe">随「来源类型」动态切换</span>
        </div>
        <span class="badge" :class="isCopyleftLicense ? 'badge-red' : 'badge-green'">
          {{ isCopyleftLicense ? '⚠ 强传染协议 · 需法务复核' : '✓ 商用合规' }}
        </span>
      </div>
      <div class="cli-dyn-grid-2">
        <div class="form-group" style="margin:0">
          <label class="form-label">* 开源仓库地址</label>
          <input v-model="modelValue.originMeta.repoUrl" class="form-input cli-mono" placeholder="https://github.com/org/repo" />
        </div>
        <div class="form-group" style="margin:0">
          <label class="form-label">开源许可证（License）</label>
          <select v-model="modelValue.originMeta.ossLicense" class="form-select">
            <option value="MIT">MIT</option>
            <option value="Apache-2.0">Apache-2.0</option>
            <option value="BSD-3-Clause">BSD-3-Clause</option>
            <option value="ISC">ISC</option>
            <option value="MPL-2.0">MPL-2.0</option>
            <option value="GPL-3.0">GPL-3.0（强传染性 · 需法务复核）</option>
            <option value="AGPL-3.0">AGPL-3.0（强传染性 · 需法务复核）</option>
            <option value="OTHER">其他协议</option>
          </select>
        </div>
      </div>
      <div style="font-size:11px;color:#64748b;margin-top:6px">
        {{ isCopyleftLicense
          ? '⚠ 检测到强传染性开源协议（GPL / AGPL），提交 BPMN 2.0 审批时将自动附加法务合规复核提示，并建议采用企业私服镜像隔离分发。'
          : '提示：切换为开源生态时已默认推荐「私服包管理器镜像」，防止员工本机直接从公网拉取未校验依赖包。' }}
      </div>
    </div>

    <!-- 动态区块 B：随「分发方式」4 态切换 -->
    <!-- 态 1：内网二进制托管 -->
    <div v-if="modelValue.installType === 'ARTIFACT'" class="cli-dyn-card cli-dyn-card-emerald">
      <div class="cli-dyn-card-hdr">
        <div class="cli-dyn-card-title">
          <strong style="color:#065f46">📦 内网二进制制品托管（多架构签名发布）</strong>
          <span class="cli-dyn-tag" style="color:#065f46;border-color:#a7f3d0">随「分发方式」联动</span>
        </div>
        <span class="badge badge-green">支持平台更新服务 & SHA-256 校验</span>
      </div>
      <div class="cli-arch-table">
        <div class="cli-arch-row cli-arch-head">
          <span>目标系统架构</span>
          <span>制品包 URL / 上传制品路径</span>
          <span>SHA-256 校验和</span>
        </div>
        <div v-for="arch in archDefs" :key="arch.key" class="cli-arch-row">
          <label class="cli-arch-check">
            <input v-model="modelValue.distribution.artifacts[arch.key].enabled" type="checkbox" />
            <span>{{ arch.label }}</span>
          </label>
          <div style="display:flex;gap:5px;align-items:center">
            <input
              v-model="modelValue.distribution.artifacts[arch.key].url"
              class="form-input cli-input-xs cli-mono"
              style="flex:1"
              :disabled="!modelValue.distribution.artifacts[arch.key].enabled"
              :placeholder="modelValue.distribution.artifacts[arch.key].uploadedFile ? `已上传：${modelValue.distribution.artifacts[arch.key].uploadedFile}` : `https://art.corp.internal/${cmdPreview}/${verPreview}-${arch.key}.tgz`"
            />
            <label
              v-if="cliCode && modelValue.distribution.artifacts[arch.key].enabled"
              class="btn btn-outline btn-sm"
              style="height:26px;padding:0 7px;font-size:11px;display:inline-flex;align-items:center;cursor:pointer;white-space:nowrap"
              title="上传真实二进制/压缩包并自动计算 SHA-256"
            >
              {{ uploadingArch === arch.key ? '上传中...' : '⬆ 上传包' }}
              <input type="file" style="display:none" @change="onUploadArtifact(arch.key, $event)" />
            </label>
          </div>
          <input
            v-model="modelValue.distribution.artifacts[arch.key].sha256"
            class="form-input cli-input-xs cli-mono"
            :disabled="!modelValue.distribution.artifacts[arch.key].enabled"
            placeholder="自动计算或填 SHA-256"
          />
        </div>
      </div>
      <div class="cli-code-preview">
        <div class="cli-code-preview-lbl">实时预览 · 平台受控安装与老版本更新命令</div>
        <code>ih cli install {{ cmdPreview }}@{{ verPreview }} &amp;&amp; ih cli upgrade {{ cmdPreview }}</code>
      </div>
    </div>

    <!-- 态 2：私服包管理器镜像 -->
    <div v-else-if="modelValue.installType === 'PACKAGE_MIRROR'" class="cli-dyn-card cli-dyn-card-blue">
      <div class="cli-dyn-card-hdr">
        <div class="cli-dyn-card-title">
          <strong style="color:#1e40af">🪞 企业私服包管理器镜像源</strong>
          <span class="cli-dyn-tag" style="color:#1e40af;border-color:#bfdbfe">随「分发方式」联动</span>
        </div>
        <span class="badge badge-blue">内网隔离 · 阻断公网投毒</span>
      </div>
      <div class="cli-dyn-grid-2" style="margin-bottom:8px">
        <div class="form-group" style="margin:0">
          <label class="form-label">包管理器类型</label>
          <select v-model="modelValue.distribution.mirrorManager" class="form-select">
            <option value="HOMEBREW">Homebrew Tap</option>
            <option value="NPM">npm / pnpm 私有仓</option>
            <option value="PYPI">PyPI / uv 私有源</option>
            <option value="GO_CARGO">Go Proxy / Cargo 私服</option>
            <option value="ARTIFACTORY">企业 Artifactory / Nexus</option>
          </select>
        </div>
        <div class="form-group" style="margin:0">
          <label class="form-label">* 私服包名</label>
          <input v-model="modelValue.distribution.packageName" class="form-input cli-mono" :placeholder="`corp/${cmdPreview}`" />
        </div>
      </div>
      <div class="form-group" style="margin:0 0 8px">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:4px">
          <label class="form-label" style="margin:0">* 企业私服镜像源地址</label>
          <button type="button" class="btn-link" style="font-size:11.5px" @click="checkExternalUrl(modelValue.distribution.mirrorUrl)">
            {{ checkingUrl ? '检测中...' : '⚡ 检测外联白名单' }}
          </button>
        </div>
        <input v-model="modelValue.distribution.mirrorUrl" class="form-input cli-mono" placeholder="https://mirror.corp.internal/homebrew-tap" />
        <div v-if="urlCheckState && urlCheckState.url === modelValue.distribution.mirrorUrl" class="cli-url-check" :class="urlCheckState.allowed ? 'ok' : 'err'">
          <span>{{ urlCheckState.allowed ? '✓ ' : '⛔ ' }}{{ urlCheckState.message }}</span>
          <button v-if="!urlCheckState.allowed && urlCheckState.canWhitelist" type="button" class="btn-link" style="font-size:11px;white-space:nowrap" @click="goToEgressWhitelist(urlCheckState.url)">去网络与外联安全加白 →</button>
        </div>
      </div>
      <div class="cli-code-preview">
        <div class="cli-code-preview-lbl">实时预览 · 私服安装与 ih 受控托管命令</div>
        <code>{{ mirrorInstallPreview }}</code>
      </div>
    </div>

    <!-- 态 3：商业/官方校验源 -->
    <div v-else-if="modelValue.installType === 'VENDOR_OFFICIAL'" class="cli-dyn-card cli-dyn-card-orange">
      <div class="cli-dyn-card-hdr">
        <div class="cli-dyn-card-title">
          <strong style="color:#9a3412">✅ 商业 / 官方校验源配置（供应链防篡改）</strong>
          <span class="cli-dyn-tag" style="color:#9a3412;border-color:#fed7aa">随「分发方式」联动</span>
        </div>
        <span class="badge badge-amber">✓ 联动「网络与外联安全」白名单</span>
      </div>
      <div class="form-group" style="margin:0 0 8px">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:4px">
          <label class="form-label" style="margin:0">* 官方下载源 / Release 基准 URL</label>
          <button type="button" class="btn-link" style="font-size:11.5px" @click="checkExternalUrl(modelValue.distribution.officialDownloadUrl)">
            {{ checkingUrl ? '检测中...' : '⚡ 检测外联白名单' }}
          </button>
        </div>
        <input v-model="modelValue.distribution.officialDownloadUrl" class="form-input cli-mono" :placeholder="`https://releases.vendor.com/${cmdPreview}/latest.tgz`" />
        <div v-if="urlCheckState && urlCheckState.url === modelValue.distribution.officialDownloadUrl" class="cli-url-check" :class="urlCheckState.allowed ? 'ok' : 'err'">
          <span>{{ urlCheckState.allowed ? '✓ ' : '⛔ ' }}{{ urlCheckState.message }}</span>
          <button v-if="!urlCheckState.allowed && urlCheckState.canWhitelist" type="button" class="btn-link" style="font-size:11px;white-space:nowrap" @click="goToEgressWhitelist(urlCheckState.url)">去网络与外联安全加白 →</button>
        </div>
      </div>
      <div class="cli-dyn-grid-2" style="margin-bottom:8px">
        <div class="form-group" style="margin:0">
          <label class="form-label">* 官方安装命令模板</label>
          <input v-model="modelValue.distribution.installCmdTemplate" class="form-input cli-mono" :placeholder="`brew install ${cmdPreview}`" />
        </div>
        <div class="form-group" style="margin:0">
          <label class="form-label">* 官方 SHA-256 / GPG 签名指纹</label>
          <input v-model="modelValue.distribution.officialSha256" class="form-input cli-mono" placeholder="sha256:8e4c9a127d0b..." />
        </div>
      </div>
      <div class="cli-code-preview">
        <div class="cli-code-preview-lbl">实时预览 · 校验官方签名后的受控接入命令</div>
        <code>ih cli install {{ cmdPreview }}@{{ verPreview }} --verify-sha256 {{ modelValue.distribution.officialSha256 || '<official-sha256>' }}</code>
      </div>
    </div>

    <!-- 态 4：云端沙箱镜像（免本地安装） -->
    <div v-else class="cli-dyn-card cli-dyn-card-sky">
      <div class="cli-dyn-card-hdr">
        <div class="cli-dyn-card-title">
          <strong style="color:#0369a1">☁️ 云端沙箱容器与强隔离配置</strong>
          <span class="cli-dyn-tag" style="color:#0369a1;border-color:#bae6fd">随「仅云端沙箱」联动</span>
        </div>
        <span class="badge badge-blue">零本地安装 · 密钥永不出机房</span>
      </div>
      <div class="cli-sky-info">
        仅云端沙箱模式：员工无需在个人电脑安装任何 CLI 二进制，直接在「AI 实验场」在线试跑，或一键封装为 MCP 工具供智能体安全调用。
      </div>
      <div class="cli-dyn-grid-2" style="margin-bottom:8px">
        <div class="form-group" style="margin:0">
          <label class="form-label">* 沙箱容器镜像地址</label>
          <input v-model="modelValue.sandboxConfig.image" class="form-input cli-mono" :placeholder="`registry.corp.internal/cli-sandbox/${cmdPreview}:${verPreview}`" />
        </div>
        <div class="form-group" style="margin:0">
          <label class="form-label">* 镜像内命令入口路径</label>
          <input v-model="modelValue.sandboxConfig.entrypoint" class="form-input cli-mono" :placeholder="`/usr/local/bin/${cmdPreview}`" />
        </div>
      </div>
      <div class="cli-dyn-grid-3" style="margin-bottom:8px">
        <div class="form-group" style="margin:0">
          <label class="form-label">CPU / 内存上限</label>
          <select v-model="modelValue.sandboxConfig.quota" class="form-select">
            <option value="0.5C / 512MB">0.5 Core / 512 MB</option>
            <option value="1C / 1GB">1 Core / 1 GB</option>
            <option value="2C / 2GB">2 Core / 2 GB</option>
          </select>
        </div>
        <div class="form-group" style="margin:0">
          <label class="form-label">单次执行超时</label>
          <select v-model.number="modelValue.sandboxConfig.timeoutSec" class="form-select">
            <option :value="15">15 秒</option>
            <option :value="30">30 秒</option>
            <option :value="60">60 秒</option>
            <option :value="120">120 秒</option>
          </select>
        </div>
        <div class="form-group" style="margin:0">
          <label class="form-label">沙箱网络隔离</label>
          <select v-model="modelValue.sandboxConfig.networkMode" class="form-select">
            <option value="DENY_ALL">完全禁止出网</option>
            <option value="ALLOWLIST_INTERNAL">仅允许白名单内网</option>
            <option value="ALLOWLIST_EGRESS">按外联安全白名单放行</option>
          </select>
        </div>
      </div>
      <div class="cli-code-preview">
        <div class="cli-code-preview-lbl">实时预览 · 云端沙箱调用入口（无本地二进制分发）</div>
        <code>POST /api/v1/cli/sandbox/run { "commandName": "{{ cmdPreview }}", "subcommand": "...", "args": [...] }</code>
      </div>
    </div>

    <!-- 动态区块 C：执行模式伴随配置（仅非 CLOUD_IMAGE 时渲染） -->
    <div v-if="modelValue.installType !== 'CLOUD_IMAGE' && modelValue.execMode === 'HYBRID'" class="cli-dyn-card cli-dyn-card-slate" style="padding:10px 12px">
      <div class="cli-dyn-card-hdr" style="margin-bottom:6px">
        <strong style="font-size:12px;color:#334155">☁️ 云端沙箱运行时（双模联动 · 供 AI 实验场试跑与 MCP 封装调用）</strong>
        <span class="cli-dyn-tag">双模必配</span>
      </div>
      <div class="cli-dyn-grid-2">
        <div class="form-group" style="margin:0">
          <label class="form-label">沙箱容器镜像地址</label>
          <input v-model="modelValue.sandboxConfig.image" class="form-input cli-mono" :placeholder="`registry.corp.internal/cli-sandbox/${cmdPreview}:${verPreview}`" />
        </div>
        <div class="form-group" style="margin:0">
          <label class="form-label">资源配额与出网隔离</label>
          <select v-model="modelValue.sandboxConfig.hybridProfile" class="form-select" @change="applyHybridProfile">
            <option value="0.5C/512MB · 30s · 仅白名单内网">0.5C / 512MB · 30s · 仅白名单内网</option>
            <option value="1C/1GB · 60s · 仅白名单外联">1C / 1GB · 60s · 仅白名单外联</option>
            <option value="0.5C/512MB · 15s · 完全禁止出网">0.5C / 512MB · 15s · 完全禁止出网</option>
          </select>
        </div>
      </div>
    </div>

    <div v-else-if="modelValue.installType !== 'CLOUD_IMAGE' && modelValue.execMode === 'LOCAL_WRAPPER'" class="cli-dyn-card cli-dyn-card-slate" style="padding:10px 12px">
      <div class="cli-dyn-card-hdr" style="margin-bottom:4px">
        <strong style="font-size:12px;color:#334155">🛡️ 本地受控执行策略（已隐藏云端沙箱配置）</strong>
        <span class="cli-dyn-tag">仅本地 ih</span>
      </div>
      <div style="font-size:11.5px;color:#475569;line-height:1.55">
        员工本机通过 <code>ih</code> 启动器换取 60 秒短时态票据并内存注入凭据（磁盘零落盘）；员工离职或吊销个人 PAT 后本地命令权限即时失效。
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed } from "vue";
import { useRouter } from "vue-router";
import { api, toast } from "../api.js";

const router = useRouter();
const props = defineProps({
  modelValue: { type: Object, required: true },
  commandName: { type: String, default: "" },
  version: { type: String, default: "v1.0.0" },
  cliCode: { type: String, default: "" },
});

const checkingUrl = ref(false);
const urlCheckState = ref(null);
const uploadingArch = ref("");

async function checkExternalUrl(url) {
  const u = (url || "").trim();
  if (!u) {
    toast("请先填写待检测的 URL 地址");
    return;
  }
  checkingUrl.value = true;
  try {
    const r = await api("/api/v1/console/clis/check-url", { method: "POST", body: { url: u } });
    urlCheckState.value = { url: u, allowed: !!r.allowed, canWhitelist: !!r.canWhitelist, message: r.message || (r.allowed ? "外联安全校验通过" : "已被外联安全策略拦截") };
  } catch (e) {
    urlCheckState.value = { url: u, allowed: false, canWhitelist: true, message: e.message };
  } finally {
    checkingUrl.value = false;
  }
}

function goToEgressWhitelist(url) {
  router.push({ path: "/console/c05", query: { prefillUrl: url } });
}

async function onUploadArtifact(archKey, ev) {
  const file = ev?.target?.files?.[0];
  if (!file || !props.cliCode) return;
  uploadingArch.value = archKey;
  try {
    const fd = new FormData();
    fd.append("file", file);
    fd.append("arch", archKey);
    const token = localStorage.getItem("mcp_session_token") || "";
    const resp = await fetch(`/api/v1/console/clis/${encodeURIComponent(props.cliCode)}/artifacts/upload?arch=${encodeURIComponent(archKey)}`, {
      method: "POST",
      headers: token ? { Authorization: `Bearer ${token}` } : {},
      body: fd,
    });
    const data = await resp.json();
    if (!resp.ok) throw new Error(data.message || "上传失败");
    props.modelValue.distribution.artifacts[archKey].uploadedFile = data.filename;
    props.modelValue.distribution.artifacts[archKey].sha256 = data.sha256;
    toast("✓ " + data.message);
  } catch (e) {
    toast("上传制品失败：" + e.message);
  } finally {
    uploadingArch.value = "";
    if (ev?.target) ev.target.value = "";
  }
}

const archDefs = [
  { key: "darwin-arm64", label: "macOS (arm64)" },
  { key: "linux-x64", label: "Linux (x86_64)" },
  { key: "windows-x64", label: "Windows (x64)" },
];

const cmdPreview = computed(() => (props.commandName || "my-cli").trim().toLowerCase() || "my-cli");
const verPreview = computed(() => {
  const v = (props.version || "v1.0.0").trim();
  return v ? (v.startsWith("v") ? v : "v" + v) : "v1.0.0";
});

const isCloudOnly = computed(() => props.modelValue.installType === "CLOUD_IMAGE" || props.modelValue.execMode === "CLOUD_SANDBOX");
const isCopyleftLicense = computed(() => ["GPL-3.0", "AGPL-3.0"].includes(props.modelValue.originMeta?.ossLicense));

const mirrorInstallPreview = computed(() => {
  const mgr = props.modelValue.distribution?.mirrorManager || "HOMEBREW";
  const url = props.modelValue.distribution?.mirrorUrl || "https://mirror.corp.internal/repo";
  const pkg = props.modelValue.distribution?.packageName || `corp/${cmdPreview.value}`;
  if (mgr === "NPM") return `npm i -g ${pkg}@${verPreview.value.replace(/^v/, "")} --registry=${url} && ih cli install ${cmdPreview.value}`;
  if (mgr === "PYPI") return `uv tool install ${pkg}==${verPreview.value.replace(/^v/, "")} --index-url ${url} && ih cli install ${cmdPreview.value}`;
  if (mgr === "GO_CARGO") return `GOPROXY=${url} go install ${pkg}@${verPreview.value} && ih cli install ${cmdPreview.value}`;
  if (mgr === "ARTIFACTORY") return `curl -fsSL ${url}/${pkg}/${verPreview.value}.tgz | tar -xz && ih cli install ${cmdPreview.value}`;
  return `brew tap corp/tap ${url} && ih cli install ${cmdPreview.value}@${verPreview.value}`;
});

function recommendedInstallTypeFor(origin) {
  if (origin === "VENDOR") return "VENDOR_OFFICIAL";
  if (origin === "OPENSOURCE") return "PACKAGE_MIRROR";
  return "ARTIFACT";
}

function onOriginChange(nextOrigin) {
  props.modelValue.sourceOrigin = nextOrigin;
  // Auto-suggest recommended distribution unless locked to cloud-only sandbox
  if (props.modelValue.installType !== "CLOUD_IMAGE" && props.modelValue.execMode !== "CLOUD_SANDBOX") {
    props.modelValue.installType = recommendedInstallTypeFor(nextOrigin);
  }
}

function onInstallTypeChange(nextInstallType) {
  props.modelValue.installType = nextInstallType;
  if (nextInstallType === "CLOUD_IMAGE") {
    props.modelValue.execMode = "CLOUD_SANDBOX";
  } else if (props.modelValue.execMode === "CLOUD_SANDBOX") {
    props.modelValue.execMode = "HYBRID";
  }
}

function onExecModeChange(nextExecMode) {
  props.modelValue.execMode = nextExecMode;
  if (nextExecMode === "CLOUD_SANDBOX") {
    props.modelValue.installType = "CLOUD_IMAGE";
  } else if (props.modelValue.installType === "CLOUD_IMAGE") {
    props.modelValue.installType = recommendedInstallTypeFor(props.modelValue.sourceOrigin);
  }
}

function applyHybridProfile() {
  const p = props.modelValue.sandboxConfig?.hybridProfile || "";
  if (p.includes("1C/1GB")) {
    props.modelValue.sandboxConfig.quota = "1C / 1GB";
    props.modelValue.sandboxConfig.timeoutSec = 60;
    props.modelValue.sandboxConfig.networkMode = "ALLOWLIST_EGRESS";
  } else if (p.includes("禁止出网")) {
    props.modelValue.sandboxConfig.quota = "0.5C / 512MB";
    props.modelValue.sandboxConfig.timeoutSec = 15;
    props.modelValue.sandboxConfig.networkMode = "DENY_ALL";
  } else {
    props.modelValue.sandboxConfig.quota = "0.5C / 512MB";
    props.modelValue.sandboxConfig.timeoutSec = 30;
    props.modelValue.sandboxConfig.networkMode = "ALLOWLIST_INTERNAL";
  }
}
</script>

<style scoped>
.cli-dyn-wrap {
  display: flex;
  flex-direction: column;
  gap: 11px;
  margin-bottom: 12px;
}
.cli-dyn-grid-3 {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}
.cli-dyn-grid-2 {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}
.cli-dyn-lbl-active {
  color: #1d4ed8 !important;
  font-weight: 600;
}
.cli-dyn-select-active {
  border-color: #2563eb !important;
  background-color: #ffffff;
}
.cli-dyn-card {
  border-radius: 10px;
  padding: 11px 13px;
  border: 1px solid #cbd5e1;
}
.cli-dyn-card-slate {
  background: #f8fafc;
  border-color: #cbd5e1;
}
.cli-dyn-card-amber {
  background: #fffbeb;
  border-color: #fde68a;
}
.cli-dyn-card-violet {
  background: #f5f3ff;
  border-color: #ddd6fe;
}
.cli-dyn-card-emerald {
  background: #ecfdf5;
  border-color: #a7f3d0;
}
.cli-dyn-card-blue {
  background: #eff6ff;
  border-color: #bfdbfe;
}
.cli-dyn-card-orange {
  background: #fff7ed;
  border-color: #fed7aa;
}
.cli-dyn-card-sky {
  background: #f0f9ff;
  border-color: #bae6fd;
}
.cli-dyn-card-hdr {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 8px;
}
.cli-dyn-card-title {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  font-size: 12.5px;
}
.cli-dyn-tag {
  font-size: 10.5px;
  padding: 1px 8px;
  border-radius: 99px;
  background: #ffffff;
  border: 1px solid #cbd5e1;
  color: #475569;
  font-weight: 500;
}
.cli-sky-info {
  background: #eff6ff;
  border: 1px solid #bfdbfe;
  border-radius: 7px;
  padding: 7px 10px;
  font-size: 11.5px;
  color: #1e40af;
  margin-bottom: 9px;
  line-height: 1.5;
}
.cli-arch-table {
  border: 1px solid #cbd5e1;
  border-radius: 7px;
  background: #ffffff;
  overflow: hidden;
  margin-bottom: 8px;
}
.cli-arch-row {
  display: grid;
  grid-template-columns: 138px 1.45fr 1fr;
  gap: 8px;
  align-items: center;
  padding: 6px 10px;
  border-top: 1px solid #f1f5f9;
}
.cli-arch-head {
  border-top: none;
  background: #f8fafc;
  font-size: 11px;
  font-weight: 700;
  color: #475569;
}
.cli-arch-check {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  font-weight: 500;
  color: #0f172a;
  cursor: pointer;
}
.cli-input-xs {
  padding: 4px 8px !important;
  font-size: 11.5px !important;
  height: 28px !important;
}
.cli-mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 11.5px;
}
.cli-code-preview {
  background: #0f172a;
  border-radius: 7px;
  padding: 8px 11px;
  color: #34d399;
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 11px;
  overflow-x: auto;
}
.cli-code-preview-lbl {
  font-family: inherit;
  font-size: 10.5px;
  color: #94a3b8;
  margin-bottom: 3px;
}
.cli-url-check {
  margin-top: 6px;
  padding: 6px 10px;
  border-radius: 7px;
  font-size: 11.5px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
}
.cli-url-check.ok {
  background: #ecfdf5;
  border: 1px solid #a7f3d0;
  color: #065f46;
}
.cli-url-check.err {
  background: #fef2f2;
  border: 1px solid #fecaca;
  color: #b91c1c;
}
@media (max-width: 720px) {
  .cli-dyn-grid-3, .cli-dyn-grid-2, .cli-arch-row {
    grid-template-columns: 1fr;
  }
}
</style>
