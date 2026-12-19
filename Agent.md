# Agent.md — Neo-Local-Dream 工程协作与开发规范

本文件面向参与 `Neo-local-dream`（基于 `xororz/local-dream` `3.0.0-alpha.8` 的维护与演进分支）开发的所有 AI Agent 与人类开发者。在修改任何代码前，请先阅读本手册及 [Project.md](./Project.md)。

> **当前进度（2026-12-18 20:19 核对）**：Phase 0、Phase 1、Phase 2 已完成并提交；当前分支 `feat/phase3-workbench`（从 Phase 2 HEAD `2a87e61` 切出；Phase 0–3 均尚未合入 `master`）。**Phase 3（生图工作台拆分与交互焕新）进行中**，已交付 53 个代码/配置提交（下方 7 个交互/能力提交 + 46 个拆分/列表/逻辑/组件/规则/裁剪重构提交）：`3937510`（提示词页参数摘要芯片条、数值直输+滑块 BottomSheet、预设快捷选择、进度卡停止按钮与 ETA、模型加载非阻塞顶部横幅）、`184de74`（显性 UltraFix 导入卡片 + 不可用原因引导 + 一键 CFG 1.0）、`a92855f`（Draw 默认直触/Redo/按抬笔分段撤销/紧凑带标签工具栏；Inpaint 清空/反选蒙版/重置视图/色环提示）、`364086a`（UpscaleScreen 改走 BackendService + 卷帘对比 + 重置缩放）、`d044dca`（RemoteScreen IP 复制/最近主机记忆；cropify keep 规则按 javap 结果补注释）、`de704f7`（全局图库→对应模型复现参数/送入 img2img/预载历史图直达超分；抽出 `applyReproducedParams`）、`18b4b07`（超分结果→选择本地 SDXL 模型→暂存 PNG→运行页一次性接管并打开 UltraFix 确认框；仅 CFG≠1 自动应用 1.0，尺寸不足落结果页提示先超分；仅本地模式）；`f22dac9`（ModelRunScreen 首批拆分：抽出 `GenerationBatchRequest`/`toServiceExtras`/`GenerationBatchRunner` 批次执行器与 `GenerationProgressUiState`/`GenerationProgressCard` 进度卡轻量组件，主函数 4348 → 4231 行，Generate 批循环从约 140 行缩为调用执行器 + 请求工厂）；`68d9f87`（ModelListScreen 检索与安装状态筛选：新增 `ModelListFilterStateHolder` + 不可变 `ModelListFilterState` + 纯 `filterModels`，列表页加搜索框、清除按钮、全部/已安装/可下载 FilterChip，空态区分「无匹配 + 清除筛选」与空 Tab）；`72efa65`（复现参数映射抽为纯函数 `ui/screens/modelrun/ReproduceParams.kt`：`@Immutable ReproduceParameterUpdate` + `buildReproduceParameterUpdate`，封装字段选择、随机种子、UltraFix 步数/降噪反算与 10 步上限、固定画布宽高比，`ModelRunScreen.applyReproducedParams` 缩为对 live controls 赋值，主函数 4,231 → 4,202 行）；`4564643`（提示词页非阻塞加载横幅与错误横幅抽为 `ui/screens/modelrun/RunPageStatusBanners.kt` 的 `ModelLoadingBanner(visible)` / `GenerationErrorBanner(message, onDismiss)` 轻量组件，主函数 4,202 → 4,140 行）；`275c1af`（生成按钮门控与 UltraFix 窗口规则抽为 `ui/screens/modelrun/GenerationRules.kt`：`canStartGeneration`/`ultrafixTileSize`/`fitsUltrafixWindow`，Generate enabled、结果页/历史详情门控、导入确认与超分交接共用，行数 4,140 → 4,149）；`fe25aec`（剪贴板导入参数映射抽为纯函数 `ui/screens/modelrun/ImportedParamsMapping.kt`：`ImportedParamsUpdate` + `buildImportedParamsUpdate`，导入对话框 onApply 缩为写回 live 控件，主函数 4,149 → 4,137 行）；`819a82e`（ModelListScreen 非阻塞下载：新增 `ui/screens/models/ModelDownloadStatusCard.kt` 的 `ModelDownloadBannerState`/`formatDownloadProgressText`/`ModelDownloadStatusCard`，以内联状态卡替代下载期的全屏 `BlockingProgressOverlay`；下载中显示波浪进度+百分比+字节数+取消按钮（派发 `ModelDownloadService.ACTION_CANCEL_DOWNLOAD`），解压中显示旋转指示且不提供取消）；`1b74776`（`CropImageScreen` 去反射自绘裁剪：新增 `ui/screens/crop/CropGeometry.kt` 纯几何函数 + 重写 `CropImageScreen`，移除 cropify 依赖/catalog 条目/`CropifyState` R8 keep 规则，`CropGeometryTest` 8 用例）；`fef0b1b`（ModelListScreen 架构过滤芯片：`ModelArchFilter`（ALL/SD15/SDXL/ANIMA）+ `modelMatchesArchFilter` + `architectureFilterOptions` + `ModelListFilterStateHolder.filteredForPage`；多架构页（如 NPU）在安装状态芯片下显示架构 FilterChip，单架构页不显示，切页时缺失的芯片选择按 ALL 生效但不改写已存选择；`ModelListFilterTest` 扩到 7 用例）；`e59c87b`（ModelListScreen 大拆：新增 `ModelDownloadSession.kt`（不可变 `ModelDownloadSessionState`/`ModelDownloadEvent` + 纯 `reduceModelDownloadSession` + 收集 `ModelDownloadService.downloadState` 的 `ModelDownloadSessionStateHolder`）、`ModelSelectionStateHolder.kt`（选择模式/已选/置顶/重命名/删除确认流转）、`ModelImportStateHolder.kt`（三种自定义模型导入对话框与转换/解压进度），以及 6 个轻量 UI 文件 `ModelListTopBar/Header/Cards/Dialogs/ConversionOverlay/ModelLogExport`；主文件约 2,390 → 1,570 行，新增 `ModelDownloadSessionTest`(10)、`ModelSelectionStateHolderTest`(7)、`ModelImportStateHolderTest`(4)）；`c33bfe3`（ModelRunScreen 参数域迁移：新增 `ui/screens/modelrun/GenerationParameterStateHolder.kt`（`@Immutable GenerationParameterState`/`UltrafixParameterState`/`InitialGenerationParameters`、`resolveInitialGenerationParameters`、holder 拥有 steps/cfg/seed/denoise/OpenCL/batch/scheduler/aspect/width/height + UltraFix 参数、去抖保存任务、初始偏好解析及预设/复现/导入/重置写回，持久化与协程注入可测），屏内保留薄 Compose 代理；抽出 `PromptReferenceStrip.kt`（选中图/蒙版/参考图缩略条与绘制/局部重绘入口）与 `UltrafixConfirmDialog.kt`（UltraFix 步数/降噪步数/质量提示词确认框）；主文件 4,137 → 3,546 行，新增 `GenerationParameterStateHolderTest`(22)）；`f2e55fb`（ModelListScreen 收尾拆分：新增 `ModelListActionsStateHolder.kt`（`ModelListBuckets`/`deriveModelListBuckets`/`coerceInitialModelPage`/`resolveModelCardClick`/`shouldEnterSelection` 纯函数 + 下载确认目标状态）、`ModelListPagerContent.kt`（`ModelListPageSpec`/`deriveModelListPageSpec` + `ModelListPager` + 架构芯片/AddCard/模型列表/空态/TabRow/PageIndicator）、`ModelListCustomDialogs.kt`（`LoRAFile` 与自定义 SD1.5/NPU 模型对话框）、`ModelImportPipeline.kt`（`CountingInputStream`/`extractNpuModel`/`convertCustomModel`）、`ModelListDialogHosts.kt`（日志/导入/选择/下载确认宿主与协程编排）、`ModelListScreenEffects.kt`（下载服务状态收集与 snackbar 效果）；主文件 1,570 → 364 行、主函数 588 → 283 行，新增 `ModelListActionsStateHolderTest`(7)、`ModelListPagerContentTest`(3)）；`713d8a3`（ModelRunScreen 历史会话迁移：新增 `HistorySessionStateHolder.kt`（`@Immutable HistorySessionState`、纯 `reduceHistorySession`/`historySelectionCoversAll`/`historyDetailCapabilities`、`HistoryBatchSaveOutcome`/`HistoryBatchDeleteOutcome`，holder 管理详情/选择模式/批量保存删除确认与进度、可注入 `HistorySessionStore`）、`HistoryDetailOverlay.kt`（详情大图/收藏/查看参数/超分/UltraFix/保存/删除）、`HistorySessionDialogs.kt`（参数/删除确认/批量保存确认/批量删除确认对话框）；主文件 3,546 → 3,383 行，新增 `HistorySessionStateHolderTest`(15)）；随后八路子代理并行大拆：`70b06ed`（ModelRunPages 784 → 241 行抽出 `RunPageSections/History/Logic`，ModelRunSupport 568 → 187 行抽出 `RunSupportPureLogic/BackendHealth/InpaintBlend/BitmapOps`，ModelRunScreen 3,383 → 3,128 行抽出 `ShareParamsStateHolder/DialogHost/Clipboard` 与 `RunFlowResultStateHolder/ResultOverlays/UltrafixDialogs/UpscaleAction`）；`6e0ac05`（SettingsScreen 1,278 → 440 行 + `ui/screens/settings/*` 分区/对话框/`SettingsFeatureStateHolder`）；`9e7a00e`（DrawScreen 1,100 → 488 行 + `ui/screens/draw/*` 笔刷/工具模式/历史/视口/手势/工具栏/颜色数学与 39 个单测）；`3ba1e30`（InpaintScreen 977 → 566 行 + `ui/screens/inpaint/*` 控制面/对话框/顶栏/叠层/变换预览/几何与路径运算）；`0b1c6cc`（UpscaleScreen 988 → 537 行 + `ui/screens/upscale/*` 图片/结果面板/对话框/运行时/UI 逻辑）；`6c7601b`（AssetAddonsAndPresetsTabs 1,040 → 395 行与 AssetDownloadsAndUpscalersTabs 550 → 98 行 + `assets/*` 内容组件/规则/StateHolder）；`dba71f5`（ModelListCustomDialogs 551 → 233 行 + `CustomDialogSections/Model/State`）；`00a237d`（RemoteScreen 547 → 165 行 + `ui/screens/remote/*` Host/Controller 面板、历史主机、黑屏遮罩、`RemoteConnectStateHolder` 11 用例）；`6f2289b`（HistoryFilterUI 712 → 306 行 + `ui/screens/historyfilter/*` 16 文件与 23 用例）；`2aea657`（PromptTagTextField 689 → 136 行 + `ui/components/prompttag/*` 8 文件与 20 用例）；`dcd4a41`（BackendService 758 → 544 行 + `service/backend/*` 配置/对账规则/启动规划/运行时准备/进程监控 38 用例）；随后再开八路子代理：`d499da3`（ModelRunScreen 3,128 → 2,822 行：`RunCleanupImageEditStateHolder/Actions` 接管参考图/裁剪/img2img/inpaint/绘制 17 个编辑状态及位图文件副作用，`RunPromptHostsImageEditors/CropSizing` 包装裁剪与蒙版编辑器，38 用例）；`5ee518b`（`data/Model.kt` 927 → 276 行 + `data/model/*` 12 文件：扫描/SoC/包规则/保留 ID/仓库，28 用例）；`e023af4`（`TagAutocompleteRepository` 895 → 297 行 + `data/tags/*` 5 文件：解析/索引/缓存编解码/搜索/提示词编辑，35 用例）；`011bad3`（`BackgroundGenerationService` 673 → 351 行 + `service/background/*` Intent/附件/载荷/SSE/图像/通知/运行规则，36 用例）；`a3a3420`（`AssetInventoryRepository` 542 → 324 行 + `data/assets/inventory/*`，15 用例）；`713f5d7`（`SharedComponentStore` 540 → 243 行 + `data/storage/shared/*` 引用计数/索引/哈希/文件操作/blob 核心，41 用例）；`f888afa`（`AdvancedSettingsDialog` 519 → 93 行 + `ui/screens/advancedsettings/*` 骨架/内容/尺寸与采样分区/种子/规则，16 用例）；`c9d0e31`（`ParamShareDialogs` 463 → 77 行 + `ui/components/paramshare/*` 对话框内容/组件/纯逻辑/选择状态，14 用例）。**Phase 3 尚未完成**：`ModelRunScreen` 其余状态/弹窗/历史逻辑的 StateHolder/ViewModel 拆分、`ModelListScreen` 巨型函数拆分及架构筛选/非阻塞下载打磨、RemoteScreen 二维码、cropify 去反射或 release 验证。详细状态见 [Project.md](./Project.md)。

