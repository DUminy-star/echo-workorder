# 回声工单 · 语音优先的校园维修工单系统

> GitHub 仓库：<https://github.com/DUminy-star/echo-workorder.git>
### v1.6「回声不息」· 别人有的 SLA 我们有，别人没有的“修复后仍被守护”我们也有

> 后端：Spring Boot + Spring MVC + MyBatis + MySQL　｜　前端：Vue 3 + Vite + Pinia　｜　智能能力：SenseVoiceSmall 本地语音转写 + 可解释规则分诊 + 派单建议 + 回声聚合 + 回声共鸣 + 回声广场 + 回声星图

“回声工单”把**语音**放在校园维修的真实入口，又把每一次报修当作会传播的“回声”：说出现场，系统真实转写并整理出可修改初稿；有人已经报过同一件事，**不必再建重复票**，可以在报修人一级导航「**回声广场**」找到它，补一句话、现传一段自己的原声作证；已提交的重复票由调度员**回声聚合并单**；师傅从**历史回声**复用经验；大家从**回声星图**看见校园声场；修好后系统用真实记录铸成一张可保存的**修复回声签**；调度员一键生成带共鸣热点的**值班交接简报**。

![v1.6 回声值守台：SLA时限守卫 × 回声复诊/复发守护，真实康复率50%与返修票血缘](echo-workorder/docs/screenshots/31_回声值守台_SLA时限与复发守护.png)

## ★ v1.6 的核心突破：把行业底座补齐，再做别人没有的“修复后生命周期”

### 别人有的，我们补齐：公开 SLA 服务时限守卫

- **规则明示**：紧急接单15分/处理2小时；高30分/8小时；普通4小时/24小时；低24小时/72小时。待验收由报修人决定，**计时暂停**，不把用户等待误算成技师超时。
- **队列每行可见**：工单调度列表新增真实 SLA 徽章，显示剩余分钟/小时、已超时或待验收暂停；每30秒走时。页头新增“回声值守台”，调度员侧栏新增一级入口「回声值守」。
- **回声值守台**：六格真实指标 SLA 已超时/即将到时/守约推进中/待复诊/已确认康复/复发返修；左列逐单截止时刻与责任人，右列复诊时间线。超时/临期只是提醒调度介入，不自动改派、不扣分、不做黑箱预测。
- 实测初始队列 T1 高优待派单显示“SLA 剩余 8 分钟”；值守台6单计时+2单待验收暂停，公开政策与剩余时间均真实来自 `EchoGuardianService`。

### 别人没有的，我们做成护城河：回声复诊 → 康复 / 复发 → 自动返修

传统系统把“验收通过”当终章。v1.6 偏要多问一句：**后来还好吗？**

- 每张真实闭环单自动获得24小时后的 **回声复诊计划**（新表 `ticket_recheck`）；只有原报修人本人可回应一次，不是满意度问卷。
- **已经好了，确认康复**：写下真实观察，工单追加 `RECHECK_RECOVERED`；不新建票。T9 实测“用了几天一直很稳，空调没有再滴水，确认已经康复。”
- **还没好，又出现了**：必须写这次看到的现象。系统**不抹掉原闭环/原验收/原反馈/恢复回声签**，而是在同一事务自动新建一张关联返修票 `WO-20261222-0016`：
  - `ticket.recurrence_of_id = 原单id` 真实原单血缘；
  - 标题【复发返修】、保留地点/品类/报修人/安全标记；
  - 紧急度 **保底HIGH**，状态待派单，立即进入调度队列和值守台红警；
  - 原单追加 `RECHECK_RECURRED`，返修票头部显示“复发返修·原单 WO-20261217-0010”可回点。
  - T10 实测复发后无需重填地点类型，自动返修；值守台可见原单→新票直达，最终康复率**50%**=真实已康复/(已康复+复发)，未回应绝不计作康复。
- 最终库：16张票（原15+自动返修1）＝closed7/merged1/processing3/pendingAcceptance2/pendingDispatch3；有效原声3、共鸣1；7条复诊计划＝待复诊5（4到期）/康复1/复发1。新增第9张表 `ticket_recheck` 与 `ticket.recurrence_of_id`，旧库需重建，根SQL已同步。

![回声复诊：原报修人闭环后被温柔追问](echo-workorder/docs/screenshots/27_回声复诊_闭环后的温柔追问.png)
![复发确认：自动生成原单血缘返修票](echo-workorder/docs/screenshots/29_回声复诊_确认复发_自动返修.png)

## 上一轮 v1.5：回声参谋，把「听到的」变成「做对的」

### 为什么这比再加一个功能更高一层？

v1.4 让 AI 解决了报修人“说不完整”的问题；但现场真正执行的是技师。他打开工单，要自己从现场描述、并单回声、共鸣原话、原声、时间线、调度备注、历史回声里拼出行动——信息都在，却不成“行动”。v1.5 的**回声参谋**第一次让系统从**对话智能**跨到**行动智能**：只读地融合六类有来源的证据，按「出发前 60 秒 → 听到谁的声音 → 完成后回应谁 → 前人走过的路」组织成一张有态度、有温度、可追溯的到场行动卡。

