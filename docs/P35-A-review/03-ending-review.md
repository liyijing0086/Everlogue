# 03-ending-review

P3.5 V1.0 · c8f9a74 · A 侧建议，未联合签收。原始规则与校验值见[结构化结果](03-ending-review.json)。

## umbrella

- **endingId**　umbrella
- **displayName**　伞下相逢
- **themeId**　romance
- **emotion**　心动
- **conditionMeaning**　确有伞与当面相助，双方愿意停留
- **preserve**　保留谁先相助
- **forbid**　无伞或仅转述不触发
- **guidance**　只用本趟确认的伞下细节
- **rule**　{"endingId": "umbrella", "storyId": "bridge_meeting", "requiresAny": [["fact_span", "fact_bridge"]], "requiredConfirmations": ["umbrella_present", "helped_in_person", "both_stay"]}
- **roleIds**　["bai_suzhen", "messenger", "painter", "scholar"]
- **proof**　{"requiresAny": [["fact_span", "fact_bridge"]], "status": "REACHABLE", "matchedFactIds": ["fact_span", "fact_bridge"], "path": [{"eventId": "event_span", "requires": [], "produces": ["fact_span"]}, {"eventId": "event_token", "requires": [], "produces": ["fact_token", "read_duanqiao_k4"]}, {"eventId": "event_escort", "requires": [], "produces": ["fact_escort", "read_duanqiao_k4"]}, {"eventId": "event_bridge", "requires": ["fact_token", "fact_escort"], "produces": ["fact_bridge"]}]}
- **tests**　{"positive": true, "missing": false, "missingReceipt": false, "contraryWithOldFlags": true, "contraryAfterVeto": false, "substitutionOnly": false}
- **syntheticPositive**　{"facts": ["fact_bridge", "fact_span"], "confirmations": ["both_stay", "helped_in_person", "umbrella_present"]}
- **missingFact**　fact_bridge
- **missingFlag**　both_stay
- **veto**　选择金钗且无伞或拒绝相助
- **personal**　保留谁先相助
- **substitution**　共享阅读仅可作前置，不直发结局
- **allowedStoryIds**　["bridge_meeting"]
- **overlap**　["lake_message"]
- **priority**　先主题、否决和有效回执，同主题并存交游客选择
- **skipped**　缺任一必要条件则排除，提前结束仅个人回顾
- **recap**　A4-9A只引用授权经历，不反推结局
- **geography**　BLOCKED
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　单列现场伞、当面相助和双方停留回执，不能只靠传说

## lake_message

- **endingId**　lake_message
- **displayName**　湖上有信
- **themeId**　romance
- **emotion**　期待
- **conditionMeaning**　已获准并完成故事内传递
- **preserve**　注明送达层级
- **forbid**　投出不等于获爱
- **guidance**　落在交付的动作
- **rule**　{"endingId": "lake_message", "storyId": "bridge_meeting", "requiresAny": [["fact_trust", "fact_escort", "fact_wish"]], "requiredConfirmations": ["relay_authorized", "delivery_receipt"]}
- **roleIds**　["bai_suzhen", "messenger", "painter", "scholar"]
- **proof**　{"requiresAny": [["fact_trust", "fact_escort", "fact_wish"]], "status": "REACHABLE", "matchedFactIds": ["fact_trust", "fact_escort", "fact_wish"], "path": [{"eventId": "event_token", "requires": [], "produces": ["fact_token", "read_duanqiao_k4"]}, {"eventId": "event_escort", "requires": [], "produces": ["fact_escort", "read_duanqiao_k4"]}, {"eventId": "event_trust", "requires": ["read_duanqiao_k4"], "produces": ["fact_trust"]}, {"eventId": "event_wish", "requires": ["fact_trust"], "produces": ["fact_wish"]}]}
- **tests**　{"positive": true, "missing": false, "missingReceipt": false, "contraryWithOldFlags": true, "contraryAfterVeto": false, "substitutionOnly": false}
- **syntheticPositive**　{"facts": ["fact_escort", "fact_trust", "fact_wish"], "confirmations": ["delivery_receipt", "relay_authorized"]}
- **missingFact**　fact_escort
- **missingFlag**　delivery_receipt
- **veto**　暂不转达或撤权
- **personal**　注明送达层级
- **substitution**　共享阅读仅可作前置，不直发结局
- **allowedStoryIds**　["bridge_meeting", "green_white", "between_worlds", "sunset_vow", "classmates", "farewell", "butterfly"]
- **overlap**　["umbrella"]
- **priority**　先主题、否决和有效回执，同主题并存交游客选择
- **skipped**　缺任一必要条件则排除，提前结束仅个人回顾
- **recap**　A4-9A只引用授权经历，不反推结局
- **geography**　BLOCKED
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　绑定同一消息、许可对象、送达回执及主动转达，解耦私人愿望