---

## 1. 项目概况与运行模型

- **仓库定位**：Android 端侧 AI 图像生成应用，支持 Snapdragon NPU（Qualcomm QNN HTP & Hexagon `ggml-hexagon`）、CPU/GPU（MNN / OpenCL）推理与局域网远程协同。
- **核心架构**：
  - **Android UI & 服务层（Kotlin + Jetpack Compose + Material 3 Expressive）**：位于 `app/src/main/java/io/github/xororz/localdream/`。
  - **原生推理后端（C++ 独立子进程）**：位于 `app/src/main/cpp/`，编译为 `libstable_diffusion_core.so`（实际为独立 ARM64 ELF 可执行文件，通过 `ProcessBuilder` 启动）与按需 `dlopen` 的 `libdit_engine.so`（基于 `happyyzy/stable-diffusion.cpp`）。两者通过本地 HTTP + SSE（端口 `8081`）通信。**Phase 0–2 未改动原生层，ABI 仍为 v5。**
- **技术栈基线**：
  - `applicationId = "io.github.spaceastra.neolocaldream"`（可与原版 `io.github.xororz.localdream` 并存安装；代码 `namespace` 保持 `io.github.xororz.localdream` 以避免破坏性全量改包），应用名 `Neo Local Dream`，当前版本 `3.1.0-alpha.1` (`versionCode = 75`)
  - AGP `9.1.1` / Gradle `9.3.1` / Kotlin `2.3.21` / Compose BOM `2025.10.01` / Material3 `1.5.0-alpha20`
  - Room `2.8.4` + KSP `2.3.8` / Paging `3.3.6` / OkHttp `4.12.0` / Coil `2.4.0`
  - `minSdk = 28`、`compileSdk = 37`、`targetSdk = 37`、仅支持 `arm64-v8a`
  - Product Flavors：`basic`（GitHub 版，声明 `MANAGE_EXTERNAL_STORAGE`）与 `filter`（内置 `safety_checker.mnn`，不声明全盘存储权限）
