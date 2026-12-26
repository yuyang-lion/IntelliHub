/**
 * Global Enterprise Table Enhancer for IntelliHub
 * Automatically equips all `.data-table`, `.net-table`, and `.rbac-table` elements with:
 *  1. Column Width Drag-Resizing (8px edge handle, live vertical guideline + px tooltip, double-click reset)
 *  2. Column Pinning / Freezing (pin left / pin right / unpin via header pin menu OR "⚙ 列设置" panel)
 *  3. Per-table localStorage persistence (keyed by route + column header signature)
 *  4. Automatic sync across Vue pagination / filtering / dynamic row re-renders
 */

const TABLE_SELECTOR = "table.data-table, table.net-table, table.rbac-table";
const MIN_COL_WIDTH = 80;
const MAX_COL_WIDTH = 680;

const enhancedTables = new WeakMap();
let activePopover = null;
let dragGuide = null;
let dragBadge = null;

function injectStyles() {
  if (document.getElementById("ih-table-enhancer-styles")) return;
  const style = document.createElement("style");
  style.id = "ih-table-enhancer-styles";
  style.textContent = `
    .ih-tbl-toolbar {
      position: sticky;
      left: 0;
      display: flex;
      align-items: center;
      justify-content: flex-end;
      gap: 8px;
      padding: 6px 12px;
      background: #fafbfc;
      border-bottom: 1px solid #eef2f6;
      font-size: 12px;
      color: #64748b;
      z-index: 15;
    }
    .ih-tbl-toolbar-pill {
      font-size: 11px;
      font-weight: 600;
      padding: 2px 8px;
      border-radius: 999px;
      background: #eff6ff;
      color: #1d4ed8;
    }
    .ih-tbl-toolbar-reset {
      border: none;
      background: none;
      color: #64748b;
      font-size: 11.5px;
      cursor: pointer;
      padding: 2px 6px;
      border-radius: 5px;
    }
    .ih-tbl-toolbar-reset:hover {
      color: #dc2626;
      background: #fef2f2;
    }
    .ih-tbl-toolbar-btn {
      display: inline-flex;
      align-items: center;
      gap: 5px;
      height: 26px;
      padding: 0 9px;
      border: 1px solid #e2e8f0;
      border-radius: 6px;
      background: #ffffff;
      color: #334155;
      font-size: 11.5px;
      font-weight: 500;
      cursor: pointer;
      transition: all 0.12s ease;
    }
    .ih-tbl-toolbar-btn:hover {
      border-color: #93c5fd;
      color: #1d4ed8;
      background: #f8fbff;
    }
    th.ih-enhanced-th {
      position: relative;
      padding-right: 30px !important;
      white-space: nowrap;
      user-select: none;
    }
    .ih-th-pin {
      position: absolute;
      right: 9px;
      top: 50%;
      transform: translateY(-50%);
      width: 20px;
      height: 20px;
      padding: 0;
      border: 1px solid transparent;
      border-radius: 4px;
      background: transparent;
      color: #94a3b8;
      font-size: 11px;
      line-height: 1;
      display: inline-flex;
      align-items: center;
      justify-content: center;
      cursor: pointer;
      opacity: 0;
      transition: opacity 0.12s ease, background 0.12s ease, color 0.12s ease;
      z-index: 3;
    }
    th.ih-enhanced-th:hover .ih-th-pin,
    .ih-th-pin.pinned-left,
    .ih-th-pin.pinned-right {
      opacity: 1;
    }
    .ih-th-pin:hover {
      background: #e2e8f0;
      color: #0f172a;
    }
    .ih-th-pin.pinned-left {
      background: #dbeafe;
      color: #1d4ed8;
      border-color: #93c5fd;
    }
    .ih-th-pin.pinned-right {
      background: #d1fae5;
      color: #047857;
      border-color: #6ee7b7;
    }
    .ih-th-resizer {
      position: absolute;
      right: 0;
      top: 0;
      bottom: 0;
      width: 8px;
      cursor: col-resize;
      z-index: 4;
    }
    .ih-th-resizer::after {
      content: "";
      position: absolute;
      right: 2px;
      top: 22%;
      bottom: 22%;
      width: 2px;
      border-radius: 2px;
      background: transparent;
      transition: background 0.12s ease;
    }
    th.ih-enhanced-th:hover .ih-th-resizer::after {
      background: #cbd5e1;
    }
    .ih-th-resizer:hover::after,
    .ih-th-resizer.dragging::after {
      top: 0;
      bottom: 0;
      background: #2563eb;
    }
    th.ih-sticky-cell,
    td.ih-sticky-cell {
      position: sticky !important;
      background-clip: padding-box;
    }
    th.ih-sticky-cell {
      z-index: 12 !important;
      background: #f8fafc !important;
    }
    th.ih-sticky-cell.ih-pin-left {
      background: #f4f8ff !important;
    }
    th.ih-sticky-cell.ih-pin-right {
      background: #f2fbf7 !important;
    }
    td.ih-sticky-cell {
      z-index: 6 !important;
      background: #ffffff !important;
    }
    tr:hover > td.ih-sticky-cell {
      background: #f8fafc !important;
    }
    .ih-pin-left-edge {
      box-shadow: 6px 0 12px -6px rgba(15, 23, 42, 0.16) !important;
      border-right: 1px solid #cbd5e1 !important;
    }
    .ih-pin-right-edge {
      box-shadow: -6px 0 12px -6px rgba(15, 23, 42, 0.16) !important;
      border-left: 1px solid #cbd5e1 !important;
    }
    .ih-tbl-popover {
      position: fixed;
      z-index: 9999;
      background: #ffffff;
      border: 1px solid #cbd5e1;
      border-radius: 10px;
      box-shadow: 0 14px 36px rgba(15, 23, 42, 0.18);
      padding: 8px;
      min-width: 210px;
      font-family: inherit;
      font-size: 12.5px;
      color: #0f172a;
    }
    .ih-tbl-pop-head {
      display: flex;
      justify-content: space-between;
      align-items: center;
      padding: 4px 8px 8px;
      margin-bottom: 6px;
      border-bottom: 1px solid #f1f5f9;
      font-size: 12px;
      font-weight: 700;
      color: #334155;
    }
    .ih-tbl-pop-item {
      width: 100%;
      text-align: left;
      border: none;
      background: transparent;
      padding: 7px 10px;
      border-radius: 6px;
      font-size: 12.5px;
      color: #334155;
      cursor: pointer;
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 8px;
    }
    .ih-tbl-pop-item:hover {
      background: #f1f5f9;
      color: #0f172a;
    }
    .ih-tbl-pop-item.active {
      background: #eff6ff;
      color: #1d4ed8;
      font-weight: 600;
    }
    .ih-tbl-panel {
      width: 390px;
      max-width: 92vw;
      max-height: 70vh;
      display: flex;
      flex-direction: column;
      padding: 12px;
    }
    .ih-tbl-panel-body {
      overflow-y: auto;
      display: flex;
      flex-direction: column;
      gap: 10px;
      padding-right: 2px;
    }
    .ih-tbl-panel-sec {
      background: #f8fafc;
      border: 1px solid #eef2f6;
      border-radius: 8px;
      padding: 8px;
    }
    .ih-tbl-panel-sec-title {
      font-size: 11px;
      font-weight: 700;
      margin-bottom: 6px;
      color: #475569;
    }
    .ih-tbl-panel-row {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 8px;
      padding: 6px 8px;
      background: #ffffff;
      border: 1px solid #eef2f6;
      border-radius: 6px;
      margin-bottom: 4px;
    }
    .ih-tbl-panel-row:last-child {
      margin-bottom: 0;
    }
    .ih-tbl-col-name {
      font-size: 12px;
      font-weight: 600;
      color: #0f172a;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
      max-width: 145px;
    }
    .ih-tbl-col-w {
      font-size: 11px;
      color: #94a3b8;
      font-variant-numeric: tabular-nums;
      min-width: 42px;
      text-align: right;
    }
    .ih-tbl-pin-grp {
      display: inline-flex;
      gap: 3px;
      flex-shrink: 0;
    }
    .ih-tbl-pin-chip {
      border: 1px solid #e2e8f0;
      background: #f8fafc;
      color: #64748b;
      font-size: 10.5px;
      font-weight: 600;
      padding: 2px 6px;
      border-radius: 5px;
      cursor: pointer;
    }
    .ih-tbl-pin-chip:hover {
      border-color: #cbd5e1;
      color: #0f172a;
    }
    .ih-tbl-pin-chip.active-left {
      background: #2563eb;
      border-color: #2563eb;
      color: #ffffff;
    }
    .ih-tbl-pin-chip.active-none {
      background: #0f172a;
      border-color: #0f172a;
      color: #ffffff;
    }
    .ih-tbl-pin-chip.active-right {
      background: #059669;
      border-color: #059669;
      color: #ffffff;
    }
    .ih-drag-guide {
      position: fixed;
      width: 2px;
      background: #2563eb;
      z-index: 9998;
      pointer-events: none;
    }
    .ih-drag-badge {
      position: fixed;
      z-index: 9999;
      background: #0f172a;
      color: #ffffff;
      font-size: 11px;
      font-weight: 600;
      padding: 3px 8px;
      border-radius: 6px;
      pointer-events: none;
      box-shadow: 0 4px 12px rgba(15, 23, 42, 0.25);
    }
  `;
  document.head.appendChild(style);
}

