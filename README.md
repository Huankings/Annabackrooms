# Annabackrooms

SP-Backrooms Revamped 1.1.8 的 Minecraft 1.21.1 Fabric 移植工程。沿用原作者 SpacePotato、Herr Chaos 等人的代码、素材和署名。Java 根包为 `annina`，模组与存档命名空间保留 `spb-revamped`。这是独立模组，运行时不需要 Wathe。本次未迁移 SPV_addon。

## 安装

1. 客户端和服务端都选择 Minecraft 1.21.1、Fabric Loader 0.16.10 和 Java 21。
2. 将 [联机测试目录](build/playtest/mods/) 的四个 JAR 复制到双方的 `mods` 目录。已有相同依赖时先核对版本，避免重复。只拿后室本体时，另装下表中的三个外部依赖。
3. 使用全新存档。先确认客户端可以创建世界、进入后室，再按 [多人测试流程](MULTIPLAYER_TEST.md) 组队。未验证 1.20.1 存档升级，不要直接覆盖旧存档。

| 组件 | 使用版本 | 安装方式 |
| --- | --- | --- |
| 后室本体 | 1.1.8+annina.1 | 取 build/libs 中不含 sources 的 JAR |
| Fabric API | 0.116.7+1.21.1 | 双方安装 |
| GeckoLib | 4.7.6 Fabric 1.21.1 | 双方安装 |
| Simple Voice Chat | 1.21.1-2.6.4 Fabric | 双方安装 |
| Veil | 1.0.0.150 | 本体内嵌 |
| Cardinal Components API | 6.1.1 的 base、entity 和 world | 本体内嵌 |
| MidnightLib | 1.5.7-fabric | 本体内嵌 |
| Mod Menu | 11.0.3 | 客户端可选，便于调整画面 |

原模组声明与 Sodium、Iris、Lithium、Indium、OptiFine、Phosphor、Create 和 Modern Industrialization 冲突。测试时请用干净的实例。新光源、阴影和后处理使用指定版本的 Veil，不建议额外装另一份。着色器和计算绘制依赖显卡及驱动能力，当前配置未覆盖所有硬件。

## Modern UI 兼容测试

客户端可选装 Modern UI 和它的前置 Forge Config API Port。保留原版字体文件和 Veil ImGui，无需额外启动参数，服务端也无需为此安装 Modern UI。后室仅在 Veil 构建编辑器字体图集前跳过 `modernui:jetbrains-mono-medium`，Modern UI 仍会加载自己的字体。

本机副本使用 Minecraft 1.21.1、Java 21、Fabric Loader 0.17.2 和 Fabric API 0.116.19+1.21.1。后室、GeckoLib、Simple Voice Chat 与上表一致，另装以下四个模组。

| 模组 | 已验证版本 |
| --- | --- |
| Modern UI | 3.12.0.2 |
| Forge Config API Port | 21.1.6 |
| Entity Model Features | 3.0.7 |
| Entity Texture Features | 7.0.6 |

本组合已通过连续三次启动、中文聊天和物品提示、窗口与全屏切换、资源包切换、主菜单和游戏内资源重载、六个后室层级的调试传送、返回主世界及重新进档。单人验证包含手电、阴影和生存体力条。自然过层及真人联机需按 [多人测试流程](MULTIPLAYER_TEST.md) 另测。

### 本机复测

在 PCL 中选择隔离版本 `Annabackrooms-1.21.1-CompatTest`。可复用单人存档“Modern UI 兼容测试”（种子 441122）。原实例 `1.21.1-Fabric 0.17.2` 保留作故障对照。关闭副本并在工程根目录完成下文构建后，可用 PowerShell 更新同名发行包。

```powershell
$gameDir = 'D:\mc\哈比快车整合包\versions\列车对方测试\.minecraft\versions\Annabackrooms-1.21.1-CompatTest'
$mods = Join-Path $gameDir 'mods'
$release = @(Get-ChildItem -LiteralPath 'build/playtest/mods' -File -Filter 'spb-revamped-*.jar')
$installed = @(Get-ChildItem -LiteralPath $mods -File -Filter 'spb-revamped-*.jar')
if ($release.Count -ne 1 -or $installed.Count -ne 1 -or $release[0].Name -ne $installed[0].Name) {
    throw '请先核对本体版本及数量，确保 mods 内只保留一份后室发行包。'
}
Copy-Item -LiteralPath $release[0].FullName -Destination $installed[0].FullName -Force
```

启动后在第 0 层按 F3+T 重载三次，每次等画面恢复。在副本的 `logs/latest.log` 中核对 Modern UI 注册 JetBrains Mono Medium、Veil 构建 `veil:jetbrains_mono` 和 `veil:remixicon`。若出现 `Unknown font type mono-medium` 或 `Font Atlas not built`，先核对已部署 JAR 和内嵌 Veil 版本。Modern UI 3.12.0.2 仍会报告忽略 `muii18ncompat/OFL.txt`，实测此提示不影响进档和重载。

## 玩法与配置

在主世界生存状态下，身体和头部被沙子或沙砾持续掩埋约 40 tick 后，玩家单独进入后室。服务器保存主栏、快捷栏、护甲与副手，在后室期间使用独立的临时背包。成功逃出后恢复原物品，后室内物品不会带回主世界。管理命令 `/level` 直接传送，跳过入场备份与动画。