- **行动原则**：按真实故障类别给出内置到场原则。给排水 T1 是“先止水、再防滑；别只盯漏点，也要看水流到了哪里。”；紧急用电 T4 是“先断电、再验电；有焦味、冒烟或火花时先撤离再处置。”页面明示“系统内置 · 品类到场原则”。
- **出发前 60 秒**：真实 `safetyFlag`/`urgency` 决定是否先保人，安全正文取数据库类别安全提示；建议工具与防护为**明示的品类预设**；显示真实接手人技能匹配、派单备注原文、最新调度补充原文，每条都有来源小字。
- **别漏听这些声音**：把原报修、去重后的并入回声、所有共鸣原话原样排好并分色标注，附真实原声秒数。T1 同时听见周予安的原始描述、被并单T15的走廊积水提醒、许知夏的共鸣原话与13秒原声。
- **完成后，把话接住**：对每个等待者给出具体回应提示；T1 提醒在完成说明里回应许知夏的13秒原声与周予安的并单票，原报修人验收权不变。
- **前人走过的路 · 真实历史处方**：仅引用同类别已闭环工单 `RESOLVED` 完成说明原文，并只按标点拆成动作短句；显示真实闭环用时、星评、是否同地点、票号来源。T1 是“水龙头已修好，已清理地面积水。”（WO-20261217-0010，历史1小时20分，4星）；没有同类历史时明确写“暂无”，**不编造处方**。
- **不神化 AI**：这是确定性、可重放、逐条溯源的决策支持，不调用生成模型、不预测根因、不承诺用时、不替代专业安全规范。只对调度员和负责技师开放，报修人与其他技师无权读取；只读无新表。

![T1 到场行动卡完整区域实拍](echo-workorder/docs/screenshots/26_回声参谋_T1到场行动卡.png)

## 上一轮 v1.4：回声接线员，让 AI 会察觉“自己还不知道什么”

以前 ASR＋规则分诊只回答一次：若报修人只说“这边出了点问题，麻烦尽快来看看。”，初稿只是45%完整度的“其他报修”，没有地点、没有安全线索，剩下的只能靠用户自己猜系统想要什么。v1.4 新增的 **回声接线员** 把一次性工具变成可解释的多轮协作：

- **主动识别缺口，一次只问最关键的一问**：按地点 → 具体故障 → 安全风险 → 紧急影响的优先级，仅对真实缺失的维度提问。每问都解释“为什么问”，最多3轮，信息完整立即停止，不为刷对话而硬问。
- **三种自然回答方式**：文字自由回答、点一条快捷回答（如“有焦味或冒烟，需要马上处理”）、暂时跳过稍后手动填写；初始语音与所有回答保留在表单里。
- **每答重新理解整段话**：后端把原话＋回答拼回一起，重新跑同一套可解释分诊规则；前端的标题、描述、类别、地点、安全标记、紧急程度、完整度与依据实时更新。初始语音仍保留原 `voiceId`，不会因为追问变成文字票。
- **真实语音实测**：新 TTS 夹具 `repair_vague_unknown.wav` 的真实转写“这边出了点问题，麻烦尽快来看看。”→ 45%／其他报修／无地点；第1问“在哪儿”→ 回答“在实验楼二楼走廊，走廊的灯一直闪。”→ 直接变为**用电照明／实验楼二楼走廊／95%**，但安全仍未知；第2问自适应转为现场有没有漏电、冒烟、积水或受伤 → 点“有焦味或冒烟，需要马上处理”→ **紧急·需要立即响应／安全风险开启／完整度95%**，安全依据“命中冒烟”，描述保留三行原话＋补充。仅2轮完成，没有第3问硬凑。
- **克制与诚实**：这不是大模型自由聊天，而是无状态、可重放、可由单元测试验证的规则追问状态机；问题来自缺失槽位，答案来自真实用户自述，不编造事实，不自动提交。AI 初稿仍由本人核对。

| 图23：模糊语音只到45%，先问“在哪儿” | 图24：第一答后初稿更新，继续自适应追问安全 |
|---|---|
| ![回声接线员首问](echo-workorder/docs/screenshots/23_回声接线员_模糊语音主动追问.png) | ![回声接线员第二轮](echo-workorder/docs/screenshots/24_回声接线员_回答后自适应安全追问.png) |

<!-- 上面的两图是1600宽桌面相同尺寸；完整补全后的状态见顶部主图25与代码说明图25。若两图并排显示过窄，可单独打开原图。 -->

## 回顾 · v1.3：让入口触手可及，让闭环留下回声签

### 上一轮 v1.3 的两个新创意，以及入口为什么更好找

### 1. 回声广场 · 把“我也遇到了”从流程深处请到第一眼

v1.2 的回声共鸣藏在“先上传语音 → 等 AI 初稿 → 再在右栏找回声站”的流程里，好能力却不好发现。v1.3 为报修人新增**一级导航“回声广场”**（`/echo`），新建报修、我的报修页头也有金色快捷入口：

