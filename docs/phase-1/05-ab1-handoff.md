> **已撤回 · 仅供历史核查**　本稿及其命令、名单与交接要求已停用。请见[重建说明](../content-restart.md)。

# AB0-5 名单复核单 · A1.1

A 已填写 [themes.json](../../west-lake-content/themes.json)、[characters.json](../../west-lake-content/characters.json)。请 B 对照[八个地点及实例](03-id-registry.md)、[五张矩阵](04-combination-matrix.md)、[证词边界](02-theme-character-design.md)逐项回复同意、替换或待核。AB0-5 尚未共同签收。

- [ ] 主题 draft_romance、friendship、heritage，6 个游客，8 个 NPC，许仙和白素贞复用，共 12 人。确认保留 draft_ 键，映射 roleId 到 characterId。按主题筛玩家，再从关系中排除本人、异时空及未允许搭档。换站重排也沿用同一玩家。
- [ ] 请确认 draft_duanqiao、draft_baidi、sudi、pinghu_qiuyue、liulang_wenying、qinghefang、hangzhou_party_history、constitution_1954。有既定键请回传对照。B 落 places.json、坐标、时间、驻留、距离矩阵、GPS 与可达性后，A 回填 placeIds。两馆静读与馆外复核分开评估，不能用馆外 GPS 证明进馆。
- [ ] 确认传说和当代创作分场、红色材料缺失时停用、小青 PENDING 禁作核实事实。确认独立在场、披露授权和询问完成由哪层取证。不得仅据背景授予事实。
- [ ] 保留 met_bai / trust_bai / doubt / heard_doubt。请复测允许听闻与必须亲见两档，以及拒答、未完成、无授权。确认 s4 与 item_4 为新实例，保留旧计划历史。
- [ ] planning.Character 只投影 characterId、displayName、characterType、isPlayable、canBeNpc、verificationStatus、sourceUrls。原创缺省值分别为 null 和 []（最后两项）。严禁把全文传给严格模型。tags 只推荐。建议后续共同定义主题与 NPC 适用范围、证词出处和披露条件、人物初始知识和禁说项的结构及版本，当前未扩字段。

从仓库根运行 `python -m backend.services.knowledge.check_content`，再运行 `python -m pytest backend/tests -q -W error`。检查器验证编目与设计组合，不能证明地理可行、事实获准使用或实际对话安全。Android 动态入口、真实求解和持久化另期联调。
