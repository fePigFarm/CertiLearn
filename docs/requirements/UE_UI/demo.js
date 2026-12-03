"use strict";

const demoRoot = document.getElementById("demo");
const demoDialog = document.getElementById("demo-dialog");
const demoLive = document.getElementById("demo-live");
const scenarioPicker = document.getElementById("scenario");
const fmtDate = new Intl.DateTimeFormat("zh-CN", { dateStyle: "short", timeStyle: "short", timeZone: "Asia/Shanghai" });
const statusText = {
  pending: "待支付", paid: "已支付", closed: "已关闭", selling: "销售中", draft: "草稿", stopped: "已停售",
  success: "成功", failed: "失败", revoked: "已撤回", ready: "已开课"
};
const hue = { pending:"warning", paid:"success", selling:"success", stopped:"warning", success:"success", failed:"danger", ready:"success", revoked:"danger" };
const scenarios = {
  shop:"S01", price:"S04", expiry:"S08", refund:"S11", refundFailure:"S11", learning:"S16", publish:"T12", content:"T11", rbac:"A03"
};
const requiresStudent = new Set(["S07","S08","S09","S10","S11","S12","S13","S14","S15","S16","S17","S18"]);
let state = createDemoState();
let ui = initialUi();

function initialUi() {
  return {
    screen: "S01", product: "econ", project: "builder", year: "2026", subject: "", productType: "", projectFilter: "", catalogQuery: "",
    order: state.orders[0]?.no, version: "eco26", lesson: "eco01", picked: [], quote: "", requestCounter: 0, intent: "",
    afterLogin: "", orderFilter: "", editingProduct: "management", editingVersion: "eco26", productDraft: null, problems: {}, dialogAction: null, deny: ""
  };
}

const html = escapeHtml;
const money = cents => "¥" + priceValue(cents);
const date = stamp => stamp === null || stamp === undefined ? "—" : fmtDate.format(stamp);
const type = value => value === "bundle" ? "双科／多科套餐" : "单科商品";
const badge = (status, label = statusText[status] || status) => '<span class="badge ' + (hue[status] || "") + '">' + html(label) + "</span>";
const notice = (msg, tone = "") => '<p class="demo-alert ' + tone + '" ' + (tone === "danger" ? 'role="alert"' : "") + ">" + html(msg) + "</p>";
const btn = (label, action, value = "", cls = "secondary", opts = "") =>
  '<button type="button" class="button ' + cls + '" data-action="' + action + '" data-value="' + html(value) + '" ' + opts + ">" + html(label) + "</button>";
const control = (label, value, active) => '<button type="button" class="demo-tab" data-action="go" data-value="' + value + '"' +
  (active ? ' aria-current="page"' : "") + ">" + html(label) + "</button>";
const back = (label, page) => btn("← " + label,"go",page,"tertiary demo-back");
const title = (t, description = "", kicker = "") =>
  (kicker ? '<p class="section-kicker">' + html(kicker) + "</p>" : "") + '<h3 class="demo-title" tabindex="-1">' + html(t) + "</h3>" +
  (description ? '<p class="demo-lead">' + html(description) + "</p>" : "");
const block = (label, body) => '<section class="demo-card"><h4>' + html(label) + "</h4>" + body + "</section>";
const ul = lines => '<ul class="demo-rows">' + lines.map(line => "<li>" + line + "</li>").join("") + "</ul>";
const wrap = body => '<div class="demo-body">' + body + "</div>";
const img = (id, lazy = true) => '<img src="assets/' + id + '.webp" width="1200" height="719" alt=""' + (lazy ? ' loading="lazy"' : "") + ">";
const rowName = (text, hint) => "<div><strong>" + html(text) + "</strong>" + (hint ? '<p class="demo-small">' + html(hint) + "</p>" : "") + "</div>";
const selected = (actual,wanted) => actual === wanted ? " selected" : "";
const selectField = (label,id,options,attributes = "") => '<div class="field"><label for="' + id + '">' + html(label) +
  '</label><select id="' + id + '" ' + attributes + ">" + options + "</select></div>";
const checked = on => on ? " checked" : "";
const disabled = on => on ? " disabled" : "";
const demoSec = seconds => `${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2,"0")}`;
const refundStatus = obj => ({ pending:"退款处理中", success:"退款成功", failed:"退款失败" })[obj.status];
const courseOf = id => sampleCourses[id];
const currentOrder = () => ownedOrder(state,ui.order) || (!ui.order ? state.orders.find(o => o.owner === state.user) : undefined);
const canSeeProducts = () => can(state,"product.menu");
const canPublish = () => can(state,"product.menu","product.publish","product.api");
const canEdit = () => can(state,"product.menu","product.edit","product.api");
const canProcess = () => can(state,"refund.menu","refund.process","refund.api");
const surface = () => ui.screen[0] === "S" ? "learner" : (ui.screen[0] === "T" || (ui.screen === "A05" && ui.deny)) ? "teaching" : "platform";
const currentVersion = () => courseOf(ui.version);
const rowsForMine = () => Object.values(state.records).filter(record => record.student === state.user).sort((a,b) => b.updatedAt - a.updatedAt);
const lessonRecord = id => state.records[state.user + ":" + id];

function announce(message) {
  demoLive.textContent = message;
}

function goTo(page, options = {}) {
  if (!samplePages.has(page)) return;
  const requested = page;
  if (requiresStudent.has(page) && !state.user) {
    ui.afterLogin = page;
    page = "S05";
  }
  const guards = { T09:"version.menu", T11:"video.menu", T12:"product.menu", T13:"order.menu", T14:"refund.menu" };
  if (guards[page] && !can(state,guards[page])) {
    ui.deny = screenById.get(page).title;
    page = "A05";
  } else if (page !== "A05") {
    ui.deny = "";
  }
  if (page !== ui.screen) ui.problems = {};
  ui.screen = page;
  if (options.history !== false && location.hash !== "#" + page) {
    window.history.pushState({ demo: page }, "", "#" + page);
  }
  render();
  if (options.scroll) document.getElementById("preview").scrollIntoView({ block: "start" });
  if (options.focus !== false) {
    const heading = demoRoot.querySelector(".demo-title");
    heading?.focus({ preventScroll: true });
    if (!options.scroll && heading) {
      const { top, bottom } = heading.getBoundingClientRect();
      const header = document.querySelector(".doc-header");
      const covered = getComputedStyle(header).position === "sticky" ? header.offsetHeight + 4 : 0;
      if (top < covered || bottom > window.innerHeight) heading.scrollIntoView({ block: "start" });
    }
  }
  if (requested !== page && page === "A05") announce("访问受限。");
}

function loadScenario(id, scroll = false) {
  if (!scenarios[id]) return;
  state = createDemoState(id);
  ui = initialUi();
  scenarioPicker.value = id;
  goTo(scenarios[id],{ scroll, focus: scroll });
  announce("已载入演练场景。");
}

function render() {
  const focus = document.activeElement;
  const activeAction = demoRoot.contains(focus) && focus.dataset.action ? [focus.dataset.action,focus.dataset.value] : null;
  const current = surface();
  document.querySelectorAll("[data-surface]").forEach(b => { b.setAttribute("aria-pressed", String(b.dataset.surface === current)); });
  demoRoot.dataset.screen = ui.screen;
  demoRoot.innerHTML = current === "learner" ? learnerShell() : adminShell(current);
  document.getElementById("demo-label").textContent = surfaceLabels[ui.screen[0]] + " · " + screenById.get(ui.screen).title;
  document.getElementById("demo-spec").href = "#screen-" + ui.screen;
  if (activeAction) {
    Array.from(demoRoot.querySelectorAll("[data-action]")).find(el => el.dataset.action === activeAction[0] && el.dataset.value === activeAction[1] && !el.disabled)?.focus({ preventScroll: true });
  }
}

