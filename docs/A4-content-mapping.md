# A4 内容映射逐项审查

由 python -m backend.agents.a4_mapping 生成。MISSING 表示 B 表没有对应记录。角色来自主题、故事和任务的交集。完整路径及 B 校验原文见同名 JSON。

## A 侧引用与可达性异常
- 未发现异常

缺少来源链接的条目 无

## 方言自带来源，未收录在 sources.json（现有规则允许）

方言|链接
---|---
hz_chat|https://mdaily.hangzhou.com.cn/hzrb/2026/02/13/article_detail_1_20260213A088.html
hz_close|https://hznews.hangzhou.com.cn/shehui/content/2018-07/20/content_7038944_0.htm
hz_leisure|https://hznews.hangzhou.com.cn/shehui/content/2018-07/20/content_7038944_2.htm
hz_praise|https://hznews.hangzhou.com.cn/shehui/content/2018-07/20/content_7038944_2.htm
hz_early|https://mdaily.hangzhou.com.cn/hzrb/2026/02/13/article_detail_1_20260213A088.html
hz_first|https://hznews.hangzhou.com.cn/shehui/content/2018-07/20/content_7038944_2.htm
hz_impressed|https://www.hzzx.gov.cn/cshz/content/2024-08/20/content_8775967.htm
hz_petals|https://www.hzzx.gov.cn/cshz/content/2024-08/20/content_8775967.htm

## 候选验收 · romance / scholar / bridge_meeting（仅查引用）

地点|NPC|事件|任务|内容匹配
---|---|---|---|---
duanqiao|xiao_qing|event_token|task_token|True
qingbo_gate|xu_xian|event_trust|task_trust|True
leifeng_pagoda|bai_suzhen|event_wish|task_wish|True

## stations.json → places.json

驻点|NPC|坐标|B 状态
---|---|---|---
duanqiao|xiao_qing|PENDING|MISSING
qingbo_gate|xu_xian|PENDING|MISSING
leifeng_pagoda|bai_suzhen|PENDING|MISSING
wansong_academy|liang_shanbo|PENDING|MISSING
long_bridge|zhu_yingtai|PENDING|MISSING
sudi|su_shi|PENDING|MISSING
crane_pavilion|lin_bu|PENDING|MISSING
yue_temple|yue_fei|PENDING|MISSING
yu_shrine|yu_qian|PENDING|MISSING
qiu_jin_tomb|qiu_jin|PENDING|MISSING

## 任务与 taskLinks.json

任务|文件|类型|内容状态|判定|B 状态|可执行|缺少模板字段
---|---|---|---|---|---|---|---
task_silhouette|tasks.json|PHOTO|PUBLIC_TEMPLATE|AWAITING_B|invalid|False|
task_reflection|tasks.json|PHOTO|PUBLIC_TEMPLATE|AWAITING_B|invalid|False|
task_lake_frame|tasks.json|PHOTO|PUBLIC_TEMPLATE|AWAITING_B|invalid|False|
task_span|interactions.json|OBSERVE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_token|interactions.json|CLUE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_escort|interactions.json|DIALOGUE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_guard|interactions.json|CHOICE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_gate|interactions.json|CLUE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_address|interactions.json|READ|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_rumor|interactions.json|DIALOGUE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_trust|interactions.json|DIALECT_TEXT|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_brick|interactions.json|READ|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_version|interactions.json|CHOICE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_wish|interactions.json|WRITE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_inscription|interactions.json|OBSERVE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_peer|interactions.json|DIALOGUE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_page|interactions.json|CLUE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_mark|interactions.json|WRITE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_hint|interactions.json|CHOICE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_say_it|interactions.json|DIALOGUE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_butterfly|interactions.json|WRITE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_weather|interactions.json|READ|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_channel|interactions.json|OBSERVE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_poem|interactions.json|WRITE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_branch|interactions.json|OBSERVE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_listen|interactions.json|LISTEN|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_visit|interactions.json|CHOICE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_scroll|interactions.json|WRITE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_wall|interactions.json|READ|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_chronicle|interactions.json|CLUE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_attribution|interactions.json|CHOICE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_resolve|interactions.json|WRITE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_lime|interactions.json|READ|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_defense|interactions.json|CLUE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_hand|interactions.json|CHOICE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_inherit|interactions.json|WRITE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_byline|interactions.json|READ|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_years|interactions.json|CLUE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_friend|interactions.json|CHOICE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds
task_reader|interactions.json|WRITE|CONTENT_ONLY|AWAITING_B|MISSING|False|completion, resultType, estimatedMinutes, allowedTagIds, allowedPhraseIds

## events.json → stories.json.events

