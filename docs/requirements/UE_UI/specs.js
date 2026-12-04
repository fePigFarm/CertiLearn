"use strict";

const screenRows = `
S01|发现课程|/discover|访客、学员|站点导航、考试项目入口、可售商品卡。卡片展示商品名、年度适用范围、价格、版本数。按项目和商品类型筛选。|初次展示可售商品。点项目进 S02，点卡片进 S03。搜索/筛选留在 URL，返回恢复。|加载骨架。无匹配时显示重置筛选。请求失败提供重试。隐藏项目或不可售商品不进入默认结果。|读 考试项目、项目年度、年度科目、商品、商品明细。筛选走版本关联。|E1 E3|S02 S03 S04|§2.1、§3.1、§3.3
S02|考试项目与年度科目|/exams/:projectId?year=:yearId|访客、学员|项目说明、主推年度、可展示年度、当年科目快照（name_snapshot）、专业范围、对应商品。招生或展示状态分列。|切年度清空失效的科目与专业选择。展示公共课与仅专业课的条件见 D03。点商品进 S03，返回恢复筛选。|年度隐藏/不存在时说明不可见，保留返回当前年度入口。当年无已配置商品时提供其他可见年度。|读 项目、年度、科目、年度科目、专业、商品明细、课程版本年度科目关联。|E1 E2 E3|S01 S03|§3.1、§3.2.3、§3.3.1
S03|商品详情|/products/:productId|访客、学员|封面、售价、销售状态与区间、讲师、版本明细与章节概览、权益说明。套装逐门披露版本名和适用科目。|在售才可加入购物车/立即购买。立即购买走 S07。已有权益逐版本提示。是否允许重叠购买见 D04。|未开售、停售、找不到、内容暂停分别说明。停售只关闭购买入口，已有权益从 S14 查询。|读 商品 / 商品明细 / 版本关联 / 章节课时 / 有效课程权益。写 本人购物车明细。|E2 E3 E5|S04 S05 S07 S14|§3.2、§3.3、§3.5.1
S04|购物车|/cart|学员，游客草稿见 D06|选中控件、商品原显示价格与当前价格、变动/失效原因、合计与结算。数字商品按一个商品行展示，数量策略见 D04。|只结算选中且可售行。同一购物车新增重复商品定位已存在行。登录后回到结算意图。|空车可回课程目录。价格或版本清单变化要求确认。停售行保留可移除，失效行不计入合计。|读 购物车、明细、实时商品与版本。写 删除/新增本人购物车明细。勾选是客户端视图。|E3|S01 S03 S05 S07|§3.3.2、§5
S05|学员登录|/login?returnTo=:localPath|访客、会话过期的学员|账号、密码、显示密码、注册入口、返回购买。输入支持浏览器密码管理器、复制粘贴。|账号密码为 Web 交互提案 D06。登录恢复受支持的站内路径。注册、后台账号走各自主体。|失败提示凭证或服务异常，保留账号与购物车选项。会话失效先登录后重读服务端状态。|读 学员账号状态。成功建立学员会话。学员认证字段与端间绑定见 D06。|E3 E5|S06 S07 S10 S14|§2.3、§3.3.2
S06|学员注册|/register|访客|账户标识、昵称、凭证与确认。按实际认证方案显示必要字段与条款入口。|注册与唯一购物车成对成功。身份冲突时引导登录。成功后按 D06 统一进入登录或继续原意图。|输入不合规在字段旁反馈。多个错误给摘要。注册未完成可重试，禁止产生额外购物车。|写 学员账号、购物车。图中学员只有 id/name，认证字段需补充。|E3 E5|S05 S04|§2.3、§3.3.2、§5
S07|确认订单|/checkout|已登录学员|确认页列出商品名、类型、课程版本、价格、成交合计、权益与模拟交易说明。|提交时服务端重查商品、时间、金额、版本清单。同一请求重试沿用同一购买意图键。收到差异后重新确认。|变价／内容变动展示差异。失效阻止提交。响应丢失查原请求或重试。用户确认前不生成订单。|读 商品和版本。写 订单、订单明细、订单课程快照、操作记录。购物车清理时机见 D09。|E2 E3 E4|S04 S08 S11|§3.3、§3.4.1–3.4.3、§5
S08|模拟收银台|/orders/:orderNo/pay|本人、待付且有效|订单号、应付金额、服务端截止时间、当前/历史支付结果。页内始终标「模拟支付」。|一次支付尝试一条记录。失败可在有效期内新尝试。支付过程中禁用重复， 结果未知时先查单。|超时/主动关闭引导看订单详情。旧支付结果或其他账号访问经服务端拒绝。重复结果不二次支付或发课。|读 订单和支付记录。写 支付记录、订单状态/支付时间、状态操作记录。成功触发课程权益。|E4 E5|S09 S10 S11|§3.4.4、§3.5.1、§5
S09|支付与开课结果|/orders/:orderNo/result|本人|分开显示交易结果和课程授权结果。显示订单号、实付、版本列表和进入课程动作。|授权确认后才展示「去学习」。已付待开课时保持查询、重进订单与客服路径。支付按钮关闭。|查单失败可刷新。处理中不要求再付。授权失败按 D10 恢复，完成后可学习。|读 订单、支付记录、订单课程快照、课程权益有效来源。|E4 E5|S10 S11 S14|§3.4.4、§3.5.1、§5
S10|我的订单|/orders|已登录学员|订单号、商品快照摘要、金额、创建时间、订单与退款状态。按状态筛选，分页保留。|只展示本人订单。各行主操作由状态决定（继续支付、查看结果或详情）。|空订单带课程入口。请求失败保留筛选。会话过期回登录。|读 订单、订单明细、支付记录、退款记录。|E4|S01 S08 S11 S13|§3.4、§5
S11|订单详情|/orders/:orderNo|本人|主单金额、截止和关闭原因。成交商品/课程快照、支付记录、退款记录、操作时间线。|待付可继续支付或确认关闭。已付且符合整单退款条件时进入 S12。按订单号重新查状态。|退过以后显示原结果，退款失败仍有权益。后续改价、停售、改名均保持成交快照原样。|读 订单、订单明细、课程快照、支付、退款、操作记录。写 本人关闭动作（按 D09）。|E4 E5|S08 S10 S12 S13|§3.4、§5
S12|申请整单退款|/orders/:orderNo/refund|本人、符合退款条件|展示整单实付与全部受影响版本，填写原因，二次确认，说明同版本其他订单权益保留。|提交前重新校验本人订单、已支付与退款记录唯一。成功进入 S13。退款处理口径见 D01。|已存在退款则显示现有记录。请求超时先查结果。失败保留已填原因。|读 支付实际金额、订单课程快照、退款。写 退款记录及订单操作记录。|E4 E5|S11 S13|§3.4.5、§3.5.1、§5
S13|退款进度|/orders/:orderNo/refund-status|本人|记录编号、整单模拟退款金额、原因、受影响版本、结果与操作时间线。|显示处理中/成功/失败。成功后重读学习资格，失败提示原权益仍有效。|未知结果只显示核对中。重进订单恢复。其他有效订单不得被撤销。|读 退款记录、订单课程快照、操作记录、有效权益。|E4 E5|S10 S11 S14 S17|§3.4.5、§3.5、§5
S14|我的课程|/learning|已登录学员|继续学习卡、按课程版本聚合的已开课列表、完成课时数、最近学习位置和课程状态。|同版本多条有效来源合并为一张卡。进入课程时重新检查有效来源。暂停版提示暂不可播放。|没有有效权益展示空态与选课入口。退款后学习记录从 S17 查看。停售可回原课程。|读 课程权益、版本、可见章节课时、学习记录。联查聚合，无学员课程表。|E2 E5|S01 S15 S16 S17|§3.5、§5
S15|课程与目录|/learning/:versionId|本人、持有该版本权益|版本与讲师、章节折叠、课时排序和状态、最近一课与总完成数。|继续学习打开最近可播放课时。未学习先选第一个可播。失效后展示解释与返回。|无可播课时给明确状态。停售保留既有观看。停播原因按运营可公开口径。|读 教学内容、课程权益来源与学习记录。|E2 E5|S14 S16|§3.2.4–3.2.5、§3.5
S16|视频播放器|/learning/:versionId/lessons/:lessonId|本人、有效权益、内容可播放|播放器、速度/音量/字幕（有字幕才出现）、课时目录、位置与保存反馈。按课时续播。|开播与重新获取地址都校验学员、课时、版本和资源。暂停、切换、离开触发保存。90% 计算见规则与 D08。|弱网可重试并展示最后确认位置。授权被撤回停止播放并返回。资源不可用联系运营检查。|读 课时 / 视频 / 权益。写 每学员每课时一条学习记录。|E2 E5|S14 S15 S17|§3.2.5、§3.5.2、§5
S17|学习记录|/learning/history|已登录学员|最近学习排序，版本、课时、位置、累计学习时长、完成状态、最近学习时间。|点击继续前重查资格，退款后保留记录并标记观看状态。时间和进度分开展示。|无记录回课程，课程失效或停播仍保留历史。返回列表时保留筛选。|读 学习记录、课时、版本及有效权益，不新增聚合表。|E2 E5|S14 S16|§3.5.2、§5
S18|学员账户|/account|已登录学员|显示本人公开身份字段、我的订单、学习记录和退出。|退出清掉学员会话，返回发现。从账户进入订单和课程都复查学员身份。|会话已过期直接去登录。隐私与客服入口依运营材料配置，注册/关联见 D06。|读 学员。写 会话退出。|E5|S01 S05 S10 S17|§2.3
T01|运营工作台|/teaching|有后台菜单权限|待上架商品、近期订单、退款待处理等可钻取汇总。所有数字带统计范围。|点击数字使用明确筛选到列表。在菜单权限范围内显示模块和可执行动作。|暂无数据显示 0。局部请求失败只在对应区块重试。无权限返回 A05。|读 教学、商品、订单、退款的聚合。动作授权由 RBAC。|E2 E3 E4 E6|T02 T12 T13 T14 A05|§2.2、§3.4、§3.6
T02|考试项目|/teaching/exam/projects|考试项目读写权限|项目名、编码、介绍、主推年度、排序、展示状态。列表到编辑。|只能选择本项目年度作为主推。关闭展示影响发现入口，旧订单与权益独立。|编码冲突、高风险隐藏给原因。已被引用时停用策略见 D03。|读写 考试项目。读 项目考试年度。|E1|T03 T04 S02|§3.1
T03|项目考试年度|/teaching/exam/projects/:id/years|项目年度读写权限|项目、年度、招生状态、展示状态、年度说明。主推标识来自项目。|同项目同年度唯一建议 D03。切换招生状态与展示状态分开保存。下钻 T05。|重复年度、隐藏主推年度、被引用年度给具体影响，禁止跨项目选择主推。|读写 项目考试年度。读 项目、年度科目。|E1|T02 T05 S02|§3.1
T04|考试科目|/teaching/exam/subjects|考试科目读写权限|项目、科目编码、科目名称、介绍与展示状态。|基础科目独立维护。改名后旧年度快照维持原值。|编码冲突留在表单。被年度引用的基础科目不可无提示破坏关联。|读写 考试科目。读 年度科目引用。|E1|T05|§3.1
T05|年度科目|/teaching/exam/years/:id/subjects|年度科目读写权限|所属项目年度、基础科目、名称快照（name_snapshot）、排序、必考、说明、展示状态。公共/专业口径见 D03。|首次带入科目名，保存年度独立快照。候选基础科目与项目一致。下钻专业与课程版本。|同一关联重复或请求已失效，保留编辑输入。拦截错误项目的科目。|读写 年度科目。读 年度、基础科目、专业。|E1|T04 T06 T09 S02|§3.1
T06|专业|/teaching/exam/year-subjects/:id/majors|专业读写权限|年度科目、专业名、编码、展示状态、引用说明。|专业从属年度科目，修改只影响当年范围。课程版本和商品通过年度科目溯源。|没有专业时提示检查科目类型。专业被使用后的隐藏影响由 D03 决定。|读写 专业。读 年度科目。|E1|T05 T09|§3.1、§3.2.3
T07|讲师|/teaching/teachers|讲师读写权限|姓名、简介、擅长领域、合作类型、自营/外部与状态。可查看负责课程。|一个讲师可负责多门课。课程只能选择一位负责人。讲师作为业务档案维护。|讲师停用前展示受影响课程。处置已有引用按 D05。|读写 讲师。读 课程引用。|E2|T08|§3.2.1
T08|课程|/teaching/courses|课程读写权限|名称、负责讲师、来源、协议引用、维护责任、状态和版本列表。|外部合作时按 D05 校验授权材料。协议和维护字段限后台授权人员。允许课程没有版本。|负责人失效、合作材料缺失、停用后影响需明示。保留历史引用。|读写 课程。读 讲师与版本。|E2|T07 T09|§3.2.2–3.2.3
T09|课程版本与年度科目|/teaching/courses/:id/versions|版本与关联读写权限|版本名称/说明、所属课程、适用年度科目多选、关联的商品及可播课时概览。|可跨年度复用同一版本。通过独立关系保存多选。复制或修改版本的影响见 D05。|未配置适用范围或可播内容时上架提示。无效关联逐行指出。|读写 课程版本、课程版本年度科目关联。读 年度科目、商品明细。|E1 E2 E3|T05 T10 T12 S15|§3.2.3、§3.3.1
T10|章节与课时|/teaching/versions/:id/outline|章节课时读写权限|章节名、顺序、状态。课时名、顺序、状态、视频资源与时长。上下移与直接修改顺序。|视频可被多个课时引用。先选版本再改目录。发布前检查至少有可播内容的口径见 D05。|视频处理失败、目录校验失败说明到课时。历史进度关联已存在时保留课时标识。|读写 章节、课时。读 视频资源、学习记录影响范围。|E2 E5|T09 T11 S15 S16|§3.2.4–3.2.5、§3.5.2
T11|视频资源|/teaching/videos|视频读写权限|名称、对象存储标识、访问地址、格式、时长、大小、封面、宽高、状态，列表显示引用课时数。|上传/登记后预览校验，记录处理状态，支持按引用定位课时。替换/停播按 D05/D08。|上传中保留操作反馈。失败提示可重新提交。已引用资源不直接删除，复用影响在提交前可见。|读写 视频资源。读 课时引用。|E2|T10 S16|§3.2.5
T12|商品配置与上下架|/teaching/products|商品读写和发布权限分别控制|名称、单科/套餐、售价、销售窗、封面、说明、详情、权益说明和可排序的课程版本明细。|保存配置后再发售。发布前校验价格、销售窗、版本清单和交付。停售与内容停播分开。|字段错误原位说明。重复点击不重复发布。变价、清单变化、停售都不改历史快照。|读写 商品和商品明细。读 课程版本与交付条件。|E2 E3 E4|T09 T13 S01 S03|§3.3.1、§3.4.2–3.4.3
T13|订单与支付记录|/teaching/orders/:orderNo?|交易查看权限|按订单号、学员、状态、日期过滤。详情展示订单快照、各次支付、退款记录与操作时间线。|客服或运营按权限核对。已支付金额和课程快照只读。人工可执行动作依授权和状态。|本人客服或权限数据范围按 D07。重复/迟到/金额冲突保留证据，不自动重开。|读 订单、明细、课程快照、支付、退款和操作记录。|E4 E5 E6|T14 S11|§3.4、§5
T14|退款处理与订单日志|/teaching/refunds/:refundNo?|查看与模拟处理权限分别控制|全额退款待处理列表。详情同时列实付、历史课程快照、原因、上次处理和受影响版本。|处理前重新读取唯一退款记录。对成功/失败的模拟结果二次确认，成功撤本订单权益，失败保留权益。|重复请求返回原处理结果。模拟渠道结果未知进入核对，不建议重建退款单。失败重试见 D01。|读 订单与退款、课程快照。写 退款状态、课程权益、订单相关状态和操作记录。|E4 E5 E6|T13 S13 S17|§3.4.5–3.4.6、§3.5、§5
A01|后台登录|/admin/login?returnTo=:localPath|后台用户|后台登录表单，明确账号用途与当前工作区。密码输入可粘贴和自动填充。|进入后台后读取当前用户的角色权限。默认落到有权访问区域。学员会话不通用。|账号禁用、登录失败、会话失效给可恢复入口。已登录但无权限进入 A05。|读 后台用户、用户角色、角色权限。写 后台会话。|E6|A02 A05 T01|§2.3、§3.6
A02|后台账号|/admin/users|后台用户管理权限|账号列表、状态、已分配角色、编辑/启停入口。不回显密码。|多选角色保存。权限刷新策略见 D07。退出现有访问与保留合法管理员的保护需技术设计。|账号重名、角色已删、禁用确认失败及时反馈。服务端复查账号状态。|读写 后台用户、用户角色关联。读 角色。|E6|A03 A05|§3.6
A03|角色与权限配置|/admin/roles|角色读写及授权权限|角色名称与编码、影响账号数、菜单/按钮/接口权限分组、变更预览。|可分配多权限。提交前显示移除与新增项。成功后菜单刷新、下次操作重验。前端显隐同时配合服务端鉴权。|保存失败保留未提交选择。当前账号失去页面访问时转 A05。未经授权的直接请求拒绝。|读写 角色、角色权限关联。读 权限资源和受影响账号。|E6|A02 A04 A05 T01|§3.6
A04|权限资源|/admin/permissions|权限资源查看/管理权限|资源名称、编码、类型、使用中的角色。菜单/按钮/接口分组或筛选。|资源编码与接口操作统一维护。发布方式（内置或管理端编辑）见 D07。|被引用资源变更要提示影响。已有引用的处理规则待确认。不存在动作给 403。|读 权限、角色权限关联。资源写入由 D07 配置方式定。|E6|A03 A05|§3.6
A05|拒绝访问与会话恢复|/admin/forbidden|无目标权限或过期会话|说明当前账号无法执行操作，提供返回有权限页面或重新登录。避免展示受限对象内容。|过期会话走后台登录，登录后复查目标权限。无权限深链与按钮/接口均拒绝。|页面内权限被撤时收起受限操作，跳往可访问区域。|读 当前账号、角色/权限。拒绝只记录必要排查信息。|E6|A01 T01|§3.6
`;