function learnerShell() {
  const home = '<button type="button" class="brand demo-brand" data-action="go" data-value="S01"><span class="brand-mark" aria-hidden="true">' + iconOf("book-open") + '</span><span>CertiLearn<small>职业资格培训</small></span></button>';
  const nav = [["发现课程","S01"],["我的课程","S14"],["我的订单","S10"],["学习记录","S17"]].map(([label, page]) => control(label,page,ui.screen === page)).join("");
  const cartName = "购物车" + (cartFor(state).length ? " " + cartFor(state).length : "");
  const cartButton = '<button type="button" class="button tertiary" data-action="go" data-value="S04">' + htmlIcon("shopping-cart") + html(cartName) + "</button>";
  const user = btn(state.user ? state.userName : "登录","go",state.user ? "S18" : "S05","secondary");
  const pages = {
    S01:storePage, S02:projectPage, S03:productPage, S04:cartPage, S05:() => authPage(false), S06:() => authPage(true),
    S07:checkoutPage, S08:paymentPage, S09:resultPage, S10:ordersPage, S11:orderPage, S12:refundForm, S13:refundPage,
    S14:myCourses, S15:coursePage, S16:playerPage, S17:historyPage, S18:accountPage
  };
  return '<header class="demo-head">' + home + '<nav class="demo-nav" aria-label="学员端导航">' + nav +
    '</nav><div class="demo-user">' + cartButton + user + "</div></header>" + wrap(pages[ui.screen]());
}

function courseCard(p) {
  const scope = samplePrograms.flatMap(program => {
    const years = Object.entries(program.years).filter(([,rows]) => matchesSubjects(state,p,rows.map(([id]) => id))).map(([year]) => year).reverse();
    return years.length ? [program.name + " " + years.join(" / ")] : [];
  }).join("、");
  return '<article class="course-card">' + img(p.image) + '<div class="course-card-content"><p>' + html(scope || "课程版本") + " · " + p.versions.length + " 个课程版本</p><h4>" + html(p.name) +
    '</h4><p>' + html(p.teacher) + ' · 录播视频</p><div class="course-card-foot"><strong class="price">' + money(p.price) +
    "</strong>" + btn("查看商品","product",p.id,"secondary") + "</div></div></article>";
}

function storePage() {
  const offers = state.products.filter(p => isSelling(state,p)).filter(p => {
    const pr = samplePrograms.find(program => program.id === ui.projectFilter);
    const searchable = [p.name,p.teacher,p.copy,...p.versions.map(version => courseOf(version).name)].join(" ").toLowerCase();
    return (!pr || matchesSubjects(state,p,Object.values(pr.years).flat().map(([id]) => id))) &&
      (!ui.productType || p.type === ui.productType) && searchable.includes(ui.catalogQuery.toLowerCase());
  });
  const hero = '<div class="store-hero">' + img("economics",false) + '<div class="store-copy"><p class="store-kicker">职业资格考试 · 录播课程</p>' +
    '<h3 class="demo-title" tabindex="-1">找到适合你的备考课程</h3><p class="demo-lead">按考试项目、年度和科目挑选。购买前可查看课程版本、目录与价格。</p>' +
    btn("浏览在售课程","browse-products","","light") + "</div></div>";
  const shortcuts = '<div class="exam-shortcuts" role="group" aria-label="考试项目入口"><strong>考试项目</strong>' +
    samplePrograms.map(program => btn("查看" + program.name,"project",program.id,"secondary")).join("") + "</div>";
  const filters = '<div class="demo-filter">' + selectField("考试项目","project-filter",'<option value="">全部项目</option>' +
    samplePrograms.map(p => '<option value="' + p.id + '"' + selected(ui.projectFilter,p.id) + ">" + p.name + "</option>").join(""),'data-field="projectFilter"') +
    selectField("商品类型","product-type",'<option value="">全部类型</option><option value="single"' + selected(ui.productType,"single") +
    '>单科商品</option><option value="bundle"' + selected(ui.productType,"bundle") + ">套餐商品</option>",'data-field="productType"') +
    '<form class="catalog-search" data-form="catalog-search"><label class="field">搜索课程<input type="search" name="query" value="' +
    html(ui.catalogQuery) + '" placeholder="课程或讲师"></label><button type="submit" class="button secondary">搜索</button></form></div>';
  return hero + shortcuts + '<div class="card-heading"><h4 id="store-list-title" tabindex="-1">在售课程</h4>' + filters + "</div>" +
    (offers.length ? '<div class="card-grid">' + offers.map(courseCard).join("") + "</div>" :
      notice("当前筛选没有在售课程，可切换项目、类型或关键词。") + btn("重置筛选","reset-catalog","","tertiary"));
}

function projectPage() {
  const pr = samplePrograms.find(p => p.id === ui.project);
  const subjects = pr.years[ui.year];
  const subjectIds = subjects.filter(([id]) => !ui.subject || id === ui.subject).map(([id]) => id);
  const offers = state.products.filter(p => isSelling(state,p) && matchesSubjects(state,p,subjectIds));
  return back("发现课程","S01") + title(pr.name,"按考试年度选择对应科目。历史年度沿用当年的科目名称。","考试项目") +
    '<div class="card-heading"><div class="demo-filter">' +
    selectField("考试年度","exam-year",Object.keys(pr.years).sort().reverse().map(year => '<option' + selected(ui.year,year) + ">" + year + "</option>").join(""),'data-field="year"') +
    selectField("年度科目","year-subject",'<option value="">全部科目</option>' + subjects.map(([id,label]) => '<option value="' + id + '"' + selected(ui.subject,id) + ">" + html(label) + "</option>").join(""),'data-field="subject"') +
    "</div>" + badge("success",ui.year === pr.main ? "主推年度" : "历史年度") + "</div>" +
    (offers.length ? '<div class="card-grid">' + offers.map(courseCard).join("") + "</div>" : notice("该年度科目暂无在售商品。"));
}

function productPage() {
  const p = productById(state,ui.product);
  const versions = p.versions.map(courseOf);
  const existing = p.versions.filter(id => activeVersions(state).includes(id));
  const available = isSelling(state,p);
  return back("返回发现","S01") + title(p.name, p.copy, type(p.type)) +
    '<div class="demo-cols">' + block("课程版本与目录", img(p.image) + ul(versions.map(v => rowName(v.name, v.teacher + " · " + v.lessons.length + " 个课时")))) +
    block("购买与权益", '<p class="price">' + money(p.price) + '</p><p class="demo-copy">录播视频 · 永久学习权益</p><p class="demo-small">销售窗 ' + html(p.start.replace("T"," ")) + " 至 " + html(p.end.replace("T"," ")) + "</p>" +
      (available ? "" : notice(p.status === "stopped" ? "课程已停售，已购课程请从我的课程进入。" : "当前不在该商品销售期内。","warning")) +
      (existing.length ? notice("已有 " + existing.length + " 门同版本课程。继续购买将按当前商品价成交。","warning") : "") +
      '<div class="actions">' + (available ? btn("立即购买","buy",p.id,"primary") + btn("加入购物车","add",p.id) : btn("查看我的课程","go","S14","primary")) +
      '</div><p class="demo-small">V1.0 采用模拟支付，购买演练不扣款。</p>') + "</div>";
}

