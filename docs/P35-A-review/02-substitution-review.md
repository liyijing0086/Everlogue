# 02-substitution-review

P3.5 V1.0 · c8f9a74 · A 侧建议，未联合签收。原始规则与校验值见[结构化结果](02-substitution-review.json)。

## task_token->task_escort

- **ruleId**　task_token->task_escort
- **taskId**　task_token
- **substituteTaskId**　task_escort
- **factIds**　["read_duanqiao_k4"]
- **condition**　仅限同站核读 duanqiao_k4 的记录，不能代替亲见、许可或选择
- **extraMinutes**　0
- **fromPlace**　duanqiao
- **toPlace**　duanqiao
- **fromEvents**　{"event_token": ["fact_token", "read_duanqiao_k4"]}
- **toEvents**　{"event_escort": ["fact_escort", "read_duanqiao_k4"]}
- **storyId**　bridge_meeting
- **material**　{"materialId": "duanqiao_k4", "placeId": "duanqiao", "title": "金钗识人", "kind": "LEGEND", "text": "《韵味杭州》所录版本用许仙拾得金钗引出与白、青二人的相识。", "observable": "信物描述", "verificationStatus": "VERIFIED", "sourceUrls": ["https://ywhz.hangzhou.com.cn/hzgs/content/content_6219848.htm"], "noteDigest": "0aa016a1e6423be8281ad96bbb45bf5414ec57c1186965874e1c80844f9fe1d6"}
- **themes**　["friendship", "romance"]
- **roles**　["bai_suzhen", "messenger", "painter", "scholar"]
- **trigger**　原方式不可用且另行同意，仍在本站；跳站或明确拒绝同一行为禁用
- **scope**　部分替代
- **editorial**　金钗摘记可共读。问许可不能证明辨出信物，后续只谈读过此版。
- **downgrade**　原证据不可转用，只核共享资料
- **source**　改记目标任务核读；只保留资料级，不升为亲见、选择或许可
- **causal**　仅延续['event_trust']的共享前提
- **consequence**　保留原拒绝和不可逆选择；重新核对['umbrella', 'lake_message']，不补原任务
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　对白仅称读过《金钗识人》。另验记录被询问者答复、对象、可转内容和有效期；不能声称传说中的信物用途

## task_escort->task_token

- **ruleId**　task_escort->task_token
- **taskId**　task_escort
- **substituteTaskId**　task_token
- **factIds**　["read_duanqiao_k4"]
- **condition**　仅限同站核读 duanqiao_k4 的记录，不能代替亲见、许可或选择
- **extraMinutes**　0
- **fromPlace**　duanqiao
- **toPlace**　duanqiao
- **fromEvents**　{"event_escort": ["fact_escort", "read_duanqiao_k4"]}
- **toEvents**　{"event_token": ["fact_token", "read_duanqiao_k4"]}
- **storyId**　bridge_meeting
- **material**　{"materialId": "duanqiao_k4", "placeId": "duanqiao", "title": "金钗识人", "kind": "LEGEND", "text": "《韵味杭州》所录版本用许仙拾得金钗引出与白、青二人的相识。", "observable": "信物描述", "verificationStatus": "VERIFIED", "sourceUrls": ["https://ywhz.hangzhou.com.cn/hzgs/content/content_6219848.htm"], "noteDigest": "0aa016a1e6423be8281ad96bbb45bf5414ec57c1186965874e1c80844f9fe1d6"}
- **themes**　["friendship", "romance"]
- **roles**　["bai_suzhen", "messenger", "painter", "scholar"]
- **trigger**　原方式不可用且另行同意，仍在本站；跳站或明确拒绝同一行为禁用
- **scope**　部分替代
- **editorial**　识别金钗不代表同伴同意披露。无同意仍守密，阻断传书。
- **downgrade**　原证据不可转用，只核共享资料
- **source**　改记目标任务核读；只保留资料级，不升为亲见、选择或许可
- **causal**　仅延续['event_trust']的共享前提
- **consequence**　保留原拒绝和不可逆选择；重新核对['umbrella', 'lake_message']，不补原任务
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　对白仅称读过《金钗识人》。另验金钗引用k4说明相识，伞引用k5说明借还；另验k4才发共享读证；不能声称本次实际获准的转述范围

