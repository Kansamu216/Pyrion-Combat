# Pyrion Combat · 通用战斗增强

## 当前进展 · 2026-12-22

alpha.8 的联动钩子在服务端闪避有效期内请求本体判定免伤。盾牌和闪避分别判断，持续伤害保留。12 项独立测试与 336 项联合测试通过。隔离客户端联动记录见主工程 docs/release/2026-12-22-survival-trail.md。未发布。

## alpha.7 历史

alpha.7 在 D:\Pyrion-Combat 独立开发。详见 [安装与验证](README.md) 和 [武器动作与连招](攻击系统设计.md)。单独构建和运行均无需漂泊之森、Curios 或引擎。保留模组 ID、六个可选网络通道和旧设置。只在检测到 pyrion 时注册 PyrionCompat.Hooks，本体接口声明位于 src/pyrionApi，仅供编译。客户端第三人称改用 PlayerPoseMixin，在外层皮肤复制前处理一次。没有修改本体源码。

原版剑、斧、三叉戟分别对应剑、斧、长矛连招。其他模组按标签和物品类型适配，整合包可以用 pyrion_combat:excluded 排除指定装备。V 保留地面翻滚、水下闪避和可配置的空中闪避。默认 CHALLENGE 在独立安装时不开放空中动作。新增 evadeMobMelee 控制普通敌对生物直接近战的前五刻避伤。漂泊之森首领仍走独立的可格挡判定。

独立构建副本与工作区 JAR 一致。独立必测 12 项、合装本体 alpha.3 必测 317 项全部通过。另验同一成品在独立环境、合装 alpha.3 的隔离世界装卸和 alpha.2 旧档加载。日志见 build/review 下的 portable-alpha7.log、combined-alpha7.log、standalone-jar-alpha7.log、standalone-remove-alpha7.log、save-with-alpha7.log、save-without-alpha7.log 与 save-previous-alpha7.log。后续优先联测实际第三方武器、第三人称姿态和多人延迟。继续使用隔离实例，保留玩家原档，不操作桌面。

## 历史进展 · 2026-12-21

独立工程与本体分开构建。先看 [安装与验证](README.md) 和 [首领挑战设计](首领挑战设计.md)。本体 0.1.0-alpha.2 保持不变，附属 0.1.0-alpha.6 已通过 314 项合装必测、成品审计和旧档隔离副本装卸。V 键随环境切换，地面翻滚消耗 30 点、水下闪避消耗 30 点、空中闪避消耗 40 点。对应冷却为 12、10、14 刻，避伤仍为 5 刻。满体力能快速翻滚三次或水下闪避三次，剩 10 点，第三次起步 2 秒后能再用一次。Stamina 按世界游戏刻计算恢复，服务端校验，stamina 是第四个可选通道。体力条使用护甲上方的独立图层，showStamina 单独控制显示。

剑、斧和长矛已接入 alpha.6。普通左键命中会建立短暂连招状态，G 键由客户端发送意图，服务端校验武器、连段、目标、体力和动作冷却。剑有退锋与穿心刺，斧有点按横抡和长按开山劈，长矛有回马刺以及水下闪避后的追潮刺。战技主目标按判定刻走 Player.attack，防御与血量限制前计算倍率。AttackMove 统一时序，CombatAttack 维护连段，AttackTargets 负责碰撞和命中，AttackAnimation 负责本机两种视角与远端粒子。新增可选 technique 和 motion 通道，旧版四通道仍可用翻滚与盾反。弓和弩仍停留在设计阶段。工具 tools/StaminaPreview.java 已离线检查像素范围。本体此前独装通过 273 项。运行测试前核对本体工程的 engine_version，独立引擎位于 D:\Pyrion-Engine。尚待实测客户端手感、真实多人延迟、第三方动作模组与普通装备通关。

## 攻击系统 · 近战已接入

见 [武器动作与连招](攻击系统设计.md)。五类武器各两条战技路线，普通攻击保持免费。alpha.6 已实现剑、斧和长矛的六条近战路线，弓和弩继续保留在设计稿。时序见 `design/attack-combos.json`。运行 `node design/check-attacks.cjs` 核对 1,010 个起手体力与连招组合。合装 GameTest 目前通过 314 项，新增 24 项攻击测试覆盖三类武器、六条战技、耐久、锋利、双灵与输入时序。

## 原始交接 · v9 基线（历史）


用户决定在新会话独立开发玩家战斗系统，降低整合包与其他战斗、动画和镜头模组的冲突风险。Pyrion-Combat 是临时目录名。这里目前只有交接和 P3 参考稿，尚未建立附属工程或产出 JAR。

## 先确认当前工作区