function cartPage() {
  const rows = cartFor(state);
  if (!rows.length) return title("购物车","当前购物车没有商品。") + '<div class="actions">' + btn("发现课程","go","S01","primary") + "</div>";
  const selectedRows = rows.filter(row => row.checked && isSelling(state,productById(state,row.id)));
  const changed = row => {
    const p = productById(state,row.id);
    return row.price !== p.price || row.versions !== p.versions.join(",");
  };
  const stale = selectedRows.some(changed);
  return title("购物车", state.user ? "选择要结算的课程。金额以当前校验结果为准。" : "登录后会把当前临时清单合并到账号购物车。") +
    '<div class="demo-cols">' + block("商品明细", ul(rows.map(row => {
      const p = productById(state,row.id);
      const live = isSelling(state,p);
      const input = '<label class="checkline"><input type="checkbox" aria-label="选择' + html(p.name) + '" data-cart-select="' + p.id + '"' + checked(row.checked && live) + disabled(!live) +
        '><span>' + html(p.name) + "</span></label>";
      return "<div>" + input + '<p class="demo-small">' + (!live ? "已停售，无法结算" : row.price !== p.price ? "原价 " + money(row.price) + "，现价 " + money(p.price) :
        changed(row) ? "课程清单已变化，请确认。" : money(p.price)) + '</p></div><div class="actions">' +
        (live && changed(row) ? btn("确认变动","accept-price",p.id) : "") + btn("移除","remove",p.id,"tertiary") + "</div>";
    }))) + block("结算摘要", '<p class="price">' + money(selectedRows.reduce((sum,row) => sum + productById(state,row.id).price,0)) +
      '</p><p class="demo-small">选中 ' + selectedRows.length + " 件可结算商品</p>" + (stale ? notice("请先确认商品/价格变动。","warning") : "") +
      '<div class="actions">' + btn("去结算","cart-checkout","","primary",disabled(!selectedRows.length || stale)) + "</div>") + "</div>";
}

function authPage(register) {
  const name = register ? "注册学员账号" : "学员登录";
  return '<div class="demo-auth">' + title(name, register ? "完成注册后可继续浏览、选课和学习。" : "登录后可同步购物车和学习记录。") +
    '<form class="demo-card demo-stack" data-form="' + (register ? "register" : "login") + '">' +
    '<label class="field">账号<input name="username" autocomplete="username" placeholder="例如 learner_demo" required></label>' +
    (register ? '<label class="field">昵称<input name="nickname" autocomplete="nickname" maxlength="24" required></label>' : "") +
    '<label class="field">密码<input name="password" type="password" autocomplete="' + (register ? "new-password" : "current-password") + '" minlength="8" required></label>' +
    (register ? '<label class="field">确认密码<input name="confirmation" type="password" autocomplete="new-password" minlength="8" required></label>' : "") +
    '<p class="error-text" data-auth-error role="alert" hidden></p><div class="actions"><button type="submit" class="button primary">' + (register ? "演示注册" : "登录") + "</button>" +
    (!register ? btn("使用演示账号","sample-login") : "") + btn(register ? "返回登录" : "注册账号","go",register ? "S05" : "S06","tertiary") +
    '</div><p class="demo-small">原型仅使用演示身份。请勿输入真实凭证。</p></form></div>';
}

function steps(stage) {
  return '<ol class="pay-steps" aria-label="购买进度">' + ["确认订单","模拟支付","支付与开课"].map((word,index) =>
    '<li' + (stage === index ? ' aria-current="step"' : "") + ">" + (index + 1) + ". " + word + "</li>").join("") + "</ol>";
}

function checkoutPage() {
  const offer = checkoutOffer(state,ui.picked);
  if (!offer.products.length) return title("确认订单","请从商品页或购物车选择商品。") + '<div class="actions">' + btn("返回发现","go","S01","primary") + "</div>";
  const overlap = new Set(offer.products.flatMap(p => p.versions).filter(v => activeVersions(state).includes(v)));
  const stale = ui.quote !== offer.revision;
  const changed = ui.problems.checkout || (stale ? "商品价格或课程清单已变动，请重新核对。" : "");
  return steps(0) + title("确认订单","核对商品及包含的课程版本后再提交。") +
    '<div class="demo-cols">' + block("购买清单", ul(offer.products.filter(Boolean).map(p => rowName(p.name,p.versions.map(v => courseOf(v).name).join(" / ")) + "<strong>" + money(p.price) + "</strong>"))) +
    block("应付金额", '<p class="price">' + money(offer.total) + '</p><p class="demo-small">模拟交易 · 永久学习权益</p>' +
      (overlap.size ? notice("已有 " + overlap.size + " 门同版本课程。此订单将保留独立权益来源。","warning") : "") +
      (offer.invalid ? notice("有商品无法购买，请返回购物车调整。","warning") : changed ? notice(changed,"warning") : "") +
      '<div class="actions">' + (offer.invalid ? btn("回购物车","go","S04","primary") : stale ? btn("确认当前价格和课程","refresh-quote","","primary") :
        btn("提交订单","order","","primary")) + "</div>") + "</div>";
}

function paymentPage() {
  const o = currentOrder();
  if (!o) return title("模拟收银台","没有待支付的订单。") + '<div class="actions">' + btn("查看我的订单","go","S10","primary") + "</div>";
  if (o.status === "paid") return resultPage();
  const ready = o.status === "pending" && state.now < o.expiresAt;
  const failed = o.payment.at(-1)?.status === "failed";
  return steps(1) + title("模拟收银台","订单号 " + o.no + " · 本演练不会扣款。") +
    '<div class="demo-cols">' + block("交易信息", '<p class="price">' + money(o.total) + "</p><p>支付截止 " + date(o.expiresAt) + "</p><p>" + badge(o.status) + "</p>" +
      (failed && ready ? notice("支付失败，可在订单有效期内重试。","danger") : "") + (!ready ? notice(o.closeReason || "订单已到支付截止时间。","warning") : "") +
      '<div class="actions">' + (ready ? btn("模拟支付成功","pay","success","primary") : btn("查看订单详情","go","S11","primary")) +
      (ready ? btn("模拟支付失败","pay","fail") : "") + "</div>") + block("异常演练", '<p class="demo-small">用同一订单验证到期和支付后待开课的界面反馈。</p><div class="actions">' +
      btn("推进至支付截止","expire","","secondary",disabled(!ready)) + btn("模拟已付待开课","pay","grantLater","secondary",disabled(!ready)) + "</div>") + "</div>";
}

function resultPage() {
  const o = currentOrder();
  if (!o || o.status !== "paid") return title("支付结果","支付状态以订单为准。") + '<div class="actions">' + btn("查看我的订单","go","S10","primary") + "</div>";
  const ready = o.fulfillment === "ready";
  const revoked = o.fulfillment === "revoked";
  return steps(2) + title(revoked ? "订单已退款" : ready ? "支付成功，课程已开通" : "已支付，课程开通中", "订单号 " + o.no + " · 实付 " + money(o.amount)) +
    '<div class="demo-cols">' + block("课程交付", ul(o.items.flatMap(p => p.versions.map(v => rowName(v.name,"成交课程快照") + badge(ready ? "ready" : revoked ? "revoked" : "pending", ready ? "已开课" : revoked ? "已退款" : "待开课"))))) +
    block("下一步", '<p class="demo-copy">' + (ready ? "进入我的课程查看可播放的课程版本。" : revoked ? "可查看本次整单退款记录。" : "正在核验开课，无需重复支付。") +
      '</p><div class="actions">' + (ready ? btn("去学习","go","S14","primary") : revoked ? btn("查看退款","go","S13","primary") : btn("核验并完成开课","grant","","primary")) +
      btn("查看订单","go","S11") + "</div>") + "</div>";
}

