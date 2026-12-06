[English](README.md) | [简体中文](README.zh-CN.md)

# 魔幻地球 · Fantasy Earth (`earth_magic`)

`魔幻地球 (Fantasy Earth)` 是一款可独立游玩的魔幻大型模组，公开品牌、工作空间、构建产物与主命名空间已统一为 `Fantasy Earth / 魔幻地球` 与 `earth_magic`（旧 `earth_online_magic` 注册 ID 与 `earth_online_arcana.*` 玩家数据仅作为迁移兼容保留）。

本模组自带完整的入门材料、世界生成、成长路线、生物、聚落与原版兜底配方；安装《地球：核心》《地球：人类》或《玄幻地球》时自动启用可选的材料、人体与共享法力联动，但均非游玩前置。

## 目标环境与当前版本

- **Minecraft**: `26.1.2` | **NeoForge**: `26.1.2.124` | **Java**: `25`
- **Mod ID**: `earth_magic` | **当前版本**: `0.7.0-alpha.10`（开发中可玩测试版）
- **构建产物**: `neoforge-26.1.2/build/libs/earth-magic-neoforge-26.1.2-0.7.0-alpha.10.jar`

## 核心特性

- **便携冥想与回路系统**：默认 `M` 键打开奥术面板，随时随地以 72% 基础效率进行单次调谐（专注垫提供完整效率与持续专注）；默认 `B` 键消耗法力施放当前回路主动法术。
- **区块以太场与局部充能**：区块级 `AetherChunkField` 结合以太水晶、仪式、符文与炼金源项；法术图声明真实 `local_aether` AEU 消耗并在场域过稀时拒施。
- **六步独立入门旅程与实战成长收益**：研读入门笔记、完成调谐、收取设施产物、施放主动法术、消耗回蓝物品与契约使魔；耐力降低饱食消耗、护体减免战斗/跌落伤害、屏息降低水下耗氧。
- **6 种原创生物与多套程序化聚落**：包含 `AetherFox`、`ManaWisp`、`RuneWolf`、`CrystalSpider`、`RunicWatcher` 与 `ArcaneSettler`，配备独立骨架动画、自发光光环层、4 种专属粒子与女巫村落/哥布林集市/学院前哨/矮人矿坑/精灵林地等聚落（增量分帧刷怪防卡顿）。
- **基础设施与双语手册**：炼金台、符文雕刻台、仪式底座、以太晶簇与永久《野外奥术笔记》（支持中英双语 `zh_cn` / `en_us`）。

## 设计文档

- [Initial Plan](docs/initial-plan.md) · [Shared Mana and Magic](docs/shared-mana-and-magic.md) · [Ecosystem Integration Contract](docs/ecosystem-integration-contract.md) · [Large-Scale Development Plan](docs/large-scale-development-plan.md)

## 本地构建

```powershell
cd neoforge-26.1.2
.\gradlew.bat build --no-daemon --offline
```

## 治理与合规入口

- [NOTICE.md](./NOTICE.md) — 原创声明、公开规范来源与非官方关联说明
- [CONTRIBUTING.md](./CONTRIBUTING.md) — 贡献规范与双语文档同步约定
- [SECURITY.md](./SECURITY.md) — 安全政策与漏洞反馈方式
- [CHANGELOG.md](./CHANGELOG.md) — 版本变更记录
- [LICENSE](./LICENSE) — GNU AGPLv3 开源协议