- **产品形态现状（Phase 0–2 之后）**：
  - 紧凑屏底部 `NavigationBar` / 展开屏（≥600dp）`NavigationRail` 的一级导航：`Models`（模型与生图工作台）/ `Gallery`（全局历史）/ `Assets`（资产中心）/ `Tools`（独立设置页）。
  - Room 数据库 **v4**：`generation_history` + `generation_presets`（提示词/参数预设）。
  - 模型清单已声明式化：`app/src/main/assets/model_catalog.json` 收录 **28 款生图模型（含 7 款 Tier 1 新增）+ 2 款超分模型**，另有远程清单订阅与缓存。
  - **Phase 3 进行中新增能力**：提示词页参数摘要芯片条（尺寸/步数/CFG/调度器/降噪/批次/种子，点击弹出滑块+数字直输的快速编辑 BottomSheet，尺寸芯片进入高级设置）、预设快捷选择行（收藏优先内联芯片 + 全量 BottomSheet，空库有引导）、进度卡停止生成按钮与基于耗时的 ETA、模型加载改为非阻塞顶部横幅（只门控生成按钮）；结果页显性「导入图片进行 UltraFix」卡片与不可用原因引导（仅 CFG≠1 时可一键应用 CFG 1.0）；Draw 默认直触、Redo、按抬笔分段撤销、带标签紧凑工具栏；Inpaint 清空蒙版（含二次确认）/反选蒙版（预览与导出同步）/重置视图/色环+调色板图标；UpscaleScreen 走 `BackendService` 的 `upscaler` 模式并支持卷帘对比与重置缩放；RemoteScreen 地址复制与最近主机记忆；全局图库预览可一键把历史图送入超分（带 `imagePath` 预载）、在参数对话框里复现参数或送入 img2img（经 `Screen.ModelRun` 的 `action`/`historyId` 参数跳转到对应已安装模型，未安装则 Toast 提示，运行页初始化后一次性处理并校验条目归属模型）；独立超分页结果区新增「送入 UltraFix」：选择本地已安装的 SDXL 模型后把结果 PNG 暂存到 `filesDir/ultrafix_pending.png` 并以 `action=ultrafix` 跳转运行页，运行页初始化后按 `UltrafixReadiness` 接管（仅 CFG≠1 时自动置 1.0，其余阻断弹引导框），`applyUltrafixImport` 载入结果位，满足窗口（长边 >1024 且短边 ≥ tile）直接打开 UltraFix 确认框，否则停在结果页并 Toast 提示先超分；远程模式/无已装 SDXL 模型时给出明确 Toast。**复现参数纯化**：`ReproduceParams.kt` 的 `buildReproduceParameterUpdate` 根据记录参数、所选字段、固定画布/img2img 开关、当前宽高比与当前 UltraFix 降噪步数产出不可变更新对象（`null` 表示不改动），不依赖 Compose/Android，`ReproduceParamsTest` 7 用例覆盖。**拆分开头**：`GenerationBatchRunner`（注入 startBatch/awaitTerminal/awaitServiceStopped/resetServiceState，支持测试）接管串行批次循环，`finally` 保证中断时复位 currentBatchIndex/isRunning；`GenerationProgressUiState`（含 `remainingMillis()`/`percent`）与 `GenerationProgressCard` 接管进度卡 UI（标题/停止/波进度/百分比/ETA/可选预览）。**模型列表检索/筛选**：`ui/screens/models/ModelListFilter.kt` 的 `ModelListFilterStateHolder` 持有查询词与 `ModelInstallFilter`（全部/已安装/可下载）；`filterModels` 不区分大小写匹配名称/id/描述并保留置顶排序；`ModelListScreen` 在每个 Tab 的模型列表中应用过滤，空态在筛选生效时显示「无匹配 + 清除筛选」按钮。**裁剪屏自绘**：`CropImageScreen` 用 `ImageDecoder` 解码工作位图（长边 ≤4096）并自绘到 Canvas，双指缩放 1–4×、平移夹紧保证画面始终盖住固定宽高比裁剪框，三分线+遮罩+重置缩放+缩放百分比徽标；确认后按 `CropGeometry` 纯函数映射并裁出整数像素矩形，回传 PNG base64、裁剪位图与 `AndroidRect`（`1b74776`，已彻底移除 cropify）。

---

## 2. 关键路径速查

| 模块 | 路径 | 说明 |
|---|---|---|
| 应用入口与导航 | `app/src/main/java/io/github/xororz/localdream/MainActivity.kt`<br>`navigation/Navigation.kt` | Edge-to-Edge、历史迁移门控、NavHost；一级目标枚举 `Models/Gallery/Assets/Tools`，600dp 断点切换底栏/侧栏，进入 `ModelRun`/`Upscale`/`RemoteLink` 时隐藏导航栏 |
| 模型与配置 | `data/Model.kt`, `data/ModelConfig.kt`, `data/DitEngine.kt`, `data/DitResolution.kt`, `data/GenerationDefaults.kt`, `data/catalog/ModelCatalogModels.kt` | 模型定义、芯片兼容判定、ConvRot 分流、默认参数合并、清单数据模型 |
| 声明式模型清单 | `app/src/main/assets/model_catalog.json`, `data/catalog/ModelCatalogParser.kt`, `data/catalog/ModelCatalogRepository.kt` | Schema 校验与 `backendType` 白名单（`sd15cpu/sd15npu/sdxl/sdxlmnn/anima/zimage/klein/qwen21/krea2turbo`）、相对路径防穿越；远程 HTTPS 订阅缓存到 `filesDir/catalog_cache/remote_catalog.json` |
| 存储与迁移 | `data/ModelStorage.kt`, `data/storage/SharedComponentStore.kt`, `service/ModelMoveService.kt`, `utils/TempCleaner.kt` | 双根路径（`INTERNAL` / `Download/LocalDream`）；`models/`、`embeddings/`、`loras/`、`shared_blobs/` 同级并在 `MOVED_DIRS` 中一起迁移；去重池 `shared_blobs/<sharedKey>/<file>` + `shared_index.json`，硬链接→软链接→拷贝回退，引用计数回收 |
| 下载服务 | `service/ModelDownloadService.kt`, `service/ModelDownloadEngine.kt`, `service/DownloadTransferHelpers.kt`, `service/DownloadNotificationHelper.kt`, `utils/Http.kt` | 前台下载服务：HTTP `Range` 字节级续传（206 追加 / 416 边界 / 服务端不支持时 200 回退全量）、单活跃有序队列、暂停/恢复/重试/取消、EMA 速度与 ETA、可选 HF Bearer Token（仅限受信任 HTTPS 域）、流式 SHA-256 |
| 资产与预设 | `data/assets/AssetInventoryRepository.kt`, `data/assets/SafetensorsHeaderSniffer.kt`, `data/PresetRepository.kt`, `data/db/GenerationPresetEntity.kt`, `data/db/GenerationPresetDao.kt` | `Dispatchers.IO` 异步扫描 + 不可变 `StateFlow<AssetInventorySnapshot>`；只读 `.safetensors` 头部（≤2 MiB）识别 Embedding 架构；Room v4 提示词/参数预设库 |
| 推理与远程服务 | `service/BackendService.kt`, `service/BackgroundGenerationService.kt`, `service/RemoteHostService.kt`, `remote/*` | 子进程期望态调谐、SSE 生成流、8808 控制面 + 8081 数据面 |
| 历史数据库与备份 | `data/db/*`, `data/HistoryManager.kt`, `data/HistoryFilter.kt`, `data/HistoryBackup.kt` | Room v4、RawQuery 动态筛选、Paging 3、ZIP 备份恢复 |
| 界面与组件 | `ui/screens/*`, `ui/screens/assets/*`, `ui/screens/modelrun/*`, `ui/screens/inpaint/*`, `ui/screens/upscale/*`, `ui/screens/SettingsScreen.kt`, `ui/screens/CustomDitModelDialog.kt`, `ui/components/*`, `ui/theme/*` | 模型列表（已瘦身）、生图工作台（**Phase 3 已抽出 `modelrun/*` 参数芯片/快速编辑/预设行/UltraFix 引导组件，主函数仍待拆分**）、全局历史、超分（`BackendService` + 卷帘对比）、涂鸦（默认直触/Redo/分段撤销）、局部重绘（清空/反选/重置视图）、设备互联（IP 复制/主机记忆）、独立设置页、资产中心（6 Tab）、自定义 DiT 组装向导；`ui/theme/Color.kt` 已删除 |
| 单元测试 | `app/src/test/java/io/github/xororz/localdream/**` | 每变体 135 个测试套件 974 个用例，覆盖 TempCleaner、降采样、HistoryFilter、Preset/ParamShare、Safetensors 嗅探、Room、顶层导航、ModelCatalog 解析、下载传输辅助、共享组件去重、自定义 DiT 组装，及 Phase 3 新增的参数解析/格式化/预设映射/ETA、UltraFix 可用性判定、蒙版反选与对比色、卷帘拖拽边界、最近主机合并与编解码、图库交接动作解析与一次性门控、批次请求 extras/串行执行器/中断复位/进度 ETA 等 |
| C++ 原生核心 | `app/src/main/cpp/src/*`, `app/src/main/cpp/dit/*`, `app/src/main/cpp/include/DitEngine.h` | QNN/MNN/Anima/DiT 推理管线与 ABI v5 桥接（Phase 4 才动） |
| 代码检查配置 | `app/detekt.yml`, `.editorconfig`, `app/build.gradle.kts` | ktlint `1.8.0` + Detekt `1.23.7`（`NoUnusedImports` 自动修正） |