## held_letter

- **endingId**　held_letter
- **displayName**　未寄之书
- **themeId**　romance
- **emotion**　克制
- **conditionMeaning**　留有未传出的心意且选择暂缓
- **preserve**　保留未寄
- **forbid**　不得生成收信回复
- **guidance**　允许以心中草稿作结
- **rule**　{"endingId": "held_letter", "storyId": "green_white", "requiresAny": [["fact_guard"]], "requiredConfirmations": ["private_expression", "defer_chosen", "unsent"]}
- **roleIds**　["bai_suzhen", "messenger", "painter", "scholar"]
- **proof**　{"requiresAny": [["fact_guard"]], "status": "REACHABLE", "matchedFactIds": ["fact_guard"], "path": [{"eventId": "event_guard", "requires": [], "produces": ["fact_guard"]}]}
- **tests**　{"positive": true, "missing": false, "missingReceipt": false, "contraryWithOldFlags": true, "contraryAfterVeto": false, "substitutionOnly": false}
- **syntheticPositive**　{"facts": ["fact_guard"], "confirmations": ["defer_chosen", "private_expression", "unsent"]}
- **missingFact**　fact_guard
- **missingFlag**　defer_chosen
- **veto**　已送达或未写
- **personal**　保留未寄
- **substitution**　共享阅读仅可作前置，不直发结局
- **allowedStoryIds**　["green_white", "between_worlds", "sunset_vow", "farewell", "butterfly"]
- **overlap**　[]
- **priority**　先主题、否决和有效回执，同主题并存交游客选择
- **skipped**　缺任一必要条件则排除，提前结束仅个人回顾
- **recap**　A4-9A只引用授权经历，不反推结局
- **geography**　BLOCKED
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　另验存在自留表达、暂缓和未寄状态，不取原文

## resonance

- **endingId**　resonance
- **displayName**　高山流水
- **themeId**　friendship
- **emotion**　共鸣
- **conditionMeaning**　回应过彼此表达并确认一处共同理解
- **preserve**　保留双方各自的措辞
- **forbid**　单方留言不等于回应
- **guidance**　用两人各选的一个细节收束
- **rule**　{"endingId": "resonance", "storyId": "classmates", "requiresAny": [["fact_school"]], "requiredConfirmations": ["mutual_reply", "shared_understanding"]}
- **roleIds**　["messenger", "painter", "scholar"]
- **proof**　{"requiresAny": [["fact_school"]], "status": "REACHABLE", "matchedFactIds": ["fact_school"], "path": [{"eventId": "event_peer", "requires": [], "produces": ["fact_peer", "read_wansong_academy_k3"]}, {"eventId": "event_page", "requires": [], "produces": ["fact_page", "read_wansong_academy_k3"]}, {"eventId": "event_school", "requires": ["fact_peer", "fact_page"], "produces": ["fact_school"]}]}
- **tests**　{"positive": true, "missing": false, "missingReceipt": false, "contraryWithOldFlags": true, "contraryAfterVeto": false, "substitutionOnly": false}
- **syntheticPositive**　{"facts": ["fact_school"], "confirmations": ["mutual_reply", "shared_understanding"]}
- **missingFact**　fact_school
- **missingFlag**　mutual_reply
- **veto**　只有一方留言
- **personal**　保留双方各自的措辞
- **substitution**　共享阅读仅可作前置，不直发结局
- **allowedStoryIds**　["bridge_meeting", "green_white", "classmates", "farewell", "lake_friends", "seek_hermit", "across_scroll", "dredge_lake", "mirror_lake"]
- **overlap**　["meet_again"]
- **priority**　先主题、否决和有效回执，同主题并存交游客选择
- **skipped**　缺任一必要条件则排除，提前结束仅个人回顾
- **recap**　A4-9A只引用授权经历，不反推结局
- **geography**　BLOCKED
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　双向回应分别绑定两位说话者与同一共识

