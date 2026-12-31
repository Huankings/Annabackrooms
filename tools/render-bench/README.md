# 渲染基准

在项目根目录使用 JDK 21 和本项目的 Gradle 版本。基准通过开发模组启动单机客户端，自动在 `work/bench/instances/<标签>` 新建超平坦测试存档，结束后自行退出。测试入口只附加到本次 `runClient` 的类路径，不写入本体。请保留游戏窗口可见，避免操作鼠标和键盘。运行期间不要改资源，开发模式下 Veil 会自动重新加载文件。

## 单次测试

```powershell
& "D:\gradle-9.4.1\bin\gradle.bat" -I tools/render-bench/bench.gradle runClient -PbenchRun=after
```

每次用新标签，避免覆盖结果。默认使用当前版本的默认画质。可加 `-PbenchProfile=ORIGINAL`、`-PbenchProfile=BALANCED` 或 `-PbenchProfile=PERFORMANCE` 测试指定档位。加 `-PbenchQuick=true` 可做短时画面检查，短测只采一轮且关闭相机抖动，不能与正式测试混用。

- 目标分辨率为 1920×1080，实际分辨率见 `poses.csv`。视距 8、模拟距离 5，关闭垂直同步，帧率滑块设为原版上限（不限帧）。
- 世界种子 441122，创造模式，关闭原版昼夜与天气循环、自然刷怪，隐藏 HUD。通过调试命令固定机位。主世界为超平坦空地，不能代表普通地形。
- 每场景预热 120 tick，采集三轮，每轮约 4 秒。帧间隔来自连续世界渲染开始事件，GPU 时间戳每 8 帧取一对，覆盖 Veil VHS 管线。关卡加载和截图不计入成绩。
- 静态场景计时保留手持晃动，计时结束后关闭晃动和相机平滑再拍照。另测第 0 层左右 45 度转头。第 0 层和池室附关阴影截图。滤镜噪点、草叶、水面、鸟群会变化。
- 该测试没有覆盖自然过层、真人联机、不同显卡和长距离跑图。

若要单独验证优化版的档位切换、手电、故障效果、资源重载和关闭 VHS 换层，使用新标签并加 `-PbenchChecks=true`。此路径会临时更改测试角色的客户端表现，结果只用于检查画面，不计入帧率对比。

## 对照版本与离线报告

使用同一套脚本在原始源码上运行 `-PbenchRun=before`，再在优化源码上运行 `-PbenchRun=after`。可以在独立目录检出旧版本并复制本工具。原版没有画质预设，请勿显式指定档位。原画质档仍包含通用优化，不能代替原始代码。

把两次完整的 `work/bench/results/<标签>` 目录分别放在报告根目录的 `before` 和 `after` 下，保留 `frames.csv`、`post.csv`、`poses.csv` 和 `screenshots`。使用 Node.js 运行下列命令，不需要安装外部包。

```powershell
node tools/render-bench/generate.cjs work/bench/results
```

输出 `index.html`、`summary.csv`、`rounds.csv`。打开页面可查看对比图、指标定义和逐轮结果。保留相对目录即可离线使用。可在报告根目录放入可选的 `notes.json`，用 `settings` 对象描述设备参数，用 `notes` 字符串数组说明测试条件。