| 地点 | 正常推进方式 | 调试入口 |
| --- | --- | --- |
| 第 0 层 | 找到向下楼梯，落地高度不高于 11 | `/level level0` |
| 第 1 层 | 穿过仓库，找到向下楼梯，落地高度不高于 12 | `/level level1` |
| 第 2 层 | 沿管道向正或负 Z 方向前进到出口半径 | `/level level2` |
| 池室 | 找到完全黑暗且高度在 52 与 60 之间的出口 | `/level poolrooms` |
| 无尽草原 | 登上出口，落地高度大于 57.5 | `/level inf_grass` |
| 第 324 层 | 保留雨夜加油站、水坑与红土支线，主线入口关闭 | `/level level324` |
| 主世界 | 成功逃出，或使用管理员命令返回 | `/level overworld` |

- 自然过层会带走同一维度的存活玩家。调试命令只传送执行者。规则 `/gamerule stuck_in_the_backrooms true` 会把草原出口改回第 0 层，背包备份保留到真正离开后室。
- R 键开关手电。池室与无尽草原不能使用手电。第 1 层停电时可用手电直视笑魇将其驱散。体力上限为 300，非创造、非旁观玩家耗尽后恢复到 200 以上才能再次疾跑。原有体力与慢走规则也会影响主世界。
- 配置文件为实例目录下的 `config/spb-revamped.json`。单人用 `exitSpawnRadius`，专服用 `server.properties` 中的 `backrooms-exit-spawn-radius`，默认 300。建议在建档前确定，修改后已生成的房间不会自动重铺。
- `enableVoiceMimic` 由服务端控制，默认开启。第 0 层的窃皮者可模仿公开语音，每位玩家最多缓存 20 条短句，每条约 4 秒以内。语音只保留在内存中，离层、断线或停服会清理。私人群组语音不参与模仿。关闭后不缓存片段，公开发言时长与音量仍参与实体判定。
- 画面过暗或帧率不足时先调整灯光距离、阴影、反射、动态模糊、草地与鸟群质量。后室内外的 VHS 开关分开设置。
- 客户端“渲染画质”默认为均衡（`renderProfile=BALANCED`）。原画质（`ORIGINAL`）保留全分辨率环境光遮蔽和高采样，性能（`PERFORMANCE`）进一步减少反射、体积光、远景材质和鸟群计算。三档共享静态阴影复用、按层后处理和灯光批量提交，均保留手电、VHS 和单项效果开关。切换档位不会改写服务器规则。

## 从源码构建

工程使用 JDK 21、Yarn 1.21.1+build.3、Loom 1.15.5 和 Gradle 9.4.1。

在 IntelliJ IDEA 中打开包含 `settings.gradle` 的工程根目录。在“项目结构 → 项目”中将项目 SDK 设为 JDK 21，再到“设置 → 构建、执行、部署 → 构建工具 → Gradle”将 Gradle JVM 也设为 JDK 21，使用项目自带的 Gradle Wrapper 或本地 Gradle 9.4.1。修改后在 Gradle 工具窗口重新同步项目。

如果 `compileJava` 报找不到 `languageVersion=21`，在 IDEA 的 Gradle 工具窗口运行 `javaToolchains`，确认列出了版本 21 且 `Is JDK` 为 `true`。IDEA 与终端可能使用不同的 JVM，仅设置语言级别为 21 无法指定编译器。

在 PowerShell 中使用 JDK 21，从工程根目录执行以下命令。Wrapper 会使用工程指定的 Gradle 版本，避免调用系统 PATH 中的其他版本。

```powershell
.\gradlew.bat clean build preparePlaytest
```

- `build/libs` 生成重映射发行包与源码包，`build/playtest/mods` 生成联机所用的模组组合。该目录由 Gradle 同步，个人额外模组请放在自己的游戏实例。
- `build` 会运行网络包往返测试、`checkPlayerState` 和 `checkLayouts`。玩家状态测试验证背包、组件同步和模拟语音缓存，布局测试使用游戏编解码器检查维度、模板和跨区块生成。它们不需要连接麦克风或开放网络端口。
- `checkDistribution` 读取正式 JAR，检查入口类、Mixin、内嵌依赖、结构数量以及中英文语言键和占位符。
- 使用 `runClient` 进入开发环境。使用 `runServer` 时，服主需阅读并自行决定是否接受 Minecraft EULA。开发运行目录为 `run`。
- 独立测试客户端、逐帧记录和同视角截图的复测方法见 [渲染基准](tools/render-bench/README.md)。
- `libs` 中的运行依赖分别来自 [Veil 1.0.0.150](https://maven.blamejared.com/foundry/veil/veil-fabric-1.21.1/1.0.0.150/) 与 [GeckoLib 4.7.6](https://modrinth.com/mod/geckolib/version/aHSu8jaP)。另有仅供编译的 [Sound Physics Remastered 1.4.15](https://modrinth.com/mod/sound-physics-remastered/version/MugPtn8A)，它不进入联机目录。构建还会从 Fabric、Ladysnake、Terraformers、Modrinth 和 Max Henkel 的仓库解析其他依赖。
- 代码维护和资源路径见 [AGENTS.md](AGENTS.md)。

## 来源与范围

移植基于本机 `MinecraftFoundFootage` 的 `7a0996c`。保留原项目的 LICENSE 和作者信息。原 LICENSE 的标题为 GPL v3，原 fabric.mod.json 的声明为 LGPL-3.0-only，两者有出入。若计划公开发布，请先核对原项目的授权说明。

新版按区域规划迷宫并按区块写入。保留房间资源及出口规则，同一世界种子下的布局与 1.20.1 可能不同。新版 Veil 使用动态缓冲，已重接手电、场景灯、阴影和录像效果，亮度及反射可能与原版有差异。