function closePopover() {
  if (activePopover) {
    activePopover.remove();
    activePopover = null;
  }
}

function getHeaderLabel(th, idx) {
  const clone = th.cloneNode(true);
  clone.querySelectorAll("[data-ih-tbl-ui]").forEach((el) => el.remove());
  const txt = (clone.textContent || "").replace(/\s+/g, " ").trim();
  return txt || `列 ${idx + 1}`;
}

function getStorageKey(table) {
  const ths = Array.from(table.querySelectorAll("thead tr:first-child > th"));
  const sig = ths.map((th, i) => getHeaderLabel(th, i)).join("|");
  return `ih_tbl_cfg_v1::${window.location.pathname}::${sig}`;
}

function loadState(key) {
  try {
    const raw = localStorage.getItem(key);
    if (raw) {
      const parsed = JSON.parse(raw);
      return {
        widths: parsed && typeof parsed.widths === "object" ? parsed.widths : {},
        pins: parsed && typeof parsed.pins === "object" ? parsed.pins : {},
      };
    }
  } catch {}
  return { widths: {}, pins: {} };
}

function saveState(key, state) {
  try {
    if (!Object.keys(state.widths).length && !Object.keys(state.pins).length) {
      localStorage.removeItem(key);
    } else {
      localStorage.setItem(key, JSON.stringify(state));
    }
  } catch {}
}