- **不用先上传语音**：进入广场即可看到所有仍在办理的真实报修摘要，支持关键词（地点、现象、票号）、故障类别、在办状态筛选与“共鸣最多／最需要关注”排序。
- **每张卡都有显眼的金色主按钮**“我也遇到了 · 发一声共鸣”；点开是对应的共鸣弹层，可写最多 200 字补充，也可**在弹层内直接选择／录制一段原声**，复用本地 SenseVoiceSmall 真实听写并展示逐字转写，随共鸣一并汇入主工单。
- 自己的单显示“我报过的”，已共鸣的显示“其中一声是你”，其余可共鸣；Hero 实时统计“在办／已在场共鸣／等待你的回声”随动作更新。
- **公开但不泄露身份**：`GET /api/echo-board` 只向登录报修人返回在办工单公开摘要和当前用户自己的参与状态，DTO 完全没有报修人姓名、电话、评价、内部 AI 字段；调度员／技师请求仍 403。共鸣仍走 v1.2 同一个 `TicketService.resonate` 事务：一人一单一声、非本人、目标仍在办、原声属于本人且未关联，事务失败整体回滚，**绝不 INSERT 新 ticket**。

![回声广场共鸣弹层：已现场上传并真实听写原声](echo-workorder/docs/screenshots/03_回声广场_共鸣弹层_原声已听写.png)

### 2. 修复回声签 · 每一次认真修好，都值得留下一张只属于它的凭证

工单**真实闭环后**，详情页在回声、共鸣卡下方自动出现一张深墨绿＋琥珀金的横向「**修复回声签 Echo Postcard**」：

- 只用这张工单的真实字段：标题、票号、地点、类别、维修师傅与职称、从提交到验收的真实用时、原声段数、并单回声数、共鸣数、报修人实际提供的五星评价与反馈原文。
- 左侧多层同心回响与“已修复”金印；右侧“一张工单的回响”、报修人写在反馈里的真话；底栏“维修用时 24 分钟 / 1 条回声·1 声共鸣 / 3 段原声留存 / 把现场修好的人 周海峰”；序号线来自真实 id 与闭环日期。**没有虚构编号、随机问候、外部图片或模型编造文案**。
- 点击“**保存回声签 SVG**”真实下载独立文件 `修复回声签_WO-20261217-0001.svg`，可打印、收藏或作为校园维修故事分享。示例文件 [回声签示例](echo-workorder/docs/回声签示例_WO-20261217-0001.svg) 是 Playwright 真实点击下载的结果：合法 XML，6654 字节，文本包含实际票号、用时、师傅、声量与原声段数。所有动态文字经 XML 转义，无脚本、无外链、无外部包。
- 若报修人未填反馈，只显示中性说明，不编造原话；太长反馈最多展示三行，但原工单保留全文。

![工单闭环与修复回声签](echo-workorder/docs/screenshots/16_工单闭环_修复回声签.png)

### 3. 调度员入口也在第一眼

| 想做什么 | 现在在哪里点 |
|---|---|
| 看校园声场 | 侧栏一级导航 **回声星图** → `/atlas` 专属观测台；工单调度页头也有“**打开回声星图**” |
| 马上交接 | 工单调度页头金色“**值班交接**” → `/insights?brief=1`，加载完自动生成并弹出最新简报；运行分析页头仍保留“值班交接简报” |
| 回到熟悉的分析 | “运行分析”仍保留嵌入星图、趋势、类别与团队负载，页头新增“打开回声星图” |
| 报修人发现共鸣 | 侧栏“**回声广场**”；新建报修页头“先去回声广场看看”；我的报修页头“逛逛回声广场” |
| 原声入口 | 回声广场弹层内现传；或沿原路径上传语音在初稿回声站共鸣；或报修后由调度员并单迁移原声 |

专属观测台还有三条数据读法：“金色光点＝有并单／共鸣加成、呼吸环＝仍有工单在办、点楼栋＝右侧切换真实工单”，底部直接链接“生成值班交接简报”“打开运行分析”。手机 390×844 下回声广场侧栏折叠、搜索筛选自动换行，横向溢出 0px。

![v1.3 回声星图专属观测台](echo-workorder/docs/screenshots/18_回声星图_专属观测台.png)

## 二、已有创新能力在 v1.3 里更完整

