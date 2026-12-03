"use strict";

const sampleCatalog = [
  { id: "econ", name: "建设工程经济精讲班", type: "single", price: 39900, image: "economics", teacher: "周岚", status: "selling", versions: ["eco26"], copy: "从资金时间价值到工程计价，按章节理解计算思路与典型题型。" },
  { id: "bundle", name: "一级建造师公共课双科套餐", type: "bundle", price: 69900, image: "management", teacher: "周岚、陈然", status: "selling", versions: ["eco26","law26"], copy: "包含工程经济、工程法规两个录播版本。页面逐门列出交付目录。" },
  { id: "safety", name: "安全生产管理基础班", type: "single", price: 32900, image: "law", teacher: "林澄", status: "selling", versions: ["safe26"], copy: "整理安全生产管理的基础概念，按模块建立复习框架。" },
  { id: "management", name: "施工管理进阶班", type: "single", price: 46900, image: "management", teacher: "许清", status: "draft", versions: ["manage26"], copy: "结合施工场景讲解进度、组织与质量管理。" }
];
const samplePrograms = [
  { id: "builder", name: "一级建造师", main: "2026", years: {
    "2026": [["bb26-eco","建设工程经济与财务"],["bb26-law","建设工程法规及相关知识"]],
    "2025": [["bb25-eco","建设工程经济"],["bb25-law","建设工程法规及相关知识"]]
  } },
  { id: "builder2", name: "二级建造师", main: "2026", years: { "2026": [["b226-manage","建设工程施工管理"]] } },
  { id: "safety", name: "注册安全工程师", main: "2026", years: { "2026": [["s26-manage","安全生产管理"]] } }
];
const sampleCourses = {
  eco26: { name: "建设工程经济精讲 · 2026 版", teacher: "周岚", image: "economics", lessons: [["eco01","资金时间价值",600,"veco01"],["eco02","工程经济分析",900,"veco02"],["eco03","课程学习导读",360,"vguide"]] },
  law26: { name: "建设工程法规精讲 · 2026 版", teacher: "陈然", image: "law", lessons: [["law01","建设工程法律体系",690,"vlaw01"],["law02","课程学习导读",360,"vguide"]] },
  safe26: { name: "安全生产管理基础 · 2026 版", teacher: "林澄", image: "law", lessons: [["safe01","安全管理基本理论",720,"vsafe01"],["safe02","风险分级管控",540,"vsafe02"]] },
  manage26: { name: "施工管理进阶 · 2026 版", teacher: "许清", image: "management", lessons: [["manage01","施工进度计划",840,"vmanage01"],["manage02","质量管理实务",900,"vmanage02"]] }
};
const sampleVersionSubjects = { eco26:["bb26-eco","bb25-eco"],law26:["bb26-law","bb25-law"],safe26:["s26-manage"],manage26:["b226-manage"] };
const permissionCatalog = [
  ["product.menu","课程商品菜单","菜单"], ["product.edit","保存商品配置","按钮"], ["product.publish","商品上架与停售","按钮"],
  ["product.api","变更商品接口","接口"], ["order.menu","订单查询菜单","菜单"], ["refund.menu","退款处理菜单","菜单"],
  ["refund.process","处理模拟退款","按钮"], ["refund.api","提交退款结果接口","接口"],
  ["version.menu","课程版本菜单","菜单"], ["version.edit","保存年度科目关联","按钮"], ["version.api","变更课程版本关联接口","接口"],
  ["video.menu","视频资源菜单","菜单"], ["video.edit","停播与恢复","按钮"], ["video.api","变更视频状态接口","接口"]
];
const sampleNow = Date.parse("2026-12-03T11:30:00+08:00");
const saleStart = "2026-11-01T00:00";
const saleEnd = "2027-01-31T23:59";