---

## 3. 必须遵守的架构红线（Hard Rules）

### 3.1 性能与内存红线（RAM 是端侧推理的生命线）
端侧 DiT / SDXL 推理子进程会占用数 GB 至 10+ GB 物理内存，JVM 堆每浪费几十 MB 都可能触发系统 LMKD 强杀推理进程。所有 UI 与数据变更必须遵守：
1. **严禁主线程同步 I/O**：文件扫描、`file.length()`、`walkTopDown()`、`SharedPreferences` 频繁写入、流解码、`NetworkInterface` 遍历必须放到 `Dispatchers.IO`；不得在 `@Composable` 组合阶段直接读磁盘。
2. **严禁高频状态在组合期读取**：
   - 缩放/平移/呼吸动画/滚动位移动画**必须**使用 lambda 重载 `.graphicsLayer { ... }` 或 `.offset { ... }`，禁止值参重载 `.graphicsLayer(scaleX = state.value)`。
   - 禁止在顶层巨型 Composable 中直接读取 `Animatable.value` 或 `collapsedFraction` 引发整屏重组。
3. **严禁触控每帧拷贝全分辨率 Bitmap**：
   - 涂鸦/局部重绘（`InpaintScreen`、`DrawScreen`）必须采用“已提交底层缓存 + 当前活动路径实时叠加”的双层架构，不得在指针移动事件中执行 `bitmap.copy()` 或重建 `BlurMaskFilter` / `PorterDuffXfermode`。Phase 0 已按此重构，修改时不得回退。
4. **严格约束图片解码与 Coil 缓存**：
   - 显示历史大图或超分图（最高可达 4K–8K）前必须做尺寸降采样（不超过安全展示上限及硬件纹理上限），禁止裸调 `BitmapFactory.decodeFile()` 直接送入 Compose Canvas 触发 `RecordingCanvas: trying to draw too large bitmap` 或 OOM。
   - Coil 内存缓存比例必须保持保守（建议 <= 12% 可用堆），列表项与缩略图必须指定目标尺寸与 `ContentScale.Crop` 并 `remember` `ImageRequest`；非透明缩略图优先使用 `RGB_565`。
5. **保持状态容器与 ViewModel 边界**：
   - **Phase 3 的首要目标就是拆分 `ModelRunScreen`（仍是 4,000 行级的巨型 Composable 单函数）**；Phase 1 已把设置抽屉与旧文件/Embedding 弹窗从 `ModelListScreen` 移出（拆到 `SettingsScreen.kt` 与 `ui/screens/assets/*`），不要回填。新增功能禁止继续往这两个文件里堆代码，必须用独立 `ViewModel` / `StateHolder` + 不可变 `@Immutable` UI State + 无状态子 Composable。
   - Paging 3 流必须通过 `cachedIn(viewModelScope)` 托管；多选集合必须用不可变 `Set<Long>`（$O(1)$ 查找）而非 `SnapshotStateList`。
6. **资产页与下载页同样受约束**：`AssetInventoryRepository` 的磁盘遍历只在 `Dispatchers.IO` 上跑并复用内存快照，页面切换不重扫；下载进度必须是非阻塞顶部/底部状态条或内联卡片，禁止全屏阻塞遮罩。

### 3.2 原生二进制与 C++ 边界红线
1. **`app/build.gradle.kts` 不包含 `externalNativeBuild`**：Gradle 打包不会编译 C++。原生二进制（`libstable_diffusion_core.so`、`libdit_engine.so`、`assets/qnnlibs/*`、`assets/ditlibs/*`）被 `.gitignore` 忽略且未提交到仓库。
2. **明确区分“纯 Kotlin 能力”与“需改 C++ 能力”**：
   - **纯 Kotlin 可实现**：UI/导航/资产页、声明式模型清单与远程源、Range 断点续传与队列下载、共享组件去重、自定义 DiT / 自定义 `.mnn`/`.bin` 超分模型导入、Anima 及现有 DiT 家族（`zimage`/`klein`/`qwen21`/`krea2turbo`）新权重变体适配。**这些 Phase 1–2 已落地，继续扩展仍走纯 Kotlin。**
   - **必须改动并重编 C++**：接入多文本编码器新架构（FLUX.1 / Chroma / SD3.5）、DiT 运行时动态 LoRA、开放 DiT 自定义采样器/Guidance/CPU 回退、修改 HTTP 端点或 JSON 协议。属于 Phase 4。
   - 严禁在 Kotlin 层向 C++ 发送后端未解析的假参数或指向不存在的 `--type` 枚举值。
3. **ABI 版本强一致**：若修改 `app/src/main/cpp/include/DitEngine.h`，必须同步递增 `DIT_ENGINE_ABI_VERSION` 并同时重编 `libstable_diffusion_core.so` 与 `libdit_engine.so`。
4. **保持 SDK 37 + `android.hardware.npu` 声明**：切勿随意降级 `targetSdk = 37` 或移除 `AndroidManifest.xml` 中的 `<uses-feature android:name="android.hardware.npu" android:required="false" />`，否则 Snapdragon 8 Elite Gen 6（SM8975 / HTP v85）会触发 FastRPC `error: 3`。

### 3.3 存储、目录与数据安全红线
1. **统一通过 `ModelStorage` 获取模型域路径**：所有模型、共享组件、Embedding、LoRA、临时下载路径必须基于 `ModelStorage.root(context)` 派生（`modelsDir` / `lorasDir` / `sharedBlobsDir` 等），严禁硬编码 `context.filesDir` 拼接 `models/`。
2. **保持兄弟目录契约**：`models/`、`embeddings/`、`loras/`、`shared_blobs/` 必须位于同一父目录下（原生后端从 `--model_dir` 向上两级定位 `embeddings/`）；新增目录若需随存储迁移，必须加入 `ModelStorage.MOVED_DIRS` 并确认 `MoveJournal` 兼容。
3. **兼顾大小写不敏感存储与跨挂载点**：
   - `Location.DOWNLOADS`（`Download/LocalDream`）位于共享存储，文件系统忽略大小写（`ModelStorage.ignoresCase(context) == true`）且通常不支持 POSIX 硬链接/软链接；所有去重/链接逻辑必须提供面向共享存储的安全降级路径（当前为本地拷贝复用）。
   - `temp_downloads/` 必须与 `models/` 位于同一挂载点以保证 `renameTo()` 原子提交；`.part` 断点文件只能在完成、校验或取消时按规则清理。
   - 任何涉及 `models/` 的读写必须遵守 `ModelStorage.unlessMoving` / `isBusy()` 并发互斥门控。
4. **模型识别标记与清单保持全局同步**：新增或修改任何模型目录标记（如 `ZIMAGE`/`KLEIN`/`QWEN_IMAGE_2_1`/`KREA_2_TURBO`/`ANIMA`/`SDXL`/`finished`/`npucustom`）或清单条目时，必须同步检查：
   - `ModelRepository.scanCustomModels()` 与 `data/Model.kt` 的保留 ID / 回退定义
   - `TempCleaner.isRecognizedModelEntry()`（**防止误删自定义模型！**）
   - `app/src/main/assets/model_catalog.json`、`data/catalog/ModelCatalogParser.kt` 的 `backendType` 白名单
   - 资产扫描器与 `Model.isDitPackageDownloaded()` / 完整性校验器
   - 四语种 `strings.xml` 与对应 JUnit 测试
