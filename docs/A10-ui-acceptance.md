# A10 验收 · 2026-12-28

基线 854b163，feat/a10-ui-design。保留原工作区云端配置改动。运行 tools/start-a8.cmd，联合后端 8008，A0 emulator-5570。未清空应用数据。

- Android 离线 assembleDebug、testDebugUnitTest，参数 -PdynamicRoomAcceptance=true -Pkotlin.incremental=false。旧增量产物引用已不存在的 LakeStoryTest，非增量重编后 75 项通过，无失败或跳过。
- Python 使用 pytest -q -W error，范围为 test_a8、test_a7、test_adjustment 和 agents 下 test_a5、test_closing、test_a47c、test_a47b、test_a4、test_a45。90 通过，1 项在线意图测试未显式开启。未跑全量后端。
- 原包覆盖安装，继续原清波门旅程，切换故事、对话、任务、路线，系统返回回到故事和首页。独立进入行囊三项及行迹，打开历史记录并保存故事卡，读取相册 PNG 文件头确认 1080 × 1440。
- 为保留原继续入口，首轮另用临时包名 com.everlogue.app.a10preview。选湖上有情、切换画师再选书生，90 分钟实时体验返回四站五项互动，确认后展示断桥序章。向小青请求提示取得回复，检查[键盘](A10-ui-v1/keyboard.png)、[生成中](A10-ui-v1/loading.png)、任务页。临时包已卸载。
- 默认 1080 × 1920、字体 1.0。另看过 920 × 1700、字体 1.2 的[任务](A10-ui-v1/narrow.png)与[首页](A10-ui-v1/small-home.png)，随后恢复系统设置。
- 首轮发现状态栏对比不足、页眉山景被裁、开局下方留白偏多、重启仅有通用标题。第二轮调整图标、裁切、拱窗和角色画幅、输入宽度、任务来源标签及续玩摘要。再次构建覆盖安装并检查清波门、一级导航和[强制停止再打开](A10-ui-v1/restart.png)。旧存档未提供的身份不补造。文件名含 final 及 restart、current 为第二轮，其余为首轮过程图，主题与人物加高后未重走新旅程。

未验收正式景区求解与动态重排、完整九类提交回执、跨站权限全链路、真机拍摄录音、朗读、系统分享接收端、删除、弱网与过期恢复、全页面大字号及手势导航。实时体验使用模拟路程，不能作为实地导航依据。
