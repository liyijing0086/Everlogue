# A8 本地验收 · 2026-12-27

[功能盘点](A8-function-inventory.md) · [产品结构](A8-product-architecture.md) · [旅程算法](A8-unified-journey.md) · [任务](A8-task-integration.md) · [角色](A8-npc-and-memory.md) · [模块](A8-module-integration.md) · [计量](A8-performance.md)

A7 已推送 8d503dd，[#27](https://github.com/liyijing0086/Everlogue/pull/27) 依赖 [#25](https://github.com/liyijing0086/Everlogue/pull/25)。最后 GitHub 返回 #25 dirty、#27 clean，均 open，检查运行数均为 0。本地 merge-tree 对 861fe3f 和 4262786 未列冲突文件。按远端状态暂不合并。A8 仅本地。

Python 458 通过、2 跳过、10 子测试通过。Android 73 单测通过，Debug APK 和测试 APK 构建成功。A0 覆盖安装，未清除数据。

1. [首页](A8-ready.png) → [路线](A8-preview.png) → [开场](A8-opening.png) → [回顾](A8-recap.png)。爱情、书生，四站调整为三站，共五项互动。
2. [提问](A8-chat-live.png)和[提示](A8-hint.png)成功。自由对话缺参数已修复。
3. Android 实际提交 CLUE、READ 两次、DIALECT_TEXT、PHOTO。九类均有后端离线回归，其余五类未逐项在本轮 UI 提交。
4. [相机预览](A8-photo.png) → [授权](A8-consent.png) → [反馈](A8-vision.png)。模拟器图像为色块，未授予真实景区证据。未测真机。
5. [听景](A8-listen.png)收藏桥在堤头，返回[草稿](A8-draft.png)保留选择和输入。
6. [调整](A8-proposal.png)先拒绝再接受，移除万松书院。[余章](A8-repair.png)和[跨站承接](A8-linked.png)保留金钗及方言理解。
7. HTTP 实测友情画师、家国岳飞开场后提前结束，均显示尚未互动。未在有多站记录时实机提前结束。
8. [重启恢复](A8-resume.png)清波门。完结后重启应用，从[行迹](A8-archive.png)打开[故事卡](A8-card.png)并[导出](A8-export.png)。未对外发送。
9. 友情画师从断桥经雷峰塔至西泠桥，首项观察。家国岳飞从岳王庙经于谦祠至西泠桥，首项创作。苏堤起点的岳飞路线两次开场 503，原因尚待定位。三组输入不同，不能单独归因于偏好。
10. 独立[行囊](A8-bag.png)、[识景](A8-identify.png)、[拾遗](A8-collection.png)可打开。未独立再传照片。
11. [失效会话](A8-expired.png)和[反馈失败](A8-network.png)有恢复入口。方言反馈两次 503 后重试成功。撤回、私人提交及修复失败有离线覆盖，未穷举断网、超时、媒体拒绝与进程中断组合。

正式发布检查未过，299 项问题。地点、任务、事件、替代、步行边、结局规则可用数为零。A 端可继续处理生成失败诊断、持久化、组件真机验收与性能对照。首页、设置、预览、剧情、任务、行囊、行迹和卡片可进入 UI 设计。B 端需提供通过发布校验的图、任务证据与规则，双方再联调正式状态、任意重排和结局。
