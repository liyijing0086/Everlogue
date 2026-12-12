# 入景 · 西湖篇 | 03 选择人物

顶部显示[上一步](02-theme.md)选定的主题，保留「切换主题」入口。切换后只展示新主题关联的角色。原先选中的人物若已不适用，清除选择。

| 爱情传说示例 | 立绘 | 头像 | 竖排题签 |
| --- | --- | --- | --- |
| [白素贞](assets/theme-role/preview/03_bai.jpg) | `portrait_bai` | `avatar_bai` | `name_bai` |
| [许仙](assets/theme-role/preview/03_xu.jpg) | `portrait_xu` | `avatar_xu` | `name_xu` |
| [小青](assets/theme-role/preview/03_qing.jpg) | `portrait_qing` | `avatar_qing` | `name_qing` |

滑动立绘、点两侧箭头或头像时，一起切换人物、题签、小传与选中标记。点击「确认人物」后把主题和人物带入[行程设置](04-trip-settings.md)。

[示例配置](assets/theme-role/assets/theme_role_preview.json)按主题从 `themeRoles` 选取并排序，再从 `roles` 读取立绘与头像。角色小传跟随主题关联，允许同一人物在不同主题下使用不同介绍。[备选四角色](assets/role-alt/README.md)单独保存，未绑定本页主题。

[查看原始设计图](references/03-role.png)