const screens = screenRows.trim().split("\n").map(line => {
  const [id, title, route, actor, layout, behavior, states, records, mappings, next, prd] = line.split("|");
  return { id, title, route, actor, layout, behavior, states, records, mappings: mappings.split(" "), next: next.split(" "), prd };
});
const screenById = new Map(screens.map(screen => [screen.id, screen]));
const surfaceLabels = { S: "学员端", T: "教学运营后台", A: "平台管理后台" };
const samplePages = new Set("S01 S02 S03 S04 S05 S06 S07 S08 S09 S10 S11 S12 S13 S14 S15 S16 S17 S18 T01 T09 T11 T12 T13 T14 A02 A03 A04 A05".split(" "));

const erd = [
  ["E1","考试体系","exam.png",1626,2850,"项目、年度、科目、年度科目与专业。","图 (1)"],
  ["E2","教学体系","teaching.png",2554,3800,"讲师、课程、版本关联、章节、课时与视频。","图 (3)"],
  ["E3","商品与购物车","products.png",2454,1954,"商品明细、课程版本和学员唯一购物车。","图 (4)"],
  ["E4","订单、支付与退款","orders.png",4122,2920,"订单、两层快照、支付、退款和操作记录。","图 (5)"],
  ["E5","课程权益与学习","learning.png",1848,1144,"权益按课程版本授权，学习记录按课时保存。","图 (6)"],
  ["E6","后台账号与 RBAC","rbac.png",2198,918,"用户与角色、角色与权限分别为多对多。","图 (7)"]
];