5. **模型清单只写真数据**：`model_catalog.json` 中每个下载 URL 必须真实核验存在并与原生后端格式匹配，提供的 SHA-256 必须来自真实文件；严禁编造 HuggingFace 路径或哈希。
6. **Room 数据库严禁破坏性迁移**：`AppDatabase` 禁用 `fallbackToDestructiveMigration()`；当前 `version = 4`（`MIGRATION_1_2` / `MIGRATION_2_3` / `MIGRATION_3_4`，`generation_presets` 表）。下一次表结构变更必须升到 v5 并编写 `MIGRATION_4_5`（兼容 Android 9 / SQLite < 3.35 限制）及迁移单测。
7. **共享组件回收走引用计数**：删除/重命名模型时通过 `SharedComponentStore` 更新 `shared_index.json` 与引用计数，引用归零才回收；不得裸删 `shared_blobs/` 下的文件。
8. **尊重 Flavor 差异**：涉及 `MANAGE_EXTERNAL_STORAGE` 的功能仅在 `ModelStorage.isPublicStorageAvailable(context)` 为真时开放，不得污染 `filter` Flavor 的权限清单。

---

## 4. 历史缺陷与修复状态

### 4.1 Phase 0（`092b5e7`）已修复，严禁复发
1. **`TempCleaner` 高危误删**：`isRecognizedModelEntry()` 已识别 `ANIMA`/`ZIMAGE`/`KLEIN`/`QWEN_IMAGE_2_1`/`KREA_2_TURBO` 等标记，并清理 `dit_references.json`。
2. **`InpaintScreen` / `DrawScreen` 卡顿**：每帧整图 `Bitmap.copy()` 与全量重绘已改为双层增量绘制。
3. **`UpscaleScreen` 临时文件泄漏**：清理逻辑已补 `.png`。
4. **`GenerationPreferences.clearPreferencesForModel()` 漏删**：已改为按 `<modelId>_` 前缀清理该模型全部偏好，新增键无需再逐个登记。
5. **全局历史页交互 Bug**：`HistoryFilterSheet` 重置清 `modelIds`、`hasAdvancedFilters()` 计入 `modelIds`、历史大图预览删除按钮、多选底栏底部留白；Phase 1 又给 `HistoryScreen` 增加 `isTopLevel` 适配顶层 Tab。
6. **`CustomModelDialog`**：补齐纵向滚动、禁止重复选同一 LoRA（防 Compose `key` 崩溃），并打通持久化 `loras/` 库快选。
7. **内存与解码**：`LocalDreamApplication` 自定义 Coil `ImageLoaderFactory`（内存上限 + `RGB_565`）与安全降采样解码器已就位。

