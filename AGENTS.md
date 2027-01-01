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

## 第 3 至 5 层维护

- 方案 A 的主动出口集中在 `world/levels/BranchRoutes`。第 2 层旧出口继续按半径轮询，只有目标为池室才同步 `poolDive`。检修门、电梯、楼梯门都从方块使用事件进入 `PlayerComponent.beginTransitions`。不要让路过、放置装饰或跨维度命令触发全队移动。第 4 层回程要在半径内校验净空和地面。
- `InteriorPlan` 负责 5×5 区域连通图、共边开口和地标分配。`InteriorChunkGenerator` 的三个独立 Codec 共用摆放算法。房间模板宽深各 16 格，地面在 Y=19，北侧通道从本地 X=6 到 9。旋转原点需移到对应角点，负坐标使用向下取整。检查普通隔断、开放办公室整墙和不同材质封墙。修改布局算法会影响已生成地图的房间判定，必须在新档和旧档分别核对。
- 公共资源 `src/main/resources/annina/interiors.json` 是两端共同使用的注册清单，按 16 单位为一格定义尺寸和碰撞。部件编号从朝南模型的西北底角开始，先 X 后 Z 再 Y，旋转只改变 `facing`。空部件不占格。多格供给设备从底座扣减库存，客房门同时更新上下扇。新增登记必须附带方块状态、物品与方块模型、语言键和结构调色板。不要把审阅用大场景直接塞进区块。
- 建筑材质位于 `textures/block/interiors`。PBR 三通道须同尺寸、同前缀。旅馆地毯的轴向随结构旋转，PBR 参数第三分量按位传递视差与居中标志。灯具经 `InteriorLampEntity → LightHooks → ClientWrapper` 创建和回收 Veil 光源，关闭 VHS 时也要保持方块亮度和停电状态一致。
- `InteriorExposure` 只记当前玩家临时接触状态。`WorldEvents` 每 80 tick 由 `InteriorWildlife` 检查附近已加载房间，遵循难度和刷怪规则。猎犬和雌雄死亡飞蛾的选择目标、追击、伤害与安抚保留在服务端。GeckoLib 模型正向已在导出骨骼修正，飞蛾在 `InteriorMobRenderer` 注册时按翼展缩放，不能二次缩放。改编资源署名维护在 `src/main/resources/ANNINA-BACKROOMS-CREDITS.txt`。
- `CheckInteriors` 通过已有 `checkLayouts` 执行。扩展模板时增加旋转、进出口连通、跨区域对接和检修门边界样本。发行包检查覆盖室内层和深层的结构、资源、骨骼与动作，当前结构下限为 347。新功能的副本验收见 [多人测试流程](MULTIPLAYER_TEST.md)。

## 第 6 至 8 层维护

