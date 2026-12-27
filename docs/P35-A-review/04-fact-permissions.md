# 04-fact-permissions

P3.5 V1.0 · c8f9a74 · A 侧建议，未联合签收。原始规则与校验值见[结构化结果](04-fact-permissions.json)。

## fact_span

- **factId**　fact_span
- **storyId**　bridge_meeting
- **description**　核对记录：桥堤的实际轮廓
- **acquisition**　WITNESSED
- **initial**　false
- **producerEventIds**　["event_span"]
- **consumerEventIds**　[]
- **consumerEndingIds**　["umbrella"]
- **taskIds**　["task_span"]
- **dimensions**　["B", "C", "D"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　true
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["现场描述一处堤桥色差或遮挡"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　现场与媒体分验，拒绝自选标签代证

## fact_token

- **factId**　fact_token
- **storyId**　bridge_meeting
- **description**　核对记录：传说中的信物用途
- **acquisition**　HEARD
- **initial**　false
- **producerEventIds**　["event_token"]
- **consumerEventIds**　["event_bridge"]
- **consumerEndingIds**　[]
- **taskIds**　["task_token"]
- **dimensions**　["A", "C", "D"]
- **npcBackground**　true
- **cultureBackground**　true
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["金钗引用k4说明相识，伞引用k5说明借还；另验k4才发共享读证"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　仅背景可转述，核读须独立记录

## fact_escort

- **factId**　fact_escort
- **storyId**　bridge_meeting
- **description**　核对记录：本次实际获准的转述范围
- **acquisition**　HEARD
- **initial**　false
- **producerEventIds**　["event_escort"]
- **consumerEventIds**　["event_bridge"]
- **consumerEndingIds**　["lake_message"]
- **taskIds**　["task_escort"]
- **dimensions**　["C", "D", "E"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["记录被询问者答复、对象、可转内容和有效期"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　REVISE
- **revision**　改验实际回应和许可，不能以听闻代替

## fact_trust

- **factId**　fact_trust
- **storyId**　bridge_meeting
- **description**　核对记录：对口语的理解与传递选择
- **acquisition**　CHOICE
- **initial**　false
- **producerEventIds**　["event_trust"]
- **consumerEventIds**　["event_wish"]
- **consumerEndingIds**　["lake_message"]
- **taskIds**　["task_trust"]
- **dimensions**　["C", "D", "E"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["验hz_close释义只剩一点路，再独立存转达意向"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　只认本人记录，禁止由NPC补选

## fact_wish

- **factId**　fact_wish
- **storyId**　bridge_meeting
- **description**　核对记录：仅本人愿望及可见范围
- **acquisition**　CHOICE
- **initial**　false
- **producerEventIds**　["event_wish"]
- **consumerEventIds**　[]
- **consumerEndingIds**　["lake_message"]
- **taskIds**　["task_wish"]
- **dimensions**　["C", "D", "E"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["本人本地确认愿望已写并单独选择披露对象，允许全关"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　只认本人记录，禁止由NPC补选

## fact_bridge

- **factId**　fact_bridge
- **storyId**　bridge_meeting
- **description**　对照记录：区分物件来源和转述许可
- **acquisition**　CHOICE
- **initial**　false
- **producerEventIds**　["event_bridge"]
- **consumerEventIds**　[]
- **consumerEndingIds**　["umbrella"]
- **taskIds**　["task_escort", "task_token"]
- **dimensions**　["C", "D", "E"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["记录被询问者答复、对象、可转内容和有效期", "金钗引用k4说明相识，伞引用k5说明借还；另验k4才发共享读证"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　只认本人记录，禁止由NPC补选

## read_duanqiao_k4

- **factId**　read_duanqiao_k4
- **storyId**　bridge_meeting
- **description**　已核读材料：金钗识人
- **acquisition**　HEARD
- **initial**　false
- **producerEventIds**　["event_token", "event_escort"]
- **consumerEventIds**　["event_trust"]
- **consumerEndingIds**　[]
- **taskIds**　["task_escort", "task_token"]
- **dimensions**　["A", "D"]
- **npcBackground**　true
- **cultureBackground**　true
- **requiresWitness**　false
- **requiresAction**　false
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　核读指定材料并取得回执
- **substitute**　["task_token->task_escort", "task_escort->task_token"]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　仅背景可转述，核读须独立记录

## fact_guard

- **factId**　fact_guard
- **storyId**　green_white
- **description**　核对记录：游客选择的披露范围
- **acquisition**　CHOICE
- **initial**　false
- **producerEventIds**　["event_guard"]
- **consumerEventIds**　[]
- **consumerEndingIds**　["held_letter"]
- **taskIds**　["task_guard"]
- **dimensions**　["C", "D", "E"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["确认只说所见、征询或暂缓及披露范围"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　只认本人记录，禁止由NPC补选

## fact_gate

- **factId**　fact_gate
- **storyId**　between_worlds
- **description**　核对记录：旧门与现址的区别
- **acquisition**　HEARD
- **initial**　false
- **producerEventIds**　["event_gate"]
- **consumerEventIds**　["event_version"]
- **consumerEndingIds**　[]
- **taskIds**　["task_gate"]
- **dimensions**　["A", "C", "D"]
- **npcBackground**　true
- **cultureBackground**　true
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["标出旧称与今址的区别并选择标志或地名来源"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　仅背景可转述，核读须独立记录

## fact_address

- **factId**　fact_address
- **storyId**　between_worlds
- **description**　核对记录：版本与收信人的对应
- **acquisition**　HEARD
- **initial**　false
- **producerEventIds**　["event_address"]
- **consumerEventIds**　["event_medicine"]
- **consumerEndingIds**　[]
- **taskIds**　["task_address"]
- **dimensions**　["A", "C", "D"]
- **npcBackground**　true
- **cultureBackground**　true
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["分列话本箭桥与京剧清波门外及各自所指"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　仅背景可转述，核读须独立记录

## fact_rumor

- **factId**　fact_rumor
- **storyId**　between_worlds
- **description**　核对记录：对话中实际给出的来源或拒答
- **acquisition**　HEARD
- **initial**　false
- **producerEventIds**　["event_rumor"]
- **consumerEventIds**　["event_medicine"]
- **consumerEndingIds**　[]
- **taskIds**　["task_rumor"]
- **dimensions**　["C", "D", "E"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["记录实际答复来源或明确拒答，核读地址单列"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　REVISE
- **revision**　改验实际回应和许可，不能以听闻代替

## fact_medicine

- **factId**　fact_medicine
- **storyId**　between_worlds
- **description**　对照记录：圈出可以询问的一句
- **acquisition**　CHOICE
- **initial**　false
- **producerEventIds**　["event_medicine"]
- **consumerEventIds**　[]
- **consumerEndingIds**　[]
- **taskIds**　["task_address", "task_rumor"]
- **dimensions**　["C", "D", "E"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["分列话本箭桥与京剧清波门外及各自所指", "记录实际答复来源或明确拒答，核读地址单列"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　只认本人记录，禁止由NPC补选

## fact_version

- **factId**　fact_version
- **storyId**　between_worlds
- **description**　核对记录：采用的版本标记
- **acquisition**　CHOICE
- **initial**　false
- **producerEventIds**　["event_version"]
- **consumerEventIds**　[]
- **consumerEndingIds**　[]
- **taskIds**　["task_version"]
- **dimensions**　["C", "D"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["分别标出镇塔和重聚的版本后任选或并列"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　只认本人记录，禁止由NPC补选

## read_qingbo_gate_k5

- **factId**　read_qingbo_gate_k5
- **storyId**　between_worlds
- **description**　已核读材料：地址异文
- **acquisition**　HEARD
- **initial**　false
- **producerEventIds**　["event_address", "event_rumor"]
- **consumerEventIds**　["event_version"]
- **consumerEndingIds**　[]
- **taskIds**　["task_address", "task_rumor"]
- **dimensions**　["A", "D"]
- **npcBackground**　true
- **cultureBackground**　true
- **requiresWitness**　false
- **requiresAction**　false
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　核读指定材料并取得回执
- **substitute**　["task_address->task_rumor", "task_rumor->task_address"]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　仅背景可转述，核读须独立记录

## fact_silhouette

- **factId**　fact_silhouette
- **storyId**　sunset_vow
- **description**　核对记录：本趟所选画面主体
- **acquisition**　WITNESSED
- **initial**　false
- **producerEventIds**　["event_silhouette"]
- **consumerEventIds**　[]
- **consumerEndingIds**　[]
- **taskIds**　["task_silhouette"]
- **dimensions**　["B", "C", "D", "E"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　true
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["绑定本趟可读授权照片及塔身或天际标签"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　现场与媒体分验，拒绝自选标签代证

## fact_brick

- **factId**　fact_brick
- **storyId**　sunset_vow
- **description**　核对记录：塔史先后
- **acquisition**　HEARD
- **initial**　false
- **producerEventIds**　["event_brick"]
- **consumerEventIds**　[]
- **consumerEndingIds**　[]
- **taskIds**　["task_brick"]
- **dimensions**　["A", "C", "D"]
- **npcBackground**　true
- **cultureBackground**　true
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["提交木檐损毁、1924年旧塔倒塌、后重建的有序序列"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　仅背景可转述，核读须独立记录

## fact_inscription

- **factId**　fact_inscription
- **storyId**　classmates
- **description**　核对记录：实际读到的名称
- **acquisition**　WITNESSED
- **initial**　false
- **producerEventIds**　["event_inscription"]
- **consumerEventIds**　[]
- **consumerEndingIds**　[]
- **taskIds**　["task_inscription"]
- **dimensions**　["B", "C", "D"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　true
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["开放区读出一处标识并解释用途"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　现场与媒体分验，拒绝自选标签代证

## fact_peer

- **factId**　fact_peer
- **storyId**　classmates
- **description**　核对记录：双方明确表达的理解
- **acquisition**　HEARD
- **initial**　false
- **producerEventIds**　["event_peer"]
- **consumerEventIds**　["event_school"]
- **consumerEndingIds**　["meet_again"]
- **taskIds**　["task_peer"]
- **dimensions**　["C", "D", "E"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["双方各表达求学或陪伴理由并确认共同点"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　REVISE
- **revision**　改验实际回应和许可，不能以听闻代替

## fact_page

- **factId**　fact_page
- **storyId**　classmates
- **description**　核对记录：证据类别和缺口
- **acquisition**　HEARD
- **initial**　false
- **producerEventIds**　["event_page"]
- **consumerEventIds**　["event_school"]
- **consumerEndingIds**　[]
- **taskIds**　["task_page"]
- **dimensions**　["A", "C", "D"]
- **npcBackground**　true
- **cultureBackground**　true
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["标明传说与改编两类并指出缺少的证明"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　仅背景可转述，核读须独立记录

## fact_mark

- **factId**　fact_mark
- **storyId**　classmates
- **description**　核对记录：创作记号及分享意愿
- **acquisition**　CHOICE
- **initial**　false
- **producerEventIds**　["event_mark"]
- **consumerEventIds**　[]
- **consumerEndingIds**　["meet_again"]
- **taskIds**　["task_mark"]
- **dimensions**　["C", "D", "E"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["原创记号注明所借堂名字形和解释意愿"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　只认本人记录，禁止由NPC补选

## fact_school

- **factId**　fact_school
- **storyId**　classmates
- **description**　对照记录：寻找双方共同认可的一处
- **acquisition**　CHOICE
- **initial**　false
- **producerEventIds**　["event_school"]
- **consumerEventIds**　[]
- **consumerEndingIds**　["resonance"]
- **taskIds**　["task_page", "task_peer"]
- **dimensions**　["C", "D", "E"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["标明传说与改编两类并指出缺少的证明", "双方各表达求学或陪伴理由并确认共同点"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　只认本人记录，禁止由NPC补选

## read_wansong_academy_k3

- **factId**　read_wansong_academy_k3
- **storyId**　classmates
- **description**　已核读材料：三载同窗
- **acquisition**　HEARD
- **initial**　false
- **producerEventIds**　["event_peer", "event_page"]
- **consumerEventIds**　["event_mark"]
- **consumerEndingIds**　[]
- **taskIds**　["task_page", "task_peer"]
- **dimensions**　["A", "D"]
- **npcBackground**　true
- **cultureBackground**　true
- **requiresWitness**　false
- **requiresAction**　false
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　核读指定材料并取得回执
- **substitute**　["task_peer->task_page", "task_page->task_peer"]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　仅背景可转述，核读须独立记录

## fact_hint

- **factId**　fact_hint
- **storyId**　farewell
- **description**　核对记录：对比喻的个人解释
- **acquisition**　CHOICE
- **initial**　false
- **producerEventIds**　["event_hint"]
- **consumerEventIds**　[]
- **consumerEndingIds**　["brief_love"]
- **taskIds**　["task_hint"]
- **dimensions**　["C", "D"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["选惜别、犹豫或未知并给出相送细节"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　只认本人记录，禁止由NPC补选

## fact_say_it

- **factId**　fact_say_it
- **storyId**　farewell
- **description**　核对记录：被明确解释的部分
- **acquisition**　HEARD
- **initial**　false
- **producerEventIds**　["event_say_it"]
- **consumerEventIds**　[]
- **consumerEndingIds**　["part_friends", "brief_love"]
- **taskIds**　["task_say_it"]
- **dimensions**　["C", "D", "E"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["记录送行人实际解释或保留比喻的回应"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　REVISE
- **revision**　改验实际回应和许可，不能以听闻代替

## fact_reflection

- **factId**　fact_reflection
- **storyId**　farewell
- **description**　核对记录：图像中的自选细节
- **acquisition**　WITNESSED
- **initial**　false
- **producerEventIds**　["event_reflection"]
- **consumerEventIds**　[]
- **consumerEndingIds**　[]
- **taskIds**　["task_reflection"]
- **dimensions**　["B", "C", "D", "E"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　true
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["本趟无人水景和轮廓或水纹标签"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　现场与媒体分验，拒绝自选标签代证

## read_long_bridge_k2

- **factId**　read_long_bridge_k2
- **storyId**　farewell
- **description**　已核读材料：送别场景
- **acquisition**　HEARD
- **initial**　false
- **producerEventIds**　["event_hint", "event_say_it"]
- **consumerEventIds**　[]
- **consumerEndingIds**　[]
- **taskIds**　["task_hint", "task_say_it"]
- **dimensions**　["A", "D"]
- **npcBackground**　true
- **cultureBackground**　true
- **requiresWitness**　false
- **requiresAction**　false
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　核读指定材料并取得回执
- **substitute**　["task_hint->task_say_it", "task_say_it->task_hint"]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　仅背景可转述，核读须独立记录

## fact_butterfly

- **factId**　fact_butterfly
- **storyId**　butterfly
- **description**　核对记录：寄语和寄送意愿
- **acquisition**　CHOICE
- **initial**　false
- **producerEventIds**　["event_butterfly"]
- **consumerEventIds**　[]
- **consumerEndingIds**　[]
- **taskIds**　["task_butterfly"]
- **dimensions**　["C", "D", "E"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["原创留别并区分自留、拟交给对方"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　只认本人记录，禁止由NPC补选

## fact_weather

- **factId**　fact_weather
- **storyId**　lake_friends
- **description**　核对记录：一项有出处的诗意
- **acquisition**　HEARD
- **initial**　false
- **producerEventIds**　["event_weather"]
- **consumerEventIds**　[]
- **consumerEndingIds**　[]
- **taskIds**　["task_weather"]
- **dimensions**　["A", "C", "D"]
- **npcBackground**　true
- **cultureBackground**　true
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["两首诗各对应天气或访友依据"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　仅背景可转述，核读须独立记录

## fact_poem

- **factId**　fact_poem
- **storyId**　lake_friends
- **description**　核对记录：原创文字和目标读者
- **acquisition**　CHOICE
- **initial**　false
- **producerEventIds**　["event_poem"]
- **consumerEventIds**　[]
- **consumerEndingIds**　["blank_invite"]
- **taskIds**　["task_poem"]
- **dimensions**　["C", "D", "E"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["本人原创短句标记友人或未来读者"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　只认本人记录，禁止由NPC补选

## read_sudi_k2

- **factId**　read_sudi_k2
- **storyId**　lake_friends
- **description**　已核读材料：晴雨皆宜
- **acquisition**　HEARD
- **initial**　false
- **producerEventIds**　["event_weather", "event_poem"]
- **consumerEventIds**　[]
- **consumerEndingIds**　[]
- **taskIds**　["task_poem", "task_weather"]
- **dimensions**　["A", "D"]
- **npcBackground**　true
- **cultureBackground**　true
- **requiresWitness**　false
- **requiresAction**　false
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　核读指定材料并取得回执
- **substitute**　["task_weather->task_poem", "task_poem->task_weather"]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　仅背景可转述，核读须独立记录

## fact_listen

- **factId**　fact_listen
- **storyId**　seek_hermit
- **description**　核对记录：听感或不可分辨
- **acquisition**　WITNESSED
- **initial**　false
- **producerEventIds**　["event_listen"]
- **consumerEventIds**　[]
- **consumerEndingIds**　[]
- **taskIds**　["task_listen"]
- **dimensions**　["B", "C", "D"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　true
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["记录当下听感或不可辨，另验鹤讯资料"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　现场与媒体分验，拒绝自选标签代证

## fact_visit

- **factId**　fact_visit
- **storyId**　seek_hermit
- **description**　核对记录：访客的处置
- **acquisition**　CHOICE
- **initial**　false
- **producerEventIds**　["event_visit"]
- **consumerEventIds**　[]
- **consumerEndingIds**　[]
- **taskIds**　["task_visit"]
- **dimensions**　["C", "D"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["读放鹤逸闻后确认留字、静候或不打扰"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　只认本人记录，禁止由NPC补选

## fact_branch

- **factId**　fact_branch
- **storyId**　seek_hermit
- **description**　核对记录：视野内的疏密
- **acquisition**　WITNESSED
- **initial**　false
- **producerEventIds**　["event_branch"]
- **consumerEventIds**　[]
- **consumerEndingIds**　[]
- **taskIds**　["task_branch"]
- **dimensions**　["B", "C", "D"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　true
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["报告公开步道所见枝间空隙或遮挡"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　现场与媒体分验，拒绝自选标签代证

## read_crane_pavilion_k4

- **factId**　read_crane_pavilion_k4
- **storyId**　seek_hermit
- **description**　已核读材料：以鹤传讯
- **acquisition**　HEARD
- **initial**　false
- **producerEventIds**　["event_listen", "event_visit"]
- **consumerEventIds**　[]
- **consumerEndingIds**　[]
- **taskIds**　["task_listen", "task_visit"]
- **dimensions**　["A", "D"]
- **npcBackground**　true
- **cultureBackground**　true
- **requiresWitness**　false
- **requiresAction**　false
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　核读指定材料并取得回执
- **substitute**　["task_listen->task_visit", "task_visit->task_listen"]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　仅背景可转述，核读须独立记录

## fact_scroll

- **factId**　fact_scroll
- **storyId**　across_scroll
- **description**　核对记录：作者归属与新题记
- **acquisition**　CHOICE
- **initial**　false
- **producerEventIds**　["event_scroll"]
- **consumerEventIds**　[]
- **consumerEndingIds**　[]
- **taskIds**　["task_scroll"]
- **dimensions**　["C", "D", "E"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["分列原作和后人回应，再标原创题记"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　只认本人记录，禁止由NPC补选

## fact_channel

- **factId**　fact_channel
- **storyId**　dredge_lake
- **description**　核对记录：观察记录及不能确定的水路
- **acquisition**　WITNESSED
- **initial**　false
- **producerEventIds**　["event_channel"]
- **consumerEventIds**　["event_shore"]
- **consumerEndingIds**　["public_good"]
- **taskIds**　["task_channel"]
- **dimensions**　["B", "C", "D"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　true
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["记一处可见水堤关系和一项未知水路"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　现场与媒体分验，拒绝自选标签代证

## fact_lake_frame

- **factId**　fact_lake_frame
- **storyId**　dredge_lake
- **description**　核对记录：选定的画面重点
- **acquisition**　WITNESSED
- **initial**　false
- **producerEventIds**　["event_lake_frame"]
- **consumerEventIds**　[]
- **consumerEndingIds**　[]
- **taskIds**　["task_lake_frame"]
- **dimensions**　["B", "C", "D", "E"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　true
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["可读授权湖景及水面或堤线标签"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　现场与媒体分验，拒绝自选标签代证

## fact_shore

- **factId**　fact_shore
- **storyId**　dredge_lake
- **description**　对照记录：选择赠答或公共说明
- **acquisition**　CHOICE
- **initial**　false
- **producerEventIds**　["event_shore"]
- **consumerEventIds**　[]
- **consumerEndingIds**　["public_good"]
- **taskIds**　["task_lake_frame", "task_poem"]
- **dimensions**　["C", "D", "E"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["可读授权湖景及水面或堤线标签", "本人原创短句标记友人或未来读者"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　只认本人记录，禁止由NPC补选

## fact_wall

- **factId**　fact_wall
- **storyId**　loyalty
- **description**　核对记录：字样对应的证据层
- **acquisition**　HEARD
- **initial**　false
- **producerEventIds**　["event_wall"]
- **consumerEventIds**　[]
- **consumerEndingIds**　[]
- **taskIds**　["task_wall"]
- **dimensions**　["A", "C", "D"]
- **npcBackground**　true
- **cultureBackground**　true
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["对照背字尽忠与手书精忠，分列来源"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　仅背景可转述，核读须独立记录

## fact_attribution

- **factId**　fact_attribution
- **storyId**　loyalty
- **description**　核对记录：已核来源类型
- **acquisition**　CHOICE
- **initial**　false
- **producerEventIds**　["event_attribution"]
- **consumerEventIds**　[]
- **consumerEndingIds**　["pure_heart"]
- **taskIds**　["task_attribution"]
- **dimensions**　["C", "D"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["来源选项绑定当前文字与出处"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　只认本人记录，禁止由NPC补选

## fact_chronicle

- **factId**　fact_chronicle
- **storyId**　loyalty
- **description**　核对记录：两个有据的时间节点
- **acquisition**　HEARD
- **initial**　false
- **producerEventIds**　["event_chronicle"]
- **consumerEventIds**　["event_resolve"]
- **consumerEndingIds**　["pure_heart"]
- **taskIds**　["task_chronicle"]
- **dimensions**　["A", "C", "D"]
- **npcBackground**　true
- **cultureBackground**　true
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["两个来源分别对应先改葬后建庙"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　仅背景可转述，核读须独立记录

## fact_resolve

- **factId**　fact_resolve
- **storyId**　loyalty
- **description**　核对记录：个人志愿
- **acquisition**　CHOICE
- **initial**　false
- **producerEventIds**　["event_resolve"]
- **consumerEventIds**　[]
- **consumerEndingIds**　[]
- **taskIds**　["task_resolve"]
- **dimensions**　["C", "D", "E"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["本人确认个人守护意愿与史料分开"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　只认本人记录，禁止由NPC补选

## read_yue_temple_k5

- **factId**　read_yue_temple_k5
- **storyId**　loyalty
- **description**　已核读材料：尽忠与精忠
- **acquisition**　HEARD
- **initial**　false
- **producerEventIds**　["event_wall", "event_attribution"]
- **consumerEventIds**　["event_resolve"]
- **consumerEndingIds**　[]
- **taskIds**　["task_attribution", "task_wall"]
- **dimensions**　["A", "D"]
- **npcBackground**　true
- **cultureBackground**　true
- **requiresWitness**　false
- **requiresAction**　false
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　核读指定材料并取得回执
- **substitute**　["task_wall->task_attribution", "task_attribution->task_wall"]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　仅背景可转述，核读须独立记录

## fact_lime

- **factId**　fact_lime
- **storyId**　clear_conscience
- **description**　核对记录：自述的比喻理解
- **acquisition**　HEARD
- **initial**　false
- **producerEventIds**　["event_lime"]
- **consumerEventIds**　[]
- **consumerEndingIds**　[]
- **taskIds**　["task_lime"]
- **dimensions**　["A", "C", "D"]
- **npcBackground**　true
- **cultureBackground**　true
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["据作品梗概解释清白与石灰的联系"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　仅背景可转述，核读须独立记录

## fact_hand

- **factId**　fact_hand
- **storyId**　clear_conscience
- **description**　核对记录：确认的题署层次
- **acquisition**　CHOICE
- **initial**　false
- **producerEventIds**　["event_hand"]
- **consumerEventIds**　[]
- **consumerEndingIds**　[]
- **taskIds**　["task_hand"]
- **dimensions**　["C", "D"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["依资料选诗作者、后书者或无法确认"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　只认本人记录，禁止由NPC补选

## fact_defense

- **factId**　fact_defense
- **storyId**　clear_conscience
- **description**　核对记录：经材料支持的行动
- **acquisition**　HEARD
- **initial**　false
- **producerEventIds**　["event_defense"]
- **consumerEventIds**　["event_inherit"]
- **consumerEndingIds**　["carry_forward"]
- **taskIds**　["task_defense"]
- **dimensions**　["A", "C", "D"]
- **npcBackground**　true
- **cultureBackground**　true
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["以依据区分危局、反对南迁与守城"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　仅背景可转述，核读须独立记录

## fact_inherit

- **factId**　fact_inherit
- **storyId**　clear_conscience
- **description**　核对记录：一条未来计划
- **acquisition**　CHOICE
- **initial**　false
- **producerEventIds**　["event_inherit"]
- **consumerEventIds**　[]
- **consumerEndingIds**　["carry_forward"]
- **taskIds**　["task_inherit"]
- **dimensions**　["C", "D", "E"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["本人自愿确认一项尚未实行的公正计划"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　只认本人记录，禁止由NPC补选

## read_yu_shrine_k3

- **factId**　read_yu_shrine_k3
- **storyId**　clear_conscience
- **description**　已核读材料：石灰寄志
- **acquisition**　HEARD
- **initial**　false
- **producerEventIds**　["event_lime", "event_hand"]
- **consumerEventIds**　["event_inherit"]
- **consumerEndingIds**　[]
- **taskIds**　["task_hand", "task_lime"]
- **dimensions**　["A", "D"]
- **npcBackground**　true
- **cultureBackground**　true
- **requiresWitness**　false
- **requiresAction**　false
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　核读指定材料并取得回执
- **substitute**　["task_lime->task_hand"]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　仅背景可转述，核读须独立记录

## fact_byline

- **factId**　fact_byline
- **storyId**　mirror_lake
- **description**　核对记录：可核的名字与刊物
- **acquisition**　HEARD
- **initial**　false
- **producerEventIds**　["event_byline"]
- **consumerEventIds**　[]
- **consumerEndingIds**　[]
- **taskIds**　["task_byline"]
- **dimensions**　["A", "C", "D"]
- **npcBackground**　true
- **cultureBackground**　true
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["分别核对自称与刊名并标来源"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　仅背景可转述，核读须独立记录

## fact_years

- **factId**　fact_years
- **storyId**　mirror_lake
- **description**　核对记录：地点与行动对应
- **acquisition**　HEARD
- **initial**　false
- **producerEventIds**　["event_years"]
- **consumerEventIds**　[]
- **consumerEndingIds**　["evidence"]
- **taskIds**　["task_years"]
- **dimensions**　["A", "C", "D"]
- **npcBackground**　true
- **cultureBackground**　true
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["分开留学、绍兴活动与西泠纪念"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　仅背景可转述，核读须独立记录

## fact_friend

- **factId**　fact_friend
- **storyId**　mirror_lake
- **description**　核对记录：所选见证及主体
- **acquisition**　CHOICE
- **initial**　false
- **producerEventIds**　["event_friend"]
- **consumerEventIds**　["event_memory"]
- **consumerEndingIds**　[]
- **taskIds**　["task_friend"]
- **dimensions**　["C", "D"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["明确友人营葬或后人纪念的主体和时代"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　只认本人记录，禁止由NPC补选

## fact_reader

- **factId**　fact_reader
- **storyId**　mirror_lake
- **description**　核对记录：带出处的个人寄语
- **acquisition**　CHOICE
- **initial**　false
- **producerEventIds**　["event_reader"]
- **consumerEventIds**　["event_memory"]
- **consumerEndingIds**　[]
- **taskIds**　["task_reader"]
- **dimensions**　["C", "D", "E"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["分开当代寄语和有据事实，原文留本地"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　只认本人记录，禁止由NPC补选

## fact_memory

- **factId**　fact_memory
- **storyId**　mirror_lake
- **description**　对照记录：明确谁在回应谁
- **acquisition**　CHOICE
- **initial**　false
- **producerEventIds**　["event_memory"]
- **consumerEventIds**　[]
- **consumerEndingIds**　["evidence"]
- **taskIds**　["task_friend", "task_reader"]
- **dimensions**　["C", "D", "E"]
- **npcBackground**　false
- **cultureBackground**　false
- **requiresWitness**　false
- **requiresAction**　true
- **receipt**　true
- **characterPermission**　仅获准角色可读个人记录，转述另核，撤权立即屏蔽
- **evidence**　["明确友人营葬或后人纪念的主体和时代", "分开当代寄语和有据事实，原文留本地"]
- **substitute**　[]
- **recap**　同旅程已确认且未撤回才摘要
- **card**　默认关闭，逐次展示与公开分开同意
- **review**　APPROVE_WITH_CONDITIONS
- **revision**　只认本人记录，禁止由NPC补选