## meet_again

- **endingId**　meet_again
- **displayName**　故人重逢
- **themeId**　friendship
- **emotion**　欣喜
- **conditionMeaning**　有过往联系且本趟已实际重识
- **preserve**　保留相认凭据
- **forbid**　不得让隔代作者重逢
- **guidance**　写认出彼此的瞬间
- **rule**　{"endingId": "meet_again", "storyId": "classmates", "requiresAny": [["fact_mark", "fact_peer"]], "requiredConfirmations": ["prior_contact", "recognition"]}
- **roleIds**　["messenger", "painter", "scholar"]
- **proof**　{"requiresAny": [["fact_mark", "fact_peer"]], "status": "REACHABLE", "matchedFactIds": ["fact_mark", "fact_peer"], "path": [{"eventId": "event_peer", "requires": [], "produces": ["fact_peer", "read_wansong_academy_k3"]}, {"eventId": "event_mark", "requires": ["read_wansong_academy_k3"], "produces": ["fact_mark"]}]}
- **tests**　{"positive": true, "missing": false, "missingReceipt": false, "contraryWithOldFlags": true, "contraryAfterVeto": false, "substitutionOnly": false}
- **syntheticPositive**　{"facts": ["fact_mark", "fact_peer"], "confirmations": ["prior_contact", "recognition"]}
- **missingFact**　fact_mark
- **missingFlag**　prior_contact
- **veto**　初见或否认相识
- **personal**　保留相认凭据
- **substitution**　共享阅读仅可作前置，不直发结局
- **allowedStoryIds**　["classmates", "lake_friends"]
- **overlap**　["resonance"]
- **priority**　先主题、否决和有效回执，同主题并存交游客选择
- **skipped**　缺任一必要条件则排除，提前结束仅个人回顾
- **recap**　A4-9A只引用授权经历，不反推结局
- **geography**　BLOCKED
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　核验既往联系记录与本趟重识，排除跨时代会面

## part_friends

- **endingId**　part_friends
- **displayName**　江湖再见
- **themeId**　friendship
- **emotion**　洒脱
- **conditionMeaning**　已确认告别并尊重分行
- **preserve**　保留分开的决定
- **forbid**　不补新约或同行
- **guidance**　写各自带走的记忆
- **rule**　{"endingId": "part_friends", "storyId": "farewell", "requiresAny": [["fact_say_it"]], "requiredConfirmations": ["farewell_confirmed", "separate_paths"]}
- **roleIds**　["messenger", "painter", "scholar"]
- **proof**　{"requiresAny": [["fact_say_it"]], "status": "REACHABLE", "matchedFactIds": ["fact_say_it"], "path": [{"eventId": "event_say_it", "requires": [], "produces": ["fact_say_it", "read_long_bridge_k2"]}]}
- **tests**　{"positive": true, "missing": false, "missingReceipt": false, "contraryWithOldFlags": true, "contraryAfterVeto": false, "substitutionOnly": false}
- **syntheticPositive**　{"facts": ["fact_say_it"], "confirmations": ["farewell_confirmed", "separate_paths"]}
- **missingFact**　fact_say_it
- **missingFlag**　farewell_confirmed
- **veto**　未同意告别或继续同行
- **personal**　保留分开的决定
- **substitution**　共享阅读仅可作前置，不直发结局
- **allowedStoryIds**　["green_white", "classmates", "farewell", "lake_friends", "seek_hermit", "dredge_lake", "mirror_lake"]
- **overlap**　["brief_love"]
- **priority**　先主题、否决和有效回执，同主题并存交游客选择
- **skipped**　缺任一必要条件则排除，提前结束仅个人回顾
- **recap**　A4-9A只引用授权经历，不反推结局
- **geography**　BLOCKED
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　确认分行且不生成新约