| 能力 | 真实落地 |
|---|---|
| **回声聚合并单** | 子票 `MERGED` 留痕；描述、原声、紧急度、安全标记聚合，主工单 `echoCount` 实时统计；`MERGED` 不占在办、闭环、满意度；v1.3 工作台队列仍显示“回声 ×N”与“共鸣 ×N”。 |
| **历史回声** | 给技师／调度员展示同类别真实 `CLOSED` 案例的最后 `RESOLVED` 原文、用时、星级。最终走查仍命中“水龙头已修好，已清理地面积水”。 |
| **回声共鸣** | 新入口在回声广场，原初稿回声站仍保留。最终许知夏先用广场弹层发带 13 秒原声的共鸣，周予安仍提交 T15，调度员并单。主工单头“回声聚合 ×1 / 共鸣 ×1”，2 段来源清晰的原声，随后技师进展原声成为第 3 段；共鸣人“我的报修”只看到参与的主工单，最终看到五星评价与回应。 |
| **值班交接简报** | 五段规则汇总，含“另有 1 声共鸣已汇入既有主工单”、“共收到 2 份报告、1 声共鸣”、“把共鸣原声与主工单进展同步给处理人”。最终复制 Markdown 1028 字符；工作台快捷链接自动弹开实测通过。 |
| **语音识别与人工确认** | SenseVoiceSmall 真实 CPU 推理、可回放原声、提交／进展确认；回声广场选择原声只先听写返回草稿 `voiceId`，发出共鸣时才在同一事务绑定为 `REPORT`。未启动 AI 时保留文字共鸣与可读错误，不假成功。 |

## 三、完整功能与真实截图（31 张，最终 v1.6.0）

| 角色 | 核心功能 |
|---|---|
| 报修人 `student` 周予安 / `student2` 许知夏（均为 REPORTER；登录卡片后者标“共鸣人”） | 语音或文字报修、可解释初稿；**回声广场**一级发现、搜索筛选、直接共鸣、可选原声听写；初稿回声站（自己的单只读不可自我共鸣）；提交、进度、验收／返工；查看主工单回声集群与共鸣卡；**闭环后的修复回声签与 SVG 下载** |
| 调度员 `dispatcher` 林晓岚 | 队列、搜索、筛选、风险横幅；回声并单、可解释派单、备注；**回声星图专属观测台**与运行分析嵌入图；**工作台一键交接**与简报复制 |
| 维修人员 `zhou` / `ma` / `he` | 只看自己的任务，双徽章“已聚合 N 条回声”“N 声共鸣”；看共鸣原声、历史回声；语音／文字进展、本人确认、提交完成；查看验收和回声签 |

| 回声广场：第一眼就在 | 共鸣回执：带原声、未新建票 |
|---|---|
| ![回声广场](echo-workorder/docs/screenshots/02_回声广场_一级入口.png) | ![共鸣成功回执](echo-workorder/docs/screenshots/04_回声广场_共鸣成功回执.png) |

| 主工单：回声与共鸣齐聚 | 修复回声签：真实数据纪念物 |
|---|---|
| ![主工单双徽章](echo-workorder/docs/screenshots/12_主工单_回声与共鸣齐聚.png) | ![修复回声签](echo-workorder/docs/screenshots/16_工单闭环_修复回声签.png) |

**31 张真实截图**＝27张完整视口（26张1600宽桌面含长图＋1张390×844手机）＋4张真实组件区域图（图26行动卡1240×1305；图27复诊待答863×304；图28康复结果863×187；图29复发结果863×213）。全部由 v1.6 最终代码重拍。新增图27–31：复诊待答/确认康复/确认复发自动返修/复发返修票血缘/回声值守台；图09工作台真实显示SLA徽章，图16闭环详情含修复回声签+回声复诊，图14保留行动卡。另含真实下载的独立 SVG。逐张说明见 [代码说明文档](echo-workorder/docs/代码说明文档.docx)／[PDF](echo-workorder/docs/代码说明文档.pdf)／[Markdown 源稿](echo-workorder/docs/代码说明文档.md)。

### 最终正式走查（截图顺序）

1. `student2` 登录默认 `/report`，页头有“先去回声广场看看”，侧栏三项。点击“回声广场”看到 **8 件仍在办理 / 0 声共鸣 / 8 件等待你的回声**。搜“图书馆”过滤为唯一 `WO-20261217-0001`，点“我也遇到了 · 发一声共鸣”，填补充、弹层选择 `repair_library_water.wav`，等真实 ASR 返回“原声已听写 13 秒”与转写，再点“带上原声 · 发出共鸣”。回执显示第 1 声、13 秒、未新建工单。共鸣后广场回显 8 件在办 / 1 声共鸣 / 7 件等待，目标卡显示“其中一声是你”。
2. 共鸣人进入主工单，只看到共鸣卡、自己的原声与观察提示，没有验收按钮。`student` 的初稿回声站对同一单只读提示，选择仍单独提交，得到第 15 张语音票 `WO-20261220-0015`。
3. `dispatcher` 登录工作台页头有“打开回声星图｜值班交接｜刷新队列”；打开 T15，并单建议候选带“已有 1 声共鸣”，并单后打开 T1：头部 **回声聚合 ×1 / 共鸣 ×1**、2 段原声、3 条事件；备注派周海峰并追加调度备注。
4. `zhou` 任务卡双徽章；进入主工单，看回声集群、共鸣、历史回声，上传 `progress_water_fixed.wav` 听写确认后入时间线，再补文字进展、提交完成说明回应共鸣中的走廊。主工单最终 **3 段原声**。
5. `student` 五星评价并确认验收；主工单 `CLOSED`，9 条事件全保留，真实用时“24 分钟”，自动出现修复回声签，点保存真实下载合法 SVG。`student2` 的“我的报修”只有参与的主工单，能看到最终反馈与同一张回声签。三段原声均可加载。
6. `dispatcher` 点击侧栏“回声星图”进专属观测台，可见读图提示、星图、底部快捷；点学生公寓3号楼右侧切为 2 条真实工单。再从工作台金色“值班交接”一键进入 `/insights?brief=1` 自动弹出简报，五段可见、复制 1028 字符。
7. 手机 390×844 打开 `/echo`：单列 Hero、可触摸搜索与筛选，无横向溢出。