## task_address->task_rumor

- **ruleId**　task_address->task_rumor
- **taskId**　task_address
- **substituteTaskId**　task_rumor
- **factIds**　["read_qingbo_gate_k5"]
- **condition**　仅限同站核读 qingbo_gate_k5 的记录，不能代替亲见、许可或选择
- **extraMinutes**　0
- **fromPlace**　qingbo_gate
- **toPlace**　qingbo_gate
- **fromEvents**　{"event_address": ["fact_address", "read_qingbo_gate_k5"]}
- **toEvents**　{"event_rumor": ["fact_rumor", "read_qingbo_gate_k5"]}
- **storyId**　between_worlds
- **material**　{"materialId": "qingbo_gate_k5", "placeId": "qingbo_gate", "title": "地址异文", "kind": "ART", "text": "冯梦龙话本写箭桥双茶坊巷口，田汉京剧则让许仙说家在清波门外。", "observable": "不同版本的称呼", "verificationStatus": "VERIFIED", "sourceUrls": ["https://pic.hangzhou.com.cn/hzyx/content/content_9017164.html"], "noteDigest": "f8ba8f07b473a31189ed1e124ab23a8d573338935a689c7e619bd2413e0cad52"}
- **themes**　["romance"]
- **roles**　["bai_suzhen", "messenger", "painter", "scholar"]
- **trigger**　原方式不可用且另行同意，仍在本站；跳站或明确拒绝同一行为禁用
- **scope**　部分替代
- **editorial**　追问出处不等于完成两版地址匹配。许仙只能称询过来源。
- **downgrade**　原证据不可转用，只核共享资料
- **source**　改记目标任务核读；只保留资料级，不升为亲见、选择或许可
- **causal**　仅延续['event_version']的共享前提
- **consequence**　保留原拒绝和不可逆选择；重新核对[]，不补原任务
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　对白仅称读过《地址异文》。另验记录实际答复来源或明确拒答，核读地址单列；不能声称版本与收信人的对应

## task_rumor->task_address

- **ruleId**　task_rumor->task_address
- **taskId**　task_rumor
- **substituteTaskId**　task_address
- **factIds**　["read_qingbo_gate_k5"]
- **condition**　仅限同站核读 qingbo_gate_k5 的记录，不能代替亲见、许可或选择
- **extraMinutes**　0
- **fromPlace**　qingbo_gate
- **toPlace**　qingbo_gate
- **fromEvents**　{"event_rumor": ["fact_rumor", "read_qingbo_gate_k5"]}
- **toEvents**　{"event_address": ["fact_address", "read_qingbo_gate_k5"]}
- **storyId**　between_worlds
- **material**　{"materialId": "qingbo_gate_k5", "placeId": "qingbo_gate", "title": "地址异文", "kind": "ART", "text": "冯梦龙话本写箭桥双茶坊巷口，田汉京剧则让许仙说家在清波门外。", "observable": "不同版本的称呼", "verificationStatus": "VERIFIED", "sourceUrls": ["https://pic.hangzhou.com.cn/hzyx/content/content_9017164.html"], "noteDigest": "f8ba8f07b473a31189ed1e124ab23a8d573338935a689c7e619bd2413e0cad52"}
- **themes**　["romance"]
- **roles**　["bai_suzhen", "messenger", "painter", "scholar"]
- **trigger**　原方式不可用且另行同意，仍在本站；跳站或明确拒绝同一行为禁用
- **scope**　部分替代
- **editorial**　核读地址不能证明本人或旁人作过陈述，消息出处仍待问。
- **downgrade**　原证据不可转用，只核共享资料
- **source**　改记目标任务核读；只保留资料级，不升为亲见、选择或许可
- **causal**　仅延续['event_version']的共享前提
- **consequence**　保留原拒绝和不可逆选择；重新核对[]，不补原任务
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　对白仅称读过《地址异文》。另验分列话本箭桥与京剧清波门外及各自所指；不能声称对话中实际给出的来源或拒答

## task_peer->task_page