const entityRows = [
  [
    ["考试项目","id name code description main_year sort status","T02 / S01","主推年度属展示语义，只存年份值，不关联年度记录。"],
    ["项目考试年度","id project_id exam_year enrollment_status description display_status","T03 / S02","招生和展示两个维度。"],
    ["考试科目","id project_id name code description status","T04 / T05","基础名称用于年度配置的初始值。"],
    ["年度科目","id project_year_id subject_id name_snapshot sort is_required description status","T05 / S02","显示当年快照。必考与公共/专业属于不同判断，分类字段见 D03。"],
    ["专业","id year_subject_id name code status","T06 / S02","只从属年度科目。"]
  ],
  [
    ["讲师","id name cooperation_type introduction expertise status","T07 / T08","只有档案，无独立讲师账号。"],
    ["课程","id teacher_id name source_type cooperation_agreement maintenance_responsibility status","T08 / S15","一门课一位负责讲师。协议与维护字段在获授权的后台显示。"],
    ["课程版本","id course_id name description","T09 / S03 / S14","图中未给出版本状态、封面列。版本可见与停播口径见 D05。"],
    ["课程版本年度科目关联","id course_version_id year_subject_id","T09 / S02","多对多关系，教学体系图中的年度科目名称以考试体系图的 name_snapshot 对齐。"],
    ["章节","id course_version_id name sort status","T10 / S15","按版本归属和排序。"],
    ["课时","id chapter_id video_id name sort status","T10 / S16","学习记录挂课时。不同课时可复用一条视频资源。"],
    ["视频资源","id name object_key url format duration size cover width height status","T11 / S16","学员只获取授权后的播放信息。运营检查资源引用范围。"]
  ],
  [
    ["学员（引用）","id name","S05 / S06 / T13","学员账号字段见 D06。"],
    ["商品","id name type price sale_status sale_start_time sale_end_time description detail cover entitlement_description","T12 / S03","年度/科目从明细溯源。专业从年度科目查范围。"],
    ["商品明细","id product_id course_version_id sort","T12 / S03 / S07","包含的课程版本及顺序。历史订单读取成交快照。"],
    ["购物车","id student_id","S04 / S06","每个已注册学员严格一车。"],
    ["购物车明细","id cart_id product_id created_at","S04 / S07","未成交价格和内容以服务端重新校验的商品为准。"]
  ],
  [
    ["订单","id student_id order_no order_amount discount_amount actual_amount status created_at paid_at expired_at close_reason","S07–S11 / T13","金额来自服务端核价。购买请求去重见 D09。"],
    ["订单明细","id order_id product_id product_name_snapshot product_type_snapshot price_snapshot actual_price","S11 / T13","商品快照与行成交价禁止随商品更新。"],
    ["订单课程快照","id order_item_id course_version_id course_name_snapshot","S07 / S11 / T13","归属订单明细，保留成交时的版本与名称。"],
    ["支付记录","id order_id payment_no amount channel status result paid_at","S08 / S09 / T13","一订单可有多次尝试，模拟成功结果只提交一次。"],
    ["退款记录","id order_id refund_no amount status reason created_at","S12 / S13 / T14","一单最多一条。完成时间从操作日志定位，退款操作者与渠道口径见 D01。"],
    ["订单操作记录","id order_id operator operation_type before_status after_status remark created_at","S11 / T13 / T14","学员只看可公开结果，后台可追踪操作者与状态变化。"]
  ],
  [
    ["学员","id name","S05 / S06 / S18","简化引用。身份、认证和账号状态口径见 D06。"],
    ["课程权益","id student_id course_version_id status granted_at","S09 / S14–S16 / T14","图中没有订单来源。按订单撤权必需追溯来源，见 D02。"],
    ["学习记录","id student_id lesson_id last_position total_study_duration is_completed completed_at last_study_at","S14–S17","同学员、同课时唯一。累计时长与当前位置独立。退款保留。"]
  ],
  [
    ["后台用户","id username password status","A01 / A02","password 是图示概念，实际按服务端密码摘要存储。前端不可查询此值。"],
    ["角色","id name code","A02 / A03","角色下一组权限可供多个后台用户复用。"],
    ["权限","id name code type","A03 / A04","菜单、按钮和接口三层权限。"],
    ["用户角色关联","id admin_user_id role_id","A02 / A03","多个角色并存。权限合并口径见 D07。"],
    ["角色权限关联","id role_id permission_id","A03 / A04","角色变更后受影响账号的后续动作重验。"]
  ]
];

