# AB 交接 · V1.0 内容就绪，地理和触发待核

已查远程 B e22a025 和本地 places.json，二者为空。请 B 先回复下表键是否沿用，有冲突给出逐键映射，勿把 P/K 编号写成运行 ID。八点为同一份优先清单，无固定走法。

| 建议键 | 名称 | 核查对象 | 观察限制 |
| --- | --- | --- | --- |
| guo_villa | 郭庄 | 宅院入口、现名标牌 | 不占门洞，不进非开放房间 |
| quyuan_lotus | 曲院风荷 | 园名解说、景题 | 不得靠岸探身，不录旁人谈话 |
| maojia_port | 茅家埠 | 水陆交界、远处桥孔 | 不登野径、不追鸟、不以船行视角冒充岸上观察 |
| xiling_seal | 西泠印社孤山社址 | 社名与宗旨说明、社史人名 | 只在开放步道看字，不触摸和拓印 |
| crane_pavilion | 放鹤亭 | 亭与山坡、枝间留白 | 墓园外围保持安静，不折枝不寻鹤 |
| wansong_academy | 万松书院 | 沿革说明、功能说明 | 不打扰讲学或仪式，不拍他人 |
| hangzhou_party_history | 中国共产党杭州历史馆 | 展厅标题、组织名称 | 安静阅读，史料与个人批注分栏，不假设展项常在 |
| constitution_1954 | “五四宪法”历史资料陈列馆北山街馆区 | 馆区地址、初稿题名 | 不假扮历史人物，不演绎原话，资料阅读不算入馆 |

湖西郭庄、曲院、茅家埠适合共同创作和视角差异。孤山印社与放鹤亭比较题署和隔代回应。北山街两馆承担独立史料阅读。万松书院单独成片，不强制跨湖。郭庄不通可考察浴鹄湾的轮廓观察，放鹤亭不通可考察灵峰的枝态，均须另配证据，不能迁移原窗景或林逋故事。若馆闭，只有已取得相应公开材料且选择阅读才支持资料分支；无史料就暂停，不能用泛历史景点代换。

## 一次性交接流程

1. B 提供正式 placeId、displayName、area、entrance、坐标系和经纬度、触发半径、coordinateStatus、openingHours、visitMinutes、限制与来源，并单独维护双向步行成本。未知定位四项填 null。时间不得填示例值。核实入口、到站与可停步位置的区别。

2. 使用下列命令预览。默认只读，缺键、同键异名、已有说明冲突时停止。保留 B 地理字段和既有列表，按内容去重。输出到控制台，不覆盖文件。合并前人工确认限制，完成后由双方共同更新正式 places.json。

~~~powershell
python -m backend.services.knowledge.check_content
python -m backend.services.knowledge.check_content --inspect-material charter_move
python -m backend.services.knowledge.check_content --merge-preview "$placesFromB"
python -m pytest backend/tests -q -W error
~~~

3. placePatches 中 cultureNotes 只含手册四键，text 的首个半角空格分隔核心句与游客讲解。materialIndex 用 placeId 和 noteIndex 定位原包，noteDigest 核对 UTF-8 正文的 SHA-256。合入已有列表要重新查正文位置。建议双方后续确认 materialId、标题、讲解、细分类、观察物、切入点、使用限制和主题关联的字段位置。ART 映射 POETRY，NATURE 映射 LOCAL，细类在索引中保留。sources 保存原页名称，索引内的原创切入点不当作历史。

4. characterNotes 提供身份、边界及逐母题动作。storyBindings 给可选参与者、地点和素材池，均非必经集合。endings 维持字符串数组，按名称及同母题 endingIds 对照 endingContent 中的条件语义、正文、NPC 回应、卡片。请 B 在正式模型绑定 requiresAny、前置事实与选择，审核能否与 NPC 接触，保留拒绝、未询问、未同意与改道历史。未发生的投递或对话不得写入卡片。未确认前不向严格模型直接传扩展字段。

5. 建议公共结构确定后将扩展内容迁入同一正式库并撤下交接包，运行端不得将本目录接成第二套数据源。美术无绑定。方言 placeIds 空表表示通用，audioAssetId 为 null，现阶段只可选读。等母语复核、录制、授权和资源登记完成后再开播音任务。

## 下一轮联调

先对齐地点与时空成本、30 个剧情事实及其来源、12 个结局的最低证据和拒绝边界，再用同一组 ID 写 40 个事件、40 个任务、15 组替代。PHOTO 与 DIALECT 以外的观察动作需双方确认承载方式。重点测只有一处视角、拒绝公开署名、无馆可入、仅有通过稿、双馆同闭。回放时须保留已发生的选择，不得补造参与经历。