### 4.2 仍然已知 / 留给后续阶段（Phase 3 进行中，2026-12-18 核对）
1. **`CropImageScreen` 已去反射（`1b74776`）**：cropify 依赖、catalog 条目、`CropifyState` R8 keep 规则与全部反射代码已移除。新实现用 `ImageDecoder` 解码 EXIF 感知的工作位图（长边上限 4096 px，超大源图会被降采样），Canvas 绘制 + 双指缩放 1–4×/平移夹紧/三分线/遮罩/重置缩放/缩放徽标；确认时由纯函数 `computeCropRectPx` 把画面框映射回源位图像素并裁剪，回传 PNG base64 + 裁剪位图 + 整数 `AndroidRect`；`ModelRunScreen.handleCropComplete` 仍用 `BitmapRegionDecoder` 从原图重裁同一矩形以保留全分辨率细节，失败时回退到裁剪屏位图。**未在真机验证触控手感与 EXIF 旋转照片**（回退路径的 RegionDecoder 不处理 EXIF 方向，可能需后续校正）。
2. **`ModelRunScreen` 已大幅瘦身（`36a1dca` 后约 2,275 行，原 4,348 行）但仍是单函数**：参数域已迁入 `GenerationParameterStateHolder`（不可变快照、初始偏好解析、去抖持久化、预设/复现/导入/重置写回；屏内保留薄 `by` 代理），并抽出 `PromptReferenceStrip`、`UltrafixConfirmDialog`；历史会话域迁入 `HistorySessionStateHolder`（不可变 `HistorySessionState`、纯 reducer/门控规则、可注入 `HistorySessionStore` 的批量保存/删除编排），抽出 `HistoryDetailOverlay`、`HistorySessionDialogs`；分享/参数导入导出迁入 `ShareParamsStateHolder`/`ShareParamsDialogHost`/`ShareParamsClipboard`；结果输出与结果动作（生成完成落结果、历史加载、UltraFix 导入、超分回写、保存拼接、报告/参数/预览/UltraFix 弹窗）迁入 `RunFlowResultStateHolder`、`RunFlowResultOverlays`、`RunFlowUltrafixDialogs`、`RunFlowUpscaleAction`；`ModelRunPages` 的巨型结果页/历史页拆为 `RunPageSections*`；`ModelRunSupport` 的纯规则/健康检查/Inpaint 几何/位图操作拆为 `RunSupport*`；参考图/裁剪/img2img/inpaint/绘制/清理流程迁入 `RunCleanupImageEditStateHolder`（17 个编辑状态与派生规则）与 `RunCleanupImageEditActions`（位图/文件/协程副作用：高分辨率重裁、mask 补边、参考图解码去重、tmp.txt/mask.txt 写入、绘制层合并、参考图 JSON 清理），裁剪与蒙版编辑器包装为 `RunPromptHostsImageEditors`/`RunPromptHostsCropSizing`（`d499da3`，38 单测）；生成过程又迁入 `RunGenerationStateHolder`（不可变 `RunGenerationState`、纯 `reduceRunGenerationState`、批次/UltraFix 模板与请求构造、进度映射）与 `RunGenerationCoordinator`（远程目录恢复、模型/后端启动、健康检查重试、分辨率切换重启、进度时钟、批次启动冻结参考图、UltraFix 启动收尾、结果/历史落盘、停止清理由 `RunGenerationHosts` 两个显式宿主接入；`36a1dca`，25 单测）；`GenerationParameterStateHolder` 自身也拆出 `ParamStateModels/Specs/Initial/DebouncedPersister/Controls`（`1d81b0e`，18 单测）。**仍留在主函数内**：历史筛选与复现参数弹窗宿主、参数联动/面板接线/标签输入/远程初始化等 remaining coordinator/reactive 状态（尚未迁入 ViewModel）。
3. **`ModelListScreen` 主体拆分完成（`f2e55fb` 后约 364 行，原约 2,390 行；主函数约 283 行）**：状态容器 `ModelDownloadSessionStateHolder`、`ModelSelectionStateHolder`、`ModelImportStateHolder`、`ModelListActionsStateHolder`（分桶/卡片点击决策/下载确认）；UI 拆出 `ModelListTopBar/Header/Cards/Dialogs/ConversionOverlay/ModelLogExport/PagerContent/CustomDialogs/DialogHosts/ScreenEffects`；导入管线抽到 `ModelImportPipeline.kt`；搜索、安装状态/架构筛选、非阻塞下载均保留。主函数只剩状态入口、首次启动/分页持久化效果、Scaffold 骨架与 overlay 装配，已不再是巨型函数；后续可按需将其入口迁移为真正的 AndroidX ViewModel。
3. **`UpscaleScreen` 已接入 `BackendService`（`BACKEND_TYPE_UPSCALER`），卷帘对比、一键重置缩放与「送入 UltraFix」均已交付（`18b4b07`）**：结果区「送入 UltraFix」仅本地模式可用，弹窗列出本地已安装的 SDXL 模型（未按 DMD2 进一步过滤，由用户选择），确认后把 PNG 暂存到 `filesDir/ultrafix_pending.png` 并以 `action=ultrafix` 跳转 `Screen.ModelRun`；运行页在初始化后读取暂存文件（读取后删除）、仅 CFG≠1 时自动置 1.0、其余阻断显示 `UltrafixGuidanceDialog`，满足窗口尺寸直接打开 UltraFix 确认框，否则结果页 + Toast 提示先超分到长边 1024 以上。跨页面交接与暂存文件尚未在真机验证；独立超分的执行进度仍是不确定进度（原先每 tile 日志进度随私有进程一并移除）。
4. **已交付**：`DrawScreen` 默认直触、Redo、按抬笔分段撤销（每次抬笔一条 `StrokePath`，连续同笔刷不再合并）、带标签紧凑工具栏；`InpaintScreen` 清空/反选蒙版/重置视图/色环提示；`RemoteScreen` IP 复制、最近主机记忆（上限 8 条）。**未交付**：RemoteScreen 二维码（仓库无扫码端也未引入二维码依赖）。
5. **全局图库联动已交付（`de704f7`）**：`HistoryScreen` 预览可一键预载历史图到独立超分页；参数对话框的「reproduce」/「img2img」通过 `Screen.ModelRun` 的可选 `action=reproduce|edit` 与 `historyId` 跳到对应模型的运行页，运行页初始化后读取历史条目、校验模型归属并应用全部记录参数（img2img 还会解码原图送入 `sendBitmapToImg2img`）。仅在目标模型**本地已安装**时跳转，否则 Toast 提示；**跨设备/远程模型的图库联动与历史条目已被删除的竞态未在真机验证**。`Screen.Upscale` 路由新增可选 `imagePath` 参数，`SettingsScreen` 改用 `createRoute()`；`GalleryRunAction` 另含 `ULTRAFIX`（`action=ultrafix`，不要求 `historyId`，载荷来自暂存 PNG）。**DiT 运行时 LoRA、多文本编码器、自定义采样器**仍属 Phase 4（需改 C++）。
6. **其他巨型函数已于 2026-12-19 八路子代理波次拆分完成**（各文件仍有独立函数但不再有超长单函数；详见 Project.md 第 0、4.3 节）：`SettingsScreen` 1,278 → 440（`ui/screens/settings/*`）；`DrawScreen` 1,100 → 488（`ui/screens/draw/*` + 39 单测）；`InpaintScreen` 977 → 566（`ui/screens/inpaint/*`）；`UpscaleScreen` 988 → 537（`ui/screens/upscale/*`）；`AssetAddonsAndPresetsTabs` 1,040 → 395 与 `AssetDownloadsAndUpscalersTabs` 550 → 98（`ui/screens/assets/*`）；`ModelListCustomDialogs` 551 → 233（`CustomDialog*.kt`）；`RemoteScreen` 547 → 165（`ui/screens/remote/*` + 11 单测）；`HistoryFilterUI` 712 → 306（`ui/screens/historyfilter/*` + 23 单测）；`PromptTagTextField` 689 → 136（`ui/components/prompttag/*` + 20 单测）；`BackendService` 758 → 544（`service/backend/*` 配置/对账规则/启动规划/运行时准备/进程监控 + 38 单测）。此外 2026-12-19 12:45 前另一轮八路子代理又拆：`AdvancedSettingsDialog` 519 → 93（`ui/screens/advancedsettings/*` + 16 单测）、`ParamShareDialogs` 463 → 77（`ui/components/paramshare/*` + 14 单测）、`data/Model.kt` 927 → 276（`data/model/*` + 28 单测）、`TagAutocompleteRepository` 895 → 297（`data/tags/*` + 35 单测）、`BackgroundGenerationService` 673 → 351（`service/background/*` + 36 单测）、`AssetInventoryRepository` 542 → 324（`data/assets/inventory/*` + 15 单测）、`SharedComponentStore` 540 → 243（`data/storage/shared/*` + 41 单测）、以及 ModelRun 清理流程 3,128 → 2,822（`RunCleanup*`/`RunPromptHosts*` + 38 单测）。第三轮八路子代理（2026-12-19 13:01 起）：`36a1dca`（ModelRunScreen 2,822 → 2,275 行：`RunGenerationStateHolder` 不可变状态 + 纯 reducer + 生成状态/模板构造，`RunGenerationCoordinator` 接管远程目录恢复、模型/后端启动、健康检查重试、分辨率切换重启、进度时钟、批次启动与参考图冻结、UltraFix 启动/收尾、结果落盘与历史、停止清理，`RunGenerationHosts` 两个显式参数宿主，25 用例）；`1d81b0e`（GenerationParameterStateHolder 501 → 310 行 + `ParamStateModels/Specs/Initial/DebouncedPersister/Controls`，18 用例）；`1d7c9fa`（InpaintScreen 566 → 159 行 + `InpaintEditorStateHolder`/`InpaintStateMaskCompositor`/`InpaintEditorsCanvas`/`InpaintEditorsChrome`，15 用例）；`38531e6`（UpscaleScreen 537 → 148 行 + `UpscaleSessionStateHolder/ImageLoader/Content`，22 用例）；`c22e470`（ModelDownloadEngine 455 → 165 行 + `service/download/*` 传输规则/请求工厂/进度流/文件操作/可续传下载器/包执行器，16 用例）；`0921714`（CustomDitModelDialog 470 → 217 行 + `ui/screens/customdit/*` 骨架/内容/槽位行/选择器/状态/规则/下载确认框，19 用例）；`51e3fc3`（ModelStorage 491 → 329 行 + `data/storage/modelstorage/*` 布局/位置规则/移动门控/状态归约/命名规则/名称检查/文件树，29 用例）；`ad84193`（HistoryScreen 492 → 296 行 + `ui/screens/history/*` 骨架/顶栏/预览叠层/对话框宿主/批量状态与执行器，19 用例）。第四轮八路子代理（2026-12-20 00:36 起，6 路产物经 lead 修复并接入，2 路因限流/配额未产出并被丢弃）：`65103e5`（RunGenerationCoordinator 580 → 220 行 + `RunGenStartIntents/BackendLauncher/BatchLauncher/UltrafixLauncher/ResultHandler` + `RunGenHelpersPure`，纯规则单测）；`69b4f11`（ImageUtils 500 → 94 行 + `utils/image/*` 9 文件：AlphaCompositor/Rules、解码、导出、举报载荷、Upscale 等，5 测试类）；`cee27b1`（AssetModelsTab 491 → 72 行 + `AssetModelsTabContent/DetailSheet/Rules` + 规则测试）；`a1f3dc0`（ModelCatalogParser 480 → 74 行 + `data/catalog/parse/*` 5 文件：DocumentParser/EntryParser/DefaultsMapper/JsonExtensions/Rules，3 测试类）；`c638b89`（ModelDownloadService 444 → 279 行 + `service/downloadservice/*` 4 文件：Intent/ProgressPublisher/ServiceState/StateRules，4 测试类）；`a3bb095`（DrawScreen 488 → 215 行 + `ui/screens/draw/DrawRemaining*` 6 文件：StateHolder/ExportExecutor/BottomBar/CanvasSection/Dialogs/TopBar，2 测试类）。**注意**：这些拆分均为机械迁移 + 纯逻辑抽取，原公开签名/字符串/导航保持不变，但只经过 Gradle 编译、ktlint/detekt、JVM 单测与 debug 打包，未在设备上运行；`BackendService` 重构涉及服务启动/进程监控/运行时准备，真实设备推理前需重点冒烟验证。
7. **Phase 3 新交互均未在真机/模拟器验证界面手感与运行行为**：仓库无原生推理二进制与设备，仅完成 Kotlin 编译、双变体单测、detekt/ktlint 与 debug APK 打包（导航路由匹配与一次性交接流程也未在运行态验证）。**release 构建冒烟已通过**（2026-12-18 23:44）：用 `build/release-smoke.jks` 一次性临时自签 keystore 注入 `RELEASE_STORE_*` 属性，`assembleBasicRelease assembleFilterRelease` 共 105 任务、`BUILD SUCCESSFUL in 5m 43s`，两变体均过 `minifyReleaseWithR8` + `isShrinkResources=true` + `lintVitalRelease`；产出 release APK basic 7,248,764 字节 / filter 18,259,931 字节、R8 mapping 约 72.4/72.5 MB。该 keystore 仅用于构建验证（在 ignored `build/` 下），不可当发布包；真机启动/触控/EXIF/路由仍**未测**。