## brief_love

- **endingId**　brief_love
- **displayName**　情深缘浅
- **themeId**　romance
- **emotion**　怅然
- **conditionMeaning**　已表达心意并选择分别
- **preserve**　尊重不继续的决定
- **forbid**　不能强行复合
- **guidance**　从最后共有的景物告别
- **rule**　{"endingId": "brief_love", "storyId": "farewell", "requiresAny": [["fact_hint", "fact_say_it"]], "requiredConfirmations": ["feelings_expressed", "parting_chosen"]}
- **roleIds**　["messenger", "painter", "scholar"]
- **proof**　{"requiresAny": [["fact_hint", "fact_say_it"]], "status": "REACHABLE", "matchedFactIds": ["fact_hint", "fact_say_it"], "path": [{"eventId": "event_hint", "requires": [], "produces": ["fact_hint", "read_long_bridge_k2"]}, {"eventId": "event_say_it", "requires": [], "produces": ["fact_say_it", "read_long_bridge_k2"]}]}
- **tests**　{"positive": true, "missing": false, "missingReceipt": false, "contraryWithOldFlags": true, "contraryAfterVeto": false, "substitutionOnly": false}
- **syntheticPositive**　{"facts": ["fact_hint", "fact_say_it"], "confirmations": ["feelings_expressed", "parting_chosen"]}
- **missingFact**　fact_hint
- **missingFlag**　feelings_expressed
- **veto**　拒绝表达或未决定分别
- **personal**　尊重不继续的决定
- **substitution**　共享阅读仅可作前置，不直发结局
- **allowedStoryIds**　["bridge_meeting", "green_white", "between_worlds", "sunset_vow", "classmates", "farewell", "butterfly"]
- **overlap**　["part_friends"]
- **priority**　先主题、否决和有效回执，同主题并存交游客选择
- **skipped**　缺任一必要条件则排除，提前结束仅个人回顾
- **recap**　A4-9A只引用授权经历，不反推结局
- **geography**　BLOCKED
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　表达和分别双确认，按爱情主题过滤

## blank_invite

- **endingId**　blank_invite
- **displayName**　留白之约
- **themeId**　friendship
- **emotion**　惦念
- **conditionMeaning**　选择保留待回应的内容
- **preserve**　保留未完部分
- **forbid**　无回音不称接受
- **guidance**　给未来留出回应位置
- **rule**　{"endingId": "blank_invite", "storyId": "lake_friends", "requiresAny": [["fact_poem"]], "requiredConfirmations": ["await_reply"]}
- **roleIds**　["messenger", "painter", "scholar", "su_shi"]
- **proof**　{"requiresAny": [["fact_poem"]], "status": "REACHABLE", "matchedFactIds": ["fact_poem"], "path": [{"eventId": "event_poem", "requires": [], "produces": ["fact_poem", "read_sudi_k2"]}]}
- **tests**　{"positive": true, "missing": false, "missingReceipt": false, "contraryWithOldFlags": true, "contraryAfterVeto": false, "substitutionOnly": false}
- **syntheticPositive**　{"facts": ["fact_poem"], "confirmations": ["await_reply"]}
- **missingFact**　fact_poem
- **missingFlag**　await_reply
- **veto**　明确不等回复
- **personal**　保留未完部分
- **substitution**　共享阅读仅可作前置，不直发结局
- **allowedStoryIds**　["bridge_meeting", "green_white", "classmates", "farewell", "lake_friends", "seek_hermit", "across_scroll", "mirror_lake"]
- **overlap**　[]
- **priority**　先主题、否决和有效回执，同主题并存交游客选择
- **skipped**　缺任一必要条件则排除，提前结束仅个人回顾
- **recap**　A4-9A只引用授权经历，不反推结局
- **geography**　BLOCKED
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　增加主动待复选择，未答不算接受

## public_good

