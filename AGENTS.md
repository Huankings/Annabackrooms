# Annabackrooms 协作说明

本目录维护 Fabric 1.21.1 的后室本体。修改前先读 README.md、gradle.properties、build.gradle、src/main/resources/fabric.mod.json 和本次需求对应的代码。相邻的 MinecraftFoundFootage 是 1.20.1 参考源码，SPV_addon 是单独的附属项目。

## 代码归属

- Java 根包用 `annina`。资源和注册 ID 保留 `spb-revamped`，已有着色器还引用 `spbrevamped`。重命名会影响结构调色板和资源查找。
- `src/main/java/annina` 放双端共用的注册、网络协议、服务端规则、世界、玩家状态和实体逻辑。入口为 `SPBRevamped`。禁止直接引入 Minecraft 客户端、OpenAL、Veil 客户端渲染类。
- `src/client/java/annina` 放客户端入口 `SPBRevampedClient`、接收器、按键、界面、模型、环境音和渲染。方块灯通过 `LightHooks` 回调，实体表现通过 `EntityClientHooks` 回调。退出存档和换层时清理光源、声音及临时状态。
- `src/main/resources/data` 是数据包，1.21.1 使用 `structure` 和 `loot_table`。客户端资源放在 `src/client/resources/assets`，保留 `src/client/generated` 中的数据生成结果。避免两个目录声明重复路径。
- `src/main/resources/spb-revamped.mixins.json` 内的 `mixins` 与 `client` 分别对应两套源码。新增注入前用 1.21.1 的 Yarn 签名核对方法、调用位置和局部变量。可选依赖先在 `OptionalMixins` 判断。不要降低全局注入检查来掩盖错误。
- 给关键判断写中文注释，说明触发条件、运行端、跨线程交接、状态恢复或异常处理原因。玩家可见文字使用 `Text.translatable`，同步更新 `en_us.json` 和 `zh_cn.json`，核对占位符。

## 玩法约定

1. 主世界自然入口只处理触发者。进入前按原版槽位保存物品，传送失败则回滚。正常层间出口以同一维度中的存活玩家为一组，调试命令只移动执行者。传送成功后再执行目标层回调，返回主世界只消费一次备份。
2. 新层先核对 `init/BackroomsLevels`、层级规则、`MapCodec`、维度数据、生成器与出口。布局以种子、区域坐标计算，放置阶段按目标区块裁剪，不能在生成线程加载相邻区块。Level 324 保留命令入口，自然入口默认关闭。
3. `cca_stuff/PlayerComponent` 和 `WorldEvents` 分别负责个人与维度状态。服务端判定伤害、目标与捕获，客户端上报按键和视线。不要把背包备份写进轮询同步包。退出、意外换层、死亡、重连都要恢复原模式、视角与语音。
4. `networking/InitializePackets` 注册双端编解码器和服务端接收器，`networking/ClientPackets` 只在客户端注册。世界和玩家操作留在游戏线程。语音回调只操作受控缓存，禁用模仿、离层或退出后清理，避免记录玩家语音内容。
5. Veil 版本和相关注入紧密关联。调整版本要同时验证材质、帧缓冲、手电、阴影及各层后处理。检查全开与关闭阴影时同一视角的截图，确认没有把阴影视图画到主画面。

## 构建与检查

使用 JDK 21，在本目录执行 PowerShell 命令。指定的 Gradle 路径与系统 PATH 中的版本可能不同。

```powershell
& "D:\gradle-9.4.1\bin\gradle.bat" clean build
& "D:\gradle-9.4.1\bin\gradle.bat" checkPlayerState checkLayouts
& "D:\gradle-9.4.1\bin\gradle.bat" runClient
& "D:\gradle-9.4.1\bin\gradle.bat" runServer
```

- 模型生成任务 `runDatagen` 写入 `src/client/generated`。重生成时应复查手写的同名模型，避免重复资源。
- `ProtocolTest` 通过 JUnit 校验八种网络包的往返编解码。
- 两个 JavaExec 测试位于 `src/test/java`，单独启动 JVM。布局测试在内存中引导原版注册表，读取真实模板和数据包。玩家状态测试使用模拟语音帧。
- 提交前检查发行 JAR 里存在主端和客户端入口、两个语言文件、结构模板、Mixin、访问声明、内嵌依赖。不要打包运行存档、开发测试入口、日志或用户配置。
- 运行验证参考 [多人测试流程](MULTIPLAYER_TEST.md)。按实际验证情况区分编译、客户端进世界、独立服完整启动与真人多人测试。首次启动专服由服主自行决定是否同意 Minecraft EULA。

## 本机发行包兼容测试

整合包回归使用现有的 PCL 隔离副本。脚本把下列目录同时用作工作目录和 `--gameDir`，版本 ID 取目录名，资源与库取上两级的 `.minecraft`。不要向同级原实例 `1.21.1-Fabric 0.17.2` 写入文件。Gradle 的 `runClient` 仍使用开发目录 `run`。

```powershell
$gameDir = 'D:\mc\哈比快车整合包\versions\列车对方测试\.minecraft\versions\Annabackrooms-1.21.1-CompatTest'
$versionId = Split-Path -Leaf $gameDir
$mods = Join-Path $gameDir 'mods'
$log = Join-Path $gameDir 'logs\latest.log'
```

- 副本使用 Minecraft 1.21.1、Java 21、Loader 0.17.2、Fabric API 0.116.19+1.21.1，完整组合见 [README](README.md#modern-ui-兼容测试)。关闭副本后，按 README 中的命令仅替换后室发行 JAR。不要同步整个 `build/playtest/mods`，以免带入另一份 Fabric API。
- 可复用 `saves/ModernUI-Compat-441122` 做界面和渲染回归。需要验证首次生成时另建存档。完整组合连启三次，检查中文输入、容器提示、手电、阴影、切层和重新进存档。在主菜单、主世界和第 0 层重载资源，第 0 层连续三次，每次等加载结束。对照组仅临时移出副本内的 Modern UI，结束后恢复。
- `OptionalMixins` 按 `modernui` 启用客户端 `VeilImGuiFontManagerMixin`。升级 Veil 时复核开发与发行 JAR 中 `ImGuiFontManager.lambda$reload$3(Ljava/util/Map;)V` 的参数和字体 ID 转换。正常日志应有 `Built veil:jetbrains_mono` 和 `Built veil:remixicon`，无 `Font Atlas not built`。仅故障对照可用 `-Dveil.disableImgui=true`，验收时移除整个参数，设成 `false` 仍会禁用 ImGui。
- 临时脚本、测试入口放在工程 `work` 下，按次附加。结束后清理本次临时文件，保留副本、必要日志及截图，最后用含新发行包的八模组组合复核启动。不要保存启动器账户凭据。