function showStatus(o) {
  return badge(o.status) + (o.refund ? " " + badge(o.refund.status,o.refund.status === "pending" ? "退款处理中" : refundStatus(o.refund)) : "");
}
function snapshotRows(o) {
  return ul(o.items.map(p => rowName(p.name,type(p.type) + " · " + p.versions.map(v => v.name).join(" / ")) + "<strong>" + money(p.price) + "</strong>"));
}
function paymentRows(o) {
  return o.payment.length ? ul(o.payment.map(p => rowName(p.no,date(p.time) + " · 模拟支付 · " + money(p.amount)) + badge(p.status))) : '<p class="demo-copy">暂无支付尝试。</p>';
}
function operations(o) {
  return ul([...o.log].reverse().map(log => rowName(log.event,log.from + " → " + log.to + " · " + date(log.time))));
}

function ordersPage() {
  const rows = state.orders.filter(o => o.owner === state.user).filter(o => ui.orderFilter === "" ||
    (ui.orderFilter === "refund" ? Boolean(o.refund) : o.status === ui.orderFilter)).slice().reverse();
  return title("我的订单","商品名称、金额与课程清单按成交时的快照显示。") +
    '<div class="card-heading">' + selectField("按状态筛选","order-filter",'<option value="">全部订单</option>' +
    [["pending","待支付"],["paid","已支付"],["closed","已关闭"],["refund","有退款记录"]].map(([value,label]) => '<option value="' + value + '"' + selected(ui.orderFilter,value) + ">" + label + "</option>").join("") +
    "",'data-field="orderFilter"') + "</div>" + (rows.length ? block("订单记录", ul(rows.map(o => rowName(o.items.map(p => p.name).join("、"),o.no + " · " + date(o.createdAt) + " · " + money(o.total)) +
      '<div class="actions">' + showStatus(o) + btn("订单详情","select-order",o.no) + "</div>"))) : notice("没有匹配的订单。")) +
    '<div class="actions">' + btn("发现课程","go","S01","tertiary") + "</div>";
}

function orderPage() {
  const o = currentOrder();
  if (!o) return title("订单详情","这笔订单不可访问或不存在。") + '<div class="actions">' + btn("返回我的订单","go","S10","primary") + "</div>";
  return back("我的订单","S10") + title("订单详情",o.no + " · 创建于 " + date(o.createdAt)) +
    '<div class="actions">' + showStatus(o) + "</div>" +
    '<div class="demo-cols"><div class="demo-stack">' + block("成交快照",snapshotRows(o)) + block("支付记录",paymentRows(o)) + "</div>" +
    '<div class="demo-stack">' + block("订单摘要",'<p class="price">' + money(o.status === "paid" ? o.amount : o.total) + '</p><p class="demo-small">' +
      (o.status === "pending" ? "待支付 · 截止 " + date(o.expiresAt) : o.status === "closed" ? html(o.closeReason) : "实付 · " + date(o.paidAt)) + '</p><div class="actions">' +
      (o.status === "pending" ? btn("继续支付","go","S08","primary") + btn("关闭订单","confirm-close") :
        o.refund ? btn("查看退款进度","go","S13","primary") : o.status === "paid" ? btn("申请整单退款","go","S12","secondary") : "") + "</div>") +
      block("订单动态",operations(o)) + "</div></div>";
}

function refundForm() {
  const o = currentOrder();
  if (!o || o.status !== "paid" || o.refund) return title("申请整单退款","此订单当前不可发起退款。") + '<div class="actions">' + btn("查看订单","go","S11","primary") + "</div>";
  return back("订单详情","S11") + title("申请整单退款","退款金额为整单实付，退款成功后回收本订单的权益。") +
    '<div class="demo-cols">' + block("受影响的成交内容",snapshotRows(o)) +
    '<form class="demo-card" data-form="refund"><p class="price">' + money(o.amount) + '</p><p class="demo-copy">其他有效订单的权益与学习记录会保留。</p>' +
    '<label class="field">退款原因<textarea name="reason" rows="3" maxlength="120" required placeholder="请输入原因"></textarea></label>' +
    '<p class="error-text" data-refund-error role="alert" hidden></p><div class="actions"><button type="submit" class="button primary">确认退款信息</button></div></form></div>';
}

function refundPage() {
  const o = currentOrder();
  if (!o?.refund) return title("退款进度","这笔订单暂无退款记录。") + '<div class="actions">' + btn("查看订单","go","S11","primary") + "</div>";
  const r = o.refund;
  const description = r.status === "success" ? "本订单对应的权益已撤回。其他有效来源和学习记录仍保留。" :
    r.status === "failed" ? "整单模拟退款失败，课程权益仍有效。" : "后台正在处理。可退出并通过订单查看结果。";
  return back("订单详情","S11") + title(refundStatus(r),description,r.no) +
    '<div class="demo-cols">' + block("退款记录",'<p class="price">' + money(r.amount) + "</p><p>申请于 " + date(r.createdAt) + "</p><p>" + html(r.reason) + "</p>" + snapshotRows(o)) +
    block("订单动态",operations(o) + '<div class="actions">' + btn("查看我的课程","go","S14","primary") + btn("查看学习记录","go","S17") + "</div>") + "</div>";
}

function myCourses() {
  const ids = activeVersions(state);
  const latest = rowsForMine().find(record => ids.includes(record.version) && videoReady(state,courseOf(record.version).lessons.find(row => row[0] === record.lesson)));
  const spotlight = latest ? block("继续上次学习",
    '<div class="action-row"><div>' + rowName(courseOf(latest.version).name,"上次看到 " + demoSec(latest.pos)) + "</div>" +
    btn("继续学习","lesson",latest.version + ":" + latest.lesson,"primary") + "</div>") : "";
  return title("我的课程","课程按版本合并显示。有效权益来自已支付且仍可用的订单。") +
    (ids.length ? '<div class="demo-stack">' + spotlight + block("已开课",ul(ids.map(id => {
      const course = courseOf(id);
      const done = course.lessons.filter(l => lessonRecord(l[0])?.complete).length;
      return rowName(course.name, "已完成 " + done + " / " + course.lessons.length + " 课时 · 永久学习权益") + btn("查看课程","version",id);
    }))) + "</div>" : notice("暂无可观看课程。退款后的学习进度仍可在学习记录查看。")) +
    '<div class="actions">' + btn("发现课程","go","S01",ids.length ? "tertiary" : "primary") + btn("查看学习记录","go","S17","tertiary") + "</div>";
}

function coursePage() {
  const course = currentVersion();
  const enabled = activeVersions(state).includes(ui.version);
  return back("我的课程","S14") + title(course.name,course.teacher + " · " + course.lessons.length + " 个课时", "录播课程") +
    (enabled ? '<div class="demo-cols">' + block("课程目录",ul(course.lessons.map(lesson =>
      rowName(lesson[1],demoSec(lesson[2]) + (lessonRecord(lesson[0])?.complete ? " · 已完成" : "")) +
      btn(videoReady(state,lesson) ? "观看课时" : "查看停播状态","lesson",ui.version + ":" + lesson[0])))) +
      block("权益",'<p class="demo-copy">永久学习权益</p><p class="demo-small">权限与学习记录单独保存。</p>') + "</div>" :
      notice("当前没有该课程的观看权限。","warning") + '<div class="actions">' + btn("查看学习记录","go","S17","primary") + "</div>");
}

