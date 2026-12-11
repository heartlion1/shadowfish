# ShadowFish 钓鱼

1.12.2（网易 / Spigot）钓鱼插件，**ShadowUI 前置**：装了 ShadowUI 的玩家用和风像素面板和屏幕下方的搏鱼 HUD，
没装的玩家自动退回箱子界面和动作栏 / Boss 条文字。按 DreamFish 独立开发计划做，配置、语言文件、指令和权限沿用 DreamFish 的写法。

钓鱼只给鱼、经验、钱和任务进度，不给任何战斗材料或属性。

## 功能

- **兼容 DreamFish 的配置**：`fish.yml`、`bait.yml`、`lang_zh.yml`、`placeholder.yml` 键名照 DreamFish；
  第一次启动时如果有 `plugins/DreamFish/`，会把它整个复制到 `plugins/ShadowFish/`（原文件不动）。
  本插件新加的配置都在 `Configuration.Shadow.*`，新加的文案都在语言文件的 `Shadow:` 段，原有的键一个没改名。
- **饵**：背包里有饵就自动挂（优先 `/bait use` 选的 → 上次用的 → 背包里第一种能用的），等级和权限不够的饵不会挂；
  `As_Bait: true` 的鱼本身也是饵（活饵）。
- **掉落**：按挂的饵抽鱼（权重 `Possibility`），再按成功率（`Success_Rate` + 等级「效率」加成）判定上钩；
  `Treasure.Enable_Replace_Fish: false` 时杂物不进池子。
- **拟真搏鱼**（`Fishing.Enable_Realistic`）：鱼上钩后右键收线、左键松线。鱼会「挣扎」和「歇气」交替，
  挣扎时硬收张力会涨、线会断；一秒多不收线，线就松了，鱼会往外跑；把鱼拉到脚下就钓上来。超时算鱼跑了。
  搏鱼时鱼钩（和一个可选的水下实体）会跟着鱼在水里移动，别的玩家也看得到。
- **等级**：经验公式和计划一致（`A·lv² + B·lv + C`），满级 30；等级给捕获率、张力上限、收线速度加成。
- **防挂机**：连续几竿站着不动不转视角就不出鱼；也可以接 iAFK 之类插件的 PAPI 变量。
- **基本货币走 Vault**：卖鱼、买饵、卖饵都通过 Vault（GemsEconomy 之类注册到 Vault 的经济插件都行）；每笔卖鱼写日志。
  卖鱼也可以改成执行命令（`Economy: command` + `Sell_Command`，比如 `geco give {player} {amount}`）。
  没有可用的 Vault 经济时，卖鱼前就提示，鱼不会被拿走。
- **数据**：SQLite（单服）或 MySQL（多个子服共用，`Server_Identifier` 做表名前缀）；定时、下线、关服都会存。
  数据库读失败的玩家不会被写回，避免空数据覆盖真进度。数据库口令只在 config.yml 里读，不写日志。
- **PlaceholderAPI**：`%dreamfish_xxx%` 和 `%shadowfish_xxx%` 都能用：
  `level` `exp` `exp_next` `total_caught` `species` `species_total` `bait` `caught_<鱼id>`。
- **SkillAPI**（可选）：钓到鱼时按 `Exp × Support_SkillAPI_Multiplier` 给技能经验。
- 钓到鱼时执行条目里的 `Commands`（`<player>` / `{player}` / `%player%` 换成玩家名），方便接 BetonQuest。

## 界面

| 玩家 | 菜单 | 搏鱼 |
|---|---|---|
| 客户端装了 ShadowUI | 和风像素面板：左边 7 个页签（主页、我的数据、图鉴、向导、买饵、卖饵、卖鱼），右边 9×4 格子 + 说明 + 按钮 | 屏幕下方的 HUD：鱼名、提示（挣扎 / 歇气 / 掉头）、水面上游动的锦鲤（远近）、张力条、鱼力条；咬钩时屏幕中间弹「有鱼咬钩！」 |
| 没装 ShadowUI | 箱子界面，同样 7 页 | 动作栏或 Boss 条文字（`Information_Type`） |

默认主题「和风像素」：朱漆边框、藏青标题栏、和纸底、提灯、樱花、浪花、锦鲤。
插件第一次启动会把资源包放到 `plugins/ShadowFish/resourcepack/ShadowFish-wafu-1.12.2.zip`，装了 ShadowUI 的客户端要装这个资源包才看得到贴图。
不想要贴图：`Configuration.Shadow.ShadowUI.Theme: plain`（ShadowUI 自己画按钮，客户端不用装资源包）。
面板主题在 `plugins/ShadowFish/panels/*.json`，可以改颜色、贴图前缀。