function ensureScrollContainer(table) {
  const parent = table.parentElement;
  if (!parent) return;
  const cs = window.getComputedStyle(parent);
  if (cs.overflowX === "visible" || cs.overflowX === "hidden") {
    parent.style.overflowX = "auto";
  }
  // Ensure up to 2 ancestor wrapper cards don't have overflow:hidden which breaks position:sticky
  let anc = parent.parentElement;
  for (let depth = 0; depth < 2 && anc && anc !== document.body; depth++) {
    const acs = window.getComputedStyle(anc);
    if (acs.overflowX === "hidden" && acs.overflowY === "hidden") {
      anc.style.overflowX = "visible";
      anc.style.overflowY = "visible";
    }
    anc = anc.parentElement;
  }
}

function applyTableLayout(ctx) {
  const { table, state } = ctx;
  const ths = Array.from(table.querySelectorAll("thead tr:first-child > th"));
  if (ths.length < 2) return;

  const hasCustomWidths = Object.keys(state.widths).length > 0;
  const hasPins = Object.keys(state.pins).length > 0;

  if (hasCustomWidths || hasPins) {
    ensureScrollContainer(table);
    table.style.borderCollapse = "separate";
    table.style.borderSpacing = "0";
    table.style.width = "max-content";
    table.style.minWidth = "100%";
  } else {
    table.style.borderCollapse = "";
    table.style.borderSpacing = "";
    table.style.width = "";
    table.style.minWidth = "";
  }

  // Step 1: Apply column widths & reset previous sticky classes
  const rows = Array.from(table.querySelectorAll("tbody > tr"));
  ths.forEach((th, idx) => {
    const w = state.widths[idx];
    if (w) {
      th.style.width = `${w}px`;
      th.style.minWidth = `${w}px`;
      th.style.maxWidth = `${w}px`;
    } else {
      th.style.width = "";
      th.style.minWidth = "";
      th.style.maxWidth = "";
    }
    th.classList.remove("ih-sticky-cell", "ih-pin-left", "ih-pin-right", "ih-pin-left-edge", "ih-pin-right-edge");
    th.style.left = "";
    th.style.right = "";

    const pinBtn = th.querySelector(".ih-th-pin");
    if (pinBtn) {
      const p = state.pins[idx];
      pinBtn.classList.toggle("pinned-left", p === "left");
      pinBtn.classList.toggle("pinned-right", p === "right");
      pinBtn.title = p === "left" ? "已固定在左侧（点击调整）" : p === "right" ? "已固定在右侧（点击调整）" : "固定此列";
      pinBtn.textContent = p === "left" ? "左" : p === "right" ? "右" : "📌";
    }
  });

  for (const tr of rows) {
    const tds = Array.from(tr.children).filter((el) => el.tagName === "TD");
    if (tds.length !== ths.length) continue; // skip colspan empty/group rows
    tds.forEach((td, idx) => {
      const w = state.widths[idx];
      if (w) {
        td.style.width = `${w}px`;
        td.style.minWidth = `${w}px`;
        td.style.maxWidth = `${w}px`;
      } else {
        td.style.width = "";
        td.style.minWidth = "";
        td.style.maxWidth = "";
      }
      td.classList.remove("ih-sticky-cell", "ih-pin-left", "ih-pin-right", "ih-pin-left-edge", "ih-pin-right-edge");
      td.style.left = "";
      td.style.right = "";
    });
  }

  // Step 2: Calculate cumulative sticky offsets for pinned columns
  if (hasPins) {
    const leftIndices = [];
    const rightIndices = [];
    ths.forEach((_, idx) => {
      if (state.pins[idx] === "left") leftIndices.push(idx);
      else if (state.pins[idx] === "right") rightIndices.push(idx);
    });

    let accLeft = 0;
    leftIndices.forEach((idx, pos) => {
      const th = ths[idx];
      const offset = accLeft;
      const measured = Math.round(state.widths[idx] || th.getBoundingClientRect().width || 120);
      accLeft += measured;
      const isEdge = pos === leftIndices.length - 1;

      th.classList.add("ih-sticky-cell", "ih-pin-left");
      if (isEdge) th.classList.add("ih-pin-left-edge");
      th.style.left = `${offset}px`;

      for (const tr of rows) {
        const tds = Array.from(tr.children).filter((el) => el.tagName === "TD");
        if (tds.length !== ths.length) continue;
        const td = tds[idx];
        td.classList.add("ih-sticky-cell", "ih-pin-left");
        if (isEdge) td.classList.add("ih-pin-left-edge");
        td.style.left = `${offset}px`;
      }
    });

    let accRight = 0;
    [...rightIndices].reverse().forEach((idx, pos) => {
      const th = ths[idx];
      const offset = accRight;
      const measured = Math.round(state.widths[idx] || th.getBoundingClientRect().width || 120);
      accRight += measured;
      const isEdge = pos === rightIndices.length - 1;

      th.classList.add("ih-sticky-cell", "ih-pin-right");
      if (isEdge) th.classList.add("ih-pin-right-edge");
      th.style.right = `${offset}px`;

      for (const tr of rows) {
        const tds = Array.from(tr.children).filter((el) => el.tagName === "TD");
        if (tds.length !== ths.length) continue;
        const td = tds[idx];
        td.classList.add("ih-sticky-cell", "ih-pin-right");
        if (isEdge) td.classList.add("ih-pin-right-edge");
        td.style.right = `${offset}px`;
      }
    });
  }

  updateToolbar(ctx);
}

