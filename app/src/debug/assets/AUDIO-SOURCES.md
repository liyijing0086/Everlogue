# 本地普通话开发试音

2026-12-09，经 A 确认使用普通话开发试音。使用 Windows System.Speech / Microsoft Huihui Desktop（zh-CN），Rate=-2，在本机离线生成 WAV；没有调用在线 AI。

| 文件 | phraseId | 朗读文本 |
|---|---|---|
| mandarin_greeting.wav | phrase_01 | 你来啦 |
| mandarin_farewell.wav | phrase_02 | 再见，期待再会 |

仅用于开发联调，不是杭州话示范，也不是核实过的方言资料。页面和新故事卡均标注普通话试音/非正式方言；ScenePack 的 PENDING 与 audioRef=null 保留。正式使用需另换经核实且获许可的录音。demo_dialect_tone.wav 保留作旧开发资源，不再作为新试音映射。

2026-12-11 B 复核：以上生成过程来自 A 的本地制作记录。本轮未重新合成，也未取得 Microsoft 声音输出的对外分发许可条款或权利凭证；使用该工具不自动证明可以发布 WAV。两文件只留在 Debug 开发资源，不作为正式杭州话或已授权音频。`phrase_02` 的候选释义现为“再见”；试音中的“期待再会”是剧情引申，不是已核实的逐字释义。网页文字用例不授予音频使用权。测试输入哈希记录在根目录 `tools/content-baseline-20261211.json`。