function playerPage() {
  const course = currentVersion();
  const lesson = course.lessons.find(l => l[0] === ui.lesson) || course.lessons[0];
  if (!activeVersions(state).includes(ui.version)) return back("我的课程","S14") + title(lesson[1],"当前没有该课时的观看权限。学习记录仍可查看。","录播课程") +
    '<div class="actions">' + btn("查看学习记录","go","S17","primary") + "</div>";
  if (!videoReady(state,lesson)) return back("课程目录","S15") + title(lesson[1],course.name,"录播课程") +
    notice("视频暂不可用，课程权益和原断点已保留。","warning") +
    '<div class="actions">' + btn("返回课程目录","go","S15","primary") + btn("查看学习记录","go","S17") + "</div>";
  const record = lessonRecord(lesson[0]);
  const position = record?.pos || 0;
  const percent = Math.floor(position / lesson[2] * 100);
  const completed = course.lessons.filter(l => lessonRecord(l[0])?.complete).length;
  return back("课程目录","S15") + title(lesson[1],course.name,"录播课程") +
    '<div class="demo-cols"><section class="demo-card"><div class="preview-video">' + img(course.image) +
    btn("模拟观看 30 秒","watch",String(lesson[2]),"light",disabled(position >= lesson[2])) + '</div><form class="player-range" data-form="progress">' +
    '<label for="playhead">课时播放位置 <output id="live-position">' + demoSec(position) + " / " + demoSec(lesson[2]) + '</output></label><input name="position" id="playhead" type="range" min="0" max="' + lesson[2] + '" value="' + position +
    '" aria-valuetext="' + demoSec(position) + " / " + demoSec(lesson[2]) + '"><small>拖动位置只改变断点。累计时长只随模拟观看增加。</small><div class="actions"><button type="submit" class="button primary">保存进度</button>' +
    btn("移到 90%","move-90",String(lesson[2]),"secondary") + "</div></form></section>" +
    '<div class="demo-stack">' + block("学习进度", '<p><strong>' + percent + '%</strong> · 累计学习 ' + demoSec(record?.duration || 0) + '</p><p>' +
      badge(record?.complete ? "success" : "info",record?.complete ? "已完成" : "未完成") + '</p><p class="demo-small">已完成 ' + completed + " / " + course.lessons.length + " 个课时</p>") +
    block("课程目录",ul(course.lessons.map(([id,name]) => rowName(name,lessonRecord(id)?.complete ? "已完成" : "") + btn(id === lesson[0] ? "当前课时" : "切换课时","lesson",ui.version + ":" + id,"secondary",disabled(id === lesson[0]))))) + "</div></div>";
}

function historyPage() {
  const records = rowsForMine();
  return title("学习记录","播放断点与有效学习时长分别保留。") +
    (records.length ? '<div class="demo-stack">' + block("最近学习",ul(records.map(r => {
      const course = courseOf(r.version);
      const lesson = course.lessons.find(row => row[0] === r.lesson);
      const live = activeVersions(state).includes(r.version);
      const flag = r.complete ? "已完成" : "学习中";
      return rowName(lesson[1],course.name + " · 位置 " + demoSec(r.pos) + " · 学习 " + demoSec(r.duration) + " · " + flag) +
        (live ? btn(videoReady(state,lesson) ? "继续学习" : "查看停播状态","lesson",r.version + ":" + r.lesson) : badge("warning","记录保留 · 不可播放"));
    }))) + "</div>" : notice("暂无学习记录。")) + '<div class="actions">' + btn("返回我的课程","go","S14","tertiary") + "</div>";
}

function accountPage() {
  return title("学员账户","当前为演练身份。") + '<div class="demo-stack">' + block(state.userName,
    '<div class="actions">' + btn("我的订单","go","S10","tertiary") + btn("学习记录","go","S17","tertiary") + btn("退出学员账户","logout") + "</div>") + "</div>";
}

function adminShell(current) {
  const teaching = current === "teaching";
  const items = teaching
    ? [["运营工作台","T01", true],["课程版本","T09",can(state,"version.menu")],["视频资源","T11",can(state,"video.menu")],["课程商品","T12",canSeeProducts()],["订单查询","T13",can(state,"order.menu")],["退款处理","T14",can(state,"refund.menu")]]
    : [["后台账号","A02",true],["角色配置","A03",true],["权限资源","A04",true]];
  const content = { T01:teachingHome, T09:teachingVersions, T11:teachingVideos, T12:teachingProducts, T13:teachingOrders, T14:teachingRefunds,
    A02:platformUsers, A03:platformRoles, A04:platformPermissions, A05:forbiddenPage };
  return '<div class="admin-shell"><nav class="admin-menu" aria-label="' + (teaching ? "教学运营导航" : "平台管理导航") + '"><p>' +
    (teaching ? "教学运营" : "平台管理") + "</p>" +
    items.filter(([, ,allowed]) => allowed).map(([label, page]) => control(label,page,ui.screen === page)).join("") + "</nav>" +
    '<div class="admin-content">' + wrap(content[ui.screen]()) + "</div></div>";
}

function teachingHome() {
  const stats = [
    ["草稿商品", state.products.filter(p => p.status === "draft").length, "T12", canSeeProducts()],
    ["当前订单", state.orders.length, "T13", can(state,"order.menu")],
    ["待处理退款", state.orders.filter(o => o.refund?.status === "pending").length, "T14", can(state,"refund.menu")]
  ];
  return title("教学运营工作台","从考试目录、课程内容到课程商品与交易记录。","教学运营后台") +
    '<div class="admin-stats">' + stats.filter(([, , ,allowed]) => allowed).map(([label,count,page]) => block(label,
      "<p><strong>" + count + '</strong></p>' + btn("查看","go",page,"tertiary"))).join("") + "</div>" +
    '<div class="demo-stack">' + block("内容配置",
      '<p class="demo-copy">考试项目 → 项目年度与科目 → 课程版本、课时与视频 → 商品</p><div class="actions">' +
      '<a class="button secondary" href="#screen-T05">查看年度科目规格</a>' +
      (canSeeProducts() ? btn("配置商品","go","T12","primary") : "") + '</div>') +
    (!can(state,"refund.menu") ? block("验证当前角色",
      '<p class="demo-small">演练控件，用于验证直接访问未授权页面的响应。</p><div class="actions">' + btn("测试访问退款页面","go","T14") + "</div>") : "") + "</div>";
}

const sampleAdminTable = (caption, columns, rows) => tableOf(caption,columns,rows,"admin-table");

function textField(label, id, value, errors, extra = "") {
  return '<label class="field" for="' + id + '">' + html(label) + '<input id="' + id + '" name="' + id + '" value="' + html(value) + '" ' + extra +
    (errors[id] ? ' aria-invalid="true" aria-describedby="issue-' + id + '"' : "") + '></label>' + fieldError(errors,id);
}
function fieldError(errors,key) {
  return errors[key] ? '<p class="error-text" id="issue-' + key + '">' + html(errors[key]) + "</p>" : "";
}

function teachingVersions() {
  const version = ui.editingVersion;
  const course = courseOf(version);
  const editable = can(state,"version.menu","version.edit","version.api");
  const assigned = state.versionSubjects[version];
  const options = Object.entries(sampleCourses).map(([id,value]) =>
    '<option value="' + id + '"' + selected(version,id) + ">" + html(value.name) + "</option>").join("");
  const groups = samplePrograms.map(program => '<fieldset><legend>' + html(program.name) + "</legend>" +
    Object.entries(program.years).reverse().flatMap(([year,subjects]) => subjects.map(([id,label]) =>
      '<label class="checkline"><input type="checkbox" name="subject" value="' + id + '"' + checked(assigned.includes(id)) + disabled(!editable) + ">" +
      html(year + " · " + label) + "</label>")).join("") + "</fieldset>").join("");
  return title("课程版本与年度科目","同一版本可服务多个年度。年度科目各自保存名称快照。","教学运营后台") +
    '<div class="demo-cols">' + '<form class="demo-card demo-stack" data-form="version"><h4>版本适用范围</h4>' +
    selectField("课程版本","version-filter",options,'data-field="editingVersion"') + groups +
    (ui.problems.version ? notice(ui.problems.version,"danger") : "") + (editable ?
      '<div class="actions"><button type="submit" class="button primary">保存年度科目关联</button></div>' : notice("当前角色可查看关联。编辑权限由平台管理配置。")) + "</form>" +
    block("课程版本 · " + course.name, '<p>负责讲师 ' + html(course.teacher) + '</p><p>已关联 ' + assigned.length + ' 个年度科目</p><p class="demo-small">关联调整影响对应年度的选课入口。历史订单及已发放权益仍按成交快照追溯。</p><div class="actions">' +
      '<a class="button secondary" href="#screen-T10">查看章节与课时规格</a></div>') + "</div>";
}

