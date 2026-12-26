# A4-7C 独立任务练习

Debug 版进入正式 T1 预览，选择主题与身份，展开「任务练习 · 未经 T1」。默认关闭在线 AI，仍需连接联合后端。每次开始练习会替换当前会话的预览。多站模式以所选任务为起点，按素材顺序在同故事的其他驻点各选一项。路线不含步行耗时、开放时间或正式因果判定。

## 接口与边界

Android 通过 POST /a4/practice/menu 查询当前主题与身份可用的故事和任务。POST /a4/practice/start 让后端重新核对绑定并签发临时票据。后续复用 POST /a4/test-task，服务端按实例和版本核对证据，Journal 只保留选项摘要。沿用短期内存会话，不写入 TripService，不迁移旧存档。

摄影默认仅传临时编号与自选标签。开启在线模式并单独授权时上传压缩图进行视觉分析。聆听按素材要求记录环境声或静默，不录人声。阅读以核验资料标题绑定摘记。对话仅在同一任务在线追问时带入最近三轮问答。私人创作默认只提交字数。

## 检查方法

运行 python -m pytest backend/tests/agents/test_a47c.py -q 。逐项测试使用构造的证据，检查接口加载、非法选项、提交、幂等和回顾。多站用例覆盖三个主题下书生与画师的拒绝及推进流程。测试不证明设备交互、AI 输出、真实到访或正式任务通过。

## 素材索引

|任务 ID|名称|类型|驻点|
|---|---|---|---|
|task_silhouette|塔影入框|PHOTO|leifeng_pagoda|
|task_reflection|倒影的边界|PHOTO|long_bridge|
|task_lake_frame|水与堤如何分幅|PHOTO|sudi|
|task_span|断处在哪里|OBSERVE|duanqiao|
|task_token|两件信物|CLUE|duanqiao|
|task_escort|同行的分寸|DIALOGUE|duanqiao|
|task_guard|守口还是开口|CHOICE|duanqiao|
|task_gate|没有城楼的城门|CLUE|qingbo_gate|
|task_address|两封不同的信|READ|qingbo_gate|
|task_rumor|问清谁说的|DIALOGUE|qingbo_gate|
|task_trust|近在一耐耐路|DIALECT_TEXT|qingbo_gate|
|task_brick|旧塔和今天|READ|leifeng_pagoda|
|task_version|另一种收场|CHOICE|leifeng_pagoda|
|task_wish|塔外一愿|WRITE|leifeng_pagoda|
|task_inscription|门堂各有名|OBSERVE|wansong_academy|
|task_peer|同读不同意|DIALOGUE|wansong_academy|
|task_page|把缺页放回去|CLUE|wansong_academy|
|task_mark|只有你认得的符号|WRITE|wansong_academy|
|task_hint|短桥与长话|CHOICE|long_bridge|
|task_say_it|把暗示说直|DIALOGUE|long_bridge|
|task_butterfly|离别的写法|WRITE|long_bridge|
|task_weather|雨晴两相宜|READ|sudi|
|task_channel|堤下的路|OBSERVE|sudi|
|task_poem|一行赠答|WRITE|sudi|
|task_branch|枝间看水|OBSERVE|crane_pavilion|
|task_listen|容一刻安静|LISTEN|crane_pavilion|
|task_visit|有客不必惊鹤|CHOICE|crane_pavilion|
|task_scroll|隔卷和答|WRITE|crane_pavilion|
|task_wall|一字之别|READ|yue_temple|
|task_chronicle|墓与庙谁在先|CLUE|yue_temple|
|task_attribution|谁在讲述|CHOICE|yue_temple|
|task_resolve|守护的对象|WRITE|yue_temple|
|task_lime|读石灰的比喻|READ|yu_shrine|
|task_defense|危局中的决定|CLUE|yu_shrine|
|task_hand|作者与书者|CHOICE|yu_shrine|
|task_inherit|一件清白小事|WRITE|yu_shrine|
|task_byline|女侠的自号|READ|qiu_jin_tomb|
|task_years|把年代放回去|CLUE|qiu_jin_tomb|
|task_friend|身后的回声|CHOICE|qiu_jin_tomb|
|task_reader|写给下一位读者|WRITE|qiu_jin_tomb|