function updateToolbar(ctx) {
  if (!ctx.toolbar) return;
  const pinCount = Object.keys(ctx.state.pins).length;
  const widthCount = Object.keys(ctx.state.widths).length;
  const pill = ctx.toolbar.querySelector(".ih-tbl-toolbar-pill");
  const resetBtn = ctx.toolbar.querySelector(".ih-tbl-toolbar-reset");
  if (pinCount > 0 || widthCount > 0) {
    const parts = [];
    if (pinCount > 0) parts.push(`已锁定 ${pinCount} 列`);
    if (widthCount > 0) parts.push(`已调宽 ${widthCount} 列`);
    pill.textContent = parts.join(" · ");
    pill.style.display = "inline-flex";
    resetBtn.style.display = "inline-flex";
  } else {
    pill.style.display = "none";
    resetBtn.style.display = "none";
  }
}

function setPin(ctx, idx, dir) {
  if (dir === "left" || dir === "right") {
    ctx.state.pins[idx] = dir;
  } else {
    delete ctx.state.pins[idx];
  }
  saveState(ctx.storageKey, ctx.state);
  applyTableLayout(ctx);
}

function resetColWidth(ctx, idx) {
  delete ctx.state.widths[idx];
  saveState(ctx.storageKey, ctx.state);
  applyTableLayout(ctx);
}