function teachingVideos() {
  const videos = new Map();
  for (const course of Object.values(sampleCourses)) {
    for (const lesson of course.lessons) {
      const [,name,seconds,id] = lesson;
      if (videos.has(id)) videos.get(id).courses.push(course.name);
      else videos.set(id,{ name, seconds, courses:[course.name] });
    }
  }
  const editable = can(state,"video.menu","video.edit","video.api");
  return title("视频资源","一条资源可被多个课时引用。停播前核对引用，恢复后原进度仍可用。","教学运营后台") +
    sampleAdminTable("录播资源",["资源","引用课时","状态","操作"],Array.from(videos,([id,data]) => {
      const live = !state.stoppedVideos.includes(id);
      return [rowName(data.name,demoSec(data.seconds)),
        '<strong>' + data.courses.length + ' 个课时</strong><p class="demo-small">' + html(data.courses.join("、")) + "</p>",
        badge(live ? "success" : "warning",live ? "可播放" : "已停播"),
        editable ? btn(live ? "停播" : "恢复播放","video",id,"secondary") : "当前角色仅可查看"];
    })) + (ui.problems.video ? notice(ui.problems.video,"danger") : "");
}

function teachingProducts() {
  const rows = state.products.map(p => [
    '<strong>' + html(p.name) + '</strong><p class="demo-small">' + type(p.type) + " · " + p.versions.length + " 个课程版本</p>",
    money(p.price), badge(p.status) + (p.status === "selling" && !isSelling(state,p) ? "<br>当前未到销售窗或销售窗已结束" : ""),
    (canEdit() ? btn("编辑","edit-product",p.id,"secondary") : "") +
    (canPublish() ? p.status === "selling" ? btn("停售","sale",p.id,"tertiary") : btn("上架","sale",p.id,"tertiary") : "")
  ]);
  const current = productById(state,ui.editingProduct);
  const errors = ui.problems.fields || {};
  const values = ui.productDraft || { ...current, priceInput: (current.price / 100).toFixed(2) };
  const form = canEdit() ? '<form class="demo-card demo-stack" data-form="product" novalidate><h4 id="editor-heading" tabindex="-1">商品配置 · ' + html(current.name) + '</h4>' +
    (Object.keys(errors).length ? '<div class="demo-alert danger" role="alert" tabindex="-1" id="product-error-summary"><strong>请检查商品配置</strong><ul>' +
      Object.entries(errors).map(([key,value]) => '<li><a href="#' + key + '">' + html(value) + "</a></li>").join("") + "</ul></div>" : "") +
    textField("商品名称","productName",values.name,errors,'maxlength="64"') +
    textField("售价（元）","productPrice",values.priceInput,errors,'inputmode="decimal"') +
    selectField("类型","product-config-type",'<option value="single"' + selected(values.type,"single") + '>单科</option><option value="bundle"' + selected(values.type,"bundle") + ">套餐</option>",'name="productType"') +
    textField("销售开始（北京时间）","productStart",values.start,errors,'type="datetime-local"') +
    textField("销售结束（北京时间）","productEnd",values.end,errors,'type="datetime-local"') +
    '<fieldset id="productVersions" tabindex="-1"' + (errors.productVersions ? ' aria-describedby="issue-productVersions"' : "") + '><legend>课程版本</legend>' +
    Object.entries(sampleCourses).map(([id,course]) => '<label class="checkline"><input type="checkbox" name="versions" value="' + id + '"' + checked(values.versions.includes(id)) +
      ">" + html(course.name) + "</label>").join("") + fieldError(errors,"productVersions") + "</fieldset>" +
    (ui.problems.product ? notice(ui.problems.product,"danger") : "") +
    '<div class="actions"><button type="submit" class="button primary">保存商品配置</button></div></form>' : notice("当前角色仅能查看商品。保存、发布和接口权限分别由平台管理配置。");
  return title("课程商品","管理售价、销售时间与所含课程版本。已成交的订单继续显示原快照。","教学运营后台") +
    sampleAdminTable("商品列表",["商品","销售价","状态","操作"],rows) + (ui.problems.sale ? notice(ui.problems.sale,"danger") : "") + form;
}

function teachingOrders() {
  const rows = state.orders.slice().reverse();
  const o = rows.find(entry => entry.no === ui.order) || rows[0];
  return title("订单与支付记录","按订单追溯成交快照、支付尝试和退款结果。","教学运营后台") +
    (rows.length ? sampleAdminTable("订单列表",["订单","金额","交易状态","操作"],rows.map(entry =>
      [rowName(entry.no, date(entry.createdAt)),money(entry.total),showStatus(entry),btn("查看交易","admin-order",entry.no)])) +
      '<div class="demo-cols"><div class="demo-stack">' + block("成交快照 · " + o.no,snapshotRows(o)) + block("支付尝试",paymentRows(o)) + "</div>" + block("订单操作记录",operations(o)) + "</div>" :
      notice("暂无订单。可切到学员端完成一次购买演练。"));
}

function teachingRefunds() {
  const rows = state.orders.filter(o => o.refund);
  return title("退款处理","逐笔核对成交快照和实付金额。每笔订单最多受理一次整单模拟退款。","教学运营后台") +
    (rows.length ? sampleAdminTable("整单退款记录",["记录","整单实付","退款状态","操作"],rows.map(o => [
      rowName(o.refund.no,o.items.map(p => p.name).join("、")) + '<p class="demo-small">原因 ' + html(o.refund.reason) + "</p>",
      money(o.refund.amount), badge(o.refund.status,refundStatus(o.refund)),
      o.refund.status === "pending" && canProcess() ? btn("模拟退款成功","resolve-ok",o.no,"primary") + btn("模拟退款失败","resolve-fail",o.no) :
        o.refund.status === "pending" ? "当前角色仅可查看" : "已处理"
    ])) : notice("没有退款记录。可在学员订单发起申请。")) +
    (ui.problems.refund ? notice(ui.problems.refund,"danger") : "") +
    '<div class="actions">' + (can(state,"order.menu") ? btn("查看订单与支付记录","go","T13","tertiary") : "") + "</div>";
}

function platformUsers() {
  return title("后台账号","管理角色与员工账号。学员账号由独立的登录域维护。","平台管理后台") +
    sampleAdminTable("后台用户",["账号","状态","当前角色","操作"],[
      ["<strong>ops_demo</strong>",badge("success","启用"),"教学运营",btn("查看角色","go","A03")],
      ["<strong>admin_demo</strong>",badge("success","启用"),"平台管理员",'<a class="text-link" href="#screen-A02">查看账号管理规格</a>']
    ]);
}

function platformRoles() {
  return title("角色权限配置","选择教学运营可访问的菜单、可执行操作与接口。","平台管理后台") +
    '<div class="demo-cols"><form class="demo-card" data-form="permissions"><h4>教学运营</h4><p class="demo-small">角色编码 OPS_DEMO · 影响演练账号 1 个</p>' +
    permissionCatalog.map(([id,label,kind]) => '<label class="checkline"><input type="checkbox" name="permission" value="' + id + '"' +
      checked(can(state,id)) + "><span>" + html(label) + " · " + kind + "</span></label>").join("") +
    '<div class="actions"><button type="submit" class="button primary">保存角色权限</button></div></form>' +
    block("变更验证",'<p class="demo-copy">去掉菜单权限后，相关页面从运营侧栏移除。直接访问仍由权限校验拦截。</p>' +
    '<p class="demo-small">处理退款需要菜单、按钮和接口三项授权。</p><div class="actions">' +
    btn("查看教学运营","go","T01","secondary") + btn("查看权限资源","go","A04","tertiary") + "</div>") + "</div>";
}

