# Pyrion Combat · 战斗附属

地面翻滚、水下闪避、精准格挡与反击，搭配剑、斧和长矛的专属战技。

版本 `0.1.0-beta.1` · Minecraft Java `1.21.1` · NeoForge `21.1.268+` · Java `21`

## 安装

Pyrion Combat 可以独立运行，不需要主模组、机械动力、Flywheel、Kinetics、Curios 或 JEI。把 JAR 放进 `mods` 即可。联机时客户端和服务端安装相同版本。

搭配漂泊之森：燃素 `0.1.0-beta.1` 时，会启用首领闪避、盾反和战斗节奏联动。它仍然是独立附属，主模组 JAR 不会被打进来。

下载当前预发布版请前往 [GitHub Release](https://github.com/Kansamu216/Pyrion-Combat/releases/tag/v0.1.0-beta.1)。

## 内容

- 地面翻滚、水下闪避、空中闪避、体力条与急停
- 剑、斧、长矛的普通连段和战技
- 精准格挡、反击和首领战联动
- 服务端权威判定与客户端动作反馈
- `CombatImpactAdapter` 为 Boss AI、技能判定和特效引擎提供稳定监听通道

## 构建

使用 Java 21。默认构建使用接口声明，也可以按下例传入主模组 JAR 核对联动接口。

```powershell
.\gradlew.bat clean build -PpyrionJar=../Wandering-Woods-Pyrion/build/libs/pyrion-0.1.0-beta.1.jar
```

构建产物位于 `build/libs`。战斗附属不会把主模组打进 JAR。

## 许可证

源码采用 [MIT License](LICENSE)。