---

## 5. 开发、检查与构建工作流

### 5.1 本机环境
- **JDK 17**：`C:\Tools\Java\jdk-17`（`JAVA_HOME`）。
- **Android SDK**：已具备 `compileSdk = 37` 所需平台与 build-tools（Phase 1/2 均在本机实际产出 `assembleBasicDebug` / `assembleFilterDebug` APK）；具体 SDK 根路径以本机 `ANDROID_HOME` / `ANDROID_SDK_ROOT` 或用户级 `local.properties` 为准（`local.properties` 不入库）。
- **原生二进制仍不入库**：仓库不含 `jniLibs/`、`assets/qnnlibs/`、`assets/ditlibs/`。若要让 APK 具备真机推理能力，需将预编译原生二进制放置到：
  - `app/src/main/jniLibs/arm64-v8a/libstable_diffusion_core.so`
  - `app/src/main/jniLibs/arm64-v8a/libdit_engine.so`
  - `app/src/main/assets/qnnlibs/*.so`
  - `app/src/main/assets/ditlibs/libggml-htp-v{73,75,79,81,85}.so`
  （可从对应 `3.0.0-alpha.8` 官方 Release APK 解压提取，或在 Linux + QAIRT 2.51 + Hexagon SDK 6.7 + NDK r28/r29 环境下执行 `app/src/main/cpp/build.sh` 与 `dit/build.sh` 编译。）

### 5.2 每次改动后的必跑验证命令
任何 Kotlin 代码提交前必须保证以下任务全绿：
```powershell
# 1. Kotlin 代码格式检查（ktlint 1.8.0）
.\gradlew.bat ktlintCheck

# 2. 静态分析与未使用 import 检查（Detekt maxIssues = 0）
.\gradlew.bat detekt

# 3. 本地 JVM 单元测试（basic 与 filter 变体）
.\gradlew.bat testBasicDebugUnitTest testFilterDebugUnitTest

# 4. 可编译性与打包校验（basicDebug / filterDebug）
.\gradlew.bat assembleBasicDebug assembleFilterDebug
```
> 若遇到格式问题，可先运行 `.\gradlew.bat ktlintFormat` 与 Detekt autoCorrect，再复跑检查。
> 产物位置：单测 XML 在 `app/build/test-results/test{Basic,Filter}DebugUnitTest/`；Detekt 报告在 `app/build/reports/detekt/detekt.xml`；APK 在 `app/build/outputs/apk/{basic,filter}/debug/`。

### 5.3 Windows 构建常见坑（2026-12-13 实测）
1. **`gradle-9.3.1-bin.zip.lck … 拒绝访问`**：Gradle Wrapper 的发行版锁被其他 Gradle/IDE/残留进程占用。先停掉其他构建或 Gradle daemon，再重跑；也可在正常终端直接调用已解压发行版，绕开 wrapper 锁：
   ```powershell
   & "$env:USERPROFILE\.gradle\wrapper\dists\gradle-9.3.1-bin\23ovyewtku6u96viwx3xl3oks\gradle-9.3.1\bin\gradle.bat" -p F:\Neo-local-dream ktlintCheck detekt testBasicDebugUnitTest testFilterDebugUnitTest assembleBasicDebug assembleFilterDebug
   ```
2. **受限沙箱里跑 Gradle 会假失败**：若终端被沙箱限制写 `%USERPROFILE%\.gradle`，会报 `native-platform.dll.lock` 拒绝访问或 `Failed to load native library 'native-platform.dll' for Windows 11 amd64`。此时应改用普通 PowerShell 终端，不要删除全局缓存、不要用绕过沙箱的开关。曾把 `GRADLE_USER_HOME` 指到工作区 `.gradle-home/`（已写入 `.gitignore`），native-platform 仍可能加载失败，不作为常规方案；**任何情况下都不要提交 `.gradle-home/` 或构建缓存**。
3. **跨命令的环境变量**：`set VAR=...` 只在当前 cmd 进程有效；PowerShell 里要在同一条命令内写 `$env:GRADLE_USER_HOME='...'; .\gradlew.bat ...`。

### 5.4 编码与测试约定
- **多语言同步**：任何新增用户可见文本必须同时写入 `values/strings.xml`、`values-zh/strings.xml`、`values-ja/strings.xml`、`values-ko/strings.xml`，禁止在 Kotlin 代码中硬编码业务文案或 Toast。Phase 3 当前默认 `strings.xml` 638 条（含 1 条 `translatable="false"` 的 `model_storage_public`）、其余三语种各 637 条，可翻译 Key 对齐；新增文案必须四语种同步（注意 Android XML 中撇号需转义，韩/日/中文文案不要裸用单引号）。
- **单测补齐要求**：每新增核心逻辑模块必须配套编写 JUnit 4 单元测试放于 `app/src/test/`。当前基线（2026-12-20 复跑全绿）：**双变体各 135 个测试套件、各 974 个用例**；Phase 3 新增 122 个测试类共 928 个用例（最新一轮 6 个有效拆分新增 16 个测试类 99 个用例：RunGen 纯规则、utils/image 5 类、AssetModels、catalog parse 3 类、downloadservice 4 类、DrawRemaining 2 类；上一轮八路拆分新增 21 个测试类 163 个用例：RunGeneration 25、ParamState 18、InpaintState 15、UpscaleSession 22、download 16、CustomDit 19、modelstorage 29、history 19；上一轮八路拆分新增 28 个测试类 223 个用例，覆盖 ModelRun Cleanup、data/model、data/tags、background service、asset inventory、shared storage、AdvancedSettings、ParamShare 对话框；上一轮八路拆分新增 37 个测试类 305 个用例，覆盖 draw/assets/settings/inpaint/upscale/remote/historyfilter/prompttag/service.backend/modelrun/models 等）——此前 20 个测试类 138 个用例为：生成参数模型/UltraFix 引导/蒙版/卷帘/主机历史/图库交接/生成批次/列表筛选/复现参数/生成规则/导入映射/下载状态/裁剪几何/ModelList 状态与动作/ModelRun 参数与历史/ShareParams；`ui/screens/modelrun/GenerationParamModelTest`(8)、`ui/screens/modelrun/UltrafixGuidanceTest`(4)、`ui/screens/inpaint/InpaintMaskOpsTest`(2)、`ui/screens/upscale/CurtainCompareTest`(3)、`data/RemoteHostHistoryTest`(6)、`ui/screens/modelrun/GalleryHandoffTest`(3)、`ui/screens/modelrun/GenerationBatchTest`(8)、`ui/screens/models/ModelListFilterTest`(7)、`ui/screens/modelrun/ReproduceParamsTest`(7)、`ui/screens/modelrun/GenerationRulesTest`(6)、`ui/screens/modelrun/ImportedParamsMappingTest`(5)、`ui/screens/models/ModelDownloadStatusTest`(3)、`ui/screens/crop/CropGeometryTest`(8)、`ui/screens/models/ModelDownloadSessionTest`(10)、`ui/screens/models/ModelSelectionStateHolderTest`(7)、`ui/screens/models/ModelImportStateHolderTest`(4)、`ui/screens/modelrun/GenerationParameterStateHolderTest`(22)、`ui/screens/modelrun/HistorySessionStateHolderTest`(15)、`ui/screens/models/ModelListActionsStateHolderTest`(7)、`ui/screens/models/ModelListPagerContentTest`(3)；Phase 2 新增 4 个测试类共 15 个用例——`data/catalog/ModelCatalogParserTest`(5)、`service/DownloadTransferHelpersTest`(5)、`data/storage/SharedComponentStoreTest`(3)、`ui/screens/CustomDitAssemblyHelperTest`(2)；Phase 1 新增 `SafetensorsHeaderSnifferTest`(5)、`TopLevelNavigationTest`(2)、`PresetAndParamShareTest` 等。
- **外部模型 URL 核实原则**：写入 `model_catalog.json` 或代码中的任何模型下载地址，**必须经过真实仓库核验确认文件存在且与原生后端格式匹配**，严禁猜测或虚构 HuggingFace 路径。
- **验证诚实原则（给 AI Agent）**：汇报「构建成功 / 测试通过」必须有真实的命令输出或构建产物（测试 XML、detekt 报告、APK）为证；只做了「语法看起来对」的检查必须明说未编译验证，不允许把推断写成结果，也不允许把不存在的文件写进交付清单。