完整本体工程在 `D:\Minecraft-1.21.1-Mod`，Minecraft Java 1.21.1、NeoForge 21.1.268、JDK 21。先读本体 `AGENTS.md`，在工程根运行 `node docs/ops/context.cjs`，然后看 `docs/modules/combat.md`、`lossa.md` 和 `effects.md`。本次独立附属的决定优先于旧交接里的 P3 计划。

- 本轮结束时本体是 development 分支 b31e9c5 加本地未提交的修改和新增文件。以完整工作区为准，保留其他开发成果。公开仓库不含完整资源和游戏数据。
- 本地基线为 `D:\Minecraft-1.21.1-Mod-backups\20261221-lossa-p1-p2-v9\project`。交接时核对差异为 0，离线 compileJava 成功。v9 先前通过 274 项必测 GameTest，本次未重跑。附属兼容性尚未测试。
- P1 变招和 P2 玩家控制都还在本体中运行。先盘点注册点、事件、网络包、Mixin 和双方依赖，再拆分。不要直接把参考稿复制到构建目录。

## 建议的第一轮目标

本体独装能正常开服、进旧档、打过首领。附属可单独构建成另一个 JAR，允许依赖本体。本体不反向依赖附属。建议先打通沉城，再覆盖鹿王和锻造傀儡。

| 范围 | 现有入口 | 建议归属 |
| --- | --- | --- |
| 首领观察、变招、预警、实际伤害范围和独立像素特效 | src/boss-engine 下的 CombatDirector、AttackExchange、CombatWindows，以及 MinecraftCombat、LossaGuardian、LossaDuet、BossBalance | 保留在本体，确保原版走位、游泳和举盾有解 |
| 闪避、水下升降、输入、冷却和提示 | CombatStep、CombatStepClient | 迁到附属，服务端校验移动与冷却，按键可改可关闭 |
| 盾牌、精准格挡与反击 | PyrionShield、LossaGuardian、CombatWindows | 盾牌物品、基础格挡、首领伤害去重留本体。用小型事件接口传递可格挡信息、命中和处理结果，增强窗口由附属管理 |
| 玩家动画、镜头和特效 | ShieldMotion、WeaponMotion、ThirdPersonWeaponPose、PlayerModelMixin、GuardImpactMixin、BossHud | 逐项区分已有装备表现与附属增强，避免两边重复改姿态、重复发包或重复消费反击 |

v9 对照值见本体 combat.md。V 加方向闪避，默认后撤，水中可上浮、下潜和沿视线前冲。陆地冷却 26 刻，水中 22 刻，前 5 刻只避开可格挡首领攻击。双灵战中模组盾前 5 刻正面精准格挡可获得 10 刻保护及一次 18 至 32 刻的反击机会，伤害倍率 1.35。实际命中才消耗。迁移时先保留行为便于回归。

## P3 暂存稿

[四份源码](reference/p3-draft/) 是中断开发时的快照。CombatMotion.java 是新增曲线，另三份是带少量改动的完整本体文件，可同 v9 基线的 `src/main/java/dev/kansamu/pyrion/` 对比。CombatStep 增加 Accent 包与闪避通知，PyrionShield 在迎击成功时通知，LossaGuardian 在反击命中后发送接触点。尚缺 CombatResponse.receive，草稿不能直接编译。后续改用附属自己的包标识和客户端接收逻辑。

- ThirdPersonWeaponPose.animate 在 swimAmount 大于零时提前返回。水下要单独混合躯干、手臂和游泳姿态，同时检查第一人称手持物。
- 闪避做方向性侧倾和短水迹，精准格挡做盾面压回和回弹，反击做有出手、命中和收势的短弧。成功反馈跟随服务端确认，动画余势不延长免伤。镜头强度可调至零，避免抢走视角。
- 复用现有像素渲染能力与低画质回退，参考 FxFields.Style.PIXEL、FxFieldShader、RenderPolicy.useFieldShader。让玩家反馈与首领预警易于区分。

## 验收顺序

1. 检查本体独装时无附属按键、网络包、类加载依赖。以普通生存装备验证沉城各招均有应对方式。
2. 双方安装时检查 FootworkGameTest、LossaDuoGameTest、BossBalanceGameTest 的覆盖，补测无附属和装附属两条路径，确认每次闪避、格挡和反击只结算一次。
3. 检查专用服务器、多人延迟、两端安装差异、卸载附属后重进存档副本。缺少对应网络能力时安全降级或明确提示，不向未注册的客户端发包。
4. 选实际整合包里的战斗与动作模组联测，记录模组版本、按键冲突和镜头叠加。验证关闭增强后原版控制可用。

按用户偏好用源码、本地脚本和离线渲染检查，不操作桌面。需要进游戏时使用隔离试玩目录，保留已有客户端和存档。资源、视频、备份与草稿留在本地。