- **ruleId**　task_peer->task_page
- **taskId**　task_peer
- **substituteTaskId**　task_page
- **factIds**　["read_wansong_academy_k3"]
- **condition**　仅限同站核读 wansong_academy_k3 的记录，不能代替亲见、许可或选择
- **extraMinutes**　0
- **fromPlace**　wansong_academy
- **toPlace**　wansong_academy
- **fromEvents**　{"event_peer": ["fact_peer", "read_wansong_academy_k3"]}
- **toEvents**　{"event_page": ["fact_page", "read_wansong_academy_k3"]}
- **storyId**　classmates
- **material**　{"materialId": "wansong_academy_k3", "placeId": "wansong_academy", "title": "三载同窗", "kind": "LEGEND", "text": "地方传说把梁祝三年同窗寄托在万松书院，不能当作真实学籍。", "observable": "传说说明", "verificationStatus": "VERIFIED", "sourceUrls": ["https://ori.hangzhou.com.cn/ornews/content/2021-02/09/content_7909636.htm"], "noteDigest": "9bf77ce0b5d97d0e75c0e2b0831002ad84414bbe92dc4c31748675c68cd20d86"}
- **themes**　["friendship", "romance"]
- **roles**　["messenger", "painter", "scholar"]
- **trigger**　原方式不可用且另行同意，仍在本站；跳站或明确拒绝同一行为禁用
- **scope**　部分替代
- **editorial**　区分改编和传说不产生双向理解，重识与共鸣另验。
- **downgrade**　原证据不可转用，只核共享资料
- **source**　改记目标任务核读；只保留资料级，不升为亲见、选择或许可
- **causal**　仅延续['event_mark']的共享前提
- **consequence**　保留原拒绝和不可逆选择；重新核对['resonance', 'meet_again']，不补原任务
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　对白仅称读过《三载同窗》。另验标明传说与改编两类并指出缺少的证明；不能声称双方明确表达的理解

## task_page->task_peer

- **ruleId**　task_page->task_peer
- **taskId**　task_page
- **substituteTaskId**　task_peer
- **factIds**　["read_wansong_academy_k3"]
- **condition**　仅限同站核读 wansong_academy_k3 的记录，不能代替亲见、许可或选择
- **extraMinutes**　0
- **fromPlace**　wansong_academy
- **toPlace**　wansong_academy
- **fromEvents**　{"event_page": ["fact_page", "read_wansong_academy_k3"]}
- **toEvents**　{"event_peer": ["fact_peer", "read_wansong_academy_k3"]}
- **storyId**　classmates
- **material**　{"materialId": "wansong_academy_k3", "placeId": "wansong_academy", "title": "三载同窗", "kind": "LEGEND", "text": "地方传说把梁祝三年同窗寄托在万松书院，不能当作真实学籍。", "observable": "传说说明", "verificationStatus": "VERIFIED", "sourceUrls": ["https://ori.hangzhou.com.cn/ornews/content/2021-02/09/content_7909636.htm"], "noteDigest": "9bf77ce0b5d97d0e75c0e2b0831002ad84414bbe92dc4c31748675c68cd20d86"}
- **themes**　["friendship", "romance"]
- **roles**　["messenger", "painter", "scholar"]
- **trigger**　原方式不可用且另行同意，仍在本站；跳站或明确拒绝同一行为禁用
- **scope**　部分替代
- **editorial**　交流求学观点不能代补作品分类或史料缺页，联合核读同窗传说即可。
- **downgrade**　原证据不可转用，只核共享资料
- **source**　改记目标任务核读；只保留资料级，不升为亲见、选择或许可
- **causal**　仅延续['event_mark']的共享前提
- **consequence**　保留原拒绝和不可逆选择；重新核对['resonance', 'meet_again']，不补原任务
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　对白仅称读过《三载同窗》。另验双方各表达求学或陪伴理由并确认共同点；不能声称证据类别和缺口

## task_hint->task_say_it

