# 西湖 V1.0 · 全量内容 ID 与关系

本表由实数据生成。地点为候选键，其他为本轮内容键。历史美术、任务、剧情实例未新增或绑定。完整字段见 [ab-content.json](ab-content.json)。

| 主题ID | 名称 | 可选角色ID |
| --- | --- | --- |
| friendship | 友情·给你留一半 | lin_mo、ye_he、tang_yu、gu_wen |
| romance | 爱情·隔窗有信 | lin_mo、ye_he、tang_yu、su_yin |
| red_culture | 红色文化·纸上的来路 | gu_wen、su_yin、ji_an |

| 人物ID | 姓名 | 用途 | 主题 | 关系 |
| --- | --- | --- | --- | --- |
| lin_mo | 林墨 | 游客 | friendship、romance | ye_he、lu_zhi、he_qing、yan_qiu、shu_xian |
| ye_he | 叶荷 | 游客 | friendship、romance | lin_mo、lu_zhi、he_qing、yan_qiu、shu_xian |
| tang_yu | 唐屿 | 游客 | friendship、romance | su_yin、lu_zhi、he_qing、yan_qiu、shu_xian |
| gu_wen | 顾闻 | 游客 | friendship、red_culture | ji_an、lu_zhi、he_qing、han_ce、cheng_jian |
| su_yin | 苏吟 | 游客 | romance、red_culture | tang_yu、yan_qiu、shu_xian、han_ce、cheng_jian |
| ji_an | 纪安 | 游客 | red_culture | gu_wen、han_ce、cheng_jian |
| lu_zhi | 陆枝 | NPC | friendship | he_qing、lin_mo、ye_he、tang_yu、gu_wen |
| he_qing | 何青 | NPC | friendship | lu_zhi、lin_mo、ye_he、tang_yu、gu_wen |
| yan_qiu | 颜秋 | NPC | romance | shu_xian、lin_mo、ye_he、tang_yu、su_yin |
| shu_xian | 舒弦 | NPC | romance | yan_qiu、lin_mo、ye_he、tang_yu、su_yin |
| han_ce | 韩策 | NPC | red_culture | cheng_jian、gu_wen、su_yin、ji_an |
| cheng_jian | 程简 | NPC | red_culture | han_ce、gu_wen、su_yin、ji_an |

| 地点候选ID | 名称 | 调研 | 主题 | 数量 |
| --- | --- | --- | --- | --- |
| guo_villa | 郭庄 | P06 | friendship、romance | 7 |
| quyuan_lotus | 曲院风荷 | P05 | friendship、romance | 7 |
| maojia_port | 茅家埠 | P08 | friendship、romance | 7 |
| xiling_seal | 西泠印社孤山社址 | P01 | friendship | 7 |
| crane_pavilion | 放鹤亭 | P03 | friendship、romance | 7 |
| wansong_academy | 万松书院 | P17 | romance | 7 |
| hangzhou_party_history | 中国共产党杭州历史馆 | 补研 | red_culture | 9 |
| constitution_1954 | “五四宪法”历史资料陈列馆北山街馆区 | 补研 | red_culture | 9 |

| 母题ID | 主题 | NPC | 角色 | 地点集合 |
| --- | --- | --- | --- | --- |
| shared_frame | friendship | lu_zhi | lin_mo、ye_he、tang_yu、gu_wen | guo_villa、quyuan_lotus、maojia_port、crane_pavilion |
| joint_credit | friendship | he_qing | lin_mo、ye_he、tang_yu、gu_wen | xiling_seal、guo_villa、crane_pavilion |
| blind_spot | romance | yan_qiu | lin_mo、ye_he、tang_yu、su_yin | guo_villa、maojia_port、quyuan_lotus |
| unsent_letter | romance | shu_xian | lin_mo、ye_he、tang_yu、su_yin | wansong_academy、quyuan_lotus、crane_pavilion、guo_villa、maojia_port |
| print_trace | red_culture | han_ce | gu_wen、su_yin、ji_an | hangzhou_party_history |
| draft_margin | red_culture | cheng_jian | gu_wen、su_yin、ji_an | constitution_1954 |

