# 西湖 V1.0 · 经典原型版

运行入口为 [正式素材目录](../../west-lake-content/README.md) 和 backend.services.knowledge.catalogue.Catalogue。3 主题提供 14 个主题与身份组合。3 个通用身份可生成姓名，3 个经典身份共用驻点人物 ID。每站 4 项任务，顺序由行程决定。

- themes 选身份，characters 与 profiles 合成人设，stations 只管理文化驻点。人物关系区分相识与后人并观。
- stories 保存原型，storyLinks 连接主题、身份、人物、材料与结局。S10、S15 通过作品或遗迹串联。endings 只描述条件语义与创作边界。
- events 连接故事和任务。tasks 为公共模板，interactions 为扩展，taskLinks 记录适用身份、线索、结果和拒绝建议。候选结果不能直接写入行程。
- culture 每站 6 条，来源见 sources。noteDigest 取 Python 的 hashlib.sha256(json.dumps([text, sourceUrls], ensure_ascii=False).encode()).hexdigest()，复核出处后才能更新。摘要用于发现意外改动，不代表外部核查。方言来源单列在 dialects。
- [关联表](02-id-map.md) · [调用与交接](03-ab-handoff.md) · [旧稿备份](../archive/west-lake-before-classic/)。旧 ab-content.json 仅为归档指针，禁止作为导入源。此前旅程仅作契约回归，旧 ID 不按显示名自动迁移。
