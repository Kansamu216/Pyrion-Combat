# Pyrion Combat 0.1.0 Beta 1

- Removed the extra chime that played after a successful counter.

# Pyrion Combat 0.1.0-alpha.9

公开测试版，面向 Minecraft Java 1.21.1 与 NeoForge 21.1.268。

- 新增 `AttackDescriptor` 和服务端权威 `CombatImpact`
- 新增 `CombatImpactAdapter`，为 Boss AI、技能判定和特效引擎提供 BOSS_AI、SKILL、EFFECT 三个监听通道
- 新增命中和未命中客户端反馈，包括粒子、音效、第一人称手部后坐和第三人称模型后坐
- 增加翻滚、水下闪避、精准格挡与命中反馈的表现冲突门控
- 独立 GameTest 达到 26 项，覆盖命中结果、反馈契约、适配层分发和异常隔离

已验证

- `compileJava`、`compileStandaloneJava`
- `verifyStandaloneLinks`
- 26 项独立 GameTest
- 1,010 个攻击路线与起始体力组合

已知范围

- 尚未完成真实客户端启动、录屏和多人延迟验证
- 尚未完成漂泊之森本体的实际客户端联测
- 1.20.1 Forge 适配仍未开始
# Pyrion Combat 0.1.0-alpha.8

公开测试版。支持独立运行，与漂泊之森：燃素 `0.1.0-alpha.5` 一起安装时启用首领战联动。仓库包含完整源码、五种语言文件、Gradle Wrapper 和独立测试入口。

- 按 V 可在地面翻滚、水下闪避，或在指定首领场地空中变向。成功闪避有 5 刻避伤窗口。
- 剑、斧、长矛共六种战技。用 G 衔接命中后的连招，和闪避共用体力。支持盾牌迎击后的反击。
- 服务端按玩家协商功能。缺少战技通道时基础闪避仍可独立工作。可以单独关闭按键、姿态或战技。

构建需要主模组 Alpha5 JAR 作为可选联动 API 输入。战斗 JAR 本身不会把主模组、引擎、机械动力或 Flywheel 打进去。

## 构建和验证

需要 Java 21、Minecraft 1.21.1 和 NeoForge 21.1.268。仓库自带 Gradle Wrapper。

```powershell
.\gradlew.bat clean build -PpyrionJar=D:/Minecraft-1.21.1-Mod/build/libs/pyrion-0.1.0-alpha.5.jar
```

独立 GameTest、联测 GameTest 和手动客户端检查分别记录在 `RELEASE_READINESS.md`。真实多人延迟、第三方武器和不同按键布局仍需继续验证。

# Pyrion Combat 0.1.0-alpha.6

《漂泊之森》的可选战斗附属首次独立发布。此版本仅提供源码和版本说明，GitHub 自动生成的 ZIP 和 TAR.GZ 是源代码归档。

- 按 V 可在地面翻滚、水下闪避，或在指定首领场地空中变向。成功闪避有 5 刻避伤窗口。
- 剑、斧、长矛共六种战技。用 G 衔接命中后的连招，和闪避共用体力。支持盾牌迎击后的反击。
- 服务端按玩家协商功能。缺少战技通道时基础闪避仍可独立工作。可以单独关闭按键、姿态或战技。

## 历史说明

Alpha6 的测试数量和旧构建依赖只保留作历史记录。当前构建请以 Alpha8 文档为准。