function resetAll(ctx) {
  ctx.state.widths = {};
  ctx.state.pins = {};
  saveState(ctx.storageKey, ctx.state);
  applyTableLayout(ctx);
}

function positionPopover(pop, anchorEl) {
  document.body.appendChild(pop);
  const rect = anchorEl.getBoundingClientRect();
  const pw = pop.offsetWidth || 240;
  const ph = pop.offsetHeight || 200;
  let left = rect.right - pw;
  if (left < 12) left = Math.max(12, rect.left);
  if (left + pw > window.innerWidth - 12) left = window.innerWidth - pw - 12;
  let top = rect.bottom + 6;
  if (top + ph > window.innerHeight - 12) {
    top = Math.max(12, rect.top - ph - 6);
  }
  pop.style.left = `${Math.round(left)}px`;
  pop.style.top = `${Math.round(top)}px`;
  activePopover = pop;
}

function openHeaderMenu(ctx, idx, th, anchorEl) {
  closePopover();
  const pop = document.createElement("div");
  pop.className = "ih-tbl-popover";
  pop.dataset.ihTblUi = "1";

  const label = getHeaderLabel(th, idx);
  const curPin = ctx.state.pins[idx] || "none";

  const head = document.createElement("div");
  head.className = "ih-tbl-pop-head";
  head.textContent = `列操作 · ${label}`;
  pop.appendChild(head);

  const items = [
    { label: "📌 固定到左侧", active: curPin === "left", onClick: () => setPin(ctx, idx, "left") },
    { label: "📌 固定到右侧", active: curPin === "right", onClick: () => setPin(ctx, idx, "right") },
    { label: "✕ 取消固定（跟随滚动）", active: curPin === "none", onClick: () => setPin(ctx, idx, "none") },
    { label: "↔ 重置本列宽度", active: false, onClick: () => resetColWidth(ctx, idx) },
  ];
  for (const it of items) {
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = `ih-tbl-pop-item${it.active ? " active" : ""}`;
    btn.textContent = it.label;
    btn.addEventListener("click", (e) => {
      e.stopPropagation();
      it.onClick();
      closePopover();
    });
    pop.appendChild(btn);
  }

  positionPopover(pop, anchorEl);
}