function platformPermissions() {
  return title("权限资源","角色引用这些资源。教学端请求变更时会校验对应权限。","平台管理后台") +
    sampleAdminTable("资源清单",["权限资源","编码","类型","教学运营"],permissionCatalog.map(([id,label,kind]) =>
      [html(label),"<code>" + html(id) + "</code>",kind,can(state,id) ? badge("success","已授予") : badge("draft","未授予")])) +
    '<div class="actions">' + btn("返回角色配置","go","A03","primary") + "</div>";
}

function forbiddenPage() {
  return title("此页面无访问权限",ui.deny ? "当前教学运营角色无法访问「" + ui.deny + "」。" : "当前后台角色无法访问此资源。","403") +
    notice("请根据现有权限返回工作台。如需访问，由管理员调整角色配置。","warning") +
    '<div class="actions">' + btn("返回教学工作台","go","T01","primary") + "</div>";
}

function beginCheckout(ids) {
  ui.picked = ids;
  ui.quote = checkoutOffer(state,ids).revision;
  ui.intent = "sample-intent-" + (++ui.requestCounter);
  goTo("S07");
}

function signIn(name) {
  enterStudent(state,name);
  const next = ui.afterLogin || (ui.picked.length ? "S07" : "S01");
  ui.afterLogin = "";
  goTo(next);
  announce("已登录，购物车已同步。");
}

function askDialog(titleText, body, confirmLabel, callback, cls = "primary") {
  const opener = document.activeElement;
  demoDialog.innerHTML = '<h2 id="dialog-title">' + html(titleText) + "</h2><p>" + html(body) +
    '</p><div class="actions"><button type="button" class="button secondary" data-dismiss autofocus>取消</button><button type="button" class="button ' + cls + '" data-confirm>' +
    html(confirmLabel) + "</button></div>";
  ui.dialogAction = callback;
  demoDialog.showModal();
  demoDialog.querySelector("[data-dismiss]").focus();
  demoDialog.addEventListener("close",() => { if (opener?.isConnected) opener.focus({ preventScroll:true }); },{ once:true });
}

demoDialog.addEventListener("click",event => {
  if (event.target.closest("[data-dismiss]")) demoDialog.close();
  if (event.target.closest("[data-confirm]")) {
    const next = ui.dialogAction;
    demoDialog.close();
    ui.dialogAction = null;
    next?.();
  }
});

function statusAction(result, message, problemKey = "") {
  if (result.error && problemKey) ui.problems[problemKey] = result.error;
  if (!result.error && problemKey) delete ui.problems[problemKey];
  render();
  announce(result.error || message);
}

const actions = {
  go: value => goTo(value),
  "browse-products": () => demoRoot.querySelector("#store-list-title")?.focus(),
  project: id => {
    const pr = samplePrograms.find(p => p.id === id);
    ui.project = id;
    ui.year = pr.main;
    ui.subject = "";
    goTo("S02");
  },
  product: id => { ui.product = id; goTo("S03"); },
  "reset-catalog": () => {
    ui.projectFilter = "";
    ui.productType = "";
    ui.catalogQuery = "";
    render();
    demoRoot.querySelector("#project-filter")?.focus({ preventScroll:true });
    announce("课程筛选已重置。");
  },
  add: id => { const msg = addCart(state,id); render(); announce(msg); },
  buy: id => beginCheckout([id]),
  remove: id => {
    const rows = cartFor(state);
    const index = rows.findIndex(r => r.id === id);
    if (index >= 0) rows.splice(index,1);
    render();
    demoRoot.querySelector(".demo-title")?.focus({ preventScroll:true });
    announce("商品已移除。");
  },
  "accept-price": id => {
    const row = cartFor(state).find(entry => entry.id === id);
    const p = productById(state,id);
    row.price = p.price;
    row.versions = p.versions.join(",");
    render();
    demoRoot.querySelector('[data-action="cart-checkout"]')?.focus({ preventScroll:true });
    announce("已确认当前价格和课程清单。");
  },
  "cart-checkout": () => {
    const rows = cartFor(state).filter(row => row.checked && isSelling(state,productById(state,row.id)));
    if (rows.length) beginCheckout(rows.map(row => row.id));
  },
  "sample-login": () => signIn("林晓"),
  logout: () => {
    state.user = "";
    state.userName = "";
    ui.order = undefined;
    ui.picked = [];
    ui.afterLogin = "";
    goTo("S01");
    announce("已退出学员账户。");
  },
  "refresh-quote": () => {
    beginCheckout(ui.picked);
    announce("已核对当前商品，请重新提交。");
  },
  order: () => {
    const result = createOrder(state,ui.picked,ui.intent,ui.quote);
    if (result.error) { statusAction(result,"","checkout"); return; }
    ui.order = result.order.no;
    goTo("S08");
    announce("订单已创建。");
  },
  pay: value => {
    const result = mockPayment(state,currentOrder()?.no,value);
    if (result.error) { goTo("S11"); announce(result.error); return; }
    if (value === "fail" && !result.reused) { render(); announce("模拟支付失败。可重新尝试。"); }
    else goTo("S09");
  },
  expire: () => {
    const o = currentOrder();
    if (!o) return;
    state.now = o.expiresAt;
    closeOrder(state,o.no,true);
    goTo("S11");
    announce("订单达到支付截止时间，已关闭。");
  },
  grant: () => {
    fulfillOrder(state,currentOrder());
    render();
    demoRoot.querySelector(".demo-title")?.focus({ preventScroll:true });
    announce("课程已开通。");
  },
  "select-order": no => { ui.order = no; goTo("S11"); },
  "admin-order": no => { ui.order = no; render(); announce("已加载订单 " + no + "。"); },
  "confirm-close": () => {
    const o = currentOrder();
    if (!o) return;
    askDialog("关闭订单","关闭后这笔订单将无法继续支付。","确认关闭",() => {
      statusAction(closeOrder(state,o.no),"订单已关闭。");
      demoRoot.querySelector(".demo-title")?.focus({ preventScroll:true });
    },"destructive");
  },
  version: id => { ui.version = id; ui.lesson = courseOf(id).lessons[0][0]; goTo("S15"); },
  lesson: key => { [ui.version,ui.lesson] = key.split(":"); goTo("S16"); },
  watch: value => {
    const pos = lessonRecord(ui.lesson)?.pos || 0;
    const elapsed = Math.min(30,Number(value) - pos);
    statusAction(writeProgress(state,ui.version,ui.lesson,pos + elapsed,elapsed),"已保存本次模拟观看时长。");
  },
  "move-90": value => {
    const slider = demoRoot.querySelector("#playhead");
    slider.value = String(Math.ceil(Number(value) * .9));
    refreshPlayhead(slider);
  },
  "edit-product": id => {
    ui.editingProduct = id;
    ui.productDraft = null;
    ui.problems = {};
    render();
    demoRoot.querySelector("#editor-heading")?.focus();
  },
  sale: id => {
    const p = productById(state,id);
    const stopping = p.status === "selling";
    askDialog(stopping ? "确认停售" : "确认上架", stopping ?
      p.name + " 将退出在售目录。已开通的课程和历史订单会保留。" :
      p.name + " 通过校验后将在销售时间内出现在学员端。", stopping ? "确认停售" : "确认上架",
    () => statusAction(setSaleStatus(state,id,stopping ? "stopped" : "selling"),stopping ? "已停售。" : "已更新为上架。","sale"));
  },
  video: id => {
    const restoring = state.stoppedVideos.includes(id);
    const refs = Object.values(sampleCourses).flatMap(course => course.lessons).filter(lesson => lesson[3] === id);
    askDialog(restoring ? "确认恢复播放" : "确认停播",refs[0][1] + "关联 " + refs.length + " 个课时。" +
      (restoring ? "已有有效权益的学员可继续学习。" : "这些课时将暂时无法播放，学员的权益和进度会保留。"),
      restoring ? "确认恢复" : "确认停播",
      () => statusAction(setVideoAvailability(state,id,restoring),restoring ? "视频已恢复。" : "关联课时已停播。","video"));
  },
  "resolve-ok": no => resolveDialog(no,"success"),
  "resolve-fail": no => resolveDialog(no,"failed")
};