---

## 6. 分支与提交协作约定

### 6.1 已完成的分支与提交（截至 2026-12-18）
| 阶段 | 分支 | 提交（从旧到新） |
|---|---|---|
| Phase 0 | `feat/phase0-stability-perf` | `092b5e7` feat(phase0) 独立包名、数据安全与绘制/Coil 优化 |
| Phase 1 | `feat/phase1-nav-asset-center`（从 Phase 0 切出） | `3b163e3` Room v4 预设、持久 `loras/`、自定义超分、`AssetInventoryRepository`；`b5cfc78` 自适应一级导航、资产中心、独立 `SettingsScreen` |
| Phase 2 | `feat/phase2-catalog-download-v2`（从 Phase 1 切出） | `3f341b7` ModelCatalog 与内置清单/远程订阅；`6066db2` SharedComponentStore；`3f14a1b` 下载引擎 v2；`06996068` Tier 1 新模型、精度变体选择、自定义 DiT 组装向导；`2a87e61` 文档同步 |
| Phase 3（进行中） | `feat/phase3-workbench`（从 Phase 2 HEAD `2a87e61` 切出，**当前 HEAD**） | `3937510` 参数摘要芯片条/快速数值直输/预设快捷行/页内停止/ETA/非阻塞加载；`184de74` 显性 UltraFix 导入卡片与条件引导；`a92855f` Draw 直触默认/Redo/分段撤销 + Inpaint 清空/反选/重置视图/色环；`364086a` UpscaleScreen 走 BackendService + 卷帘对比 + 重置缩放；`d044dca` RemoteScreen IP 复制/最近主机记忆 + cropify keep 规则核实注释；`de704f7` 全局图库复现/编辑/超分联动；`18b4b07` 超分结果送入 UltraFix 交接；`f22dac9` 批次执行器与进度卡组件抽出（首批拆分）；`68d9f87` ModelList 搜索框/安装状态筛选与 `ModelListFilterStateHolder`；`72efa65` 复现参数映射纯函数 `buildReproduceParameterUpdate`（`ReproduceParams.kt`）；`4564643` 提示词页加载/错误横幅抽为 `RunPageStatusBanners.kt` 组件；`275c1af` 生成门控与 UltraFix 窗口规则纯化（`GenerationRules.kt`）；`fe25aec` 剪贴板导入参数映射纯化（`ImportedParamsMapping.kt`）；`819a82e` ModelList 非阻塞下载状态卡（`ModelDownloadStatusCard.kt`）；`1b74776` CropImageScreen 去反射自绘裁剪（`CropGeometry.kt` + 重写 `CropImageScreen.kt`，移除 cropify 依赖）；`fef0b1b` ModelList 架构过滤芯片（`ModelArchFilter`/`architectureFilterOptions`/`filteredForPage`）；`e59c87b` ModelListScreen 拆分（3 个 StateHolder + 6 个 UI 文件，约 2,390 → 1,570 行）；`c33bfe3` ModelRunScreen 参数域迁入 `GenerationParameterStateHolder` 并抽出 `PromptReferenceStrip`/`UltrafixConfirmDialog`（4,137 → 3,546 行）；`f2e55fb` ModelListScreen 收尾拆分（主文件 1,570 → 364 行，ActionsStateHolder/PagerContent/CustomDialogs/ImportPipeline/DialogHosts/ScreenEffects）；`713d8a3` ModelRunScreen 历史会话迁移（HistorySessionStateHolder + HistoryDetailOverlay + HistorySessionDialogs，3,546 → 3,383 行）；`70b06ed`–`dcd4a41` 八路子代理 11 项大拆（ModelRun Pages/Support/Share/ResultFlow、Settings、Draw、Inpaint、Upscale、Assets、ModelListCustomDialogs、Remote、HistoryFilter、PromptTag、BackendService；总新增 37 个测试类 305 个用例）；`d499da3`–`c9d0e31` 第二轮八路子代理 8 项大拆（ModelRun Cleanup、data/Model、TagAutocompleteRepository、BackgroundGenerationService、AssetInventoryRepository、SharedComponentStore、AdvancedSettingsDialog、ParamShareDialogs；新增 28 个测试类 223 个用例）；`36a1dca`–`ad84193` 第三轮八路子代理 8 项大拆（ModelRun 生成编排、GenerationParameterStateHolder、InpaintScreen、UpscaleScreen、ModelDownloadEngine、CustomDitModelDialog、ModelStorage、HistoryScreen；新增 21 个测试类 163 个用例）；`65103e5`–`a3bb095` 第四轮 6 项拆分（RunGenerationCoordinator、ImageUtils、AssetModelsTab、ModelCatalogParser、ModelDownloadService、DrawScreen；新增 16 个测试类 99 个用例）；文档同步提交（`91958c4`、`563b29a`、`fca8aeb`、`efa0552`、`1a6d657`、`40dcd86`、`6407ad2`、`46e97a3`、`1a91617`、`06ac0f0`、`3d6171c`、`a6c811f`、`3f0dad8`、`039cd44`、`2f767d8`、`26fff0f`、`62a42ea`、`8a178bb` 及本次） |

- 四条阶段分支是线性叠放的，**均未合并到 `master`**；`master` 仍停在 fork 上游基线 `acc081e`。
- Phase 2 历史中出现过一次 reset + recommit：`e054a87`、`5881e22`、`e3e07fa` 是已被替换的旧提交，**以 `06996068` 为准**，不要引用或 cherry-pick 那几个哈希。

### 6.2 下一步与规范
- **Phase 3 剩余工作**（详见 Project.md 第 0 节与 4.2）：① `ModelRunScreen` 仍 2,275 行：把剩余参数联动/面板接线/历史筛选/复现参数弹窗宿主/标签输入/远程初始化等迁入 StateHolder/ViewModel，并评估把参数域薄代理收拢为单一 `GenerationParameterState`；② `ModelListScreen` 主体拆分已完成（364 行，主函数 283 行）；四轮共 30 路子代理（其中 28 路有产出）已拆分绝大多数巨型 UI/服务/数据文件，最新一轮：RunGenerationCoordinator 220、ImageUtils 94、AssetModelsTab 72、ModelCatalogParser 74、ModelDownloadService 279、DrawScreen 215；SettingsScreen 仍 440 行（其第四轮子任务限流未接入）；③ RemoteScreen 二维码未做（需引入/自研二维码编码并配合扫码端）；④ 真机/模拟器冒烟（用户要求不用模拟器测试）：启动、推理、下载续传、`action=ultrafix`/`imagePath` 等新路由与交接、自绘裁剪触控/EXIF 旋转图、Draw/Inpaint/Upscale/BackendService/BackgroundGenerationService/ModelDownloadEngine/ModelDownloadService 等拆分后的设备行为；release R8 构建冒烟此前已通过（临时自签 keystore）。Phase 3 仍为纯 Kotlin，不要顺手改 `app/src/main/cpp`。
- **Phase 4 单独开线**：C++ ABI v6、CI 交叉编译，需 Linux 工具链。
- 单次 PR / Commit 聚焦一个阶段内的单一目标；Commit 信息沿用 Conventional Commits：`feat:`、`fix:`、`perf:`、`refactor:`、`docs:`、`test:`、`chore:`。
- 每次阶段完成时同步更新 [Project.md](./Project.md) 中的进度状态表与本文件的进度/路径说明，保持文档与代码真实状态一致；合并前复跑 5.2 全量验证并做真机冒烟。