- **ruleId**　task_hint->task_say_it
- **taskId**　task_hint
- **substituteTaskId**　task_say_it
- **factIds**　["read_long_bridge_k2"]
- **condition**　仅限同站核读 long_bridge_k2 的记录，不能代替亲见、许可或选择
- **extraMinutes**　0
- **fromPlace**　long_bridge
- **toPlace**　long_bridge
- **fromEvents**　{"event_hint": ["fact_hint", "read_long_bridge_k2"]}
- **toEvents**　{"event_say_it": ["fact_say_it", "read_long_bridge_k2"]}
- **storyId**　farewell
- **material**　{"materialId": "long_bridge_k2", "placeId": "long_bridge", "title": "送别场景", "kind": "LEGEND", "text": "杭州把长桥与梁祝十八相送联系起来，属于地方叙事。", "observable": "岸路延伸", "verificationStatus": "VERIFIED", "sourceUrls": ["https://www.hzzx.gov.cn/cshz/content/2026-06/04/content_9234096.htm"], "noteDigest": "716f7ecf3234f6931934dbc32ff6a5daaa0b3f04b0e2d904699e67dfbf45ab1e"}
- **themes**　["friendship", "romance"]
- **roles**　["messenger", "painter", "scholar"]
- **trigger**　原方式不可用且另行同意，仍在本站；跳站或明确拒绝同一行为禁用
- **scope**　部分替代
- **editorial**　送行人解释不能代游客作释义选择，仍需明确个人取舍。
- **downgrade**　原证据不可转用，只核共享资料
- **source**　改记目标任务核读；只保留资料级，不升为亲见、选择或许可
- **causal**　仅延续[]的共享前提
- **consequence**　保留原拒绝和不可逆选择；重新核对['part_friends', 'brief_love']，不补原任务
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　对白仅称读过《送别场景》。另验记录送行人实际解释或保留比喻的回应；不能声称对比喻的个人解释

## task_say_it->task_hint

- **ruleId**　task_say_it->task_hint
- **taskId**　task_say_it
- **substituteTaskId**　task_hint
- **factIds**　["read_long_bridge_k2"]
- **condition**　仅限同站核读 long_bridge_k2 的记录，不能代替亲见、许可或选择
- **extraMinutes**　0
- **fromPlace**　long_bridge
- **toPlace**　long_bridge
- **fromEvents**　{"event_say_it": ["fact_say_it", "read_long_bridge_k2"]}
- **toEvents**　{"event_hint": ["fact_hint", "read_long_bridge_k2"]}
- **storyId**　farewell
- **material**　{"materialId": "long_bridge_k2", "placeId": "long_bridge", "title": "送别场景", "kind": "LEGEND", "text": "杭州把长桥与梁祝十八相送联系起来，属于地方叙事。", "observable": "岸路延伸", "verificationStatus": "VERIFIED", "sourceUrls": ["https://www.hzzx.gov.cn/cshz/content/2026-06/04/content_9234096.htm"], "noteDigest": "716f7ecf3234f6931934dbc32ff6a5daaa0b3f04b0e2d904699e67dfbf45ab1e"}
- **themes**　["friendship", "romance"]
- **roles**　["messenger", "painter", "scholar"]
- **trigger**　原方式不可用且另行同意，仍在本站；跳站或明确拒绝同一行为禁用
- **scope**　部分替代
- **editorial**　游客理解送别不能冒充送行人答复，不据此宣告告别或表白。
- **downgrade**　原证据不可转用，只核共享资料
- **source**　改记目标任务核读；只保留资料级，不升为亲见、选择或许可
- **causal**　仅延续[]的共享前提
- **consequence**　保留原拒绝和不可逆选择；重新核对['part_friends', 'brief_love']，不补原任务
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　对白仅称读过《送别场景》。另验选惜别、犹豫或未知并给出相送细节；不能声称被明确解释的部分

## task_weather->task_poem