function createDemoState(scenario = "shop") {
  const state = {
    now: sampleNow, user: "", userName: "", cart: [], guest: [], orders: [], grants: [], records: {},
    products: sampleCatalog.map(p => ({ ...p, versions: [...p.versions], start: saleStart, end: saleEnd })),
    versionSubjects: Object.fromEntries(Object.entries(sampleVersionSubjects).map(([version, subjects]) => [version, [...subjects]])),
    stoppedVideos: [],
    permissions: permissionCatalog.map(p => p[0]), serial: 0
  };
  const seedPaid = (product, key) => {
    const order = createOrder(state, [product], key).order;
    mockPayment(state, order.no, "success");
    return order;
  };
  const signInSample = () => { state.user = "L1"; state.userName = "林晓"; };
  if (["price","expiry","refund","refundFailure","learning","publish","content"].includes(scenario)) signInSample();
  if (scenario === "price") {
    seedPaid("econ","fixture-original");
    addCart(state,"econ");
    addCart(state,"safety");
    productById(state,"econ").price = 45900;
    productById(state,"safety").status = "stopped";
  }
  if (scenario === "expiry") createOrder(state,["econ"],"fixture-expiry");
  if (scenario === "refund" || scenario === "refundFailure") {
    seedPaid("econ","fixture-single");
    if (scenario === "refund") seedPaid("bundle","fixture-bundle");
    writeProgress(state,"eco26","eco01",180,120);
  }
  if (scenario === "learning") {
    seedPaid("econ","fixture-learning");
    writeProgress(state,"eco26","eco01",534,320);
  }
  if (scenario === "publish") seedPaid("econ","fixture-publish");
  if (scenario === "content") {
    seedPaid("bundle","fixture-content");
    writeProgress(state,"eco26","eco03",104,96);
  }
  if (scenario === "rbac") state.permissions = state.permissions.filter(key => !key.startsWith("refund."));
  return state;
}

const productById = (state, id) => state.products.find(p => p.id === id);
const ownedOrder = (state, no) => state.user ? state.orders.find(o => o.no === no && o.owner === state.user) : undefined;
const cartFor = state => state.user ? state.cart : state.guest;
const can = (state, ...keys) => keys.every(key => state.permissions.includes(key));
const videoReady = (state, lesson) => !state.stoppedVideos.includes(lesson[3]);
const matchesSubjects = (state, product, subjectIds) => product.versions.some(version =>
  state.versionSubjects[version].some(subject => subjectIds.includes(subject)));