const decisions = [
  ["D01","退款发起、处理与失败后的续办","PRD §3.4.5 / E4","整单至多一条记录已确认。待确认可退款条件、谁可受理、失败是否允许在原记录上续办、退款完成时间与审计字段。","样例为学员提交全部实付金额，具备权限的运营人员模拟成功或失败。失败停在原记录，保留权益。无逐项退款、拒绝流程或第二条申请。"],
  ["D02","权益来源必须可追到订单","PRD §3.5.1 / §5 / E4–E5","图 (6) 无订单或课程快照引用。只以学员与版本定位会把其他订单的权益一并撤销。","建议保留订单级来源（学员、版本、订单），同单同版本来源去重，按订单撤销。亦可在正式表设计论证快照明细级来源。学习资格由任一有效来源决定。"],
  ["D03","公共/专业分类及年度切换","PRD §3.1 / E1","存在必考标志和专业关系，缺公共/专业分类字段。另需定主推年度隐藏时的兜底与历史年度可见规则。","计划由年度科目显式选择类型。利用已有专业表列范围。不能用 is_required 或专业数量推断分类。保留已选可见年度。若失效，告知并引导选择另一年度。样例项目的科目均为公共科目。"],
  ["D04","重叠购买、套餐筛选与价格","PRD §3.3 / E2–E3","PRD 允许跨订单权益并存，未确定前端如何处理已有权益、单科/套餐版本数量、跨年或部分匹配。","样例允许且提示重叠，以一个商品行和当前定价整单出售。单科 1 个版本、套餐至少 2 个不同版本为发布校验提案。项目年筛选基于商品任一匹配版本，商品详情仍展示完整清单。是否允许跨项目/年度混售待定。"],
  ["D05","停售与内容停播、版本发布条件","PRD §3.2 / §3.3 / E2–E3、早期会话","销售状态与资源可播状态独立。版本表缺生命周期字段。需要定哪些视频或章节失效应阻止发布，以及内容纠错、版权停播、停售之后已成交用户的处置。","样例商品停售只影响新购，已开通可继续。教学停播只关闭播放，保留权益与历史。至少一个可播放课时等发布条件、持权客户的内容修复与通知属于提案。"],
  ["D06","学员认证和端间账号绑定","PRD §2.1–2.3 / E3、E5","学员图只列 id/name，未约定账号、密码、微信绑定、状态、找回、游客车合并或注销。","Web 规格以账号密码为样式，演练只用固定虚拟身份。注册时创建唯一账号购物车，游客车为本地临时清单。小程序和 App 身份绑定、合并冲突需要定稿。"],
  ["D07","退款等后台职责、权限组合和资源配置","PRD §2.2 / §3.6 / E6","角色定义未明确售后处理人、订单可见范围和多角色冲突、会话失权生效。没有独立财务主体的必要约定。","样例在教学运营中配置查看/处理角色，平台管理员维护授权，三个权限层分别检验。角色权限以授权集合合并为演示口径，部署时仍需决定资源发布与最小权限账号。"],
  ["D08","90% 边界、并发与断点","PRD §3.5.2 / E2、E5","已确认最近位置、真实累计时长与 90% 规则。需定采样、学习会话并发、异常补报、资源替换与回看对已完成状态的影响。","样例允许向后拖动，已完成和首次完成时间保留。进度只按视频位置判定，拖动不增加时长。实际有效播放时间单独累加，端间迟到更新与并发应回归测试。"],
  ["D09","订单期限、幂等键与购物车移除时机","PRD §3.4 / E3–E4、会话 (3)","PRD 有过期字段，关系图无购买意图键。截止时长、改价、停售后已创建待付单的处理、迟到回调还需定稿。","演练为服务端模拟 30 分钟，创建订单时仅移除成功成交意图中的已下单车项。变动需刷新确认后再生成新意图。重复请求返回原单，已关闭订单的迟到结果不自动开课。"],
  ["D10","支付确认、发课核验与补偿","PRD §3.4–3.5 / §5 / E4–E5","已支付和已开课应分别可观测。需要定原子提交或持久化履约任务及补偿条件。图中无任务和异常事件模型。","正常路径确认支付并写入课程权益。若采用异步履约，状态须允许已付待开课并按订单键补偿，前台持续查单、不再收款。退款成功到撤权要有同等一致性保护。"]
];