最终库状态：15 条 ticket（种子 14＋新语音票 1）＝闭环 7、已并单 1、处理中 3、待验收 2、待派单 2；`ticket_resonance` 1；`voice_record` 3；主工单 `WO-20261217-0001` 事件 9。**v1.6 的真实闭环不止于 `CLOSED`：第9张表 `ticket_recheck` 记真实复诊，返修票 `WO-20261222-0016` 带原单血缘自动入队；模糊测试草稿仍清理，有效原声3段。**

## 四、技术架构（v1.6 重点）

```
浏览器 Vue 3 + Vite + Pinia + Vue Router
  ├─ AppShell：报修人 新建报修/回声广场/我的报修；调度员 工单调度/回声星图/运行分析
  ├─ EchoPlazaView.vue：一级回声广场、搜索筛选、共鸣弹层、原声现传听写、成功回执
  ├─ EchoAtlasView.vue：专属观测台；复用 EchoAtlas.vue（同 API 同组件）
  ├─ EchoPostcard.vue + utils/echoPostcard.js：真实工单字段 → 1200×620 独立 SVG → 下载
  └─ TicketDetail / ReporterNew / InsightsView / DispatcherWorkbench / MyTickets …
        │ /api 开发代理，JSON / multipart，Bearer
        ▼
Spring Boot 2.7.18 / Java 11 :8080
  ├─ Controller：+ EchoBoardController GET /api/echo-board；+ /{id}/resonate、/api/stats/atlas
  ├─ Service：EchoBoardService（去身份公开投影）；TicketService.resonate（事务）；
  │            EchoAtlasService（声量）；HandoverService（规则交接）；Triage/Suggestion/Voice/Stats…
  ├─ Mapper：TicketMapper.findOpenForEchoBoard；ResonanceMapper；StatsMapper.selectEchoSites…
  ├─ DTO：EchoBoardView、EchoBoardTicketView（无报修人身份）等
  └─ RestTemplate → FastAPI + FunASR :8010 → FFmpeg → SenseVoiceSmall → 转写
  ★ 回声接线员：POST /api/ai/interview → EchoInterviewService 依据分诊缺口追问 ≤3 轮
    → 回答与原话拼接 → TriageService 重新分析 → AiDraftView 实时回填（无新增表、无状态）
  ★ 回声参谋：GET /api/tickets/{id}/action-brief → EchoActionBriefService 只读融合
    当前字段＋真实事件/并单/共鸣＋真实历史处方 → EchoActionBriefView → EchoActionBrief.vue
  ★ v1.6 SLA：EchoGuardianService + utils/sla.js → 队列徽章 + EchoGuardianView 值守台
  ★ v1.6 复诊：RecheckService → ticket_recheck（闭环+24h）→ 康复/RECURRED
    └ RECURRED：事务新建 ticket.recurrence_of_id=原单 / HIGH / 待派单 → 返修票血缘 → 值守台红警
        │
        ▼
MySQL 8.0 echo_workorder：9 张表（v1.6+ticket_recheck），ticket.recurrence_of_id 复发血缘；ticket_resonance 一人一单一声
```

![v1.6 技术架构图](echo-workorder/docs/architecture.png)

完整源码讲解、表结构、API、测试与权限边界见 [代码说明文档](echo-workorder/docs/代码说明文档.docx)。

## 五、目录结构（v1.6 新增重点）