| 结局ID | 名称 | 母题 | 条件语义 |
| --- | --- | --- | --- |
| join_lines | 沿水接笔 | shared_frame | 确认共同记号，亲自选线并决定补画 |
| leave_space | 等你续画 | shared_frame | 选择留白并写下邀请 |
| two_names | 并列的名字 | joint_credit | 确认双方贡献与公开许可后选择双署 |
| private_leaf | 夹在册中 | joint_credit | 主动选择仅保留私稿 |
| ask_turn | 那半步 | blind_spot | 主动询问且收到本人关于让路的说明，选择采信其自述 |
| keep_question | 先不猜 | blind_spot | 选择暂缓判断，不要求对方作答 |
| post_words | 把话寄出 | unsent_letter | 选定有依据的意象，亲写心意并授权故事内寄出 |
| fold_words | 信留身边 | unsent_letter | 选择不寄并收回信稿 |
| credit_print | 把职责写清 | print_trace | 已核刊名与出版职责、召集与组长及旧址，选择刊出分工 |
| hold_address | 只刊能证的一行 | print_trace | 有刊名与出版职责的可靠资料，选择暂缓地点叙述 |
| trace_revision | 一条意见的去向 | draft_margin | 读过两版对应转录和移条建议，选择并列说明 |
| read_final | 读清通过稿 | draft_margin | 已核1954年通过文本及出处，选择只做定稿释读 |

