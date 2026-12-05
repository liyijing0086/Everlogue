# 游览状态、幂等与恢复


| 收到的动作 | 允许的条件 | 持久化后的结果 |
|---|---|---|
| startTrip | 路线与主题已确认 | 先登记 PREPARING；保存可用剧本后进入 ACTIVE，第一站为 PENDING。失败可用同一 tripId 恢复 |
| reportArrival | 当前站 PENDING 且属本次行程 | 站点进入 IN_PROGRESS，呈现该站对白；重复事件返回现有状态 |
| selectChoice | ACTIVE 且 nodeId、choiceId 与当前可选项相符 | 保存选择与后继节点。选择不会替代到站、拍照或方言提交 |
| submitTaskResult | 当前站 IN_PROGRESS；任务匹配且实际结果完整 | 本站进入 COMPLETED。若有下一站，更新 currentStopId 并等待到站；末站完成后进入师傅结局节点 |
| 展示结局 | 末站完成且本地剧本存在匹配结局 | trip 在末站提交事务中确定 endingNodeId，游览进入 COMPLETED、currentStopId 置空。快照的 activeDialogue 来自绑定剧本和本次已提交结果，页面重开仍可重读同一结局 |
| generateStoryCard | 游览 COMPLETED，存在结局 | 生成该次游览的成果。导出失败可单独重试，不重复完成末站 |

首版默认两站核心任务均须完成，跟读录音可选。若团队启用“跳过核心任务”，先增加 SKIPPED 的后继分支、结局与样例，再开放按钮。抵达第二站但第一站尚未完成时，提示当前委托。完成提交后的结果在 v0.1 中锁定。

写入命令按 tripId 和 commandId 去重；同一请求重试不重复产生效果，同一 commandId 携带不同输入返回 INVALID_INPUT。另用 tripId + stopId + taskId 约束一个任务只有一个有效提交，处理双击生成不同命令 ID 的情况。旧页面提交新选择若已不在当前节点则返回 INVALID_STATE。磁盘保存失败时界面保持可重试状态。重启读取已绑定的剧本，不能再次随机生成并覆盖半途游览。


## 三类状态分开记录

| 对象 | 状态或表达 | 写入依据 |
|---|---|---|
| TripSession | PREPARING → ACTIVE → COMPLETED | 剧本就绪、最后一个必做任务提交 |
| 每个 RouteStop | PENDING → IN_PROGRESS → COMPLETED | 当前站到达、本站有效任务提交 |
| 页面临时操作 | 媒体挑选中、播放中、录音中、等待确认 | 仅用于交互。TaskResult 在用户确认后进入业务记录 |

### 明确事件的优先顺序

1. 先按 tripId 与 commandId 检查重放记录。相同命令已成功时，返回当前快照且不再写入。相同 ID、不同载荷返回 INVALID_INPUT。
2. 再判断业务重复。已完成站点的重复到站不重新打开会话；相同任务、相同已提交结果返回当前快照。试图以不同结果覆盖已锁定任务返回 INVALID_STATE。
3. 随后验证当前站点、当前节点、任务、素材归属和必填字段。未来站点或过期节点返回 INVALID_STATE，游览记录保持一致。
4. 成功时在同一事务内写入结果、站点状态、下一节点及命令处理记录。两个并发提交以数据库事务及唯一性约束裁决。末站完成与结局持久化属于同一事务。
5. 网络请求、播放和生成图片放在事务外。并发开始同一 tripId 时只采用一份校验通过的剧本。相同 tripId 携带不同路线或主题时返回 INVALID_INPUT。

### 恢复与素材授权

应用需在本地保留可恢复的 tripId，例如从最近游览记录读取。PREPARING 恢复同一个开始请求；ACTIVE 使用已保存的节点、站点和结果；COMPLETED 直接重读结局。暂存素材在确认前不计入任务。授权变化不改写历史任务，重新渲染卡片时使用当前授权。原图片已缺失且任务尚未提交时提示补选；已完成行程的卡片则使用无照片版式。PNG 中只展示获准的静态内容，录音不嵌入图片。