- **endingId**　public_good
- **displayName**　山河有志
- **themeId**　patriotism
- **emotion**　担当
- **conditionMeaning**　读到一项民生实践并作出具体选择
- **preserve**　保留受益对象
- **forbid**　不改变历史成败
- **guidance**　从具体的人和事写起
- **rule**　{"endingId": "public_good", "storyId": "dredge_lake", "requiresAny": [["fact_channel", "fact_shore"]], "requiredConfirmations": ["practice_verified", "public_action_selected"]}
- **roleIds**　["messenger", "painter", "scholar", "su_shi"]
- **proof**　{"requiresAny": [["fact_channel", "fact_shore"]], "status": "REACHABLE", "matchedFactIds": ["fact_channel", "fact_shore"], "path": [{"eventId": "event_channel", "requires": [], "produces": ["fact_channel"]}, {"eventId": "event_shore", "requires": ["fact_channel"], "produces": ["fact_shore"]}]}
- **tests**　{"positive": true, "missing": false, "missingReceipt": false, "contraryWithOldFlags": true, "contraryAfterVeto": false, "substitutionOnly": false}
- **syntheticPositive**　{"facts": ["fact_channel", "fact_shore"], "confirmations": ["practice_verified", "public_action_selected"]}
- **missingFact**　fact_channel
- **missingFlag**　practice_verified
- **veto**　未主动选择民生行动
- **personal**　保留受益对象
- **substitution**　共享阅读仅可作前置，不直发结局
- **allowedStoryIds**　["across_scroll", "dredge_lake", "loyalty", "clear_conscience", "witness_hills"]
- **overlap**　[]
- **priority**　先主题、否决和有效回执，同主题并存交游客选择
- **skipped**　缺任一必要条件则排除，提前结束仅个人回顾
- **recap**　A4-9A只引用授权经历，不反推结局
- **geography**　BLOCKED
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　增加民生实践核读及选择，湖景照片不证明治理

## pure_heart

- **endingId**　pure_heart
- **displayName**　丹心长存
- **themeId**　patriotism
- **emotion**　肃敬
- **conditionMeaning**　核实一位人物的行动并区分后人赞词
- **preserve**　保留出处和个人判断
- **forbid**　不写历史人物答谢
- **guidance**　把史实和感想分开
- **rule**　{"endingId": "pure_heart", "storyId": "loyalty", "requiresAny": [["fact_chronicle", "fact_attribution"]], "requiredConfirmations": ["action_verified", "praise_distinguished"]}
- **roleIds**　["messenger", "painter", "scholar", "yue_fei"]
- **proof**　{"requiresAny": [["fact_chronicle", "fact_attribution"]], "status": "REACHABLE", "matchedFactIds": ["fact_chronicle", "fact_attribution"], "path": [{"eventId": "event_attribution", "requires": [], "produces": ["fact_attribution", "read_yue_temple_k5"]}, {"eventId": "event_chronicle", "requires": [], "produces": ["fact_chronicle"]}]}
- **tests**　{"positive": true, "missing": false, "missingReceipt": false, "contraryWithOldFlags": true, "contraryAfterVeto": false, "substitutionOnly": false}
- **syntheticPositive**　{"facts": ["fact_attribution", "fact_chronicle"], "confirmations": ["action_verified", "praise_distinguished"]}
- **missingFact**　fact_attribution
- **missingFlag**　action_verified
- **veto**　仍将赞词当史实
- **personal**　保留出处和个人判断
- **substitution**　共享阅读仅可作前置，不直发结局
- **allowedStoryIds**　["dredge_lake", "loyalty", "clear_conscience", "mirror_lake", "witness_hills"]
- **overlap**　[]
- **priority**　先主题、否决和有效回执，同主题并存交游客选择
- **skipped**　缺任一必要条件则排除，提前结束仅个人回顾
- **recap**　A4-9A只引用授权经历，不反推结局
- **geography**　BLOCKED
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　人物行动和题写来源各自核对

## carry_forward

