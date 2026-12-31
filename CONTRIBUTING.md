# 接手与贡献 Pyrion Combat

先读 [README](README.md) 了解安装方式，再看 [更新记录](CHANGELOG.md) 区分当前版本与历史测试结果。接手时记录 `git rev-parse --short HEAD`，从可复现的行为开始，一次 PR 聚焦一个改动。

## 构建与依赖

准备 JDK 21。仓库自带 Gradle Wrapper。[构建脚本](build.gradle) 使用 ModDevGradle 2.0.150、Minecraft 1.21.1、NeoForge 21.1.268 和 Parchment 2024.11.17。

默认使用仓库内的 API 声明编译。运行独立测试用 `.\gradlew.bat build runGameTestServer`。如需用本体 JAR 检查接口兼容性，可执行以下命令。

```powershell
.\gradlew.bat clean build "-PpyrionJar=../Wandering-Woods-Pyrion/build/libs/pyrion-0.1.0-beta.1.jar"
```

产物为 `build/libs/pyrion-combat-0.1.0-beta.1.jar`。按[模组元数据](src/main/resources/META-INF/neoforge.mods.toml)，运行需要 Minecraft 1.21.1 和 NeoForge `[21.1.268,21.2)`。本体可选，安装时支持 `[0.1.0-alpha.2,0.2)`。独立运行无需 Create、Flywheel 或 Kinetics。

## 选一个模块贡献

代码在 [dev.kansamu.pyrioncombat](src/main/java/dev/kansamu/pyrioncombat)。从 `PyrionCombat` 查看公共规则、客户端偏好和功能开关。

| 范围 | 主要入口 | 可独立验收的任务示例 |
| --- | --- | --- |
| 闪避、体力与反击 | `CombatStep`、`Stamina`、`Counter` | 扩展 `staminaBoundaries`，检查体力差一点和刚好够时的扣费 |
| 武器战技 | `CombatAttack`、`AttackMove`、`AttackTargets` | 扩展 `swordThrustDoesNotSweep`，换侧放置邻近目标，确认突刺只伤主目标 |
| 联机与本体联动 | `CombatNetwork`、`PyrionCompat` | 扩展 `mixedInstallations`，验证缺少可选通道时的功能降级 |
| 输入与表现 | `CombatStepClient`、`CombatAttackClient`、`StaminaBar`、`CombatPoses`、`AttackAnimation` | 调整体力条后，检查关闭 `showStamina` 的效果并附前后截图 |

保持服务端判定独立于客户端表现。`PlayerPoseMixin` 仅在客户端加载。本体专用调用沿用 `PyrionCompat` 的加载检查和嵌套 `Hooks`，避免独立安装时解析本体类。

## 验证与交接

[独立测试](src/standalone/java/dev/kansamu/pyrioncombat)和本体联测分开运行。以下为 [GameTest](src/gametest/java/dev/kansamu/pyrioncombat) 联测步骤。有完整本体开发工程时，在**本体工程根目录**执行以下命令，按实际目录调整脚本路径：

```powershell
.\gradlew.bat -I ../Pyrion-Combat/gradle/with-combat.gradle runGameTestServer
```

[联测脚本](gradle/with-combat.gradle) 将附属源码和测试加入本体，运行目录为附属的 `build/run-gametest`。检查日志中是否执行了 `CombatGameTest`、`AttackGameTest` 和 `NetworkGameTest` 的相关用例。

- **手测**先仅装附属，检查地面翻滚、水下闪避、体力恢复与战技。再加本体验证首领联动。网络改动另测专服同版和客户端缺少附属的情况，记录双方版本与结果。
- **公开范围**按 [MIT 许可](LICENSE) 贡献代码。正式资源目录为 `src/main/resources`，包含模组元数据、Mixin 配置和五种语言文件。遵循 [.gitignore](.gitignore)，不要加入本体 JAR、存档或日志。
- **PR 交接**写清基线提交、复现步骤、预期与实际行为、涉及模块、兼容风险和回退方法。列出构建命令、通过与失败的用例及未测项。缺少本体开发环境时注明联测缺口。

## 维护与发布

维护者复现问题后补回归用例。升级依赖时同步核对构建脚本、元数据版本范围、联测脚本和网络协商测试。发布负责人更新版本与更新记录，重新构建，核对 JAR 内的版本、资源范围和两种安装方式，再为验证过的提交打 `v<版本>` 标签，在 GitHub Release 附上可安装 JAR、兼容范围及已知问题，最后检查 README 下载链接。GitHub 自动生成的 ZIP 和 TAR.GZ 只含源码。
