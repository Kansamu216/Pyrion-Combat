# Pyrion Combat · 战斗附属

[下载 Beta 1](https://github.com/Kansamu216/Pyrion-Combat/releases/tag/v0.1.0-beta.1) · [更新日志](CHANGELOG.md) · [English](README.md)

在地面翻滚，在水下闪避。看准时机举盾，还能接上反击。剑、斧和长矛各有战技，与闪避共用一条体力槽。

## 安装

Minecraft Java 1.21.1 · Java 21 · NeoForge 21.1.268 起，限 21.1.x。

将 **pyrion-combat-0.1.0-beta.1.jar** 放进 `mods`。联机时，服务端和所有客户端都要安装相同版本。

战斗附属可独立使用。搭配[漂泊之森：燃素 Beta 1](https://github.com/Kansamu216/Wandering-Woods-Pyrion/releases/tag/v0.1.0-beta.1) 后，首领战也会接入闪避、精准格挡和反击。

## 默认按键

| 按键 | 动作 |
| --- | --- |
| **V** | 地面翻滚、水下闪避 |
| **G** | 使用手中武器的战技 |

## 开发

使用 Java 21 运行 `./gradlew clean build`，产物在 `build/libs`。默认使用接口声明。要核对主模组联动，可追加 `-PpyrionJar=../Wandering-Woods-Pyrion/build/libs/pyrion-0.1.0-beta.1.jar`。

其他模组可通过 `CombatImpactAdapter` 监听服务端战斗事件。

[贡献指南](CONTRIBUTING.md) · [构建与测试](RELEASING.md) · [代码许可](LICENSE)
