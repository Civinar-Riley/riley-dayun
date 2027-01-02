<div align="center">

<h1>🚛 莱利的大运</h1>

**Minecraft Java 版 1.21.1 的双座五轴半挂重卡模组。开到矿区，装满三页货，再和朋友一起把车倒进仓库。**

![Minecraft](https://img.shields.io/badge/Minecraft-1.21.1-49743a?style=flat-square)
![NeoForge](https://img.shields.io/badge/NeoForge-21.1.268-c75b24?style=flat-square)
![Java](https://img.shields.io/badge/Java-21-23547b?style=flat-square)
[![License: MIT](https://img.shields.io/badge/License-MIT-39765a?style=flat-square)](LICENSE)

[项目简介](#-项目简介) · [界面预览](#-界面预览) · [功能特性](#-功能特性) · [快速上手](#-快速上手) · [安装](#-安装) · [使用指南](#-使用指南)

[限制与已知问题](#-限制与已知问题) · [仓库结构](#-仓库结构) · [常见问题](#-常见问题) · [版本历史](#-版本历史) · [声明与授权](#-声明与授权) · [致谢](#-致谢)

</div>

---

## 📖 项目简介

![林间停车区的白色五轴厢式半挂重卡，左侧可见驾驶门、踏板和油箱](previews/gameplay/front.webp)

这辆车长 10.6 格，宽 2.6 格，高 3.65 格。车头拐过去了，挂车还会往弯里切。低速打满方向时，后三轴中心比牵引点向内多走约 2 格。绕树时晚一点打方向，给车尾留出空间。

**[下载正式版 0.1.1（JAR）](https://github.com/Civinar-Riley/riley-dayun/releases/download/v0.1.1/riley-dayun-1.21.1-0.1.1.jar)** · [发布说明](https://github.com/Civinar-Riley/riley-dayun/releases/tag/v0.1.1) · [安装与构建](#-安装) · [测试与校验](docs/试玩验收.md#terrain-speed) · [首版设计计划书](docs/设计计划书.md)

**0.1.1 爬坡与提速修复版**支持连续整格台阶、楼梯和半砖坡，前进 / 倒车上限提高至 18 / 5 格/秒。见[本轮构建与验证](docs/试玩验收.md#terrain-speed)。

## 📷 界面预览

以下均为游戏内截图，点击可看大图。装卸画面里车上有 81 格货，第一页已满，第二页占了 27 格。

![“莱利的大运”专属创造模式标签页，集中展示重卡、轮轴、车头和货厢总成](previews/gameplay/creative-tab.png)

| [侧面模型与五根车轴](previews/gameplay/side.webp) | [打开尾门后的货箱](previews/gameplay/loading.webp) |
| --- | --- |
| ![五轴侧视](previews/gameplay/side.webp) | ![半载时的对开门和两组货箱](previews/gameplay/loading.webp) |
| [第一人称驾驶室](previews/gameplay/interior.webp) | [第三人称跟车](previews/gameplay/drive.webp) |
| ![左舵方向盘和仪表台](previews/gameplay/interior.webp) | ![前进时的偏置视角](previews/gameplay/drive.webp) |
| [贴墙时换到开阔一侧](previews/gameplay/sidewall.webp) | [低顶隧道内倒车](previews/gameplay/tunnel-reverse.webp) |
| ![镜头移到远离石墙的一侧，能看见车头前的道路](previews/gameplay/sidewall.webp) | ![降低镜头后，车尾两角与两侧墙壁间的空隙清晰可见](previews/gameplay/tunnel-reverse.webp) |
| [满载连续上整格台阶](previews/gameplay/continuous-climb.webp) | [满载达到 18 格/秒](previews/gameplay/top-speed.webp) |
| ![162 格满载重卡连续爬升，仪表显示车况 100](previews/gameplay/continuous-climb.webp) | ![满载越坡后以 18 格/秒行驶，车况仍为 100](previews/gameplay/top-speed.webp) |

[低树冠](previews/gameplay/canopy.webp) · [隧道内前行](previews/gameplay/tunnel.webp) · [入夜后的车灯](previews/gameplay/dusk.webp) · [倒车视角和仪表栏](previews/gameplay/reverse.webp) · [三页货厢](previews/gameplay/cargo.png) · [燃料箱](previews/gameplay/fuel.png) · [车辆管理](previews/gameplay/manage.png)

## ✨ 功能特性

| 在车上 | 玩法 |
| --- | --- |
| 🚛 驾驶 | 平地最高 18 格/秒，倒车最高 5 格/秒。能连续通过整格台阶、楼梯和半砖坡；空载约 4.5 秒、满载约 5.65 秒达到前进极速 |
| 🚦 行车反馈 | 仪表栏显示挡位、速度、续航、货量和车况。启动、柴油机、气刹和双音喇叭各有音效 |
| 🛡 撞击 | 车速达到 6 格/秒时，正面撞击可伤害并击退敌对生物。玩家还受服务器 PvP、队伍友伤和车辆设置约束 |

| 在车旁 | 玩法 |
| --- | --- |
| 📦 尾门 | 3 页共 162 格，能装有物品的原版潜影盒。车尾分段灯和开门后的货箱表示装载量 |
| ⛏ 油箱 | 每份煤炭或木炭提供 200 格续航。前进和倒车都计程，创造模式驾驶免耗煤 |
| 🔧 车辆管理 | 放车者是车主，可分别开放驾驶权和货厢权，也可发起救援或收回空车 |

**[14 项专属进度](previews/gameplay/advancements.png)**　从亲手合成三大件，到带朋友出发、倒车停稳、满载跑完 200 格。获得任一车辆总成或重卡就能解锁进度页。已有车的玩家直接上车也能解锁。

## 🚀 快速上手

1. [装好模组](#-安装)，进入创造世界。点击创造物品栏顶部的翻页箭头，在“莱利的大运”专属标签页中取出“大运厢式半挂重卡”，轮轴、车头和货厢总成也集中在此页。
2. 找一块平地，面向出发方向，瞄准地面方块的顶面。绿色轮廓表示可以放车，黄色一端是车头。右键放下，车尾就在点击处附近。
3. 右键左门坐进驾驶位。按 **W** 起步，**A / D** 转向。朋友可以右键右门上副驾。
4. 按住**空格**直到仪表栏显示 **P**，按潜行键下车。走到车尾右键，看到 1、2、3 三个页签就能装货。

## 📦 安装

使用 **Java 21、Minecraft 1.21.1、NeoForge 21.1.268**。这是本次测试组合，无需额外车辆框架或动画库。[模组清单](src/main/resources/META-INF/neoforge.mods.toml)列出了兼容范围。

1. 下载 [`riley-dayun-1.21.1-0.1.1.jar`](https://github.com/Civinar-Riley/riley-dayun/releases/download/v0.1.1/riley-dayun-1.21.1-0.1.1.jar)。文件大小和 SHA-256 见[成品校验](docs/试玩验收.md#terrain-speed)。
2. 将成品放入游戏实例的 `mods/`。联机时，服务端和每位玩家都装同一版，移除重复的旧版。
3. 启动游戏，在模组列表中查找“莱利的大运”。首次试驾建议新建测试世界。

从源码构建时，在仓库根目录运行 `./gradlew clean build`，Windows 用 `.\gradlew.bat clean build`。成品位于 `build/libs/`。带 `-verification` 后缀的包仅用于开发验收。

## 🧭 使用指南

**生存造车**　按[工作台配方图](previews/design/truck-crafting.png)做 5 套轮轴、1 个车头、1 个货厢，再总装。共需 64 个铁锭（其中 36 个做成 4 个铁块）、20 份煤炭或木炭、6 个白色羊毛、2 个玻璃、1 份红石粉、1 个熔炉和 3 个箱子。新车油箱为空，另备行车用煤。

| 默认操作 | 作用 |
| --- | --- |
| **W / S** | 前进时按 S 刹车，停稳后松开再按 S 才倒车。从倒车切回前进同理 |
| **A / D** · **V** | 默认倒车时 A 让车尾向左，D 让车尾向右。按 V 切换为手动控制前轮 |
| **空格** · **潜行键** | 手刹驻车，然后下车。满载从极速用脚刹需约 12.7 格，手刹需约 8.9 格 |
| **H** · **L** | 按住 H 鸣笛，松开停止。驾驶时点按 L 开关前灯，长按只切换一次。下车后 L 仍打开进度页 |
| **F5** · **K** | F5 切换游戏视角。K 开关自动跟车，开启时倒车镜头会转向车尾 |
| 右键侧面油箱 | 停稳驻车后添加煤炭或木炭。拿铁锭潜行右键油箱，每个修复 20 点车况 |
| 右键尾门 | 各人可独立翻页。快速存入优先填当前页，放不下再找其他页 |
| 车主潜行右键驾驶室 | 管理权限、扶正救援或收车。驾驶和货厢默认仅车主可用，副驾不受这两项限制 |

**自动跟车**　贴墙时，镜头会尝试换到开阔的一侧。低树冠或隧道顶挡住两侧视线时，镜头会暂时移到驾驶位，倒车时压低到能看见车尾两角的高度。回到开阔路面后自动恢复，无需再按 F5。

服主可在 `config/riley_dayun-server.toml` 设置 `damagePlayers = false`，关闭车辆对玩家的撞击伤害与击飞。允许撞人时，直接伤害最高 8 点，即 4 颗心。

**查看进度**　下车后按 **L**，选择“莱利的大运”。同一对司机和乘客一起行驶 5 格，两人都能获得“捎你一程”。“一格不剩”归填满最后一个空货格的人。“一趟搬完”要求 162 格都有货，司机全程留在驾驶位，累计行驶 200 格。中途可以停车，离开驾驶位或空出货格会重新计程。

## 🚧 限制与已知问题

- 车头与挂车固定连接。直线进门至少留 **3 格宽、4 格高**，斜进和坡顶要再留余量。
- 不能开车穿传送门。清空货厢、让所有人下车、关闭装卸界面，背包留一个空格，再收车过门。油量零头和车况随车保留。
- 灯具会发亮，沿途方块不会被照亮。第三方背包、整合包兼容性和公网延迟下的驾驶体验仍待验证。

## 📁 仓库结构

| 位置 | 内容 |
| --- | --- |
| [src/main](src/main/) | 车辆、驾驶、交互、模型、音效、配方与本地化 |
| [src/test](src/test/) · [src/verification](src/verification/) | 驾驶计算、游戏测试、单人试驾与联机验收 |
| [tools](tools/) | 贴图、配方和声音的生成脚本，以及[单人、双人和车队试驾](docs/试玩验收.md#trials)入口 |
| [previews/gameplay](previews/gameplay/) | 客户端实机图集 |
| [previews/design](previews/design/) | 原创设计图稿，包括[外观](previews/design/truck-concept.png)、[比例](previews/design/truck-dimensions.png)、[转弯](previews/design/truck-turn.png)、[装卸](previews/design/truck-loading.png)和[合成](previews/design/truck-crafting.png) |

正式设计图和实机截图保留在 `previews/` 并纳入版本控制。构建、试驾输出和临时源码快照放在 `build/`、`run*/` 和 `.local/`，均由 `.gitignore` 排除。本地 `releases/` 仅保留当前正式版 JAR 与 SHA-256 校验文件；历史版本从发布页获取。

## ❓ 常见问题

**关上尾门后为什么踩油门还不走？** 先确认无人打开货厢或油箱。等尾门完全关好，松开再按 W。仍未起步时，检查续航和车况。

**车坏了，货物怎么办？** 车况归零会抛锚，货物仍在车内。驻车后能卸货、修理，也能在清客后带货救援。救援成功有 30 秒冷却时间。

**司机掉线会把车带走吗？** 车辆会减速驻车，副驾不会接管。两人陆续下线并重启服务端的结果见[满载重启验收](docs/试玩验收.md)。

## 🕘 版本历史

<details>
<summary>查看正式版与历次试玩版</summary>
<br>

| 版本 | 文件与范围 |
| --- | --- |
| [0.1.1 正式版](https://github.com/Civinar-Riley/riley-dayun/releases/tag/v0.1.1) | 修复连续台阶、坡顶与陡坡后轮的支撑误判，提高前进、倒车和爬坡速度，同步调整加速、刹车与仪表。见[验证记录](docs/试玩验收.md#terrain-speed) |
| [0.1.0 正式版](https://github.com/Civinar-Riley/riley-dayun/releases/tag/v0.1.0) | 新增 14 项中英文进度，覆盖造车、驾驶、双人同行、货运和维护。见[正式版验收与校验](docs/试玩验收.md#v010) |
| 0.1.0-alpha.4 | 修复驶出浅沟时误停、贴墙与低顶下镜头被车厢挡住的问题。见[34 项游戏测试、试驾和成品校验](docs/试玩验收.md#alpha4) |
| 0.1.0-alpha.3 | 修复过坡顶误停，补充坡道、绕树倒车入库和满载运输测试。见[验收记录](docs/试玩验收.md#alpha3) |
| 0.1.0-alpha.2 | 修复驾驶时短按 L 误开进度页、车灯未切换的问题。新增[满载车队测试与成品校验](docs/试玩验收.md#alpha2) |
| 0.1.0-alpha.1 | `riley-dayun-1.21.1-0.1.0-alpha.1.jar`，双座驾驶、三页货运、车辆音效、维修与联机。见[测试记录和校验值](docs/试玩验收.md#alpha1) |

</details>

## 📜 声明与授权

© 2026 Civinar-Riley。本项目采用 [MIT 许可证](LICENSE)。第三方组件遵循各自的许可证。

[0.1.0 正式版](https://github.com/Civinar-Riley/riley-dayun/releases/tag/v0.1.0) 的 MIT 许可证单独随发布页提供。此后从主分支构建的 JAR 内含 `META-INF/LICENSE`，因此校验值与原始发布包不同。

## 🙏 致谢

感谢 NeoForge 项目提供模组加载、网络同步和游戏测试支持。