function openColumnsPanel(ctx, anchorEl) {
  closePopover();
  const ths = Array.from(ctx.table.querySelectorAll("thead tr:first-child > th"));
  const pop = document.createElement("div");
  pop.className = "ih-tbl-popover ih-tbl-panel";
  pop.dataset.ihTblUi = "1";

  const head = document.createElement("div");
  head.className = "ih-tbl-pop-head";
  const titleSpan = document.createElement("span");
  titleSpan.textContent = `列设置（共 ${ths.length} 列）`;
  const resetLink = document.createElement("button");
  resetLink.type = "button";
  resetLink.className = "ih-tbl-toolbar-reset";
  resetLink.style.color = "#2563eb";
  resetLink.textContent = "↺ 恢复默认";
  resetLink.addEventListener("click", (e) => {
    e.stopPropagation();
    resetAll(ctx);
    openColumnsPanel(ctx, anchorEl);
  });
  head.appendChild(titleSpan);
  head.appendChild(resetLink);
  pop.appendChild(head);

  const body = document.createElement("div");
  body.className = "ih-tbl-panel-body";

  const groups = [
    { key: "left", title: "固定在左侧", color: "#1d4ed8", cols: [] },
    { key: "none", title: "中间横向滚动列", color: "#475569", cols: [] },
    { key: "right", title: "固定在右侧", color: "#047857", cols: [] },
  ];
  ths.forEach((th, idx) => {
    const p = ctx.state.pins[idx] || "none";
    const g = groups.find((x) => x.key === p) || groups[1];
    const widthVal = Math.round(ctx.state.widths[idx] || th.getBoundingClientRect().width || 0);
    g.cols.push({ idx, name: getHeaderLabel(th, idx), widthVal, pin: p });
  });

  for (const g of groups) {
    if (!g.cols.length) continue;
    const sec = document.createElement("div");
    sec.className = "ih-tbl-panel-sec";
    const st = document.createElement("div");
    st.className = "ih-tbl-panel-sec-title";
    st.style.color = g.color;
    st.textContent = `${g.title}（${g.cols.length}）`;
    sec.appendChild(st);

    for (const c of g.cols) {
      const row = document.createElement("div");
      row.className = "ih-tbl-panel-row";

      const nm = document.createElement("span");
      nm.className = "ih-tbl-col-name";
      nm.textContent = c.name;
      nm.title = c.name;

      const rightWrap = document.createElement("div");
      rightWrap.style.display = "inline-flex";
      rightWrap.style.alignItems = "center";
      rightWrap.style.gap = "8px";

      const wSpan = document.createElement("span");
      wSpan.className = "ih-tbl-col-w";
      wSpan.textContent = c.widthVal ? `${c.widthVal}px` : "自动";

      const grp = document.createElement("div");
      grp.className = "ih-tbl-pin-grp";
      for (const [mode, lbl] of [
        ["left", "左固定"],
        ["none", "不固定"],
        ["right", "右固定"],
      ]) {
        const b = document.createElement("button");
        b.type = "button";
        b.className = `ih-tbl-pin-chip${c.pin === mode ? ` active-${mode}` : ""}`;
        b.textContent = lbl;
        b.addEventListener("click", (e) => {
          e.stopPropagation();
          setPin(ctx, c.idx, mode);
          openColumnsPanel(ctx, anchorEl);
        });
        grp.appendChild(b);
      }

      rightWrap.appendChild(wSpan);
      rightWrap.appendChild(grp);
      row.appendChild(nm);
      row.appendChild(rightWrap);
      sec.appendChild(row);
    }
    body.appendChild(sec);
  }

  pop.appendChild(body);
  positionPopover(pop, anchorEl);
}