事件|故事|地点|任务|可用身份并集|内容状态|B 状态|缺失机器字段
---|---|---|---|---|---|---|---
event_span|bridge_meeting, green_white|duanqiao|task_span|bai_suzhen, messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_token|bridge_meeting|duanqiao|task_token|bai_suzhen, messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_escort|green_white, bridge_meeting|duanqiao|task_escort|bai_suzhen, messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_guard|green_white|duanqiao|task_guard|bai_suzhen, messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_gate|bridge_meeting, between_worlds|qingbo_gate|task_gate|bai_suzhen, messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_address|between_worlds, bridge_meeting|qingbo_gate|task_address|bai_suzhen, messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_rumor|between_worlds|qingbo_gate|task_rumor|bai_suzhen, messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_trust|bridge_meeting, between_worlds|qingbo_gate|task_trust|bai_suzhen, messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_silhouette|sunset_vow, green_white|leifeng_pagoda|task_silhouette|bai_suzhen, messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_brick|sunset_vow, between_worlds|leifeng_pagoda|task_brick|bai_suzhen, messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_version|between_worlds, sunset_vow|leifeng_pagoda|task_version|bai_suzhen, messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_wish|green_white, sunset_vow, bridge_meeting|leifeng_pagoda|task_wish|bai_suzhen, messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_inscription|classmates|wansong_academy|task_inscription|messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_peer|classmates, farewell|wansong_academy|task_peer|messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_page|classmates, butterfly|wansong_academy|task_page|messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_mark|classmates, farewell|wansong_academy|task_mark|messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_hint|farewell, classmates|long_bridge|task_hint|messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_reflection|farewell, butterfly|long_bridge|task_reflection|messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_say_it|farewell|long_bridge|task_say_it|messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_butterfly|butterfly, farewell|long_bridge|task_butterfly|messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_weather|lake_friends, across_scroll|sudi|task_weather|messenger, painter, scholar, su_shi|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_lake_frame|lake_friends, dredge_lake|sudi|task_lake_frame|messenger, painter, scholar, su_shi|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_channel|dredge_lake, witness_hills|sudi|task_channel|messenger, painter, scholar, su_shi, yue_fei|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_poem|lake_friends, across_scroll, dredge_lake|sudi|task_poem|messenger, painter, scholar, su_shi|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_branch|seek_hermit, across_scroll|crane_pavilion|task_branch|messenger, painter, scholar, su_shi|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_listen|seek_hermit|crane_pavilion|task_listen|messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_visit|seek_hermit, across_scroll|crane_pavilion|task_visit|messenger, painter, scholar, su_shi|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_scroll|across_scroll, seek_hermit|crane_pavilion|task_scroll|messenger, painter, scholar, su_shi|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_wall|loyalty, witness_hills|yue_temple|task_wall|messenger, painter, scholar, su_shi, yue_fei|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_chronicle|loyalty|yue_temple|task_chronicle|messenger, painter, scholar, yue_fei|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_attribution|loyalty, witness_hills|yue_temple|task_attribution|messenger, painter, scholar, su_shi, yue_fei|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_resolve|loyalty, witness_hills|yue_temple|task_resolve|messenger, painter, scholar, su_shi, yue_fei|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_lime|clear_conscience|yu_shrine|task_lime|messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_defense|clear_conscience, witness_hills|yu_shrine|task_defense|messenger, painter, scholar, su_shi, yue_fei|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_hand|clear_conscience, witness_hills|yu_shrine|task_hand|messenger, painter, scholar, su_shi, yue_fei|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_inherit|clear_conscience|yu_shrine|task_inherit|messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_byline|mirror_lake|qiu_jin_tomb|task_byline|messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_years|mirror_lake, witness_hills|qiu_jin_tomb|task_years|messenger, painter, scholar, su_shi, yue_fei|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_friend|mirror_lake, witness_hills|qiu_jin_tomb|task_friend|messenger, painter, scholar, su_shi, yue_fei|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_reader|mirror_lake, witness_hills|qiu_jin_tomb|task_reader|messenger, painter, scholar, su_shi, yue_fei|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_bridge|bridge_meeting, green_white|duanqiao|task_token, task_escort|bai_suzhen, messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_medicine|between_worlds|qingbo_gate|task_address, task_rumor|bai_suzhen, messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_school|classmates, farewell|wansong_academy|task_page, task_peer|messenger, painter, scholar|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_shore|lake_friends, dredge_lake|sudi|task_lake_frame, task_poem|messenger, painter, scholar, su_shi|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds
event_memory|mirror_lake, witness_hills|qiu_jin_tomb|task_friend, task_reader|messenger, painter, scholar, su_shi, yue_fei|AWAITING_B|MISSING|eventId, excludesEventIds, placeIds, producesFactIds, requiresAny, roleIds, taskIds