- **ruleId**　task_weather->task_poem
- **taskId**　task_weather
- **substituteTaskId**　task_poem
- **factIds**　["read_sudi_k2"]
- **condition**　仅限同站核读 sudi_k2 的记录，不能代替亲见、许可或选择
- **extraMinutes**　0
- **fromPlace**　sudi
- **toPlace**　sudi
- **fromEvents**　{"event_weather": ["fact_weather", "read_sudi_k2"]}
- **toEvents**　{"event_poem": ["fact_poem", "read_sudi_k2"]}
- **storyId**　lake_friends
- **material**　{"materialId": "sudi_k2", "placeId": "sudi", "title": "晴雨皆宜", "kind": "ART", "text": "《饮湖上初晴后雨》把西湖比作西子，晴与雨各有意味。", "observable": "天色", "verificationStatus": "VERIFIED", "sourceUrls": ["https://hznews.hangzhou.com.cn/wghz/content/2020-11/16/content_7854443.html"], "noteDigest": "dd56c8e1ddeee4999b49971b11a741345f60bc6b31f93c178c2c4e0293ff95bd"}
- **themes**　["friendship"]
- **roles**　["messenger", "painter", "scholar", "su_shi"]
- **trigger**　原方式不可用且另行同意，仍在本站；跳站或明确拒绝同一行为禁用
- **scope**　部分替代
- **editorial**　新诗不是古诗天气比较的证据，只能核读晴雨一篇。
- **downgrade**　原证据不可转用，只核共享资料
- **source**　改记目标任务核读；只保留资料级，不升为亲见、选择或许可
- **causal**　仅延续[]的共享前提
- **consequence**　保留原拒绝和不可逆选择；重新核对['blank_invite']，不补原任务
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　对白仅称读过《晴雨皆宜》。另验本人原创短句标记友人或未来读者；不能声称一项有出处的诗意

## task_poem->task_weather

- **ruleId**　task_poem->task_weather
- **taskId**　task_poem
- **substituteTaskId**　task_weather
- **factIds**　["read_sudi_k2"]
- **condition**　仅限同站核读 sudi_k2 的记录，不能代替亲见、许可或选择
- **extraMinutes**　0
- **fromPlace**　sudi
- **toPlace**　sudi
- **fromEvents**　{"event_poem": ["fact_poem", "read_sudi_k2"]}
- **toEvents**　{"event_weather": ["fact_weather", "read_sudi_k2"]}
- **storyId**　lake_friends
- **material**　{"materialId": "sudi_k2", "placeId": "sudi", "title": "晴雨皆宜", "kind": "ART", "text": "《饮湖上初晴后雨》把西湖比作西子，晴与雨各有意味。", "observable": "天色", "verificationStatus": "VERIFIED", "sourceUrls": ["https://hznews.hangzhou.com.cn/wghz/content/2020-11/16/content_7854443.html"], "noteDigest": "dd56c8e1ddeee4999b49971b11a741345f60bc6b31f93c178c2c4e0293ff95bd"}
- **themes**　["friendship"]
- **roles**　["messenger", "painter", "scholar", "su_shi"]
- **trigger**　原方式不可用且另行同意，仍在本站；跳站或明确拒绝同一行为禁用
- **scope**　部分替代
- **editorial**　读诗不产生游客原创、赠予或待复，不能解锁 blank_invite。
- **downgrade**　原证据不可转用，只核共享资料
- **source**　改记目标任务核读；只保留资料级，不升为亲见、选择或许可
- **causal**　仅延续[]的共享前提
- **consequence**　保留原拒绝和不可逆选择；重新核对['blank_invite']，不补原任务
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　对白仅称读过《晴雨皆宜》。另验两首诗各对应天气或访友依据；不能声称原创文字和目标读者

## task_listen->task_visit

- **ruleId**　task_listen->task_visit
- **taskId**　task_listen
- **substituteTaskId**　task_visit
- **factIds**　["read_crane_pavilion_k4"]
- **condition**　仅限同站核读 crane_pavilion_k4 的记录，不能代替亲见、许可或选择
- **extraMinutes**　0
- **fromPlace**　crane_pavilion
- **toPlace**　crane_pavilion
- **fromEvents**　{"event_listen": ["fact_listen", "read_crane_pavilion_k4"]}
- **toEvents**　{"event_visit": ["fact_visit", "read_crane_pavilion_k4"]}
- **storyId**　seek_hermit
- **material**　{"materialId": "crane_pavilion_k4", "placeId": "crane_pavilion", "title": "以鹤传讯", "kind": "LEGEND", "text": "逸闻说林逋外出时有客来访，童子便放鹤通知他归来。", "observable": "亭名", "verificationStatus": "VERIFIED", "sourceUrls": ["https://www.zjskw.gov.cn/art/2025/10/29/art_1229536556_65693.html"], "noteDigest": "5a6a2672568e0233c6e17a91d4e093d6bb27e0a9f7e291ba2ae8ff62e09221ec"}
- **themes**　["friendship"]
- **roles**　["messenger", "painter", "scholar"]
- **trigger**　原方式不可用且另行同意，仍在本站；跳站或明确拒绝同一行为禁用
- **scope**　部分替代
- **editorial**　读传鹤逸闻后决定静候，不能声称现场听见鹤鸣。
- **downgrade**　原证据不可转用，只核共享资料
- **source**　改记目标任务核读；只保留资料级，不升为亲见、选择或许可
- **causal**　仅延续[]的共享前提
- **consequence**　保留原拒绝和不可逆选择；重新核对[]，不补原任务
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　对白仅称读过《以鹤传讯》。另验读放鹤逸闻后确认留字、静候或不打扰；不能声称听感或不可分辨

