# P0.3 图与约束求解选型

2026-12-20 · B0-3、B0-4。结论限于 Windows 11 AMD64、CPython 3.12.7 下的合成小图。采用 NetworkX 表达有向边和独立复算路径成本，采用 OR-Tools CP-SAT 处理离散选择、顺序及整数分钟预算。单纯按最短步行时间选路可能使线索取得顺序失效。

## 来源和复用边界

| 原始资料与版本 | 许可核对 | 复用范围与团队工作 |
|---|---|---|
| NetworkX 3.7 [shortest_path 示例](https://networkx.org/documentation/stable/reference/algorithms/generated/networkx.algorithms.shortest_paths.generic.shortest_path.html) | [BSD-3-Clause](https://github.com/networkx/networkx/blob/main/LICENSE.txt) | 直接依赖图结构和路径算法。团队定义业务节点、方向、边权来源及地点与事件的映射 |
| OR-Tools 9.15.6755 [CP-SAT 官方示例](https://developers.google.com/optimization/cp/cp_solver) | [Apache-2.0](https://github.com/google/or-tools/blob/stable/LICENSE) | 使用 Python 建模和求解接口。团队定义时间核算、先后依赖、目标函数与独立检查。不能将 UNKNOWN 解释为已证明无解 |
| StoryPlaces [技术说明与 JSON 2.0](https://storyplaces.soton.ac.uk/software.php)、[格式定义](https://github.com/storyplaces/schema-conversion/blob/master/schema/story.schema.02.json) | [ReadingTool 保存的原版权声明](https://github.com/StoryMINE/ReadingTool#original-copyright-notice) 列出源码与二进制再分发条件，未据此推定其他仓库或内容的许可 | 借鉴页面关联位置、条件及状态变化的表达。沿用项目自身内容包和 TripService 写入边界，不导入其代码、格式文件或故事 |
| Fox、Gerevini、Long、Serina，ICAPS 2006，[Plan Stability: Replanning versus Plan Repair](https://lpg.unibs.it/lpg/pubblications/ICAPS06.pdf)，论文中的 LPG-adapt | 引用论文的方法，未确认对应实现的可复用许可和二进制版本，不引入程序或源代码 | 借鉴以原计划为参照、同时考察可行性与计划改动量的实验思路。后续由团队实现历史冻结、证据缺口、亲见限制、选择后果保留及替代代价 |

上表版本指本地安装版本、格式版本或论文年份。在线示例按原问题重建并增加断言。当前仅前两项为软件依赖。正式分发前再核对随包许可和通知文件。

## 怎样复核

按 [后端说明](../backend/README.md) 安装依赖，在仓库根目录运行：

```powershell
.\.venv\Scripts\python.exe -m pytest backend/tests/test_solver_smoke.py -q -s -W error
```

[测试代码](../backend/tests/test_solver_smoke.py) 先检查五点链的 0 到 4 最短路径，再验证三个整数变量各取 0 至 2 且 x 与 y 不同。合法赋值不唯一。

三点样例从 A 出发，B、C 各访问一次，不返程，只计算步行。A→B 为 4 分钟，A→C 为 2 分钟，B→C 为 5 分钟，C→B 为 3 分钟。只有两种顺序，能直接手算验证。

| 预算 | 前置要求 | 可独立核对的结果 |
|---|---|---|
| 9 分钟 | B 取证后才能在 C 使用 | A→B→C，4 + 5 = 9，OPTIMAL |
| 8 分钟 | 同上 | 唯一合法顺序需要 9 分钟，INFEASIBLE |
| 8 分钟 | 取消先后要求 | A→C→B，2 + 3 = 5，OPTIMAL |

三点测试用同一张图生成边选择变量，并用 NetworkX 复算求解顺序的成本。此处不包含真实地理数据、剧情生成、等待、任务时长或动态修复。计时只用于确认运行，不能推断正式数据规模下的性能。