```
echo-workorder/
├── backend/                       Spring Boot 1.6.0
│   ├── controller/RecheckController.java（mine/respond/guardian）
│   ├── service/RecheckService.java（复诊→康复/复发→自动返修票）
│   ├── service/EchoGuardianService.java（透明SLA + 复诊指标）
│   ├── mapper/RecheckMapper.java、entity/TicketRecheck.java
│   ├── src/test/…/RecheckServiceTest.java（3）、EchoGuardianServiceTest.java（2）；共 25 个单测
│   ├── controller/EchoActionBriefController.java（GET /tickets/{id}/action-brief）
│   ├── service/EchoActionBriefService.java（六类有源信息→行动卡）
│   ├── dto/EchoActionBriefView.java（含BriefItem/FieldVoice/HistoryPrescription/ResponseCue）
│   ├── src/test/…/EchoActionBriefServiceTest.java（3）
│   ├── controller/AiController.java（+POST /api/ai/interview）
│   ├── service/EchoInterviewService.java（可解释多轮追问）
│   ├── dto/EchoInterviewRequest.java、EchoInterviewTurn.java、EchoInterviewView.java
│   ├── src/test/…/EchoInterviewServiceTest.java（3）
│   ├── controller/EchoBoardController.java
│   ├── service/EchoBoardService.java
│   ├── dto/EchoBoardView.java、EchoBoardTicketView.java
│   ├── mapper/TicketMapper.java（findOpenForEchoBoard）
│   ├── resources/mapper/TicketMapper.xml

├── frontend/                      Vue 1.6.0
│   ├── src/views/EchoGuardianView.vue（回声值守台）、components/EchoRecheck.vue（回声复诊）、utils/sla.js
│   ├── src/components/EchoActionBrief.vue（深墨绿金边到场行动卡，按需加载）
│   ├── src/views/ReporterNew.vue：回声接线员气泡、快捷回答、实时字段同步
│   ├── src/views/EchoPlazaView.vue、EchoAtlasView.vue
│   ├── src/components/EchoPostcard.vue、EchoAtlas.vue
│   ├── src/utils/echoPostcard.js（纯函数生成独立 SVG）
│   ├── src/router/index.js（受角色守卫 /echo、/atlas）
│   └── src/layouts/AppShell.vue、views/{ReporterNew,DispatcherWorkbench,InsightsView,…}.vue
├── ai-service/app.py              FastAPI ASR，版本 1.6.0
├── docs/
│   ├── 代码说明文档.docx / .pdf / .md
│   ├── architecture.png           v1.6 架构图
│   ├── 回声签示例_WO-20261217-0001.svg   浏览器真实下载的 6654 字节合法 SVG
│   └── screenshots/               31 张最终真实运行截图
├── samples/audio/                 4 段 TTS 合成测试夹具（+repair_vague_unknown.wav）
├── scripts/build_sql.py、sql/echo_workorder.sql
├── README.md
```

## 六、环境与快速启动

已验证环境：Windows 11；Intel CPU 纯 CPU；Temurin JDK 11.0.30；Maven 3.9.16；MySQL 8.0.46；Node 24.16.0 / npm 11.13.0；Spring Boot 2.7.18；MyBatis Starter 2.3.2；Vue 3.5.47；Router 4.6.5；Pinia 2.3.1；Vite 6.4.6；lucide-vue-next 0.468.0；Python 3.12.13；FastAPI 0.115.0；Uvicorn 0.30.6；FunASR 1.4.29；PyTorch 2.15.0+cpu；SenseVoiceSmall 本地缓存 CPU；FFmpeg。

端口：后端 8080、前端 5173、AI 8010、MySQL 默认 3306；本机验证使用隔离 MySQL 3307（`DB_PORT` 可覆盖），不动已有系统库。

**数据库**：v1.6 为 **9 表**（新增 `ticket_recheck`，`ticket` 增 `recurrence_of_id`），6 账号含 `student2`/许知夏、17 地点、7 类别、14 种子工单、50 事件、`ticket_resonance` 初始为空；旧库需重建。可直接导入根目录 `sql/echo_workorder.sql`，或让后端 `spring.sql.init.mode=always` 自动初始化。旧版按文档使用 v1.2 SQL 即可；修改 schema/data 后运行 `python scripts/build_sql.py`。

```powershell
# 终端 1：本地 ASR（真实语音需启动）
cd ai-service
pip install -r requirements.txt
$env:FFMPEG_BIN = "C:\Program Files\EVCapture\ffmpeg.exe"   # 按实际
python -m uvicorn app:app --host 127.0.0.1 --port 8010

# 终端 2：后端
cd backend
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "你的MySQL密码"
mvn clean package
java -jar target/echo-workorder-1.6.0.jar

# 终端 3：前端
cd frontend
npm install
npm run dev
```

打开 **http://127.0.0.1:5173**。后端 `mvn clean package` 应输出 **Tests run: 25, Failures: 0, Errors: 0, Skipped: 0**（Triage 7 + Handover 2 + Resonate 3 + EchoBoard 2 + EchoInterview 3 + EchoActionBrief 3 + Recheck 3 + Guardian 2）。环境变量：`DB_HOST/DB_PORT/DB_NAME/DB_USERNAME/DB_PASSWORD`、`SERVER_PORT`、`ECHO_UPLOAD_DIR`、`AI_SERVICE_URL`。AI 未启动时非语音功能正常，语音操作显示可读错误不假成功。`npm run build` 生产构建通过（1620 modules）；生成的回声签无需任何额外 npm 包。

## 七、演示账号、音频与 v1.6 路径

统一密码 **`本地演示密码（不随仓库分发）`**，登录页四张卡：

