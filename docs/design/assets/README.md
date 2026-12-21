# 入景 · 西湖篇 UI 素材库

项目和队伍的定稿标识见[品牌标识](../brand.md)。

当前设计顺序为 [01 首页](../01-home.md) → [02 主题风格](../02-theme.md) → [03 人物](../03-role.md) → [04 行程设置](../04-trip-settings.md)。

| 素材 | 查看效果 | 分层文件与说明 |
| --- | --- | --- |
| 首页 V2「青绿江湖」 | [首页合成图](home/preview.jpg) | [首页素材](home/README.md) · [位图](home/res/drawable-nodpi/) · [矢量图](home/svg/) |
| 主题风格与人物选择 | [总览](theme-role/overview.jpg) · [六种状态](theme-role/preview/) | [布局与文案](theme-role/README.md) · [位图](theme-role/res/drawable-nodpi/) · [矢量图](theme-role/svg/) |
| 备选四角色 | [画坊学徒、绣坊绣娘、江湖行客、采花姑娘](role-alt/role_overview.jpg) | [备选说明](role-alt/README.md) · [位图](role-alt/res/drawable-nodpi/) · [角色数据](role-alt/roles.json) |
| 三套素材共用控件 | 笔刷按钮、声音、箭头、选中圈和印记 | [共用位图](shared/res/drawable-nodpi/) · [共用矢量图](shared/svg/) |

![选择主题风格及爱情传说下的三个人物](theme-role/overview.jpg)

## 查找和复用

1. 在[资源总表](catalog.csv)中搜索资源名。`relative_path` 相对本目录，`used_by` 列出使用该图的素材包。总表包含 49 张 PNG、9 张 JPEG 和 11 个 SVG，合成预览不计入组件数。
2. 使用单页时组合该页专属目录和 `shared` 里的对应控件。相同文件按 SHA-256 去重，原资源名保留。SVG 与同名 PNG 选择一种导入，避免 Android 资源冲突。
3. 预览按[主题人物配置](theme-role/assets/theme_role_preview.json)联动。爱情传说有三位示例人物，知己之交和红色文化只提供画卷与题字。备选稿的 `roles.json` 独立使用。

## 来源

| 原素材包 | 项目目录 |
| --- | --- |
| `Everlogue_Home_V2.zip` | `home` 和 `shared` |
| `Everlogue_Theme_Role.zip` | `theme-role` 和 `shared` |
| `Everlogue_Role_02.zip` | `role-alt` 和 `shared` |

原先的[身份选择稿](../archive/02-role.md)与[故事主题稿](../archive/03-theme.md)保留在归档目录。这里的配置供设计预览使用，未接入正式数据和 Android 构建。