| 方言ID | 原文 | 释义 | 来源 |
| --- | --- | --- | --- |
| hz_chat | 从早间头话到夜到头 | 从早说到晚 | [用例](https://mdaily.hangzhou.com.cn/hzrb/2026/02/13/article_detail_1_20260213A088.html) |
| hz_close | 一耐耐路 | 只剩一点路 | [用例](https://hznews.hangzhou.com.cn/shehui/content/2018-07/20/content_7038944_0.htm) |
| hz_leisure | 日子过得蛮惬意！ | 近来过得挺舒心 | [用例](https://hznews.hangzhou.com.cn/shehui/content/2018-07/20/content_7038944_2.htm) |
| hz_praise | 你毛来赛嘛！ | 你真有本事 | [用例](https://hznews.hangzhou.com.cn/shehui/content/2018-07/20/content_7038944_2.htm) |
| hz_early | 我清个老早爬起来 | 我一大早就起来了 | [用例](https://mdaily.hangzhou.com.cn/hzrb/2026/02/13/article_detail_1_20260213A088.html) |
| hz_first | 头一毛碰到，就看相你的！ | 第一次见面就看上你了！ | [用例](https://hznews.hangzhou.com.cn/shehui/content/2018-07/20/content_7038944_2.htm) |
| hz_impressed | 服帖 | 我服了你了 | [用例](https://www.hzzx.gov.cn/cshz/content/2024-08/20/content_8775967.htm) |
| hz_petals | 花跌落在眠床高头 | 花掉在床上 | [用例](https://www.hzzx.gov.cn/cshz/content/2024-08/20/content_8775967.htm) |

## 文化条目

位置为合并包内的零起始下标。B 合并时按正文摘要定位，不能把下标当长期主键。每个条目的适用人物通过母题和主题反查。

| 素材ID | 标题 | 类别 | 地点及位置 | 关联母题 | 核验依据 |
| --- | --- | --- | --- | --- | --- |
| villa_owner | 丝商的宅园 | HISTORY | guo_villa / 0 | shared_frame、blind_spot | [K21](https://ywhz.hangzhou.com.cn/yjls/content/2016-06/18/content_6218545.htm)、[K21](https://hznews.hangzhou.com.cn/wghz/content/2025-02/24/content_8867213.htm) |
| villa_rename | 为何叫郭庄 | HISTORY | guo_villa / 1 | joint_credit、blind_spot | [K86](https://hznews.hangzhou.com.cn/wghz/content/2025-02/24/content_8867213.htm) |
| villa_rooms | 会客的地方 | HISTORY | guo_villa / 2 | shared_frame、blind_spot | [K22](https://ywhz.hangzhou.com.cn/yjls/content/2016-06/18/content_6218545.htm) |
| villa_corridor | 廊随池转 | ART | guo_villa / 3 | shared_frame、blind_spot | [K23](https://ywhz.hangzhou.com.cn/yjls/content/2016-06/18/content_6218545.htm) |
| villa_names | 景名里的时令 | ART | guo_villa / 4 | unsent_letter | [K24](https://ywhz.hangzhou.com.cn/yjls/content/2016-06/18/content_6218545.htm) |
| villa_frame | 门洞里的一幅梅 | ART | guo_villa / 5 | shared_frame、blind_spot | [K87](https://hznews.hangzhou.com.cn/wghz/content/2025-02/24/content_8867213.htm) |
| villa_borrow | 园外也入画 | ART | guo_villa / 6 | shared_frame、unsent_letter | [原页](https://hznews.hangzhou.com.cn/wghz/content/2025-02/24/content_8867213.htm)、[原页](https://whc.unesco.org/en/list/1334/) |
| lotus_wine | 酒务留下的名字 | HISTORY | quyuan_lotus / 0 | shared_frame、unsent_letter | [K17](https://eng.hangzhou.gov.cn/art/2021/3/10/art_811216_58875577.html) |
| lotus_title | 风荷改题 | ART | quyuan_lotus / 1 | shared_frame、unsent_letter | [K18](https://eng.hangzhou.gov.cn/art/2021/3/10/art_811216_58875577.html) |
| lotus_petals | 一池多种花形 | NATURE | quyuan_lotus / 2 | shared_frame、unsent_letter | [K19](https://eng.hangzhou.gov.cn/art/2021/3/10/art_811216_58875577.html) |
| lotus_mist | 夏雾的来处 | LOCAL | quyuan_lotus / 3 | blind_spot | [K20](https://www.hzzx.gov.cn/cshz/content/2026-07/14/content_9254990.htm) |
| lotus_zones | 园中还有竹园 | LOCAL | quyuan_lotus / 4 | shared_frame、unsent_letter | [原页](https://eng.hangzhou.gov.cn/art/2021/3/10/art_811216_58875577.html) |
| lotus_four | 四字景目 | ART | quyuan_lotus / 5 | shared_frame、unsent_letter | [原页](https://ywhz.hangzhou.com.cn/hssj/content/2016-06/20/content_6220007.htm) |
| lotus_views | 景目远行 | ART | quyuan_lotus / 6 | shared_frame | [K82](https://whc.unesco.org/en/list/1334/) |
| port_pass | 水边进山路 | HISTORY | maojia_port / 0 | shared_frame、blind_spot | [K29](https://ywhz.hangzhou.com.cn/hssj/content/content_6218769.htm) |
| port_link | 桥孔连湖 | NATURE | maojia_port / 1 | shared_frame、blind_spot | [K30](https://ywhz.hangzhou.com.cn/hssj/content/content_6218769.htm) |
| port_heron | 水鸟与水草 | NATURE | maojia_port / 2 | shared_frame | [K32](https://jrsh.hangzhou.com.cn/ent/content/2023-05/14/content_8533633.htm) |
| port_mulberry | 岸边的果木 | LOCAL | maojia_port / 3 | shared_frame | [原页](https://ywhz.hangzhou.com.cn/hssj/content/content_6218769.htm) |
| port_inflow | 南北来水 | NATURE | maojia_port / 4 | shared_frame | [原页](https://ywhz.hangzhou.com.cn/hssj/content/content_6218769.htm) |
| port_voice | 山坞里的杭州话 | LOCAL | maojia_port / 5 | shared_frame、unsent_letter | [原页](https://hznews.hangzhou.com.cn/chengshi/content/2018-08/05/content_7047206_0.htm) |
| port_scale | 从船上看开阔 | ART | maojia_port / 6 | shared_frame、blind_spot | [原页](https://jrsh.hangzhou.com.cn/ent/content/2023-05/14/content_8533633.htm) |
| seal_society | 以金石结社 | HISTORY | xiling_seal / 0 | joint_credit | [K01](https://www.ihchina.cn/Article/Index/detail?id=14008) |
| seal_head | 首任社长 | HISTORY | xiling_seal / 1 | joint_credit | [K02](https://www.ihchina.cn/Article/Index/detail?id=14008)、[K02](https://www.ihchina.cn/news_1_details/10941.html) |
| seal_room | 石室门前 | ART | xiling_seal / 2 | joint_credit | [K03](https://www.ihchina.cn/news_1_details/10941.html) |
| seal_meet | 春秋有约 | LOCAL | xiling_seal / 3 | joint_credit | [K04](https://www.ihchina.cn/Article/Index/detail?id=14008) |
| seal_pair | 读书时的商量 | HISTORY | xiling_seal / 4 | joint_credit | [原页](https://www.ihchina.cn/news_1_details/10941.html) |
| seal_gift | 众人出资 | HISTORY | xiling_seal / 5 | joint_credit | [原页](https://www.ihchina.cn/news_1_details/10941.html) |
| seal_tower | 塔上的文字 | ART | xiling_seal / 6 | joint_credit | [原页](https://www.ihchina.cn/news_1_details/10941.html) |
| crane_life | 孤山隐居 | HISTORY | crane_pavilion / 0 | shared_frame、unsent_letter | [K09](https://z.hangzhou.com.cn/2022/syjy/content/content_8420749.html) |
| crane_shadow | 梅影与水 | ART | crane_pavilion / 1 | shared_frame、unsent_letter | [K10](https://jrsh.hangzhou.com.cn/content/2025-02/17/content_8862030.html)、[K10](https://www.zjskw.gov.cn/art/2025/10/29/art_1229536556_65693.html) |
| crane_bank | 梅在后山 | NATURE | crane_pavilion / 2 | shared_frame、unsent_letter | [K11](https://jrsh.hangzhou.com.cn/content/2025-02/17/content_8862030.html) |
| crane_memory | 修复的痕迹 | HISTORY | crane_pavilion / 3 | joint_credit | [K12](https://z.hangzhou.com.cn/2022/syjy/content/content_8420749.html) |
| crane_call | 放鹤迎客 | LEGEND | crane_pavilion / 4 | shared_frame、unsent_letter | [原页](https://www.zjskw.gov.cn/art/2025/10/29/art_1229536556_65693.html) |
| crane_reply | 隔代和诗 | ART | crane_pavilion / 5 | joint_credit | [原页](https://www.zjskw.gov.cn/art/2025/10/29/art_1229536556_65693.html) |
| crane_script | 书法也有疏密 | ART | crane_pavilion / 6 | shared_frame、unsent_letter | [原页](https://www.zjskw.gov.cn/art/2025/10/29/art_1229536556_65693.html) |
| school_origin | 明代开院 | HISTORY | wansong_academy / 0 | unsent_letter | [原页](https://zschina.nanjing.gov.cn/lyzx/202507/t20250702_5598556.html) |
| school_duty | 一院多用 | HISTORY | wansong_academy / 1 | unsent_letter | [K65](https://hznews.hangzhou.com.cn/wghz/content/2021-12/15/content_8119498.htm) |
| school_halls | 门堂殿 | HISTORY | wansong_academy / 2 | unsent_letter | [K66](https://hznews.hangzhou.com.cn/wghz/content/2021-12/15/content_8119498.htm) |
| school_legend | 同窗之说 | LEGEND | wansong_academy / 3 | unsent_letter | [K67](https://hznews.hangzhou.com.cn/wghz/content/2021-12/15/content_8119498.htm)、[K67](https://www.ihchina.cn/Article/Index/detail?id=12188) |
| school_stage | 故事换媒介 | ART | wansong_academy / 4 | unsent_letter | [K68](https://www.ihchina.cn/Article/Index/detail?id=12188) |
| school_teacher | 书院讲学 | HISTORY | wansong_academy / 5 | unsent_letter | [原页](https://zschina.nanjing.gov.cn/lyzx/202507/t20250702_5598556.html) |
| school_retold | 传说再讲 | LOCAL | wansong_academy / 6 | unsent_letter | [原页](https://ori.hangzhou.com.cn/ornews/content/2009-10/08/content_2809152.htm) |
| party_gallery | 展馆的四段时间 | LOCAL | hangzhou_party_history / 0 | print_trace | [原页](https://www.zjsjw.gov.cn/ljdt/hzp/202610/t20261027_7785517.shtml) |
| party_mutual | 工人的互助会 | HISTORY | hangzhou_party_history / 1 | print_trace | [原页](https://www.hzzx.gov.cn/content/2022-07/04/content_8299815.htm) |
| party_press | 办刊人和刊名 | HISTORY | hangzhou_party_history / 2 | print_trace | [原页](https://www.hzzx.gov.cn/content/2022-07/04/content_8299815.htm) |
| party_qian | 从杭州看衙前 | HISTORY | hangzhou_party_history / 3 | print_trace | [原页](https://www.zjda.gov.cn/art/2012/7/26/art_1378535_14726764.html)、[原页](https://www.hzzx.gov.cn/content/2022-07/04/content_8299815.htm) |
| party_youth | 四月的团支部 | HISTORY | hangzhou_party_history / 4 | print_trace | [原页](https://www.zjda.gov.cn/art/2012/7/26/art_1378535_14726764.html)、[原页](https://www.hzzx.gov.cn/content/2022-07/04/content_8299815.htm) |
| party_group | 九月的杭州小组 | HISTORY | hangzhou_party_history / 5 | print_trace | [原页](https://www.hzzx.gov.cn/content/2022-07/04/content_8299815.htm)、[原页](https://www.zjda.gov.cn/art/2012/7/26/art_1378535_14726764.html) |
| party_network | 从杭州向外 | HISTORY | hangzhou_party_history / 6 | print_trace | [原页](https://www.hzzx.gov.cn/content/2022-07/04/content_8299815.htm) |
| party_province | 省级组织 | HISTORY | hangzhou_party_history / 7 | print_trace | [原页](https://www.zjda.gov.cn/art/2012/7/26/art_1378535_14726764.html) |
| party_marker | 旧址和纪念地 | HISTORY | hangzhou_party_history / 8 | print_trace | [原页](https://www.hzzx.gov.cn/zxyw/content/2025-04/07/content_8968192.htm) |
| charter_site | 北山街的工作地点 | HISTORY | constitution_1954 / 0 | draft_margin | [原页](https://www.jyg.gov.cn/ztzl/dsjy/art/2023/art_226de0dc40b444479c3104b3b1026bd6.html) |
| charter_days | 西湖稿 | HISTORY | constitution_1954 / 1 | draft_margin | [原页](https://www.jyg.gov.cn/ztzl/dsjy/art/2023/art_226de0dc40b444479c3104b3b1026bd6.html) |
| charter_preface | 总纲之前 | HISTORY | constitution_1954 / 2 | draft_margin | [原页](https://www.jyg.gov.cn/ztzl/dsjy/art/2023/art_226de0dc40b444479c3104b3b1026bd6.html)、[原页](https://www.xjpcsc.gov.cn/article/60f3bc4191d24268b7349706ad27321a) |
| charter_exchange | 京杭往返 | HISTORY | constitution_1954 / 3 | draft_margin | [原页](https://www.xjpcsc.gov.cn/article/60f3bc4191d24268b7349706ad27321a) |
| charter_move | 一条移入总纲的建议 | HISTORY | constitution_1954 / 4 | draft_margin | [原页](https://www.xjpcsc.gov.cn/article/60f3bc4191d24268b7349706ad27321a) |
| charter_final | 正式文本的第十七条 | HISTORY | constitution_1954 / 5 | draft_margin | [原页](https://www.xjpcsc.gov.cn/article/60f3bc4191d24268b7349706ad27321a) |
| charter_public | 草案公开讨论 | HISTORY | constitution_1954 / 6 | draft_margin | [原页](https://www.xjpcsc.gov.cn/article/60f3bc4191d24268b7349706ad27321a) |
| charter_vote | 九月通过 | HISTORY | constitution_1954 / 7 | draft_margin | [原页](https://www.xjpcsc.gov.cn/article/60f3bc4191d24268b7349706ad27321a)、[原页](https://www.jyg.gov.cn/ztzl/dsjy/art/2023/art_226de0dc40b444479c3104b3b1026bd6.html) |
| charter_ballot | 四种文字的表决票 | HISTORY | constitution_1954 / 8 | draft_margin | [原页](https://www.xjpcsc.gov.cn/article/60f3bc4191d24268b7349706ad27321a) |