## task_visit->task_listen

- **ruleId**　task_visit->task_listen
- **taskId**　task_visit
- **substituteTaskId**　task_listen
- **factIds**　["read_crane_pavilion_k4"]
- **condition**　仅限同站核读 crane_pavilion_k4 的记录，不能代替亲见、许可或选择
- **extraMinutes**　0
- **fromPlace**　crane_pavilion
- **toPlace**　crane_pavilion
- **fromEvents**　{"event_visit": ["fact_visit", "read_crane_pavilion_k4"]}
- **toEvents**　{"event_listen": ["fact_listen", "read_crane_pavilion_k4"]}
- **storyId**　seek_hermit
- **material**　{"materialId": "crane_pavilion_k4", "placeId": "crane_pavilion", "title": "以鹤传讯", "kind": "LEGEND", "text": "逸闻说林逋外出时有客来访，童子便放鹤通知他归来。", "observable": "亭名", "verificationStatus": "VERIFIED", "sourceUrls": ["https://www.zjskw.gov.cn/art/2025/10/29/art_1229536556_65693.html"], "noteDigest": "5a6a2672568e0233c6e17a91d4e093d6bb27e0a9f7e291ba2ae8ff62e09221ec"}
- **themes**　["friendship"]
- **roles**　["messenger", "painter", "scholar"]
- **trigger**　原方式不可用且另行同意，仍在本站；跳站或明确拒绝同一行为禁用
- **scope**　部分替代
- **editorial**　听感不能替游客决定留字或不扰，逸闻与声音分别核验。
- **downgrade**　原证据不可转用，只核共享资料
- **source**　改记目标任务核读；只保留资料级，不升为亲见、选择或许可
- **causal**　仅延续[]的共享前提
- **consequence**　保留原拒绝和不可逆选择；重新核对[]，不补原任务
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　对白仅称读过《以鹤传讯》。另验记录当下听感或不可辨，另验鹤讯资料；不能声称访客的处置

## task_wall->task_attribution

- **ruleId**　task_wall->task_attribution
- **taskId**　task_wall
- **substituteTaskId**　task_attribution
- **factIds**　["read_yue_temple_k5"]
- **condition**　仅限同站核读 yue_temple_k5 的记录，不能代替亲见、许可或选择
- **extraMinutes**　0
- **fromPlace**　yue_temple
- **toPlace**　yue_temple
- **fromEvents**　{"event_wall": ["fact_wall", "read_yue_temple_k5"]}
- **toEvents**　{"event_attribution": ["fact_attribution", "read_yue_temple_k5"]}
- **storyId**　loyalty
- **material**　{"materialId": "yue_temple_k5", "placeId": "yue_temple", "title": "尽忠与精忠", "kind": "ART", "text": "资料引《宋史·何铸传》所记背字为尽忠报国，另述宋高宗手书精忠岳飞，二者应分读。", "observable": "首字差别", "verificationStatus": "VERIFIED", "sourceUrls": ["https://www.hzzx.gov.cn/cshz/content/2023-01/18/content_8451455_0.htm"], "noteDigest": "08d533604a184db48c9d806b810eccadd0e7d9dbacb7035d8b5c11d878a86298"}
- **themes**　["patriotism"]
- **roles**　["messenger", "painter", "scholar", "yue_fei"]
- **trigger**　原方式不可用且另行同意，仍在本站；跳站或明确拒绝同一行为禁用
- **scope**　部分替代
- **editorial**　判定题写类别不等于逐字比较尽与精，不声称登临照壁。
- **downgrade**　原证据不可转用，只核共享资料
- **source**　改记目标任务核读；只保留资料级，不升为亲见、选择或许可
- **causal**　仅延续['event_resolve']的共享前提
- **consequence**　保留原拒绝和不可逆选择；重新核对['pure_heart']，不补原任务
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　对白仅称读过《尽忠与精忠》。另验来源选项绑定当前文字与出处；不能声称字样对应的证据层