function startColumnResize(ctx, idx, th, handleEl, startEvent) {
  startEvent.preventDefault();
  startEvent.stopPropagation();
  closePopover();

  const startX = startEvent.clientX;
  const startWidth = Math.round(th.getBoundingClientRect().width || 120);
  const tableRect = ctx.table.getBoundingClientRect();

  handleEl.classList.add("dragging");
  document.body.style.cursor = "col-resize";

  dragGuide = document.createElement("div");
  dragGuide.className = "ih-drag-guide";
  dragGuide.style.top = `${Math.max(0, tableRect.top)}px`;
  dragGuide.style.height = `${Math.min(window.innerHeight - Math.max(0, tableRect.top), tableRect.height)}px`;
  dragGuide.style.left = `${startX}px`;
  document.body.appendChild(dragGuide);

  dragBadge = document.createElement("div");
  dragBadge.className = "ih-drag-badge";
  dragBadge.textContent = `${startWidth} px`;
  dragBadge.style.left = `${startX + 10}px`;
  dragBadge.style.top = `${Math.max(8, startEvent.clientY - 28)}px`;
  document.body.appendChild(dragBadge);

  let latestWidth = startWidth;

  function onMove(ev) {
    const delta = ev.clientX - startX;
    latestWidth = Math.max(MIN_COL_WIDTH, Math.min(MAX_COL_WIDTH, Math.round(startWidth + delta)));
    ctx.state.widths[idx] = latestWidth;
    applyTableLayout(ctx);
    if (dragGuide) dragGuide.style.left = `${ev.clientX}px`;
    if (dragBadge) {
      dragBadge.textContent = `${latestWidth} px`;
      dragBadge.style.left = `${Math.min(window.innerWidth - 72, ev.clientX + 10)}px`;
      dragBadge.style.top = `${Math.max(8, ev.clientY - 28)}px`;
    }
  }

  function onUp() {
    handleEl.classList.remove("dragging");
    document.body.style.cursor = "";
    if (dragGuide) {
      dragGuide.remove();
      dragGuide = null;
    }
    if (dragBadge) {
      dragBadge.remove();
      dragBadge = null;
    }
    window.removeEventListener("mousemove", onMove);
    window.removeEventListener("mouseup", onUp);
    saveState(ctx.storageKey, ctx.state);
    applyTableLayout(ctx);
  }

  window.addEventListener("mousemove", onMove);
  window.addEventListener("mouseup", onUp);
}

function enhanceTable(table) {
  if (!table || table.dataset.noEnhance === "true") return;
  const ths = Array.from(table.querySelectorAll("thead tr:first-child > th"));
  if (ths.length < 2) return;

  const existing = enhancedTables.get(table);
  const key = getStorageKey(table);
  if (existing) {
    if (existing.storageKey !== key || existing.colCount !== ths.length) {
      // Headers changed (e.g. dynamic tab switch in same table) -> reload state and rebuild handles
      existing.storageKey = key;
      existing.colCount = ths.length;
      existing.state = loadState(key);
      attachHeaderControls(existing);
      applyTableLayout(existing);
    }
    return;
  }

  const ctx = {
    table,
    storageKey: key,
    colCount: ths.length,
    state: loadState(key),
    toolbar: null,
    rafId: 0,
  };
  enhancedTables.set(table, ctx);

  // Inject compact "⚙ 列设置" toolbar directly before this specific table
  const parent = table.parentElement;
  const prevToolbar = table.previousElementSibling && table.previousElementSibling.classList.contains("ih-tbl-toolbar")
    ? table.previousElementSibling
    : null;
  if (parent && !prevToolbar) {
    const bar = document.createElement("div");
    bar.className = "ih-tbl-toolbar";
    bar.dataset.ihTblUi = "1";

    const pill = document.createElement("span");
    pill.className = "ih-tbl-toolbar-pill";
    pill.style.display = "none";

    const resetBtn = document.createElement("button");
    resetBtn.type = "button";
    resetBtn.className = "ih-tbl-toolbar-reset";
    resetBtn.textContent = "恢复默认";
    resetBtn.style.display = "none";
    resetBtn.addEventListener("click", (e) => {
      e.stopPropagation();
      resetAll(ctx);
    });

    const cfgBtn = document.createElement("button");
    cfgBtn.type = "button";
    cfgBtn.className = "ih-tbl-toolbar-btn";
    cfgBtn.textContent = "⚙ 列设置";
    cfgBtn.addEventListener("click", (e) => {
      e.stopPropagation();
      openColumnsPanel(ctx, cfgBtn);
    });

    bar.appendChild(pill);
    bar.appendChild(resetBtn);
    bar.appendChild(cfgBtn);
    parent.insertBefore(bar, table);
    ctx.toolbar = bar;
  } else if (prevToolbar) {
    ctx.toolbar = prevToolbar;
  }

  attachHeaderControls(ctx);
  applyTableLayout(ctx);

  // Observe tbody mutations so newly paginated/filtered rows always keep sticky & width styles
  const tbody = table.querySelector("tbody");
  if (tbody) {
    const tbodyObs = new MutationObserver(() => {
      if (ctx.rafId) cancelAnimationFrame(ctx.rafId);
      ctx.rafId = requestAnimationFrame(() => {
        ctx.rafId = 0;
        applyTableLayout(ctx);
      });
    });
    tbodyObs.observe(tbody, { childList: true });
  }
}

