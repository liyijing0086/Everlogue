# A → B 首日交接 · 全部待 B 确认

**历史 A0 记录**　以下为 958a357 时点的设计、样例或实测。当前契约、复签结论及复现命令请看 [A0.5 复签](../AB0-A-review.md)、[新报文](interfaces.json) 和 [新轨迹](demo.json)。历史模型日志不代表新输入实测。

## AB0-1 / 2 仓库与联调

正式目录 Everlogue-publish，origin https://github.com/liyijing0086/Everlogue.git 。开工时 dev-a-android、origin/dev-a-android、main、origin/main 本地引用均 f614792，origin/B 为 8a07f85。未 fetch，未确认 B 工作树。建议双方保留各自分支，从共同基线开 PR，先合公共模型与样例，再合适配器，双人复跑后合主线。现有未提交架构、周表和素材说明需由原作者纳入交付。

A 维护 Android 页面、媒体、路由、工程、backend/agents、services/llm 与文化读取。B 维护 TripService、Room、backend/models、api、planner、repair、evaluation。双方共同审查 west-lake-content。环境与启动见 [报告](07-test-report.md)，Python 锁仅用于 A，合并前核对 B 的 Python、FastAPI 与求解器依赖。B 服务尚无本仓可执行入口。

## AB0-3 数据建议

沿用 [填写手册](../../west-lake-content/README.md)，下列为对接最小字段，正式必填全集以手册为准。

|对象|必填（除注明可空）|单位和校验|
|---|---|---|
|主题和人物|themeId、characterId、displayName 字符串，styles、playableCharacterIds 字符串数组，isPlayable、canBeNpc 布尔|roleId 原值取 characterId，同趟排除本人作为 NPC|
|地点|placeId、displayName 字符串，visitMinutes 正整数，latitude/longitude、triggerRadiusMeters 数值可空，coordinateSystem、coordinateStatus、openingHours、cultureNotes|分钟、度、米；未核实坐标和半径留空，禁止 GPS 触发|
|资料|kind、text、verificationStatus 字符串，sourceUrls 字符串数组|PENDING 写 sourceGap；VERIFIED 需可追溯来源；传说、音频许可分别核验|
|任务与故事|taskId、taskType、storyId、phraseId、assetId 各在所属表必填字符串，placeIds 字符串数组，estimatedMinutes 正整数|模板与 stopId、taskInstanceId 分离；新增事件、事实、前置组、互斥、可替代与结局条件待 B 建模|
|变更|tripId、commandId 字符串，planVersion、stateVersion 正整数|计划更新和真实操作分别计版，确认时幂等，旧 v1–v3 绑定原内容回放，未知格式保留并提示|

## AB0-4 / 5 报文和名单

请共读 [interfaces.json](history-a0/interfaces.json) 的 initial、repair、agentTool 三组请求、成功与失败。初始预算不足、缺证、过期均为合成反例。预算不足按失败响应的更小预算复测，过期按更新后的服务版本复测。工具适配入口为 run(text, snapshot, tool)，tool.repair(request) 返回 ToolResult，接口未冻结。

七个文件中 assets 有 61 项、61 个不同 assetId，其余六表均为 []，无可统计的正式实体重复，所有正式业务 ID 和跨表引用均待填。以下按来源分组，不把多张头像和标题重复计为角色或主题。

|来源|景点|主题|游客身份|NPC|
|---|---|---|---|---|
|west_lake v3 回归专用|柳浪闻莺 liulang_wenying、清河坊 qinghefang|故人重逢 old_friend、江湖送信 jianghu_letter|画坊学徒 painter_apprentice|画坊师傅 master、柳园花匠 gardener、老街摊主 merchant|
|手册示例，仅演算|苏堤 ex_su、花港观鱼 ex_pond|留白之约 ex_margin、辨景手记 ex_trace|小砚 ex_editor、阿页 ex_binder|两人可互为 NPC|
|安卓展示|同旧包|同旧包|画坊学徒 painter（与业务 ID 不同）、绣坊绣娘 embroiderer、江湖行客 traveler、采花姑娘 florist|无新增|
|候选美术和架构示例，以下 ID 均为建议|断桥 draft_duanqiao、白堤 draft_baidi|爱情传说 draft_romance、知己之交 draft_friendship、红色文化 draft_heritage|许仙 draft_xu、白素贞 draft_bai、小青 draft_qing|白素贞、小青；可玩与 NPC 标志待审|

## AB0-6 主展示候选

选用架构中的断桥信任情节与爱情传说素材，游客许仙，断桥遇白素贞并选择相信 → 白堤观察疑点 → 苏堤询问小青。原预算120分钟。跳过白堤丢失观察依据；仅当后续接受传闻且小青有权提供证词时，改为苏堤询问，完成任务后才授予 heard_doubt。48 分钟是演算占位值。信任必须得到回应，故事卡保留该选择，不记白堤到访。候选合法结局“守信再会”要求信任、疑点来源合规、求证已完成且回应已发生；若必须目击则本替代无效，须另求现场机会或请游客调整。路线、任务、事实、结局与示例 ID 均待 B 及内容审查，未证明可达。

联调验收请复跑预算失败、跳站补偿、拒绝不写、过期重算、重复确认仅一次、重启后读新快照与旧存档回放。
