# 西湖经典原型版 · AB 交接

1. 按[十站索引](02-id-map.md)核对 stations.placeId，驻点属于产品设定。places 仍由 B 维护，补齐实际入口、坐标与核验状态、开放条件、驻留和步行矩阵。切勿按行号合并。用 python -m backend.services.knowledge.check_content --merge-preview 文件路径 对完整 B 数组做只读预览。异名、缺站或冲突先核对。公共分类投影有损，原始文化类别和来源以 culture 为准。
2. 3 条 PHOTO 使用已有 TaskTemplate 字段投影，3 分钟仅为内容估计。B 核定时间、标签判定及所有前置条件。另 37 条 CONTENT_ONLY 涉及 OBSERVE、CHOICE、CLUE、DIALOGUE、DIALECT_TEXT、WRITE、READ、LISTEN，待协商结果模型与客户端能力。方言只读文字，未取得录音及授权。不要将非摄影任务包装为 PHOTO。
3. B 为 45 事件、40 任务与 12 结局补齐机器条件、互斥、实例、亲见与听闻、拒绝与替代、可达性测试。内容 ID 不能代替 taskInstanceId。AI 不负责授予事实、更新版本或操作行程。
4. 仓库根执行 python -m backend.services.knowledge.demo_content --full。Catalogue 依次调用 themes、players、stories、events、tasks、context，另有 person、npc、knowledge、endings。context(place, theme, role, event, story) 接收可信快照的 facts、按当前人物授权的 disclosed、候选白名单 allowed、拒绝列表 refused、choices、version、turns。未传 allowed 只供预览，空列表表示一项也不许做，拒绝优先。调用方需校验版本及当前任务实例。
5. DIALOGUE 仅将 npc.knownFactIds 用于 NPC 已知事实，旁白材料和玩家私有信息不得转发给 NPC 模型。MEDIATED 仅通过作品或当代旁白衔接，SELF_MEMORY 禁止生成另一位本人，PAUSED 不推进。多轮存储、模型输出校验、旧存档迁移、实地通行、图像和音频权限待联调。