## task_attribution->task_wall

- **ruleId**　task_attribution->task_wall
- **taskId**　task_attribution
- **substituteTaskId**　task_wall
- **factIds**　["read_yue_temple_k5"]
- **condition**　仅限同站核读 yue_temple_k5 的记录，不能代替亲见、许可或选择
- **extraMinutes**　0
- **fromPlace**　yue_temple
- **toPlace**　yue_temple
- **fromEvents**　{"event_attribution": ["fact_attribution", "read_yue_temple_k5"]}
- **toEvents**　{"event_wall": ["fact_wall", "read_yue_temple_k5"]}
- **storyId**　loyalty
- **material**　{"materialId": "yue_temple_k5", "placeId": "yue_temple", "title": "尽忠与精忠", "kind": "ART", "text": "资料引《宋史·何铸传》所记背字为尽忠报国，另述宋高宗手书精忠岳飞，二者应分读。", "observable": "首字差别", "verificationStatus": "VERIFIED", "sourceUrls": ["https://www.hzzx.gov.cn/cshz/content/2023-01/18/content_8451455_0.htm"], "noteDigest": "08d533604a184db48c9d806b810eccadd0e7d9dbacb7035d8b5c11d878a86298"}
- **themes**　["patriotism"]
- **roles**　["messenger", "painter", "scholar", "yue_fei"]
- **trigger**　原方式不可用且另行同意，仍在本站；跳站或明确拒绝同一行为禁用
- **scope**　部分替代
- **editorial**　区分字样不能自动判定本句出处，pure_heart 仍需史料层次确认。
- **downgrade**　原证据不可转用，只核共享资料
- **source**　改记目标任务核读；只保留资料级，不升为亲见、选择或许可
- **causal**　仅延续['event_resolve']的共享前提
- **consequence**　保留原拒绝和不可逆选择；重新核对['pure_heart']，不补原任务
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　对白仅称读过《尽忠与精忠》。另验对照背字尽忠与手书精忠，分列来源；不能声称已核来源类型

## task_lime->task_hand

- **ruleId**　task_lime->task_hand
- **taskId**　task_lime
- **substituteTaskId**　task_hand
- **factIds**　["read_yu_shrine_k3"]
- **condition**　仅限同站核读 yu_shrine_k3 的记录，不能代替亲见、许可或选择
- **extraMinutes**　0
- **fromPlace**　yu_shrine
- **toPlace**　yu_shrine
- **fromEvents**　{"event_lime": ["fact_lime", "read_yu_shrine_k3"]}
- **toEvents**　{"event_hand": ["fact_hand", "read_yu_shrine_k3"]}
- **storyId**　clear_conscience
- **material**　{"materialId": "yu_shrine_k3", "placeId": "yu_shrine", "title": "石灰寄志", "kind": "ART", "text": "《石灰吟》通过石灰表达清白之志，祠内介绍也以石灰造型呼应。", "observable": "诗与物", "verificationStatus": "VERIFIED", "sourceUrls": ["https://www.hzzx.gov.cn/hzzx/content/2010-10/26/content_5140517.htm"], "noteDigest": "21801ec2a3c5e2ac1593f802249edc12b6daad27ed370458940bd2268eeb40b6"}
- **themes**　["patriotism"]
- **roles**　["messenger", "painter", "scholar"]
- **trigger**　原方式不可用且另行同意，仍在本站；跳站或明确拒绝同一行为禁用
- **scope**　部分替代
- **editorial**　署名判断不能代替清白比喻理解。单向核读，不创建反向规则。
- **downgrade**　原证据不可转用，只核共享资料
- **source**　改记目标任务核读；只保留资料级，不升为亲见、选择或许可
- **causal**　仅延续['event_inherit']的共享前提
- **consequence**　保留原拒绝和不可逆选择；重新核对['carry_forward']，不补原任务
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　对白仅称读过《石灰寄志》。另验依资料选诗作者、后书者或无法确认；不能声称自述的比喻理解