| 账号 | 姓名 | 用途 |
|---|---|---|
| `dispatcher` | 林晓岚 | 调度员：队列、并单、派单、回声星图专属页、工作台快捷交接 |
| `student` | 周予安 | 报修人：语音初稿、原报修人验收、查看／下载修复回声签 |
| `student2` | 许知夏（登录卡片“共鸣人”，实际角色 REPORTER） | 回声广场一级入口 → 搜在办票 → 弹层补一句并上传原声 → 共鸣 → 看最终回应 |
| `zhou` | 周海峰 | 水电／照明技师：双徽章、历史回声、语音进展、闭环见回声签 |
| `ma` / `he` | 马向东 / 何静 | 其他技能技师，派单候选 |

`samples/audio/repair_library_water.wav`（13.4s）在 v1.3 由 `student2` 在回声广场弹层现场上传，经 AI 听写后随共鸣汇入 T1；同一音频也被 `student` 用来建 T15 再由调度员并单。`progress_water_fixed.wav`（11.7s）为技师进展，必须本人确认才入时间线。`repair_ac_not_cooling.wav` 可额外体验空调分诊。都是 Windows 中文 TTS 测试夹具，不含真实个人音频。

**v1.6 最简演示现场**：① 新双引擎——调度员登录`dispatcher`看工单队列，多行已有真实SLA徽章（T1高优待派单显示“SLA剩余…”），点页头或侧栏「回声值守/回声值守台」进入 `/guardian` 看SLA与复诊一屏；②用 `student` 登录→我的报修打开已闭环 T9 →“回声复诊”填“用了几天一直很稳，空调没有再滴水，确认已经康复。”→ 点“已经好了，确认康复”，卡片变成已康复；打开已闭环 T10 → 填“今天早上同一处水龙头又开始滴水了，比上次慢一些，地面还没积水。”→点“还没好，又出现了”→ 自动生成关联返修票`WO-20261222-0016`并给出链接；点进返修票头部见“复发返修·原单 WO-20261217-0010”、高优待派单。再以`dispatcher`刷新值守台：待复诊/已康复/复发返修、康复率50%、原单→新票红框。重置演示：停后端→`DROP DATABASE echo_workorder;`→清uploads→重启自动按新schema重建（v1.6新增复诊表需重建）。③此前旅程仍完整：`student`模糊语音接线员两轮补全（仅演示不提交）；`student2`回声广场搜图书馆→现场传原声→共鸣；主流程并单→派周海峰→看行动卡→语音进展→验收→回声签；工作台一键交接/星图探索。

## 八、最终验证与测试

- 后端 **25/25** 通过。新增 `RecheckServiceTest` 3项：康复写RECHECK_RECOVERED不建票；NORMAL单复发自动建PENDING_DISPATCH/HIGH/原品类地点/`recurrence_of_id`原单，写两条事件并生成新票号；非本人403、重复回应冲突、复发无现象拒。`EchoGuardianServiceTest` 2项：CRITICAL接单20分→OVERDUE剩余-5分、HIGH处理10分→ON_TRACK、待验收PAUSED、复诊待回复/已康复/复发未闭环与康复率50%；非调度403。此前 Interview3、ActionBrief3、EchoBoard2、Resonate3、Triage7、Handover2全部继续通过。
- 四个真实 Edge 上下文最终轮 **无 console error、无 page error**；后端日志无 ERROR／WARN。**v1.4 回声接线员实测**：`student` 上传 `repair_vague_unknown.wav` 得到真实转写“这边出了点问题，麻烦尽快来看看。”，初稿45%／其他报修／无地点；第1问地点，输入“在实验楼二楼走廊，走廊的灯一直闪。”后界面保留两轮气泡并转问 SAFETY，同时初稿已更新为用电照明／实验楼二楼走廊／95%；点“有焦味或冒烟，需要马上处理”后仅2轮完成：标题“实验楼二楼走廊 · 用电照明故障”，紧急、安全风险开启、95%，描述保留原话＋两条补充，依据“命中灯、一直闪／地点匹配／冒烟安全升级”。该未提交测试草稿截图后清理，最终有效 voice_record仍为3条。`student2` 从 `/report` 走金色快捷→ `/echo` 8 卡→搜“图书馆”1 卡→弹层上传真实听写13秒→回执“第 1 声共鸣、未新建票”→返回广场 `resonated` 1 张、等待 8→7；原主工单 `resonanceCount=1`，三段语音均正常加载无 403。
- `dispatcher` 工作台页头实测含“打开回声星图｜值班交接｜刷新队列”；点击“值班交接”路由确为 `/insights?brief=1` 自动弹出五段，热点“2 份报告、1 声共鸣”，复制 1028 字符。侧栏“回声星图”加载专属观测台（高1139px），10 节点，图书馆默认，点击学生公寓3号楼切为 2 条真实工单，地图无溢出。
- **回声参谋实测（v1.5）**：真实调度员评论后待行动卡刷新，组件实时显示“3条真实声音／1条历史处方／平均1小时20分／2个要被回应的声音／9处可追溯证据”。真实API `GET /api/tickets/1/action-brief`：dispatcher与负责技师zhou均200，student403，zhou访问未派给自己的T2/T6 403；payload包含T1原话、WO-20261220-0015并入描述、许知夏共鸣#1附13秒、历史WO-20261217-0010的80分钟/4星与原文两动作。只读调用前后状态与事件数不变。图26为真实行动卡组件区域1240×1305原图；图14技师整页3901px显示行动卡位于首屏标题后。
- **SLA × 回声不息实测（v1.6）**：真实浏览器队列行见SLA实时标签；最终库 `ticket`16＝closed7/merged1/processing3/pendingAcceptance2/pendingDispatch3，ticket_recheck7＝PENDING5（内到期4）/RECOVERED1(T9)/RECURRED1(T10→T16)，valid voices3。T1验收后自动待复诊，不伪标康复；T9真实提交康复观察→RECHECK_RECOVERED且不建票；T10提交复发观察→自动生成WO-20261222-0016【复发返修】urgencyHIGH、statusPENDING_DISPATCH、recurrence_of_id10，原T10仍CLOSED且4星保留，`/tickets/16`头部真实显示“复发返修·原单WO-20261217-0010”。值守台最终数据 tracked6/onTrack6/paused2；recheckTotal7/recovered1/recurred1/pending5/pendingOverdue4/recoveryRate50%/recurrenceOpen1；dispatcher200，student/zhou403；整页1600×1397、溢出0。SQL新库9表；最终有效原声3段。
- 修复回声签真实下载：`修复回声签_WO-20261217-0001.svg` 6654 字节合法 XML；纯文本真实包含票号、24分钟、周海峰、1条回声·1声共鸣、3段原声留存、实际五星反馈。原报修人与共鸣人闭环视角都渲染回声签。最终业务数据库与 v1.3 相同：15 ticket＝closed7/merged1/processing3/pendingAcceptance2/pendingDispatch2，resonance1，voices3，主工单events9；手机 `/echo` 390×844 溢出0px。
- **31 张**最终截图与 **12 页** Word/PDF 已重新生成，逐张检查标题、说明、图、图注同页；独立 `sql/echo_workorder.sql` 为 9 表／6 用户／14 工单／50 事件，v1.6 已新增ticket_recheck并变更ticket血缘列。视觉创新均在真实浏览器实测，不拿原型图冒充实拍。