- 三个维度各自登记在 `BackroomsLevels`，由 `DeepLevel` 提供无天空、手电和入场回调。`BranchRoutes.destination` 集中登记 4→6、5→6、6→5、6→7、7→6、7→8 和 8→2。前两个入口只追加到 `level4/transfer`、`level5/boiler` 的空位，保留原房间旋转及种子序列。正常出口仍由 `PlayerComponent` 统一倒计时和选取安全落点。禁止让第 7 层室内海门误触发集体跨层或池室坠落。
- `DeepChunkGenerator.Patch` 只写当前区块。普通地形直接按世界列落块，灯具通过带边界的区块区域接口登记方块实体，再由 `RoomLayout` 裁剪 NBT。任何跨界结构都要在每个相交区块用同一个世界锚点计算。不得依赖生成顺序、临时玩家位置或随机遍历顺序。新模板仍用单数 `structure`。第 7 层使用专属维度类型，第 7、8 层使用独立固定生物群系。
- `DarkMaze` 的 96×96 图按实际可走格反向广搜。门前格、台阶与堵头位置必须和 `Level6ChunkGenerator` 一致。听觉提示使用个人定点声音包，不能走玩家语音或广播路径。`DeepAtmosphere.overlay` 在世界合成后、HUD 前绘制，必须验证关闭 VHS、隐藏 HUD 和跨维度重连。亮场检修只允许创造和旁观。
- `Level7ChunkGenerator` 的水面在 Y=160，入口室在 Y=194，落水起点 Y=164.45 的头部净空必须包含 Y=166，山洞站立层 Y=56。`WetFixture` 支持独立含水状态，绳梯和铁梯同时登记到 `minecraft:climbable`。`LivingEntityMixin` 只对本层空气仍为正数的玩家放慢扣气，保留原版附魔和溺水。海雾分别走 `SeaFogMixin` 和 VHS 末段，离水和其他维度必须将 `SeaDepth` 改回 -1。禁止复用池室的酸水、时间或折射采样。
- `CaveMap` 是洞室、生境和路心的共同坐标来源。`Level8ChunkGenerator` 生成岩层、下层通道、手形石柱和菌群。主路、竖井和洪水沟需预留真实净空，不能要求陆地跳跃。`CaveFlood` 仅在已加载的支沟替换空气及本模组的洪水格，不能覆盖箱子或回收普通水。`CaveExposure` 的折返、落石、热冷和气体只影响对应玩家。
- 新层交互文字使用 `Text.keybind("key.use")` 等按键组件。不能假定右键就是使用，先查副本 `options.txt` 的 `key_key.use` 和 `key_key.attack`，本机副本当前为左键使用、右键攻击。创造模式误用攻击键会拆除整个多格设施。不可改玩家绑定来通过测试。
- `DeepExploration` 的领取位只存盘，入场背包和领取信息绝不能出现在体力同步中。灯光增强及失效状态用 `caveLight` 轻量同步，换层、重生和退出要清掉临时值。`ExpeditionArmorRenderer` 使用原版关节，胸甲与面罩都有独立的烘焙资源，F3+T 后必须重新查找模型。
- `DeepSpecies` 声明八种实体的碰撞、缩放和动作，星号代表循环。行为逻辑归 `entity/deep`，目标、前摇、遮挡、驱散和命中都由服务端决定，客户端只读动作与变体。自然生态使用 `DeepWildlife`，整层每种海兽最多一个活动个体，洞穴按已加载的生境限量。伪装爬行者只取得移动噪声和最近的落地物，不读取麦克风。普通死亡飞蛾和笑魇继续复用原有逻辑。
- `annina/deep.json` 按旧清单之后的顺序登记 61 种表面和 91 种设施。模型在 `models/block/deep`，建筑图像在 `textures/block/deep`，转角和多格标牌同时核对几何切口、UV 轴向、部件号和碰撞。高频装饰走区块烘焙，点光只给间隔布置的灯具。`CheckDeep` 由 `checkLayouts` 运行，独立 JVM 需初始化新增方块的形状和含水缓存。发行包检查同时校验 347 份结构下限、装备、贴图、17 个合成音效及 50 段动画。美术稿更新时一并复核 32,341 个关键帧的基准数和署名。

## 构建与检查

使用 JDK 21，在本目录执行 PowerShell 命令。指定的 Gradle 路径与系统 PATH 中的版本可能不同。

```powershell
& "D:\gradle-9.4.1\bin\gradle.bat" clean build preparePlaytest
& "D:\gradle-9.4.1\bin\gradle.bat" checkPlayerState checkLayouts checkDistribution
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
- 可复用 `saves/ModernUI-Compat-441122` 做界面和渲染回归。第 6 至 8 层新档为 `saves/后室深层支线-678-441122`，不得覆盖 `saves/后室支线-345-441122`。需要验证首次生成时另建存档。完整组合连启三次，检查中文输入、容器提示、手电、阴影、切层和重新进存档。在主菜单、主世界和第 0 层重载资源，第 0 层连续三次，每次等加载结束。对照组仅临时移出副本内的 Modern UI，结束后恢复。
- `OptionalMixins` 按 `modernui` 启用客户端 `VeilImGuiFontManagerMixin`。升级 Veil 时复核开发与发行 JAR 中 `ImGuiFontManager.lambda$reload$3(Ljava/util/Map;)V` 的参数和字体 ID 转换。正常日志应有 `Built veil:jetbrains_mono` 和 `Built veil:remixicon`，无 `Font Atlas not built`。仅故障对照可用 `-Dveil.disableImgui=true`，验收时移除整个参数，设成 `false` 仍会禁用 ImGui。
- 快速进入单人存档必须验证按键、鼠标和 F3+T。客户端 `QuickPlayMixin` 仅把 `QuickPlay.startSingleplayer` 中的 `IntegratedServerLoader.start(String, Runnable)` 交给客户端 `send` 排队，避免启动画面内嵌套绘制引起 ImGui 上下文失步。升级 Yarn 或 Veil 后确认 `runTasks` 仍在开帧前，检查日志没有 `ImGui failed to render previous frame`、`ImGui state de-synced` 或 `GImGui != NULL`。这项检查独立于 Modern UI 字体过滤。
- 临时脚本、测试入口放在工程 `work` 下，按次附加。结束后清理本次临时文件，保留副本、必要日志及截图，最后用含新发行包的八模组组合复核启动。不要保存启动器账户凭据。