const orderStates = [
  ["订单","待支付 → 已支付 / 已关闭","支付成功与关闭均以服务端状态为准。失败尝试可以重开支付，超时或取消后的原单留档。","S08 S09 S11 T13"],
  ["支付尝试","处理中 → 成功 / 失败","每次尝试独立记录。重复成功处理幂等，异常金额或迟到进入核对。","S08 S09 T13"],
  ["退款","无申请 → 处理中 → 成功 / 失败","单订单一条、整单实付。成功时撤本单来源，失败保留权益。订单仍保留已支付事实。","S12 S13 T14"],
  ["权益来源","有效 → 撤回","永久权益。有效来源数量变为 0 后才阻断该课程版本观看。来源恢复要有明确合法交易。","S09 S14 S16 T14"],
  ["视频与课程","可播放 / 暂停或不可用","商品停售不改已购观看权。资源中断、课程停播时提示恢复入口，保持历史进度。","T10 T11 T12 S15 S16"],
  ["学习记录","未学 → 学习中 → 已完成","位置达到视频时长 90% 即完成。时长为实际有效播放时间，退回播放位置与退款均保留既有记录。","S15 S16 S17"]
];

const acceptance = [
  ["V01","配置到学员发现","发布含课程版本与可播课时的商品，按项目/年度浏览后打开商品。","展示售价和具体版本。版本适用从年度科目关系查询，专业与商品无直连，只有当前销售窗商品可下单。","T05 T09 T12 S01 S02 S03","publish"],
  ["V02","买课与支付重试","访客选购、登录、创建订单。一次失败，再模拟成功，进入课程。","主单一条，商品/课程快照齐全。支付历史留两条，授权一次。登录回到原购买意图。","S03 S05 S07 S08 S09 S14 T13","shop"],
  ["V03","变价、停售与已购","购物车出现变价与停售行，确认新价后提交。将另一商品停售，查看旧订单。","失效行无法结算。当前金额明确，订单初次成交时价格、商品、课程清单不变，已购权益仍有效。","S04 S07 S11 S14 T12","price"],
  ["V04","重试与并发下单","下单提交响应丢失，同一键二次请求，另用同一个键提交不同购物篮。","同一请求得到原单。不同篮拒绝复用。快照和购物车变更仅落一次，不产生重复订单。","S07 S11 T13",""],
  ["V05","到期与迟到支付","将待付订单推进至服务端截止，再尝试支付。联调时注入迟到通道结果。","状态为已关闭并有时间或原因。拒绝再付、拒绝发课，保留异常证据。","S08 S11 T13","expiry"],
  ["V06","支付回调与履约","同一成功结果重复送达，或服务端已确认支付但课程还没开通。","实付和授权来源不重复。未开通时可查单，待开通状态禁再次付款，异常具备追踪入口。","S08 S09 T13 S14","shop"],
  ["V07","权益重叠与整单退款","先退含同一版本的一单，再退另外一单。","第一单撤其来源，另一有效来源仍可播放。第二单完成后播放被拒绝，旧学习记录仍可查。每订单只有一条全额退款记录。","S11 S12 S13 S16 S17 T14","refund"],
  ["V08","退款失败与重入","提交整单退款，由后台模拟失败，再打开订单与课程或重复提交。","现有退款记录可查，拒绝生成第二条，保留实收与有效权益。技术联调验证同时处理不会相互覆盖。","S12 S13 T14 S14","refundFailure"],
  ["V09","90% 与真实时长","先保存 89%，后保存 90%。再回退位置并查看学习记录。","首次达成 90% 记录完成时间。拖动仅改位置，计时只累加有效播放。同课时同学员一条记录。","S15 S16 S17","learning"],
  ["V10","历史年度与课程名","在后台改基础科目/课程名与商品清单，然后重新打开旧年度和成交订单。","历史年度显示 name_snapshot。旧订单显示商品与版本快照。后台展示新的编辑结果，已授权版本未被重指。","S02 S11 T04 T05 T09 T12",""],
  ["V11","后台 RBAC","用平台管理员新增/撤下运营功能授权，切换角色，再尝试执行旧页或直达。","菜单、按钮、接口权限分别体现。权限撤回后拒绝访问和变更，受限内容不显示。","T01 T12 T14 A02 A03 A04 A05","rbac"],
  ["V12","账号与购物车隔离","学员端注册后尝试第二次创建购物车，或用学员会话直达后台。","注册只产生唯一一车。本人订单查询隔离，空购物车有正常返回。后台独立登录。","S05 S06 S04 A01 A05",""],
  ["V13","资源复用与停播","一个视频被不同课时引用，运营停播和恢复资源。","受影响课时显式不可播，恢复后未退款的学员可续播。历史权益、学习记录与订单金额保留。","T10 T11 S15 S16 S17","content"],
  ["V14","三端恢复与可访问性","Web、微信小程序与 App 用同一账户在查单或播放时切换前后台。用移动窄屏及键盘演练。","按服务端状态恢复支付、权益、最近位置。错误可读、焦点可见、返回行为明确。真机验收录屏并关联订单号。","S05 S08 S09 S16 A05",""]
];