function attachHeaderControls(ctx) {
  const ths = Array.from(ctx.table.querySelectorAll("thead tr:first-child > th"));
  ths.forEach((th, idx) => {
    th.classList.add("ih-enhanced-th");
    // Remove stale handles if re-attaching
    th.querySelectorAll("[data-ih-tbl-ui]").forEach((el) => el.remove());

    const pinBtn = document.createElement("button");
    pinBtn.type = "button";
    pinBtn.className = "ih-th-pin";
    pinBtn.dataset.ihTblUi = "1";
    pinBtn.textContent = "📌";
    pinBtn.title = "固定此列";
    pinBtn.addEventListener("click", (e) => {
      e.stopPropagation();
      openHeaderMenu(ctx, idx, th, pinBtn);
    });

    const resizer = document.createElement("span");
    resizer.className = "ih-th-resizer";
    resizer.dataset.ihTblUi = "1";
    resizer.title = "拖动调整列宽（双击恢复默认）";
    resizer.addEventListener("mousedown", (e) => startColumnResize(ctx, idx, th, resizer, e));
    resizer.addEventListener("dblclick", (e) => {
      e.stopPropagation();
      resetColWidth(ctx, idx);
    });

    th.appendChild(pinBtn);
    th.appendChild(resizer);
  });
}

function scanAllTables() {
  document.querySelectorAll(TABLE_SELECTOR).forEach((tbl) => enhanceTable(tbl));
}

export function installTableEnhancer() {
  if (typeof window === "undefined" || typeof document === "undefined") return;
  if (window.__ihTableEnhancerInstalled) return;
  window.__ihTableEnhancerInstalled = true;

  injectStyles();

  document.addEventListener("click", (e) => {
    if (activePopover && !activePopover.contains(e.target)) {
      closePopover();
    }
  });
  window.addEventListener("keydown", (e) => {
    if (e.key === "Escape") closePopover();
  });
  window.addEventListener("resize", () => {
    closePopover();
    document.querySelectorAll(TABLE_SELECTOR).forEach((tbl) => {
      const ctx = enhancedTables.get(tbl);
      if (ctx) applyTableLayout(ctx);
    });
  });

  let scheduled = 0;
  const scheduleScan = () => {
    if (scheduled) return;
    scheduled = requestAnimationFrame(() => {
      scheduled = 0;
      scanAllTables();
    });
  };

  const rootObs = new MutationObserver(scheduleScan);
  rootObs.observe(document.body, { childList: true, subtree: true });
  scheduleScan();
}