## 九、边界与提交前人工事项

**边界**：回声接线员是语音初报后的规则化多轮追问，只询问分诊结果中缺失的地点、类型、安全或紧急线索，最多3轮；回答方式为文字或快捷选项（不是自由语音对话），所有回答作为用户自述并入原话重新分诊，仍可能出错，必须本人核对提交；不调用大模型自由生成、不编造事实、不自动提交。回声参谋是只读、可解释的决策支持：安全提示来自类别配置，工具与行动原则是明示的内置预设，历史处方逐字来自同类别真实已闭环完成说明，仅按标点切分动作；不调用生成模型、不预测根因、不承诺用时、不替代现场安全规范；无同类历史时明确显示“暂无”不编造处方；只对调度员与负责技师可见，报修人/其他技师403。回声广场只在登录报修人内可见、不公开身份，不是互联网社交平台、无排行榜／水军；共鸣是报修人自述作证，不能自动证明物理同一故障或替代现场核验，不影响星级、派单评分或验收权。回声签由真实闭环字段生成，是纪念凭证，不是官方维修证明、发票或质量认证；不编造反馈，过长反馈只截展示。回声星图为示意声场、非 GIS、非故障预测；历史回声按同类别检索，非向量语义搜索；交接简报规则汇总，不调用大模型。仍无短信／微信通知、实时流式 ASR、图片附件、原生 App。

**提交前由本人完成**：
1. 代码说明文档为精简版：12页、11张图，只保留功能、设计、核心实现和验证；公开仓库采用匿名版本，不含姓名、学号、邮箱、密码或本机路径。
2. 项目已推送到公开 GitHub 仓库；文档中的演示账号密码为“本地演示密码（不随仓库分发）”，运行前在本地配置。
3. 压缩包命名 `学号_姓名_回声工单_轨道B.zip`，根含源码夹、SQL、Word/PDF；排除 `node_modules/target/dist/workdata/uploads`。本仓库交付包已按此准备，仍需改成你的学号姓名。
4. 答辩前亲自用 `student2` 从回声广场走一遍，熟悉 `EchoBoardService.board`、`TicketService.resonate`、`EchoPlazaView.vue`、`buildEchoPostcardSvg`、`EchoAtlasView.vue`、`EchoAtlas.vue`、`VoiceService.content`、`TicketService.merge`、`HandoverService.build`，老师可能抽查讲解。
5. 向老师确认实际截止时间与提交平台（原始要求为占位符）。

---

**一句话**：v1.1 让重复报修合成回声；v1.2 共鸣与声场；v1.3 入口与回声签；v1.4 回声接线员会追问；v1.5 回声参谋把声音变成行动；**v1.6「回声不息」既有行业级 SLA 守卫，又让每一次修复都接受时间的复诊——真好了有人确认，复发了自动返修有人负责。别人有的我们有，别人没有的我们长出护城河。**