const priceValue = cents => (cents / 100).toLocaleString("zh-CN", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const marketTime = field => Date.parse(field + "+08:00");

function isSelling(state, product) {
  return product?.status === "selling" && state.now >= marketTime(product.start) && state.now < marketTime(product.end);
}

function addCart(state, id) {
  const p = productById(state,id);
  if (!isSelling(state,p)) return "该商品当前不可购。";
  const rows = cartFor(state);
  if (rows.some(row => row.id === id)) return "购物车已有此商品。";
  rows.push({ id, price: p.price, versions: p.versions.join(","), checked: true });
  return "已加入购物车。";
}

function enterStudent(state, name = "林晓") {
  if (!state.user) {
    state.user = "L1";
    state.userName = name;
    const existing = new Set(state.cart.map(row => row.id));
    state.cart.push(...state.guest.filter(row => !existing.has(row.id)));
    state.guest = [];
  }
}

function checkoutOffer(state, ids) {
  const uniqueIds = [...new Set(ids)];
  const products = uniqueIds.map(id => productById(state,id));
  const invalid = products.some(p => !isSelling(state,p));
  const total = products.filter(Boolean).reduce((sum,p) => sum + p.price,0);
  const revision = products.filter(Boolean).map(p => [p.id,p.price,p.versions.join(",")].join(":")).sort().join("|");
  return { products, invalid, total, revision };
}

function recordOrder(state, order, event, from, to) {
  order.log.push({ event, from, to, time: state.now });
}

function createOrder(state, ids, intent, expectedRevision) {
  if (!state.user) return { error: "登录后继续结算。" };
  const normalized = [...new Set(ids)].sort().join(",");
  const old = state.orders.find(o => o.owner === state.user && o.intent === intent);
  if (old) return old.intentItems === normalized && (expectedRevision === undefined || old.revision === expectedRevision)
    ? { order: old, reused: true }
    : { error: "购买意图已经使用，请重新确认订单。" };
  if (!intent || !normalized) return { error: "请选择要购买的商品。" };
  const offer = checkoutOffer(state,ids);
  if (offer.invalid) return { error: "有商品暂不可购买，请回到购物车检查。" };
  if (expectedRevision !== undefined && expectedRevision !== offer.revision) return { error: "商品价格或课程清单有变化，请重新核对。" };
  const items = offer.products.map(p => ({
    id: p.id, name: p.name, type: p.type, price: p.price,
    versions: p.versions.map(id => ({ id, name: sampleCourses[id].name }))
  }));
  const order = {
    no: "CL-261203-" + String(++state.serial).padStart(3,"0"),
    owner: state.user, intent, intentItems: normalized, revision: offer.revision,
    items, total: offer.total, amount: 0, status: "pending", fulfillment: "none",
    createdAt: state.now, expiresAt: state.now + 30 * 60 * 1000, paidAt: null, closeReason: "",
    payment: [], refund: null, log: []
  };
  state.orders.push(order);
  state.cart = state.cart.filter(row => !ids.includes(row.id));
  recordOrder(state,order,"创建订单","—","待支付");
  return { order };
}

function closeOrder(state, no, expired = false) {
  const order = ownedOrder(state,no);
  if (!order || order.status !== "pending") return { error: "此订单当前无法关闭。" };
  order.status = "closed";
  order.closeReason = expired ? "超过支付有效期" : "学员主动关闭";
  recordOrder(state,order,order.closeReason,"待支付","已关闭");
  return { order };
}

function fulfillOrder(state, order) {
  if (!order || order.status !== "paid" || order.refund?.status === "success") return false;
  const versions = new Set(order.items.flatMap(p => p.versions.map(v => v.id)));
  for (const version of versions) {
    const exists = state.grants.some(item => item.order === order.no && item.version === version && item.student === order.owner);
    if (!exists) state.grants.push({ order: order.no, version, student: order.owner, status: "active", time: state.now });
  }
  if (order.fulfillment !== "ready") recordOrder(state,order,"开通课程","待开课","已开课");
  order.fulfillment = "ready";
  return true;
}

function mockPayment(state, no, result) {
  const order = ownedOrder(state,no);
  if (!order) return { error: "当前订单不可访问。" };
  if (order.status === "paid") return { order, reused: true };
  if (order.status === "pending" && state.now >= order.expiresAt) closeOrder(state,no,true);
  if (order.status !== "pending") return { error: "订单已关闭，请查看订单详情。" };
  const failed = result === "fail";
  const attempt = {
    no: order.no + "-P" + String(order.payment.length + 1),
    amount: order.total, status: failed ? "failed" : "success", time: state.now
  };
  order.payment.push(attempt);
  if (failed) {
    recordOrder(state,order,"模拟支付失败","待支付","待支付");
    return { order };
  }
  order.status = "paid";
  order.amount = order.total;
  order.paidAt = state.now;
  order.fulfillment = "pending";
  recordOrder(state,order,"模拟支付确认","待支付","已支付");
  if (result !== "grantLater") fulfillOrder(state,order);
  return { order };
}

function requestRefund(state,no,reason) {
  const order = ownedOrder(state,no);
  if (!order || order.status !== "paid") return { error: "此订单当前无法申请退款。" };
  if (order.refund) return { error: "本订单已有退款记录。", order };
  if (!reason.trim()) return { error: "请填写退款原因。" };
  order.refund = {
    no: no + "-R1", amount: order.amount, status: "pending", reason: reason.trim().slice(0,120),
    createdAt: state.now
  };
  recordOrder(state,order,"整单退款申请","已支付","退款处理中");
  return { order };
}

function resolveRefund(state,no,result) {
  if (!can(state,"refund.menu","refund.process","refund.api")) return { error: "当前后台角色无退款处理权限。" };
  const order = state.orders.find(o => o.no === no);
  if (!order?.refund) return { error: "退款记录不存在。" };
  if (order.refund.status !== "pending") return { order, reused: true };
  if (!["success","failed"].includes(result)) return { error: "该退款结果不可用。" };
  order.refund.status = result;
  if (result === "success") {
    order.fulfillment = "revoked";
    state.grants.filter(entry => entry.order === no).forEach(entry => { entry.status = "revoked"; });
  }
  recordOrder(state,order,result === "success" ? "模拟退款成功" : "模拟退款失败","退款处理中",result === "success" ? "已退款" : "退款失败");
  return { order };
}

function activeVersions(state, id = state.user) {
  return [...new Set(state.grants.filter(entry => entry.student === id && entry.status === "active").map(entry => entry.version))];
}

function writeProgress(state, version, lessonId, position, elapsed = 0) {
  const lesson = sampleCourses[version]?.lessons.find(row => row[0] === lessonId);
  if (!lesson || !activeVersions(state).includes(version)) return { error: "当前没有该课时的观看权限。" };
  if (!videoReady(state,lesson)) return { error: "视频暂不可用，原学习记录已保留。" };
  if (!Number.isFinite(position) || !Number.isFinite(elapsed)) return { error: "无效的播放数据。" };
  const key = state.user + ":" + lessonId;
  const record = state.records[key] || { student: state.user, lesson: lessonId, version, pos: 0, duration: 0, complete: false, completedAt: null, updatedAt: null };
  record.pos = Math.max(0,Math.min(lesson[2],Math.floor(position)));
  record.duration += Math.max(0,Math.floor(elapsed));
  if (!record.complete && record.pos * 10 >= lesson[2] * 9) {
    record.complete = true;
    record.completedAt = state.now;
  }
  record.updatedAt = state.now;
  state.records[key] = record;
  return { record };
}

function updateProduct(state,id,values) {
  if (!can(state,"product.menu","product.edit","product.api")) return { error: "当前后台角色无商品编辑权限。" };
  const p = productById(state,id);
  if (!p) return { error: "商品不存在。" };
  const errors = productErrors(values);
  if (Object.keys(errors).length) return { errors };
  Object.assign(p, values, { versions: [...new Set(values.versions)] });
  return { product: p };
}

function productErrors(p, state) {
  const errors = {};
  if (!p.name || p.name.length > 64) errors.productName = "请输入 1–64 个字符的商品名称。";
  if (!Number.isSafeInteger(p.price) || p.price <= 0 || p.price > 99999999) errors.productPrice = "请输入大于 0 的价格，最多两位小数。";
  if (!Number.isFinite(marketTime(p.start)) || !Number.isFinite(marketTime(p.end)) || marketTime(p.start) >= marketTime(p.end)) errors.productEnd = "请选择晚于开始时间的结束时间。";
  const count = new Set(p.versions).size;
  if (!["single","bundle"].includes(p.type) || (p.type === "single" ? count !== 1 : count < 2) ||
      p.versions.some(id => !sampleCourses[id]?.lessons.some(lesson => !state || videoReady(state,lesson)))) {
    errors.productVersions = "演示发布口径要求单科 1 个、套餐至少 2 个可播的课程版本。";
  }
  return errors;
}

function setSaleStatus(state,id,next) {
  if (!can(state,"product.menu","product.publish","product.api")) return { error: "当前后台角色无商品发布权限。" };
  const p = productById(state,id);
  if (!p || !["selling","stopped"].includes(next)) return { error: "找不到商品或状态无效。" };
  if (next === "selling" && (Object.keys(productErrors(p,state)).length || state.now >= marketTime(p.end) ||
      p.versions.some(id => !state.versionSubjects[id].length))) return { error: "检查版本的年度科目、可播课时和销售时间后再上架。" };
  p.status = next;
  return { product: p };
}

function saveVersionSubjects(state,version,subjects) {
  if (!can(state,"version.menu","version.edit","version.api")) return { error: "当前后台角色无课程版本编辑权限。" };
  const catalog = samplePrograms.flatMap(p => Object.values(p.years).flat()).map(row => row[0]);
  if (!sampleCourses[version] || subjects.some(s => !catalog.includes(s))) return { error: "课程版本或年度科目无效。" };
  if (!subjects.length && state.products.some(product => product.status === "selling" && product.versions.includes(version))) {
    return { error: "该版本仍用于上架商品。保留至少一个年度科目，或先停售相关商品。" };
  }
  state.versionSubjects[version] = [...new Set(subjects)];
  return { version };
}

function setVideoAvailability(state,id,available) {
  if (!can(state,"video.menu","video.edit","video.api")) return { error: "当前后台角色无视频管理权限。" };
  if (!Object.values(sampleCourses).some(course => course.lessons.some(lesson => lesson[3] === id))) return { error: "找不到视频资源。" };
  const stopped = state.stoppedVideos.filter(vid => vid !== id);
  state.stoppedVideos = available ? stopped : [...stopped,id];
  return { id };
}