## endings.json → stories.json.endingRules

结局|主题|故事|B 状态
---|---|---|---
resonance|friendship|bridge_meeting, green_white, classmates, farewell, lake_friends, seek_hermit, across_scroll, dredge_lake, mirror_lake|MISSING
meet_again|friendship|classmates, lake_friends|MISSING
part_friends|friendship|green_white, classmates, farewell, lake_friends, seek_hermit, dredge_lake, mirror_lake|MISSING
blank_invite|friendship|bridge_meeting, green_white, classmates, farewell, lake_friends, seek_hermit, across_scroll, mirror_lake|MISSING
umbrella|romance|bridge_meeting|MISSING
lake_message|romance|bridge_meeting, green_white, between_worlds, sunset_vow, classmates, farewell, butterfly|MISSING
brief_love|romance|bridge_meeting, green_white, between_worlds, sunset_vow, classmates, farewell, butterfly|MISSING
held_letter|romance|green_white, between_worlds, sunset_vow, farewell, butterfly|MISSING
public_good|patriotism|across_scroll, dredge_lake, loyalty, clear_conscience, witness_hills|MISSING
pure_heart|patriotism|dredge_lake, loyalty, clear_conscience, mirror_lake, witness_hills|MISSING
carry_forward|patriotism|across_scroll, loyalty, clear_conscience, mirror_lake, witness_hills|MISSING
evidence|patriotism|across_scroll, dredge_lake, loyalty, clear_conscience, mirror_lake, witness_hills|MISSING

## 发布检查与交接

A 核对内容、来源及任务语义，B 补正式地点、任务组件、事实与结局条件。详见 A4-integration.md。
- assets.json home_west_lake [0].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json role_west_lake [1].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json home_arc [2].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json home_boat [3].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json home_book [4].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json home_button [5].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json home_button_pressed [6].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json home_diamond [7].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json home_down [8].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json home_location [9].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json home_seal [10].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json home_sound_off [11].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json home_sound_on [12].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json home_tagline [13].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json home_title [14].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json home_wordmark [15].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json role_back [16].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json role_brush_ring [17].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json role_next [18].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json role_prev [19].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json role_selected [20].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json role_stamp [21].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json role_embroiderer [22].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json avatar_embroiderer [23].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json name_embroiderer [24].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json role_florist [25].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json avatar_florist [26].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json name_florist [27].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json role_painter [28].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json avatar_painter [29].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json name_painter [30].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json role_traveler [31].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json avatar_traveler [32].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json name_traveler [33].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json mandarin_greeting [34].usage DEBUG_ONLY，发布使用前核权，调试素材不得发布
- assets.json mandarin_farewell [35].usage DEBUG_ONLY，发布使用前核权，调试素材不得发布
- assets.json demo_dialect_tone [36].usage DEBUG_ONLY，发布使用前核权，调试素材不得发布
- assets.json west_lake_boat [37].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json bg_theme_lake [38].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json bg_role_lake [39].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json theme_lake_header [40].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json ic_next_step [41].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json ic_parasol [42].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json ic_swap_theme [43].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json theme_checked [44].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json theme_outline [45].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json portrait_bai [46].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json avatar_bai [47].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json name_bai [48].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json portrait_qing [49].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json avatar_qing [50].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json name_qing [51].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json portrait_xu [52].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json avatar_xu [53].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json name_xu [54].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json cover_romance [55].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json title_romance [56].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json cover_friendship [57].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json title_friendship [58].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json cover_heritage [59].usage LOCAL，发布使用前核权，调试素材不得发布
- assets.json title_heritage [60].usage LOCAL，发布使用前核权，调试素材不得发布
- tasks.json task_silhouette [0].placeIds places 引用不存在或无效：leifeng_pagoda，修正 ID 或补齐目标记录
- tasks.json task_reflection [1].placeIds places 引用不存在或无效：long_bridge，修正 ID 或补齐目标记录
- tasks.json task_lake_frame [2].placeIds places 引用不存在或无效：sudi，修正 ID 或补齐目标记录
- places.json - places 目标 6，可用 0，补齐或核验 6 项
- places.json - cultureNotes 目标 60，可用 0，补齐或核验 60 项
- tasks.json - tasks 目标 40，可用 0，补齐或核验 40 项
- stories.json - facts 目标 30，可用 0，补齐或核验 30 项
- stories.json - events 目标 40，可用 0，补齐或核验 40 项
- tasks.json - substitutions 目标 15，可用 0，补齐或核验 15 项
- stories.json - endingRules 目标 12，可用 0，补齐或核验 12 项
- places.json - walkEdges 目标 30，可用 0，补齐或核验 30 项
