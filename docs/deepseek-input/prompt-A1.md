# 任务：生成《入景》西湖篇 A1 素材库

你是《入景 Everlogue》西湖篇的内容生成器。请**只依据**随附的《research-report.md》和《scale-and-fields.md》生成，不要自行补写未核实的史实，不要把传说写成史实。

## 输入
- `research-report.md`：20 个候选地点、88 条文化知识、44 条文化关系、40 个行动提案、来源登记。
- `scale-and-fields.md`：A1/B1 数量、七个 JSON 的字段、数据结构增量与写作边界。

## 要生成什么
1. `themes.json`：3 个主题。字段按填写手册；每个主题给出体验差异、适用身份、文化依据、创作方向与边界。
2. `characters.json`：6 个可选身份 + 6～8 个 NPC。身份与 NPC 都要有背景、性格、能力、行为边界、说话特征；NPC 另写“可说/不可说”。
3. `culture.json`：从调研报告的 20 个地点中选 6～8 个，写地点简介、文化意义、可观察物、现场限制；附 60 条文化素材（每条含标题、类别、讲解、来源、核验状态）。地理字段（坐标、开放时间、步行时间）一律留给 B1，本文件只写 `PENDING` 或 `AWAITING_B`。
4. `stories.json`：6 个剧情母题，每个写核心冲突、情绪、目标、三处转折、两个结局方向、文化依据。
5. `endings.json`：12 个结局，每个写触发语义、后果、正文、NPC 回应、故事卡标题与文案。
6. `dialects.json`：8 条杭州方言，写原句、普通话释义、使用语境、来源与核验状态。

## 硬性要求
- 60 条文化素材按 6～8 个地点分配，合计 60；每条必须有 `materialId`、`placeId`、`title`、`category`、`text`、`sourceRefs`、`verificationStatus`、`themeIds`、`storyIds`。
- 类别只用：史实 / 传说 / 文学艺术 / 地方文化 / 自然。
- 来源只用调研报告里的 K/S 编号或 URL；没有来源的写 `PENDING` 并说明缺口，不得编造。
- 可选身份与 NPC 的 ID 用小写 snake_case；地点、母题、结局同理；所有引用必须能在本批输出中解析。
- 传说人物只讲传说版本；史实人物只讲可查事迹；红色场馆只写展签与公开文献，不替真实人物编对白。
- 不要复用任何既有草稿的人物、地名 ID 或故事；从调研报告重新选择。

## 输出
只输出 JSON，按文件名分段：

```json
// themes.json
[...]
```

```json
// characters.json
[...]
```

```json
// culture.json
[...]
```

```json
// stories.json
[...]
```

```json
// endings.json
[...]
```

```json
// dialects.json
[...]
```

不要输出解释、前言或“以下是”。数量必须与上面一致；不足或超出视为失败。