const tokens = [
  ["主操作","--primary","#174CB6"],["正文","--ink","#132637"],["辅助文字","--muted","#465B69"],["页面底色","--canvas","#F5F6F4"],["卡片表面","--surface","#FFFFFF"],
  ["深色区块","--night","#0F2635"],["暖色点缀","--sand","#F2DC9A"],["成功","--success","#136044"],["等待提醒","--warning","#795004"],["失败与撤销","--danger","#9A342C"]
];

function escapeHtml(value) {
  return String(value).replace(/[&<>"']/g, ch => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[ch]));
}
const iconOf = name => icons[name] || "";
const htmlIcon = name => '<span aria-hidden="true">' + iconOf(name) + '</span>';
const screenLink = id => '<a href="#screen-' + id + '">' + id + '</a>';
const linkScreens = ids => ids.split(" ").filter(Boolean).map(screenLink).join(" · ");
const tableOf = (title, columns, rows, cls = "") => {
  const head = columns.map(name => "<th scope=\"col\" role=\"columnheader\">" + escapeHtml(name) + "</th>").join("");
  const body = rows.map(row => "<tr role=\"row\">" + row.map((value, i) => i === 0
    ? "<th scope=\"row\" role=\"rowheader\">" + value + "</th>"
    : '<td role="cell" data-label="' + escapeHtml(columns[i]) + '">' + value + "</td>").join("") + "</tr>").join("");
  return '<div class="table-frame"><table role="table" class="responsive-table ' + cls + '"><caption>' + escapeHtml(title) + '</caption><thead role="rowgroup"><tr role="row">' + head + "</tr></thead><tbody role=\"rowgroup\">" + body + "</tbody></table></div>";
};

function renderDocumentation() {
  const $ = id => document.getElementById(id);
  document.querySelectorAll("[data-icon]").forEach(element => { element.innerHTML = iconOf(element.dataset.icon); });
  $("screen-list").innerHTML = Object.entries(surfaceLabels).map(([key, label]) =>
    '<section class="spec-group" data-spec-group="' + key + '"><h3 class="group-title">' + label + "</h3>" +
    screens.filter(page => page.id.startsWith(key)).map(page => {
      const description = [
        ["建议路径","<code>" + escapeHtml(page.route) + "</code>"],["访问对象",escapeHtml(page.actor)],
        ["页面内容",escapeHtml(page.layout)],["操作及反馈",escapeHtml(page.behavior)],
        ["状态与恢复",escapeHtml(page.states)],["数据读写",escapeHtml(page.records)]
      ].map(([name, value]) => "<div><dt>" + name + "</dt><dd>" + value + "</dd></div>").join("");
      const erLinks = page.mappings.map(id => '<a href="#map-' + id + '">' + erd.find(g => g[0] === id)[1] + "</a>").join("");
      const sample = samplePages.has(page.id) ? '<a class="button secondary" href="#' + page.id + '" data-open-preview="' + page.id + '">打开界面样例</a>' : "";
      return '<details class="screen-card" id="screen-' + page.id + '"><summary><span class="spec-id">' + page.id + "</span>" + page.title +
        '</summary><div class="screen-content"><dl class="screen-grid">' + description + '</dl><p class="screen-links"><strong>PRD ' + escapeHtml(page.prd) + "</strong>" + erLinks +
        '</p><p class="screen-links"><strong>关联页面</strong>' + page.next.map(screenLink).join("") + sample + "</p></div></details>";
    }).join("") + "</section>").join("");
  $("rule-content").innerHTML =
    '<div class="spec-grid"><article><h3>发现、选购和成交</h3><p>公开展示按项目与年度筛选。后台可将一个课程版本关联到多个年度科目。商品内容取版本明细，提交订单时把商品与版本分别写入不可变的快照。</p></article>' +
    '<article><h3>交易、观看与时长</h3><p>退款只撤本单产生的课程资格。没有有效来源时关闭观看入口，仍可查看保留的进度。播放位置除以总时长达到 90% 即完成，累计时长只增加实际有效播放时间。</p></article></div>' +
    tableOf("状态与反馈", ["业务对象","状态流转","页面与开发行为","关联"], orderStates.map(row => row.map((cell, i) => i === 3 ? linkScreens(cell) : escapeHtml(cell))), "column-narrow");
  $("decision-list").innerHTML = decisions.map(([id,title,source,impact,proposal]) =>
    '<details class="data-detail" id="' + id + '"><summary><span class="mono">' + id + "</span> · " + title + '</summary><div class="screen-content"><p><strong>依据</strong> ' + escapeHtml(source) +
    "</p><p><strong>未定事项</strong> " + escapeHtml(impact) + "</p><p><strong>演示或开发提案</strong> " + escapeHtml(proposal) + "</p></div></details>").join("");
  $("token-list").innerHTML = tokens.map(([label,css,hex]) =>
    '<div class="token"><span class="token-swatch" aria-hidden="true" style="--swatch:' + hex + '"></span><strong>' + label + "</strong><code>" + css + "</code><br><code>" + hex + "</code></div>").join("");
  $("erd-list").innerHTML = erd.map(([id,title,file,w,h,desc,source]) =>
    '<article class="erd-card"><figure><img alt="" src="assets/erd/' + file + '" width="' + w + '" height="' + h + '" loading="lazy"></figure><div class="erd-info"><h3>' +
    title + "</h3><p>" + desc + "</p><a class=\"text-link\" href=\"#map-" + id + "\">字段映射</a><a class=\"text-link\" href=\"assets/erd/" + file +
    '" target="_blank" rel="noopener" aria-label="在新标签打开' + title + '关系图">查看原图 ' + source + " " + htmlIcon("arrow-up-right") + "</a></div></article>").join("");
  $("mapping-list").innerHTML = erd.map(([id,title], index) =>
    '<details class="data-detail" id="map-' + id + '"><summary>' + id + " · " + title + "</summary><div>" +
    tableOf(title + "字段映射", ["逻辑实体","关系图字段","典型页面","开发对齐点"], entityRows[index].map(([entity,fields,links,hint]) =>
      [entity, fields.split(" ").map(field => "<code>" + field + "</code>").join(" "), escapeHtml(links), escapeHtml(hint)]), "column-narrow") + "</div></details>").join("");
  $("acceptance-list").innerHTML = tableOf("实现验收清单", ["用例","操作","通过条件","关联页面与样例"], acceptance.map(([id, title, steps, expected, pages, sample]) =>
    ['<span class="mono">' + id + "</span> · " + title, escapeHtml(steps), escapeHtml(expected), linkScreens(pages) +
      (sample ? '<br><a href="#preview" class="text-link" data-load-scenario="' + sample + '">载入相关场景 ' + htmlIcon("arrow-right") + "</a>" : "")]), "column-narrow");

  function filterScreens() {
    const search = $("screen-search").value.trim().toLowerCase();
    const role = $("screen-role").value;
    document.querySelectorAll(".screen-card").forEach(card => {
      const data = screenById.get(card.id.slice(7));
      const fields = data.mappings.flatMap(key => entityRows[Number(key.slice(1)) - 1].map(row => row[1])).join(" ");
      const label = [data.id, data.title, data.route, data.layout, data.records, fields].join(" ").toLowerCase();
      card.hidden = (Boolean(role) && !data.id.startsWith(role)) || !label.includes(search);
    });
    document.querySelectorAll(".spec-group").forEach(group => { group.hidden = !group.querySelector(".screen-card:not([hidden])"); });
    const count = document.querySelectorAll(".screen-card:not([hidden])").length;
    $("screen-count").textContent = count ? "显示 " + count + " / " + screens.length + " 页" : "没有匹配页面，清除筛选后重试";
  }
  $("screen-search").addEventListener("input", filterScreens);
  $("screen-role").addEventListener("change", filterScreens);
  filterScreens();
  const revealTarget = () => {
    const id = location.hash.slice(1);
    const target = $(id);
    if (!(target instanceof HTMLDetailsElement)) return;
    if (target.hidden && id.startsWith("screen-")) {
      $("screen-search").value = "";
      $("screen-role").value = "";
      filterScreens();
    }
    target.open = true;
  };
  document.addEventListener("click", e => {
    const anchor = e.target.closest("a[href^='#']");
    if (!anchor) return;
    const target = $(anchor.hash.slice(1));
    if (target instanceof HTMLDetailsElement && target.hidden && target.id.startsWith("screen-")) {
      $("screen-search").value = "";
      $("screen-role").value = "";
      filterScreens();
    }
    if (target instanceof HTMLDetailsElement) target.open = true;
  });
  window.addEventListener("hashchange", revealTarget);
  revealTarget();
}