## 指令和权限

主指令 `/shadowfish`，别名 `/dreamfish`、`/sfish`（BetonQuest 里的 `sudo dreamfish …` 不用改）。权限节点沿用 `dreamfish.command.*`。

| 指令 | 说明 | 权限（默认） |
|---|---|---|
| `/shadowfish [menu [页]]` | 打开钓鱼菜单（页：main player career guide buy sellbait sellfish） | `dreamfish.command.menu`（所有人） |
| `/shadowfish help` | 帮助 | `dreamfish.command.help`（所有人） |
| `/shadowfish stats [玩家]` | 钓鱼数据（看别人要 `.stats.other`） | `dreamfish.command.stats`（所有人） |
| `/shadowfish list [fish\|bait]` | 列出鱼和饵 | `dreamfish.command.list`（所有人） |
| `/bait use <饵>`、`/bait list` | 选要挂的饵、看背包里的饵 | `dreamfish.command.bait`（所有人） |
| `/shadowfish load <玩家> <饵> [数量]`、`/bait load …` | 给饵（控制台可用） | `dreamfish.command.load`（OP） |
| `/shadowfish level\|exp set\|add\|take <玩家> <数>` | 改等级 / 经验（离线玩家也行） | `dreamfish.command.level` / `.exp`（OP） |
| `/shadowfish reload` | 重读配置；config.yml 坏了会保留旧配置 | `dreamfish.command.reload`（OP） |
| `/shadowfish test catch\|roll\|info …` | 测试服用：直接走钓获流程、模拟抽 N 次、看防挂机状态。要先开 `Shadow.Test_Commands` | `dreamfish.command.test`（OP） |

## 新增配置（`Configuration.Shadow`）

见 `plugin/src/main/resources/Configuration/config.yml` 里的注释：`Import_DreamFish`、`Economy`、`Sell_Command`、
`Sell_Rounding(_Digits)`、`Log_Sales`、`Bait_Sell_Ratio`、`Junk_Types`、`Test_Commands`、`Anti_Afk.*`、
`ShadowUI.Menu / Hud / Theme`、`Fight.Show_Entity / Timeout_Seconds / Start_Distance`。

## 构建

需要 JDK 8 以上和 Gradle 8（或用 `./gradlew`）。

1. spigot-api 1.12.2 的 jar 不入库：把 `spigot-api-1.12.2-R0.1-SNAPSHOT.jar` 放到
   `libs/maven-repo/org/spigotmc/spigot-api/1.12.2-R0.1-SNAPSHOT/`（pom 已经在那里）。
2. `./gradlew build` —— 用仓库里的 ShadowUI 和 PlaceholderAPI 编译桩编译；
   `./gradlew build -PshadowuiJar=路径/ShadowUIPlugin-1.0-SNAPSHOT.jar` —— 对真实的 ShadowUI 编译。
3. 插件 jar 在 `plugin/build/libs/ShadowFish-<版本>.jar`。ShadowUI、PlaceholderAPI、Vault、SkillAPI 都不打包进去。

改了贴图画法后重新生成贴图和资源包（需要 Python 3 + Pillow）：

```
python3 tools/themes/draw_wafu_fish.py --preview build/preview
```

### 代码结构

- `core/`：不依赖 Bukkit 的部分（配置解析、掉落、等级、防挂机、搏鱼模拟、数据库），有单元测试。
- `plugin/`：Bukkit 插件（事件、菜单、HUD、指令、Vault / PAPI / SkillAPI 接入）。
- `stubs/`：ShadowUI 和 PlaceholderAPI 的编译桩，只用于编译。
- `resourcepack/`：拆开的贴图（`tools/themes/draw_wafu_fish.py` 生成）。

## 测试

`./gradlew test`：24 个测试，包括样例配置解析、掉落和成功率、等级曲线、防挂机、搏鱼模拟（会玩的人大多能钓上、
一直狂按会断线、什么都不按不会钓上）、SQLite 和 MySQL（H2 模拟）存取、代码里用到的文案键都在 lang_zh.yml 里、
HUD JSON 合法、用到的贴图都画了。还没在游戏里跑过。
