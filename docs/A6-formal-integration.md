# A6 正式接入准备 · 2026-12-27

> 历史基线。PR #24 已包含 Room 动态持久化，最新接入及验收见 [A6 联调记录](A6-integration-status.md)。

入口见 [AB 接口表](P35-A-review/06-AB-interface-mapping.md)，审核基线 c8f9a74。A5 仍走现有联合后端，未更改持久化格式、共享接口和求解器。

## 接入顺序

1. B 提供已确认包、可信实例解析、媒体读取器、RepairVerifier。DynamicPlan.fromRoute 只消费 stops，绑定 pack、revision 后由 TripService.startDynamic 创建动态服务。真实 AppGraph 当前未装配该链，不能用独立票据代替。
2. 为同旅程注入一次 A3ViewModel.bindConfirmed(service, photos)。RegisteredPhotos 的实现必须与服务的 MediaAssetReader 共享登记记录。未注入时保留 A5 页面。注入后 FormalPanel 观察 DynamicSnapshot，显示当前站、实例、已确认任务及正式行迹摘要。
3. 从 capture 固化 trip、双版本、stop、instance、task 和 event。定位和页面选择用原始版本。FormalTrip 的 PHOTO 入口将 ToolCall.formal 带到行囊，回传校验快照，草稿仅内存存放。用户确认登记后才提交 PhotoResult。登记器尚待 B 联调，不复用测试 localRef。测试仅调用已登记媒体夹具。
4. 同一 PhotoSubmission 沿用 commandId、版本及完整载荷。互斥提交防重复，旧回执不写快照。已提交只代表发出，查看 taskResults 确认。STALE_VERSION 重新获取候选，COMMAND_CONFLICT 不替换 ID 偷重发。拒绝、待补偿及替代状态缺公共字段。
5. inspect 仅接收已取得的候选 JSON。previewRepair 通过后显示余程摘要；点击确认才调用 confirm，拒绝仅丢弃提案。任务版本变化失效工具草稿。当前仅用 P0.4 夹具验证，未构造生产验证器，不展示未核验的 projectedFactIds。
6. a6_history.project 只接受可信侧投影和批准摘要，校验旅程、历史选择和已完成实例，撤权优先。按剩余绑定前缀输出待更新实例。已确认经历不删除，未接通服务端传输与 T3 逐章生成。权限或选择变化需重新投影；不得缓存旧角色对白复用。

## 验证

FormalTripTest 使用 B 的 DynamicTripService、媒体替身、p04/confirm.json 和隔离验证器。覆盖预览不写入、确认换版、旧实例失效、重复照片及命令冲突。test_p35_a 校验角色过滤、撤权、重规划与已完成历史。正式地理与联机验证见 [验收记录](P35-A-review/07-joint-acceptance.md)。