function resolveDialog(no,outcome) {
  const success = outcome === "success";
  askDialog(success ? "确认模拟退款成功" : "确认模拟退款失败",success ?
    "整单退款后撤回这笔订单的权益。其他订单的有效权益和学习记录保留。" :
    "保留原交易和权益，并记录退款失败。本演练在该记录显示失败结果。",
  "确认处理",() => statusAction(resolveRefund(state,no,outcome),success ? "退款成功，已撤回本订单权益。" : "退款失败，权益未撤回。","refund"));
}

demoRoot.addEventListener("click",event => {
  const trigger = event.target.closest("button[data-action]");
  if (!trigger || trigger.disabled) return;
  actions[trigger.dataset.action]?.(trigger.dataset.value);
});

function refreshPlayhead(slider) {
  const label = demoSec(Number(slider.value)) + " / " + demoSec(Number(slider.max));
  demoRoot.querySelector("#live-position").textContent = label;
  slider.setAttribute("aria-valuetext",label);
}

demoRoot.addEventListener("input",event => {
  if (event.target.id === "playhead") refreshPlayhead(event.target);
});
demoRoot.addEventListener("change",event => {
  const { field, cartSelect } = event.target.dataset;
  if (field) {
    ui[field] = event.target.value;
    if (field === "year") ui.subject = "";
    render();
    demoRoot.querySelector('[data-field="' + field + '"]')?.focus({ preventScroll:true });
  }
  if (cartSelect) {
    cartFor(state).find(r => r.id === cartSelect).checked = event.target.checked;
    render();
    demoRoot.querySelector('[data-cart-select="' + cartSelect + '"]')?.focus({ preventScroll:true });
  }
});

demoRoot.addEventListener("submit",event => {
  const form = event.target;
  const section = form.dataset.form;
  if (!section) return;
  event.preventDefault();
  const values = new FormData(form);
  if (section === "catalog-search") {
    ui.catalogQuery = values.get("query").trim();
    render();
    demoRoot.querySelector('[name="query"]')?.focus({ preventScroll:true });
    announce("已更新课程搜索结果。");
  } else if (section === "login" || section === "register") {
    const error = form.querySelector("[data-auth-error]");
    const mismatch = values.get("password") !== values.get("confirmation");
    if ((section === "register" && mismatch) || (section === "login" && (values.get("username") !== "learner_demo" || values.get("password") !== "demo12345"))) {
      error.hidden = false;
      error.textContent = section === "register" ? "两次输入的密码不一致。" : "账号或密码不匹配，可以使用演示账号登录。";
      (section === "register" ? form.elements.confirmation : form.elements.username).focus();
      return;
    }
    signIn(section === "register" ? values.get("nickname").trim() || "林晓" : "林晓");
  } else if (section === "refund") {
    const reason = values.get("reason").trim();
    if (!reason) {
      const error = form.querySelector("[data-refund-error]");
      error.textContent = "请填写退款原因。";
      error.hidden = false;
      form.elements.reason.focus();
      return;
    }
    const order = currentOrder();
    askDialog("确认申请整单退款","订单 " + order.no + " · 模拟退款 " + money(order.amount) + "。", "提交退款申请",() => {
      const result = requestRefund(state,order.no,reason);
      if (!result.error || result.order?.refund) goTo("S13");
      announce(result.error || "已提交退款申请。");
    });
  } else if (section === "progress") {
    statusAction(writeProgress(state,ui.version,ui.lesson,Number(values.get("position"))),"断点已保存。");
    demoRoot.querySelector("#playhead")?.focus({ preventScroll:true });
  } else if (section === "version") {
    statusAction(saveVersionSubjects(state,ui.editingVersion,values.getAll("subject")),"课程版本关联已保存。","version");
    demoRoot.querySelector("#version-filter")?.focus({ preventScroll:true });
  } else if (section === "product") {
    const priceInput = values.get("productPrice").trim();
    const draft = {
      name: values.get("productName").trim(), price: /^\d{1,6}(\.\d{1,2})?$/.test(priceInput) ? Math.round(Number(priceInput) * 100) : NaN, type: values.get("productType"),
      start: values.get("productStart"), end: values.get("productEnd"), versions: values.getAll("versions")
    };
    const result = updateProduct(state,ui.editingProduct,draft);
    ui.productDraft = result.errors ? { ...draft, priceInput } : null;
    ui.problems.fields = result.errors;
    delete ui.problems.sale;
    statusAction(result,result.errors ? "请检查商品表单。" : "商品配置已保存。","product");
    (demoRoot.querySelector("#product-error-summary") || demoRoot.querySelector("#editor-heading"))?.focus();
  } else if (section === "permissions") {
    const updated = values.getAll("permission").filter(key => permissionCatalog.some(entry => entry[0] === key));
    const added = updated.filter(key => !can(state,key)).length;
    const removed = state.permissions.filter(key => !updated.includes(key)).length;
    askDialog("确认修改角色权限","影响 1 个演练账号。新增 " + added + " 项，撤回 " + removed + " 项。","确认保存",() => {
      state.permissions = updated;
      render();
      demoRoot.querySelector(".demo-title")?.focus({ preventScroll:true });
      announce("角色权限已保存。");
    });
  }
});

document.querySelector(".preview-toolbar").addEventListener("click",event => {
  const b = event.target.closest("[data-surface]");
  if (!b) return;
  goTo({ learner:"S01", teaching:"T01", platform:"A02" }[b.dataset.surface],{ focus:false });
});
document.getElementById("scenario-form").addEventListener("submit",event => {
  event.preventDefault();
  loadScenario(scenarioPicker.value);
  demoRoot.querySelector(".demo-title")?.focus({ preventScroll:true });
});
document.addEventListener("click",event => {
  const a = event.target.closest("a[data-open-preview],a[data-load-scenario]");
  if (!a || event.button !== 0 || event.metaKey || event.ctrlKey || event.altKey || event.shiftKey) return;
  event.preventDefault();
  if (a.dataset.loadScenario) loadScenario(a.dataset.loadScenario,true);
  else {
    const key = a.dataset.openPreview;
    goTo({ learner:"S01", teaching:"T12", platform:"A03", product:"S03" }[key] || key,{ scroll:true });
  }
});

function restoreDemoHash() {
  const hash = location.hash.slice(1);
  if (samplePages.has(hash)) goTo(hash,{ history:false, focus:false, scroll:true });
  if (hash === "view-teaching") goTo("T12",{ history:false, focus:false, scroll:true });
  if (hash === "view-platform") goTo("A03",{ history:false, focus:false, scroll:true });
}

renderDocumentation();
render();
restoreDemoHash();
window.addEventListener("hashchange",restoreDemoHash);