- **endingId**　carry_forward
- **displayName**　薪火相传
- **themeId**　patriotism
- **emotion**　自勉
- **conditionMeaning**　核过材料且自愿选择一项传承行动
- **preserve**　标明只是计划还是完成
- **forbid**　不能虚报践行
- **guidance**　以今日可做的小事落笔
- **rule**　{"endingId": "carry_forward", "storyId": "clear_conscience", "requiresAny": [["fact_defense", "fact_inherit"]], "requiredConfirmations": ["voluntary_plan"]}
- **roleIds**　["messenger", "painter", "scholar"]
- **proof**　{"requiresAny": [["fact_defense", "fact_inherit"]], "status": "REACHABLE", "matchedFactIds": ["fact_defense", "fact_inherit"], "path": [{"eventId": "event_lime", "requires": [], "produces": ["fact_lime", "read_yu_shrine_k3"]}, {"eventId": "event_defense", "requires": [], "produces": ["fact_defense"]}, {"eventId": "event_inherit", "requires": ["fact_defense", "read_yu_shrine_k3"], "produces": ["fact_inherit"]}]}
- **tests**　{"positive": true, "missing": false, "missingReceipt": false, "contraryWithOldFlags": true, "contraryAfterVeto": false, "substitutionOnly": false}
- **syntheticPositive**　{"facts": ["fact_defense", "fact_inherit"], "confirmations": ["voluntary_plan"]}
- **missingFact**　fact_defense
- **missingFlag**　voluntary_plan
- **veto**　拒绝承诺
- **personal**　标明只是计划还是完成
- **substitution**　共享阅读仅可作前置，不直发结局
- **allowedStoryIds**　["across_scroll", "loyalty", "clear_conscience", "mirror_lake", "witness_hills"]
- **overlap**　[]
- **priority**　先主题、否决和有效回执，同主题并存交游客选择
- **skipped**　缺任一必要条件则排除，提前结束仅个人回顾
- **recap**　A4-9A只引用授权经历，不反推结局
- **geography**　BLOCKED
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　核实行动依据并自愿确认未来计划，非践行

## evidence

- **endingId**　evidence
- **displayName**　湖山为证
- **themeId**　patriotism
- **emotion**　审慎
- **conditionMeaning**　辨明两类资料的时代或证据差异
- **preserve**　留下未核部分
- **forbid**　不能写未去过的地点
- **guidance**　用已查证的两条线索并置
- **rule**　{"endingId": "evidence", "storyId": "mirror_lake", "requiresAny": [["fact_years", "fact_memory"]], "requiredConfirmations": ["source_periods_compared"]}
- **roleIds**　["messenger", "painter", "scholar"]
- **proof**　{"requiresAny": [["fact_years", "fact_memory"]], "status": "REACHABLE", "matchedFactIds": ["fact_years", "fact_memory"], "path": [{"eventId": "event_years", "requires": [], "produces": ["fact_years"]}, {"eventId": "event_friend", "requires": [], "produces": ["fact_friend"]}, {"eventId": "event_reader", "requires": [], "produces": ["fact_reader"]}, {"eventId": "event_memory", "requires": ["fact_friend", "fact_reader"], "produces": ["fact_memory"]}]}
- **tests**　{"positive": true, "missing": false, "missingReceipt": false, "contraryWithOldFlags": true, "contraryAfterVeto": false, "substitutionOnly": false}
- **syntheticPositive**　{"facts": ["fact_memory", "fact_years"], "confirmations": ["source_periods_compared"]}
- **missingFact**　fact_memory
- **missingFlag**　source_periods_compared
- **veto**　只读一类或混淆时代
- **personal**　留下未核部分
- **substitution**　共享阅读仅可作前置，不直发结局
- **allowedStoryIds**　["across_scroll", "dredge_lake", "loyalty", "clear_conscience", "mirror_lake", "witness_hills"]
- **overlap**　[]
- **priority**　先主题、否决和有效回执，同主题并存交游客选择
- **skipped**　缺任一必要条件则排除，提前结束仅个人回顾
- **recap**　A4-9A只引用授权经历，不反推结局
- **geography**　BLOCKED
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　分列两份材料和活动地、纪念地，不靠寄语作证
