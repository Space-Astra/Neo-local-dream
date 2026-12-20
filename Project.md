# Project.md — Neo-Local-Dream 深度架构分析、性能方案与演进蓝图

> **当前基线**：基于 `xororz/local-dream` `3.0.0-alpha.8`（commit `acc081e`）演进，已启用独立包名 `io.github.spaceastra.neolocaldream`（`Neo Local Dream`，`3.1.0-alpha.1` / `versionCode = 75`），支持与原版并存安装。  
> **维护目标**：在上游停止更新的背景下，持续优化端侧生图交互体验、建立可扩展的新模型下载与适配体系、打造统一资产管理中心，并在全流程严守移动端 RAM 与帧率性能底线。

---

## 0. 当前进度快照（2026-12-18 复核）

> 本节是路线图的实时索引；下方第 4 节各阶段行的状态以本节为准。详细工程规范、红线与构建坑见 [Agent.md](./Agent.md)。

| 阶段 | 状态 | 分支 / 提交 | 一句话成果 | 验证状态 |
|---|---|---|---|---|
| **Phase 0** 止血修复、测试基建与性能底座 | ✅ 已交付 | `feat/phase0-stability-perf` @ `092b5e7` | 独立包名；修 `TempCleaner` 误删、超分临时文件泄漏、历史筛选与对话框缺陷、偏好清理漏键；Coil 内存上限与降采样；`Inpaint/Draw` 双层增量绘制；首批 JUnit 单测 | Antigravity 当时报告 ktlintCheck / detekt / 双变体单测 / assemble 全绿（未单独留档复核） |
| **Phase 1** 响应式一级导航 + 统一资产管理中心 | ✅ 已交付 | `feat/phase1-nav-asset-center` @ `3b163e3` → `b5cfc78` | Room v4（`MIGRATION_3_4` 新增 `generation_presets`）、持久 `loras/`、自定义 `.mnn/.bin` 超分、异步 `AssetInventoryRepository`；`Models/Gallery/Assets/Tools` 一级导航（600dp 切底栏/侧栏）、独立 `SettingsScreen`、`AssetsScreen` 六大 Tab 与存储仪表盘；四语种 strings 对齐 | 交付时四项 Gradle 任务退出码 0（`task-358`）；本机人工核对过路由、页面文件、DB v4、分支头与 strings 抽查 |
| **Phase 2** 声明式模型清单、下载引擎 v2、新模型 Tier 1 | ✅ 代码与构建已验收 | `feat/phase2-catalog-download-v2` @ `3f341b7` → `6066db2` → `3f14a1b` → `06996068`（**当前 HEAD**） | `model_catalog.json`（28 生图 + 2 超分，含 7 款经核验的 Tier 1 新模型）+ 远程订阅与严格校验；Range 续传/队列/暂停恢复/EMA+ETA/HF Token/SHA-256；`SharedComponentStore` 去重池与引用计数回收；精度变体自选、`CustomDitModelDialog` 自定义 DiT 组装向导；新增 4 个测试类 15 个用例 | **实测通过（2026-12-18 19:10–19:13 在本机普通 PowerShell 用 `--rerun-tasks` 强制重跑）**：`ktlintCheck`、`detekt`、`testBasicDebugUnitTest`、`testFilterDebugUnitTest`、`assembleBasicDebug`、`assembleFilterDebug` 共 **102 个任务全部实际执行**（非缓存），`BUILD SUCCESSFUL in 3m 10s`、退出码 0；双变体各 13 个测试套件、**各 46 个用例**，`failures=0 errors=0 skipped=0`；`detekt.xml` 为空报告（0 issue）；两个 debug APK 于 19:13 重新产出（basic 81,638,367 字节、filter 92,684,266 字节）。**真机推理与界面手感未测**（仓库未含原生推理二进制，APK 为 debug 签名） |
| **Phase 3** 生图工作台重构与交互焕新 | 🟡 进行中（第二十二轮交付，待续） | `feat/phase3-workbench`（从 `2a87e61` 切出）@ `3937510` → `184de74` → `a92855f` → `364086a` → `d044cda` → `de704f7` → `18b4b07` → `f22dac9` → `68d9f87` → `72efa65` → `4564643` → `275c1af` → `fe25aec` → `819a82e` → `1b74776` → `fef0b1b` → `e59c87b` → `c33bfe3` → `f2e55fb` → `713d8a3` → `70b06ed` → `6e0ac05` → `9e7a00e` → `3ba1e30` → `0b1c6cc` → `6c7601b` → `dba71f5` → `00a237d` → `6f2289b` → `2aea657` → `dcd4a41` → `d499da3` → `5ee518b` → `e023af4` → `011bad3` → `a3a3420` → `713f5d7` → `f888afa` → `c9d0e31` → `36a1dca` → `1d81b0e` → `1d7c9fa` → `38531e6` → `c22e470` → `0921714` → `51e3fc3` → `ad84193` → `65103e5` → `69b4f11` → `cee27b1` → `a1f3dc0` → `c638b89` → `a3bb095` → `9fee7c6` → `9e70972` → `9c795f0` → `f0f9ab5` → `77ec107` → `b2ad14d` → `1d8e5c8` → `65668ed` → `757a2b8` → `cb0bde3` → `d9c8146` → `5b4a78c` → `71c4d52` → `3d8722d` → `25138ee` → `70335e4` → `5b963e1` → `2e93d19` → `6fd0829` → `ceb7c6d` → 文档同步提交 | **已交付**：① 提示词页参数摘要芯片条（尺寸/步数/CFG/调度器/降噪/批次/种子）+ 滑块与数字直输 BottomSheet + 校验提示；② 预设快捷行（收藏优先内联芯片 + 全量 BottomSheet + 空库引导，Room v4 预设接入运行页）；③ 进度卡显式「停止生成」+ 基于耗时的 ETA + 步/百分比；④ 模型加载改为非阻塞顶部横幅（仅门控生成）；⑤ 结果页显性「导入图片进行 UltraFix」卡片，取代长按隐藏手势，不可用时说明原因并在仅 CFG≠1 时一键应用推荐设置；⑥ Draw 默认直触、Redo、按抬笔分段撤销、带标签紧凑工具栏与标准图标；⑦ Inpaint 清空蒙版（确认）、反选蒙版（预览/导出/重进编辑器状态一致）、重置视图、主色环+调色板提示；⑧ UpscaleScreen 改走 `BackendService` 的 `upscaler` 模式（移除私有 `ProcessBuilder` 与私有运行时复制）+ 卷帘对比 + 重置缩放；⑨ RemoteScreen 地址复制 + 最近主机记忆（8 条）；⑩ cropify keep 规则经 `javap` 核实并补注释；⑪ 全局图库预览「超分」预载历史图到独立超分页、参数对话框「reproduce」/「img2img」经 `Screen.ModelRun` 可选 `action`/`historyId` 跳到对应已安装模型并一次性应用记录参数（抽出 `applyReproducedParams`）；⑫ 超分结果区「送入 UltraFix」（仅本地模式）：选择本地已安装 SDXL 模型 → 结果 PNG 暂存 `filesDir/ultrafix_pending.png` → 以 `action=ultrafix` 跳运行页，运行页初始化后校验 `UltrafixReadiness`（仅 CFG≠1 自动置 1.0，其余阻断弹引导）、载入结果位，满足窗口直接打开 UltraFix 确认框，否则落结果页并提示先超分；⑬ ModelRunScreen 首批拆分（`f22dac9`）：抽出不可变 `GenerationBatchRequest` + 纯 `effectiveBatchCount`/`toServiceExtras` + 可注入的 `GenerationBatchRunner`（串行批次循环、`finally` 保证中断复位）以及 `GenerationProgressUiState`/`GenerationProgressCard` 轻量进度卡组件并接入主屏，主函数 4,348 → 4,231 行；⑭ ModelListScreen 检索与安装状态筛选（`68d9f87`）：新增 `ui/screens/models/ModelListFilter.kt`（不可变 `ModelListFilterState`、纯 `filterModels`、`ModelListFilterStateHolder`），主列表加搜索框 + 清除按钮 + 「全部/已安装/可下载」FilterChip，三个 Tab 共用并按当前页过滤，空态区分无匹配（含「清除筛选」）与真空 Tab；⑮ 复现参数映射纯函数化（`72efa65`）：新增 `ui/screens/modelrun/ReproduceParams.kt`（`@Immutable ReproduceParameterUpdate` + `buildReproduceParameterUpdate`），封装字段选择、空种子转随机、UltraFix 强度→步数反算与 10 步上限、固定画布宽高比门控；`applyReproducedParams` 缩为应用更新，ModelRunScreen 4,231 → 4,202 行；⑯ 提示词页加载/错误横幅抽为 `ui/screens/modelrun/RunPageStatusBanners.kt`（`ModelLoadingBanner`/`GenerationErrorBanner`，`4564643`），主函数 4,202 → 4,140 行；⑰ 生成门控与 UltraFix 窗口规则纯化（`275c1af`）：`ui/screens/modelrun/GenerationRules.kt` 提供 `canStartGeneration`（非阻塞加载期间门控 + 忙态/编码守卫）、`ultrafixTileSize`、`fitsUltrafixWindow`，主屏 Generate `enabled`、结果页与历史详情 UltraFix 门控、导入确认与超分→UltraFix 交接全部共用；主函数 4,140 → 4,149 行；⑱ 剪贴板导入参数映射纯化（`fe25aec`）：新增 `ui/screens/modelrun/ImportedParamsMapping.kt`（`@Immutable ImportedParamsUpdate` + `buildImportedParamsUpdate`，null 种子转空串、缺失字段不覆盖、MODE 不适用），导入对话框 `onApply` 仅写回控件，主函数 4,149 → 4,137 行；⑲ ModelListScreen 非阻塞下载（`819a82e`）：新增 `ui/screens/models/ModelDownloadStatusCard.kt`（`@Immutable ModelDownloadBannerState` + 纯 `formatDownloadProgressText` + 内联 `ModelDownloadStatusCard`），移除下载期全屏 `BlockingProgressOverlay`；下载中展示波浪进度条、百分比/已下字节、取消按钮（派发 `ACTION_CANCEL_DOWNLOAD`+模型 id），解压中显示旋转指示且不提供取消；列表/搜索/筛选在下载期间保持可交互；⑳ `CropImageScreen` 去反射自绘裁剪（`1b74776`）：新增 `ui/screens/crop/CropGeometry.kt`（`computeCropFrame`/`coverScale`/`clampCropPan`/`computeCropRectPx`），重写 `CropImageScreen` 用 `ImageDecoder` 解码工作位图（EXIF 感知，长边 ≤4096 px），Canvas 绘制 + 双指缩放 1–4×/平移夹紧/三分线/遮罩/重置缩放/缩放百分比徽标，确认后按整数矩形裁剪并回传 PNG base64+裁剪位图+`AndroidRect`；移除 cropify 依赖（`app/build.gradle.kts`、`gradle/libs.versions.toml`）、`CropifyState` R8 keep 规则与全部反射代码；㉑ ModelListScreen 架构过滤芯片（`fef0b1b`）：`ModelArchFilter`（ALL/SD15/SDXL/ANIMA）+ 纯 `modelMatchesArchFilter`（DiT 不算 SD15）+ `architectureFilterOptions`（ALL + 仅本页存在的架构）+ `ModelListFilterStateHolder.setArchFilter`/`filteredForPage`（当前页无此芯片时按 ALL 过滤且不改写已存选择）；多架构页（如 NPU）在安装芯片下显示架构 FilterChip，单架构页不显示；四语种新增 `model_arch_sd15/sdxl/anima`，`ModelListFilterTest` 扩到 7 用例；㉒ ModelListScreen 大拆（`e59c87b`）：新增 `ModelDownloadSession.kt`（`ModelDownloadSessionState`/`ModelDownloadEvent` + 纯 `reduceModelDownloadSession` + 收集服务状态的 `ModelDownloadSessionStateHolder`，保留 Success 先刷新再收起）、`ModelSelectionStateHolder.kt`（选择模式/已选/置顶/重命名/删除确认）、`ModelImportStateHolder.kt`（自定义导入对话框与转换/解压进度），UI 拆出 `ModelListTopBar/Header/Cards/Dialogs/ConversionOverlay/ModelLogExport` 六个文件；`ModelListScreen` 约 2,390 → 1,570 行，新增 21 个单测；㉓ ModelRunScreen 参数域迁移（`c33bfe3`）：新增 `ui/screens/modelrun/GenerationParameterStateHolder.kt`（`@Immutable GenerationParameterState`/`UltrafixParameterState`/`InitialGenerationParameters`、`resolveInitialGenerationParameters`，持有全部提示词页参数 + UltraFix 参数、去抖保存、初始偏好解析及预设/复现/导入/重置写回，持久化/协程注入可测），屏内保留薄 Compose 代理；抽出 `PromptReferenceStrip.kt`（附件/蒙版/参考图缩略条与绘制/重绘入口）与 `UltrafixConfirmDialog.kt`（UltraFix 确认对话框）；`ModelRunScreen` 4,137 → 3,546 行，新增 `GenerationParameterStateHolderTest` 22 用例；㉔ ModelListScreen 收尾拆分（`f2e55fb`）：新增 `ModelListActionsStateHolder.kt`（`ModelListBuckets`/`deriveModelListBuckets`/`coerceInitialModelPage`/`resolveModelCardClick`/`shouldEnterSelection` 纯函数 + 下载确认目标状态）、`ModelListPagerContent.kt`（`ModelListPageSpec`/`deriveModelListPageSpec` + `ModelListPager` + 架构芯片/AddCard/模型卡列表/空态/TabRow/PageIndicator）、`ModelListCustomDialogs.kt`（`LoRAFile` + 自定义 SD1.5/NPU 模型对话框）、`ModelImportPipeline.kt`（`CountingInputStream`/`extractNpuModel`/`convertCustomModel`）、`ModelListDialogHosts.kt`（日志/导入/选择/下载确认宿主与协程编排）、`ModelListScreenEffects.kt`（下载服务状态收集与 snackbar 效果）；`ModelListScreen` 1,570 → 364 行（主函数 588 → 283 行），新增 `ModelListActionsStateHolderTest`(7)、`ModelListPagerContentTest`(3)；㉕ ModelRunScreen 历史会话迁移（`713d8a3`）：新增 `ui/screens/modelrun/HistorySessionStateHolder.kt`（`@Immutable HistorySessionState`：详情/选择模式/选中 id 集合/批量保存删除确认与进度；纯 `reduceHistorySession`/`historySelectionCoversAll`/`historyDetailCapabilities` 与 `HistoryBatchSaveOutcome`/`HistoryBatchDeleteOutcome`；holder 管理详情点击/长按/全选/收藏/参数/单条删除与批量保存删除协程编排，I/O 经可注入 `HistorySessionStore` 解耦），抽出 `HistoryDetailOverlay.kt`（详情大图/收藏/参数/超分/UltraFix/保存/删除）与 `HistorySessionDialogs.kt`（参数/删除确认/批量保存确认/批量删除确认），屏内新增私有 `HistoryManagerSessionStore` 适配 `HistoryManager` 与 `saveImageFromFile`；`ModelRunScreen` 3,546 → 3,383 行，新增 `HistorySessionStateHolderTest`(15)；㉖ 2026-12-19 八路子代理并行波次 11 项大拆：`70b06ed` ModelRun Pages/Support/ShareParams/ResultFlow 抽出（`ModelRunPages` 784 → 241、`ModelRunSupport` 568 → 187、`ModelRunScreen` 3,383 → 3,128；新增 `RunPageSections*`、`RunSupport*`、`ShareParamsStateHolder/DialogHost/Clipboard`、`RunFlowResultStateHolder/ResultOverlays/UltrafixDialogs/UpscaleAction`）；`6e0ac05` SettingsScreen 1,278 → 440 + `ui/screens/settings/*` 分区/组件/对话框/`SettingsFeatureStateHolder`；`9e7a00e` DrawScreen 1,100 → 488 + `ui/screens/draw/*` 13 文件与 39 单测；`3ba1e30` InpaintScreen 977 → 566 + `ui/screens/inpaint/*` 7 文件；`0b1c6cc` UpscaleScreen 988 → 537 + `ui/screens/upscale/*` 7 文件；`6c7601b` AssetAddonsAndPresetsTabs 1,040 → 395 与 AssetDownloadsAndUpscalersTabs 550 → 98 + `assets/*` 内容组件/规则/StateHolder；`dba71f5` ModelListCustomDialogs 551 → 233 + `CustomDialogSections/Model/State`；`00a237d` RemoteScreen 547 → 165 + `ui/screens/remote/*` 面板/遮罩/`RemoteConnectStateHolder`（11 用例）；`6f2289b` HistoryFilterUI 712 → 306 + `ui/screens/historyfilter/*` 16 文件（23 用例）；`2aea657` PromptTagTextField 689 → 136 + `ui/components/prompttag/*` 8 文件（20 用例）；`dcd4a41` BackendService 758 → 544 + `service/backend/*` 配置/对账规则/启动规划/运行时准备/进程监控（38 用例）；㉗ 第二轮八路子代理 8 项大拆：`d499da3` ModelRunScreen 3,128 → 2,822（`RunCleanupImageEditStateHolder/Actions` 接管 17 个编辑状态与位图/文件/协程副作用：高分辨率重裁、mask 补边、参考图解码去重、tmp.txt/mask.txt/draw 合并、参考图 JSON 清理；`RunPromptHostsImageEditors/CropSizing` 包装 Inpaint/Draw/Crop；38 用例）；`5ee518b` `data/Model.kt` 927 → 276 + `data/model/*` 12 文件（扫描/SoC/包规则/保留 ID/ModelRepository/UpscalerRepository 等，typealias 保源码兼容，28 用例）；`e023af4` `TagAutocompleteRepository` 895 → 297 + `data/tags/*` 5 文件（词典解析/索引/缓存编解码 v3/搜索纠错/A1111 提示词编辑，35 用例）；`011bad3` `BackgroundGenerationService` 673 → 351 + `service/background/*` 9 文件（Intent/附件/载荷/SSE/图像编解码/通知/运行规则，36 用例）；`a3a3420` `AssetInventoryRepository` 542 → 324 + `data/assets/inventory/*` 3 文件（格式化/规则/扫描器，15 用例）；`713f5d7` `SharedComponentStore` 540 → 243 + `data/storage/shared/*` 6 文件（引用计数/索引编解码/哈希/文件操作/路径/blob 核心，41 用例）；`f888afa` `AdvancedSettingsDialog` 519 → 93 + `ui/screens/advancedsettings/*` 7 文件（骨架/内容/尺寸与采样分区/种子/控件/规则，16 用例）；`c9d0e31` `ParamShareDialogs` 463 → 77 + `ui/components/paramshare/*` 7 文件（分享/复现/导入对话框内容/共享组件/纯逻辑/选择状态，14 用例）；㉘ 第三轮八路子代理 8 项大拆：`36a1dca` ModelRunScreen 2,822 → 2,275（`RunGenerationStateHolder` 不可变状态 + 纯 reducer + 模板/请求构造，`RunGenerationCoordinator` 远程目录恢复/模型与后端启动/健康检查重试/分辨率重启/进度时钟/批次启动冻结参考图/UltraFix 启动收尾/结果历史落盘/停止清理，`RunGenerationHosts` 两个显式宿主，25 用例）；`1d81b0e` `GenerationParameterStateHolder` 501 → 310 + `ParamStateModels/Specs/Initial/DebouncedPersister/Controls`（18 用例）；`1d7c9fa` InpaintScreen 566 → 159 + `InpaintEditorStateHolder`/`InpaintStateMaskCompositor`/`InpaintEditorsCanvas`/`InpaintEditorsChrome`（15 用例）；`38531e6` UpscaleScreen 537 → 148 + `UpscaleSessionStateHolder/ImageLoader/Content`（22 用例）；`c22e470` ModelDownloadEngine 455 → 165 + `service/download/*` 6 文件（16 用例）；`0921714` CustomDitModelDialog 470 → 217 + `ui/screens/customdit/*` 7 文件（19 用例）；`51e3fc3` ModelStorage 491 → 329 + `data/storage/modelstorage/*` 7 文件（29 用例）；`ad84193` HistoryScreen 492 → 296 + `ui/screens/history/*` 7 文件（19 用例）；㉙ 第四轮八路子代理（6 路产物经 lead 修复并接入，2 路因限流/配额未产出并被丢弃）：`65103e5` RunGenerationCoordinator 580 → 220 + `RunGenStart*`/`RunGenHelpersPure`；`69b4f11` ImageUtils 500 → 94 + `utils/image/*` 9 文件（5 测试类）；`cee27b1` AssetModelsTab 491 → 72 + `AssetModelsTabContent/DetailSheet/Rules`；`a1f3dc0` ModelCatalogParser 480 → 74 + `data/catalog/parse/*` 5 文件（3 测试类）；`c638b89` ModelDownloadService 444 → 279 + `service/downloadservice/*` 4 文件（4 测试类）；`a3bb095` DrawScreen 488 → 215 + `ui/screens/draw/DrawRemaining*` 6 文件（2 测试类）；㉚ `9fee7c6` 主机端二维码：新增 `com.google.zxing:core 3.5.3` 依赖、`ui/screens/remote/HostQrCode.kt`（`hostQrPayload(s)` → `address:8808`、`encodeQrMatrix` UTF-8/纠错 M/margin 1、`HostQrCodeDialog` 多地址 FilterChip 切换 + 240dp 位图 + 失败占位）、`RemoteHostPanel`「显示二维码」按钮（仅在运行且有地址时启用）、四语种 5 条 strings（`remote_qr_show/title/hint/encode_failed/close`）、`HostQrCodeTest` 4 用例；㉛ 第五轮 4 项拆分：`9e70972` ModelRunScreen 2,275 → 1,872 + `RunScreenDialogsStateHolder`/`RunScreenParameterDialogsHost`/`RunScreenHistoryDialogsHost`（15 用例）；`9c795f0` SettingsScreen 440 → 25 + `SettingsHomeScreen/Content/StateHolder`（18 用例）；`f0f9ab5` RunFlowResultStateHolder 458 → 290 + `RunFlowPartsResultState/RunFlowRulesResult`（7 用例）；`77ec107` HistorySessionStateHolder 455 → 134 + `HistorySessionPartsModels/Operations`/`HistorySessionRulesReducer/Capabilities`（26 用例）；㉜ 第六轮 5 项拆分：`b2ad14d` ModelRunScreen 1,872 → 1,432 + `RunBodyPromptPage`/`RunBodyPromptStateHolder`/`RunBodyMediaPickers`/`RunBodyResultSave`（11 用例）；`1d8e5c8` BackendService 544 → 365 + `BackendFlowController`/`BackendFlowRules`/`BackendServiceHelpers`/`BackendServiceHelpersAndroid`（18 用例）；`65668ed` CropImageScreen 420 → 196 + `CropSessionStateHolder`/`CropSessionImageOps`/`CropEditorCanvas/TopBar/Controls/Status`（22 用例）；`757a2b8` AssetsScreen 408 → 144 + `AssetsHomeShell/StorageOverview/Dialogs/Rules/StateHolder`（12 用例）；`cb0bde3` RunPageSections 423 → 99 + `RunPageResultLogic/EmptyState/Header/Preview/ThumbnailStrip/ParamsCard/UltrafixImportCard`（7 用例）；㉝ 第七轮 6 项拆分：`d9c8146` ModelRunScreen 1,432 → 1,018 + `RunTailScreenHost`（551 行）/`RunTailShellStateHolder`（9 用例）；`5b4a78c` ModelListCards 409 → 73 + `ModelListCardPartsCard/Parts/AddCard/EmptyState/Indicator/Rules`（7 用例）；`71c4d52` ParameterQuickEditSheet 390 → 61 + `ParamSheetRules/NumericEditor/DoneButton/StepsEditor/CfgEditor/BatchEditor/DenoiseEditor/SeedEditor/SchedulerEditor`（11 用例）；`3d8722d` UpscalerDialog 373 → 214 + `UpscalerDialogPartsDialog/Actions/ModelCard/ScaleSelector/Logic`（12 用例）；`25138ee` RunBodyPromptPage 381 → 150 + `RunBodyPromptSectionsLogic/Header/EditEntry/AdvancedEntry/SettingsCard/PromptFields/PresetRow/ParameterSummary/GenerateButton/Banners/ReferenceStrip`（13 用例）；`70335e4` RemoteHostService 393 → 142 + `service/remotehost/RemoteHostApiHandler/ApiResponses/CatalogMapper/Network/NotificationRules/Notifications/Rules/StatusRules/AndroidBindings`（4 个测试类 35 用例）；㉞ 第八轮 4 项拆分：`5b963e1` ModelRunScreen 1,018 → 680 + `RunCoreInputs`（251 行）/`RunCoreEffectsHost`（306 行）/`RunCoreSessionStateHolder`（9 用例）；`2e93d19` RunTailScreenHost 551 → 165 + `RunTailSectionsTopBar/Scaffold/OfflineState/Pager/PromptPage/ResultPage/HistoryPage/EditorHosts/DialogHost/Logic`（20 用例）；`6fd0829` ModelListScreen 364 → 221 + `ModelListHomeStateHolder/CardClickHandler/Content/Effects/Hosts`（12 用例）；`ceb7c6d` RunCleanupImageEditActions 390 → 213 + `RunCleanupActionPartsLogic/Crop/Img2img/MaskDrawing/References/Feedback`（11 用例）。**未完成**：`ModelRunScreen` 主函数仍 680 行：剩余主 Scaffold/面板装配接线与远程初始化等迁入 StateHolder/ViewModel；`ModelListScreen` 入口可选迁为 AndroidX ViewModel；RemoteScreen 已支持主机端二维码显示，但控制器端无内嵌扫码（用系统/其他扫码工具读 `address:8808` 后手动输入或粘贴）；真机冒烟未做（用户要求不用模拟器测试）：自绘裁剪触摸/EXIF 旋转图、二维码弹窗显示、Draw/Inpaint/Upscale/BackendService/BackgroundGenerationService/ModelDownloadEngine/ModelDownloadService/RemoteHostService 等拆分后的设备行为；release R8 构建冒烟已于 2026-12-20 02:19–02:29 通过（含 zxing 与第五轮拆分，早于第六至八轮；临时自签 keystore `build/release-smoke.jks`，非发布包）但未做运行时/真机冒烟 | **2026-12-20 13:10–13:13 实测**（普通 PowerShell）：`--rerun-tasks` 强制复跑 `ktlintCheck detekt testBasicDebugUnitTest testFilterDebugUnitTest assembleBasicDebug assembleFilterDebug`，**102 个任务全部实际执行**、`BUILD SUCCESSFUL in 3m 55s`、退出码 0；双变体各 **165 个测试套件 / 1253 个用例**（failures=0 errors=0 skipped=0；较 Phase 2 新增 152 类 1207 用例；本轮新增 5 个测试类 52 用例：RunCoreSessionStateHolder 9、RunTailSectionsLogic 20、ModelListHomeStateHolder/CardClickHandler 12、RunCleanupActionPartsLogic 11）；detekt 0 issue；两个 debug APK 重新产出（basic 84,207,793 字节 @13:12:27、filter 95,252,268 字节 @13:12:33）；四语种 strings 可翻译 Key 对齐（默认 643 含 1 条 `translatable=false`，其余各 642）。**真机冒烟未做（用户要求不用模拟器测试）**：自绘裁剪与 EXIF 旋转图、路由匹配、二维码弹窗显示、RunCore 输入/效果、RunTail 分区、ModelListHome、清理动作分区等拆分后的运行行为未测；release R8/资源压缩/打包冒烟于 2026-12-20 02:19–02:29 在新增 zxing 与五轮拆分后通过（basic release 7,447,408 字节 @02:27:06、filter release 18,458,699 字节 @02:29:21；临时自签 keystore，仅验证构建，非发布签名；早于第六至八轮拆分） |
| **Phase 4** 原生 C++ 引擎与 CI（Tier 2） | ⬜ 远期规划 | 独立线 | `DitEngine` ABI v6（多文本编码器解锁 FLUX.1/Chroma/SD3.5、运行时动态 LoRA、采样器/Guidance/CPU 回退）、GitHub Actions 交叉编译流水线 | — |

**验收口径与复跑方式**

- 四个阶段的提交呈线性叠放（`092b5e7` → `3b163e3` → `b5cfc78` → `3f341b7` → `6066db2` → `3f14a1b` → `06996068` → `2a87e61` → Phase 3 的 `3937510` → `184de74` → `a92855f` → `364086a` → `d044dca` → `de704f7` → `18b4b07` → `f22dac9` → `68d9f87` → `72efa65` → `4564643` → `275c1af` → `fe25aec` → `819a82e` → `1b74776` → `fef0b1b` → `e59c87b` → `c33bfe3` → `f2e55fb` → `713d8a3` → `70b06ed` → `6e0ac05` → `9e7a00e` → `3ba1e30` → `0b1c6cc` → `6c7601b` → `dba71f5` → `00a237d` → `6f2289b` → `2aea657` → `dcd4a41` → `d499da3` → `5ee518b` → `e023af4` → `011bad3` → `a3a3420` → `713f5d7` → `f888afa` → `c9d0e31` → `36a1dca` → `1d81b0e` → `1d7c9fa` → `38531e6` → `c22e470` → `0921714` → `51e3fc3` → `ad84193` → `65103e5` → `69b4f11` → `cee27b1` → `a1f3dc0` → `c638b89` → `a3bb095` → `9fee7c6` → `9e70972` → `9c795f0` → `f0f9ab5` → `77ec107` → `b2ad14d` → `1d8e5c8` → `65668ed` → `757a2b8` → `cb0bde3` → `d9c8146` → `5b4a78c` → `71c4d52` → `3d8722d` → `25138ee` → `70335e4` → `5b963e1` → `2e93d19` → `6fd0829` → `ceb7c6d` → 文档同步提交），**均未合入 `master`**。Phase 2 曾被 reset + recommit，`e054a87`、`5881e22`、`e3e07fa` 为被替换的旧提交，不要引用。
- Phase 3 当前为**部分交付**：新增 `ui/screens/modelrun/`（`GenerationParamModel.kt`、`ParameterSummaryChips.kt`、`ParameterQuickEditSheet.kt`、`PromptPresetRow.kt`、`UltrafixGuidance.kt`、`GalleryHandoff.kt`、`GenerationBatch.kt`、`GenerationProgressCard.kt`、`ReproduceParams.kt`、`RunPageStatusBanners.kt`、`GenerationRules.kt`、`ImportedParamsMapping.kt`、`GenerationParameterStateHolder.kt`、`PromptReferenceStrip.kt`、`UltrafixConfirmDialog.kt`、`HistorySessionStateHolder.kt`、`HistoryDetailOverlay.kt`、`HistorySessionDialogs.kt`）、`ui/screens/models/ModelListFilter.kt`、`ui/screens/models/ModelDownloadStatusCard.kt`、`ui/screens/models/ModelDownloadSession.kt`、`ui/screens/models/ModelSelectionStateHolder.kt`、`ui/screens/models/ModelImportStateHolder.kt`、`ui/screens/models/ModelListTopBar.kt`、`ui/screens/models/ModelListHeader.kt`、`ui/screens/models/ModelListCards.kt`、`ui/screens/models/ModelListDialogs.kt`、`ui/screens/models/ModelListConversionOverlay.kt`、`ui/screens/models/ModelLogExport.kt`、`ui/screens/models/ModelListActionsStateHolder.kt`、`ui/screens/models/ModelListPagerContent.kt`、`ui/screens/models/ModelListCustomDialogs.kt`、`ui/screens/models/ModelListDialogHosts.kt`、`ui/screens/models/ModelListScreenEffects.kt`、`ui/screens/models/ModelImportPipeline.kt`、`ui/screens/crop/CropGeometry.kt`（并重写 `CropImageScreen.kt`，移除 cropify 依赖/keep 规则）、`ui/screens/inpaint/InpaintMaskOps.kt`、`ui/screens/upscale/CurtainCompare.kt`、`data/RemoteHostHistory.kt`；对应 152 个新测试类共 1207 个用例（最新一轮新增 5 个测试类 52 用例：RunCoreSessionStateHolder 9、RunTailSectionsLogic 20、ModelListHomeStateHolder/CardClickHandler 12、RunCleanupActionPartsLogic 11；上一轮新增 9 个测试类 87 用例：RunTailShellStateHolder 9、ModelListCardPartsRules 7、ParamSheetRules 11、UpscalerDialogPartsLogic 12、RunBodyPromptSectionsLogic 13、remotehost 4 类 35；上一轮新增 10 个测试类 70 用例：RunBodyPromptStateHolder 6、RunBodyMediaPickerRules 5、BackendFlowController/Rules/ServiceHelpers 18、CropSessionRules/StateHolder 22、AssetsHomeRules/StateHolder 12、RunPageResultLogic 7；上一轮新增 6 个测试类 70 用例：HostQrCode 4、RunScreenDialogsStateHolder 15、SettingsHomeStateHolder 18、RunFlowRulesResult 7、HistorySessionRulesReducer/Capabilities 26）；新增 `ui/screens/remote/HostQrCode.kt`、`modelrun/RunScreenDialogsStateHolder.kt`/`RunScreenParameterDialogsHost.kt`/`RunScreenHistoryDialogsHost.kt`/`RunFlowPartsResultState.kt`/`RunFlowRulesResult.kt`/`HistorySessionPartsModels.kt`/`HistorySessionPartsOperations.kt`/`HistorySessionRulesReducer.kt`/`HistorySessionRulesCapabilities.kt`、`settings/SettingsHomeScreen.kt`/`SettingsHomeContent.kt`/`SettingsHomeStateHolder.kt`，依赖新增 `com.google.zxing:core 3.5.3`（`gradle/libs.versions.toml`、`app/build.gradle.kts`），四语种 strings 新增 `remote_qr_*` 5 条；上一轮 6 个有效拆分新增 16 个测试类 99 用例（RunGen 纯规则、utils/image 5 类、AssetModels、catalog parse 3 类、downloadservice 4 类、DrawRemaining 2 类）；上一轮八路新增 21 个测试类 163 用例：RunGeneration 25、ParamState 18、InpaintState 15、UpscaleSession 22、download 16、CustomDit 19、modelstorage 29、history 19；再上一轮八路新增 28 个测试类 223 用例：ModelRun Cleanup 38、data/model 28、data/tags 35、background service 36、asset inventory 15、shared storage 41、AdvancedSettings 16、ParamShare 14；上一轮 37 个测试类 305 用例覆盖 draw(39)/assets(18)/settings/inpaint/upscale/remote(11)/historyfilter(23)/prompttag(20)/service.backend(38)/modelrun/models 等；此前 20 个测试类 138 用例含 `GenerationBatchTest`(8)、`ModelListFilterTest`(7)、`ReproduceParamsTest`(7)、`GenerationRulesTest`(6)、`ImportedParamsMappingTest`(5)、`ModelDownloadStatusTest`(3)、`CropGeometryTest`(8)、`ModelDownloadSessionTest`(10)、`ModelSelectionStateHolderTest`(7)、`ModelImportStateHolderTest`(4)、`GenerationParameterStateHolderTest`(22)、`HistorySessionStateHolderTest`(15)、`ModelListActionsStateHolderTest`(7)、`ModelListPagerContentTest`(3)）。新增包：`data/model/*`、`data/tags/*`、`data/assets/inventory/*`、`data/storage/shared/*`、`service/background/*`、`ui/screens/advancedsettings/*`、`ui/components/paramshare/*`，以及此前一轮的 `ui/screens/settings|draw|remote|historyfilter|upscale|inpaint/*`、`ui/components/prompttag/*`、`service/backend/*` 和 assets/models/modelrun 下拆出文件（详见提交 `70b06ed`–`c9d0e31`）。`CropImageScreen` 已重写为自绘裁剪，仓库不再依赖 `cropify`。`ModelListScreen` 经 `e59c87b` + `f2e55fb` 两次拆分已缩至 364 行（主函数 283 行）：4 个 StateHolder/动作容器 + `ModelListTopBar/Header/Cards/Dialogs/ConversionOverlay/ModelLogExport/PagerContent/CustomDialogs/DialogHosts/ScreenEffects` + `ModelImportPipeline`；`ModelRunScreen` 参数域由 `GenerationParameterStateHolder` 接管并抽出 `PromptReferenceStrip`/`UltrafixConfirmDialog`（`c33bfe3`），历史会话迁入 `HistorySessionStateHolder` 并抽出 `HistoryDetailOverlay`/`HistorySessionDialogs`（`713d8a3`），主文件现为 3,383 行（原 4,137 行）。`Screen.ModelRun` 路由新增可选 `action`/`historyId`，`Screen.Upscale` 路由新增可选 `imagePath`（`SettingsScreen` 改用 `createRoute()`）。`GalleryRunAction` 含 `REPRODUCE` / `EDIT` / `ULTRAFIX`：`ULTRAFIX` 不要求 `historyId`，载荷是 `filesDir/ultrafix_pending.png`（运行页读取后删除），仅本地模式可用，入口在 UpscaleScreen 结果区的模型选择对话框（列出本地已安装的 SDXL 模型）。Phase 3 新交互依赖真实模型/触控等设备能力，本轮仅完成编译、静态检查、JVM 单测与 APK 打包，未做真机 UI、路由匹配或交接运行态验证。
- 产物证据位置：单测 `app/build/test-results/testBasicDebugUnitTest/` 与 `testFilterDebugUnitTest/`；Detekt `app/build/reports/detekt/detekt.xml`；APK `app/build/outputs/apk/basic/debug/NeoLocalDream_armv8a_3.1.0-alpha.1.apk` 与 `app/build/outputs/apk/filter/debug/NeoLocalDream_armv8a_3.1.0-alpha.1_with_filter.apk`。
- 在普通 PowerShell 终端（非受限沙箱）复跑：`.\gradlew.bat ktlintCheck detekt testBasicDebugUnitTest testFilterDebugUnitTest assembleBasicDebug assembleFilterDebug`；若遇 wrapper `.lck` 占用或 native-platform 加载失败的说明见 Agent.md 第 5.3 节。
- **2026-12-18 19:13 复核结论**：对 Phase 2 HEAD `06996068` 执行 `.\gradlew.bat --no-daemon --rerun-tasks ktlintCheck detekt testBasicDebugUnitTest testFilterDebugUnitTest assembleBasicDebug assembleFilterDebug`，102 个任务全部重新执行、`BUILD SUCCESSFUL`、退出码 0。此前 12-13 在 Antigravity 沙箱内未留档 `ktlintCheck`/`assemble` 日志的疑点就此消除；Phase 2 具备可复现的完整绿色验证记录。
- **2026-12-18 19:58–20:00 Phase 3 第一次复核**：在 `feat/phase3-workbench`（5 个 Phase 3 代码提交）用同一命令加 `--rerun-tasks` 强制复跑全部任务：102 个任务全部实际执行、`BUILD SUCCESSFUL in 1m 48s`、退出码 0；双变体各 18 个套件 69 个用例全绿，detekt 0 issue，双 debug APK 重新产出。
- **2026-12-18 20:04–20:05 Phase 3 第二次复核（含 `de704f7` 图库联动）**：同一强制复跑命令 102 个任务全部实际执行、`BUILD SUCCESSFUL in 1m 19s`、退出码 0；双变体各 19 个套件 71 个用例全绿，detekt 0 issue，双 debug APK 重新产出。
- **2026-12-18 20:07–20:08 Phase 3 第三次复核（含 `18b4b07` 超分→UltraFix 交接）**：同一强制复跑命令 **102 个任务全部实际执行**、`BUILD SUCCESSFUL in 1m 15s`、退出码 0；双变体各 **19 个套件 72 个用例**全绿（failures=0 errors=0 skipped=0），detekt 0 issue，双 debug APK 于 20:08:44 / 20:08:46 重新产出（basic 82,010,563 字节、filter 93,056,666 字节）；strings 默认 629 / 其余三语种各 628。证据位置同 Phase 2：`app/build/test-results/test{Basic,Filter}DebugUnitTest/`、`app/build/reports/detekt/detekt.xml`、`app/build/outputs/apk/{basic,filter}/debug/`。
- **2026-12-18 20:11–20:12 Phase 3 第四次复核（含 `f22dac9` 拆分首批）**：同一强制复跑命令 **102 个任务全部实际执行**、`BUILD SUCCESSFUL in 1m 23s`、退出码 0；双变体各 **20 个套件 80 个用例**全绿（failures=0 errors=0 skipped=0），detekt 0 issue，双 debug APK 于 20:12:49 / 20:12:54 重新产出（basic 82,039,155 字节、filter 93,085,258 字节）；strings 默认 629 / 其余三语种各 628。证据位置同 Phase 2：`app/build/test-results/test{Basic,Filter}DebugUnitTest/`、`app/build/reports/detekt/detekt.xml`、`app/build/outputs/apk/{basic,filter}/debug/`。
- **2026-12-18 20:15–20:16 Phase 3 第五次复核（含 `68d9f87` ModelList 检索筛选）**：同一强制复跑命令 **102 个任务全部实际执行**、`BUILD SUCCESSFUL in 1m 22s`、退出码 0；双变体各 **21 个套件 84 个用例**全绿（failures=0 errors=0 skipped=0），detekt 0 issue，双 debug APK 于 20:16:05 / 20:16:10 重新产出（basic 82,067,491 字节、filter 93,113,594 字节）；strings 默认 635 / 其余三语种各 634。证据位置同 Phase 2：`app/build/test-results/test{Basic,Filter}DebugUnitTest/`、`app/build/reports/detekt/detekt.xml`、`app/build/outputs/apk/{basic,filter}/debug/`。
- **2026-12-18 20:18–20:19 Phase 3 第六次复核（含 `72efa65` 复现参数纯化）**：同一强制复跑命令 **102 个任务全部实际执行**、`BUILD SUCCESSFUL in 1m 18s`、退出码 0；双变体各 **22 个套件 91 个用例**全绿（failures=0 errors=0 skipped=0），detekt 0 issue，双 debug APK 于 20:19:21 / 20:19:25 重新产出（basic 82,077,151 字节、filter 93,123,254 字节）；strings 默认 635 / 其余三语种各 634。证据位置同 Phase 2：`app/build/test-results/test{Basic,Filter}DebugUnitTest/`、`app/build/reports/detekt/detekt.xml`、`app/build/outputs/apk/{basic,filter}/debug/`。
- **2026-12-18 20:21–20:22 Phase 3 第七次复核（含 `4564643` 横幅组件化）**：同一强制复跑命令 **102 个任务全部实际执行**、`BUILD SUCCESSFUL in 1m 4s`、退出码 0；双变体各 **22 个套件 91 个用例**全绿（failures=0 errors=0 skipped=0），detekt 0 issue，双 debug APK 于 20:22:04 / 20:22:08 重新产出（basic 82,083,351 字节、filter 93,129,454 字节）；strings 默认 635 / 其余三语种各 634。证据位置同 Phase 2：`app/build/test-results/test{Basic,Filter}DebugUnitTest/`、`app/build/reports/detekt/detekt.xml`、`app/build/outputs/apk/{basic,filter}/debug/`。
- **2026-12-18 20:24–20:25 Phase 3 第八次复核（含 `275c1af` GenerationRules 纯化）**：同一强制复跑命令 **102 个任务全部实际执行**、`BUILD SUCCESSFUL in 1m 11s`、退出码 0；双变体各 **23 个套件 97 个用例**全绿（failures=0 errors=0 skipped=0），detekt 0 issue，双 debug APK 于 20:25:31 / 20:25:35 重新产出（basic 82,083,883 字节、filter 93,129,986 字节）；strings 默认 635 / 其余三语种各 634。证据位置同 Phase 2：`app/build/test-results/test{Basic,Filter}DebugUnitTest/`、`app/build/reports/detekt/detekt.xml`、`app/build/outputs/apk/{basic,filter}/debug/`。
- **2026-12-18 20:27–20:28 Phase 3 第九次复核（含 `fe25aec` ImportedParamsMapping 纯化）**：同一强制复跑命令 **102 个任务全部实际执行**、`BUILD SUCCESSFUL in 1m 15s`、退出码 0；双变体各 **24 个套件 102 个用例**全绿（failures=0 errors=0 skipped=0），detekt 0 issue，双 debug APK 于 20:28:51 / 20:28:55 重新产出（basic 82,087,599 字节、filter 93,133,702 字节）；strings 默认 635 / 其余三语种各 634。证据位置同 Phase 2：`app/build/test-results/test{Basic,Filter}DebugUnitTest/`、`app/build/reports/detekt/detekt.xml`、`app/build/outputs/apk/{basic,filter}/debug/`。
- **2026-12-18 20:31–20:33 Phase 3 第十次复核（含 `819a82e` 非阻塞下载状态卡）**：同一强制复跑命令 **102 个任务全部实际执行**、`BUILD SUCCESSFUL in 1m 27s`、退出码 0；双变体各 **25 个套件 105 个用例**全绿（failures=0 errors=0 skipped=0），detekt 0 issue，双 debug APK 于 20:33:01 / 20:33:06 重新产出（basic 82,101,527 字节、filter 93,147,630 字节）；strings 默认 635 / 其余三语种各 634。证据位置同 Phase 2：`app/build/test-results/test{Basic,Filter}DebugUnitTest/`、`app/build/reports/detekt/detekt.xml`、`app/build/outputs/apk/{basic,filter}/debug/`。
- **2026-12-18 21:33–21:36 Phase 3 第十一次复核（含 `1b74776` 自绘裁剪去反射）**：同一强制复跑命令 **102 个任务全部实际执行**、`BUILD SUCCESSFUL in 2m 59s`、退出码 0；双变体各 **26 个套件 113 个用例**全绿（failures=0 errors=0 skipped=0），detekt 0 issue，双 debug APK 于 21:35:56 / 21:36:18 重新产出（basic 82,073,727 字节、filter 93,119,830 字节）；strings 默认 635 / 其余三语种各 634。证据位置同 Phase 2：`app/build/test-results/test{Basic,Filter}DebugUnitTest/`、`app/build/reports/detekt/detekt.xml`、`app/build/outputs/apk/{basic,filter}/debug/`。
- **2026-12-18 21:52–21:54 Phase 3 第十二次复核（含 `fef0b1b` 架构过滤芯片）**：同一强制复跑命令 **102 个任务全部实际执行**、`BUILD SUCCESSFUL in 1m 42s`、退出码 0；双变体各 **26 个套件 116 个用例**全绿（failures=0 errors=0 skipped=0），detekt 0 issue，双 debug APK 于 21:54:12 / 21:54:18 重新产出（basic 82,087,539 字节、filter 93,133,642 字节）；strings 默认 638 / 其余三语种各 637。证据位置同 Phase 2：`app/build/test-results/test{Basic,Filter}DebugUnitTest/`、`app/build/reports/detekt/detekt.xml`、`app/build/outputs/apk/{basic,filter}/debug/`。
- **2026-12-18 23:29–23:31 Phase 3 第十三次复核（含 `e59c87b` ModelList 大拆与 `c33bfe3` ModelRun 参数迁移）**：同一强制复跑命令 **102 个任务全部实际执行**、`BUILD SUCCESSFUL in 2m 53s`、退出码 0；双变体各 **30 个套件 159 个用例**全绿（failures=0 errors=0 skipped=0），detekt 0 issue，双 debug APK 于 23:30:53 / 23:31:02 重新产出（basic 82,124,715 字节、filter 93,170,818 字节）。证据位置同 Phase 2：`app/build/test-results/test{Basic,Filter}DebugUnitTest/`、`app/build/reports/detekt/detekt.xml`、`app/build/outputs/apk/{basic,filter}/debug/`。
- **2026-12-18 23:35–23:44 Phase 3 release 构建冒烟（临时自签 keystore，仅验证构建、不作发布产物）**：生成一次性 keystore `build/release-smoke.jks`（位于已忽略的 `build/`），通过 `-PRELEASE_STORE_FILE=... -PRELEASE_STORE_PASSWORD=... -PRELEASE_KEY_ALIAS=... -PRELEASE_KEY_PASSWORD=...` 注入并执行 `.\gradlew.bat assembleBasicRelease assembleFilterRelease`：105 个任务（31 executed / 74 up-to-date）、`BUILD SUCCESSFUL in 5m 43s`、退出码 0；两变体均完成 `compileReleaseKotlin`、`minifyReleaseWithR8`（`isMinifyEnabled=true` + `isShrinkResources=true`）、`lintVitalRelease`、`packageRelease`；产出 basic release APK 7,248,764 字节 @23:44:50、filter release APK 18,259,931 字节 @23:44:55，R8 mapping 分别 72,451,575 / 72,471,237 字节。说明：移除 cropify 及其 keep 规则后 R8 仍通过；release APK 使用临时自签，不可作为发布包；**未安装到真机/模拟器，未做运行时冒烟**（启动、触控、EXIF 旋转图、路由/交接流程均未验证）。
- **2026-12-19 00:02–00:05 Phase 3 第十四次复核（含 `f2e55fb` ModelList 收尾拆分与 `713d8a3` ModelRun 历史会话迁移）**：同一强制复跑命令 **102 个任务全部实际执行**、`BUILD SUCCESSFUL in 3m 20s`、退出码 0；双变体各 **33 个套件 184 个用例**全绿（failures=0 errors=0 skipped=0），detekt 0 issue，双 debug APK 于 00:04:52 / 00:05:01 重新产出（basic 82,222,911 字节、filter 93,269,010 字节）；strings 默认 638 / 其余三语种各 637。证据位置同 Phase 2：`app/build/test-results/test{Basic,Filter}DebugUnitTest/`、`app/build/reports/detekt/detekt.xml`、`app/build/outputs/apk/{basic,filter}/debug/`。
- **2026-12-19 12:19–12:21 Phase 3 第十五次复核（含八路子代理 11 项大拆提交 `70b06ed`–`dcd4a41`）**：同一强制复跑命令 **102 个任务全部实际执行**、`BUILD SUCCESSFUL in 1m 54s`、退出码 0；双变体各 **70 个套件 489 个用例**全绿（failures=0 errors=0 skipped=0），detekt 0 issue，双 debug APK 于 12:21:20 / 12:21:23 重新产出（basic 82,668,034 字节、filter 93,712,509 字节）；strings 默认 638 / 其余三语种各 637。证据位置同 Phase 2：`app/build/test-results/test{Basic,Filter}DebugUnitTest/`、`app/build/reports/detekt/detekt.xml`、`app/build/outputs/apk/{basic,filter}/debug/`。说明：本轮为机械拆分 + 纯逻辑抽取 + lead 集成修复（Motion/矩形/RemoteProtocol/WindowInsets import、DrawToolMode 属性 clash、DrawColorMath 单测半径、CustomDialogState dangling KDoc），仅完成构建/静态检查/JVM 单测，未在真机或模拟器运行。
- **2026-12-19 12:45–12:51 Phase 3 第十六次复核（含第二轮八路子代理 8 项大拆提交 `d499da3`–`c9d0e31`）**：同一强制复跑命令 **102 个任务全部实际执行**、`BUILD SUCCESSFUL in 6m 4s`、退出码 0；双变体各 **98 个套件 712 个用例**全绿（failures=0 errors=0 skipped=0），detekt 0 issue，双 debug APK 于 12:50:42 / 12:50:52 重新产出（basic 82,851,913 字节、filter 93,896,384 字节）；strings 默认 638 / 其余三语种各 637。证据位置同 Phase 2：`app/build/test-results/test{Basic,Filter}DebugUnitTest/`、`app/build/reports/detekt/detekt.xml`、`app/build/outputs/apk/{basic,filter}/debug/`。说明：lead 集成时修正 ParamShareSelectionStateTest 的 toggle-back 期望（应为原集合），其余编译/格式/detekt/单测一次通过；仍仅为构建/静态检查/JVM 单测，未在真机或模拟器运行。
- **2026-12-19 13:18–13:21 Phase 3 第十七次复核（含第三轮八路子代理 8 项大拆提交 `36a1dca`–`ad84193`）**：同一强制复跑命令 **102 个任务全部实际执行**、`BUILD SUCCESSFUL in 2m 33s`、退出码 0；双变体各 **119 个套件 875 个用例**全绿（failures=0 errors=0 skipped=0），detekt 0 issue，双 debug APK 于 13:20:53 / 13:20:58 重新产出（basic 83,010,217 字节、filter 94,054,692 字节）；strings 默认 638 / 其余三语种各 637。证据位置同 Phase 2：`app/build/test-results/test{Basic,Filter}DebugUnitTest/`、`app/build/reports/detekt/detekt.xml`、`app/build/outputs/apk/{basic,filter}/debug/`。说明：lead 集成时修正 `RunGenerationCoordinator` 参数名 `useOpenCL`（原写 useOpenCl）后一次通过；其余仅构建/静态检查/JVM 单测，未在真机或模拟器运行。
- **2026-12-20 00:49–00:53 Phase 3 第十八次复核（含第四轮 6 项有效拆分提交 `65103e5`–`a3bb095`）**：同一强制复跑命令 **102 个任务全部实际执行**、`BUILD SUCCESSFUL in 4m 4s`、退出码 0；双变体各 **135 个套件 974 个用例**全绿（failures=0 errors=0 skipped=0），detekt 0 issue，双 debug APK 于 00:53:06 / 00:53:14 重新产出（basic 83,116,521 字节、filter 94,161,000 字节）；strings 默认 638 / 其余三语种各 637。证据位置同 Phase 2：`app/build/test-results/test{Basic,Filter}DebugUnitTest/`、`app/build/reports/detekt/detekt.xml`、`app/build/outputs/apk/{basic,filter}/debug/`。说明：该轮部分子代理遇 RATE_LIMIT/ACCOUNT_QUOTA，lead 丢弃未接线的 Settings 残留文件，修复增量编译/D8 读取旧 class 异常（清理 built_in_kotlinc/kotlin-classes/dex 重建）并修正新测试的错误期望（variant remote 不允许 {chipset} 占位符、Draw 导出线程名/异常栈恢复比较）；仍仅构建/静态检查/JVM 单测，未跑设备或模拟器（用户要求不用模拟器测试）。
- **2026-12-20 02:02–02:07 Phase 3 第十九次复核（含主机端二维码 `9fee7c6` 与第五轮拆分 `9e70972`–`77ec107`）**：先 clean 清理损坏的增量 class 后执行同一强制复跑命令 **102 个任务全部实际执行**、`BUILD SUCCESSFUL in 2m 58s`、退出码 0；双变体各 **141 个套件 1044 个用例**全绿（failures=0 errors=0 skipped=0），detekt 0 issue，双 debug APK 于 02:06:46 / 02:07:13 重新产出（basic 83,773,537 字节、filter 94,818,012 字节）；strings 默认 643 / 其余三语种各 642（+5 条 remote_qr_*）。证据位置同 Phase 2：`app/build/test-results/test{Basic,Filter}DebugUnitTest/`、`app/build/reports/detekt/detekt.xml`、`app/build/outputs/apk/{basic,filter}/debug/`。说明：未在真机或模拟器运行（用户明确要求不用模拟器测试）；二维码矩阵与 payload 仅经 JVM 单测验证，弹窗显示/扫码识别未在设备上冒烟。
- **2026-12-20 02:19–02:29 Phase 3 release 构建冒烟复跑（含 zxing 3.5.3 与第五轮拆分）**：重新生成一次性 `build/release-smoke.jks`（位于已忽略的 `build/`），用 `-PRELEASE_STORE_FILE=... -PRELEASE_STORE_PASSWORD=... -PRELEASE_KEY_ALIAS=... -PRELEASE_KEY_PASSWORD=...` 注入并执行 `.\gradlew.bat assembleBasicRelease assembleFilterRelease`：`BUILD SUCCESSFUL in 10m 6s`、退出码 0；两变体均完成 `compileReleaseKotlin`、`minifyReleaseWithR8`（`isMinifyEnabled=true` + `isShrinkResources=true`）、`lintVitalRelease`、`packageRelease`；产出 basic release APK 7,447,408 字节 @02:27:06、filter release APK 18,458,699 字节 @02:29:21。说明：临时自签不可作为发布包；仍**未安装到真机/模拟器做运行时冒烟**（用户要求不用模拟器测试）。
- **2026-12-20 02:49–02:54 Phase 3 第二十次复核（含第六轮 5 项拆分提交 `b2ad14d`–`cb0bde3`）**：同一强制复跑命令 **102 个任务全部实际执行**、`BUILD SUCCESSFUL in 5m 17s`、退出码 0；双变体各 **151 个套件 1114 个用例**全绿（failures=0 errors=0 skipped=0），detekt 0 issue，双 debug APK 于 02:53:54 / 02:54:27 重新产出（basic 83,908,269 字节、filter 94,952,744 字节）；strings 默认 643 / 其余三语种各 642。证据位置同 Phase 2：`app/build/test-results/test{Basic,Filter}DebugUnitTest/`、`app/build/reports/detekt/detekt.xml`、`app/build/outputs/apk/{basic,filter}/debug/`。说明：lead 集成时修正 `AssetsHomeRulesTest` 的 `ModelFamily` 错误 import（`data.assets.ModelFamily`）后一次通过；仍仅构建/静态检查/JVM 单测，未在真机或模拟器运行（用户要求不用模拟器测试）；本轮 release R8 未重跑（上次 release 冒烟早于本轮拆分）。
- **2026-12-20 12:37–12:41 Phase 3 第二十一次复核（含第七轮 6 项拆分提交 `d9c8146`–`70335e4`）**：同一强制复跑命令 **102 个任务全部实际执行**、`BUILD SUCCESSFUL in 4m 44s`、退出码 0；双变体各 **160 个套件 1201 个用例**全绿（failures=0 errors=0 skipped=0），detekt 0 issue，双 debug APK 于 12:41:35 / 12:41:40 重新产出（basic 84,073,201 字节、filter 95,117,676 字节）；strings 默认 643 / 其余三语种各 642。证据位置同 Phase 2：`app/build/test-results/test{Basic,Filter}DebugUnitTest/`、`app/build/reports/detekt/detekt.xml`、`app/build/outputs/apk/{basic,filter}/debug/`。说明：第七轮有两个子代理以 ACCOUNT_QUOTA(402) 中断，但已写完主代码与测试；lead 集成时删除 `RunTailScreenHost.kt` 未使用的 `dialogsState` 局部属性、把 `RunTailShellStateHolderTest` 的 `Triple(hasModel = …)` 改为位置参数构造 `Triple(false, true, false)`，之后一次通过。仍仅构建/静态检查/JVM 单测，未在真机或模拟器运行（用户要求不用模拟器测试）；本轮 release R8 未重跑。
- **2026-12-20 13:10–13:13 Phase 3 第二十二次复核（含第八轮 4 项拆分提交 `5b963e1`–`ceb7c6d`）**：同一强制复跑命令 **102 个任务全部实际执行**、`BUILD SUCCESSFUL in 3m 55s`、退出码 0；双变体各 **165 个套件 1253 个用例**全绿（failures=0 errors=0 skipped=0），detekt 0 issue，双 debug APK 于 13:12:27 / 13:12:33 重新产出（basic 84,207,793 字节、filter 95,252,268 字节）；strings 默认 643 / 其余三语种各 642。证据位置同 Phase 2：`app/build/test-results/test{Basic,Filter}DebugUnitTest/`、`app/build/reports/detekt/detekt.xml`、`app/build/outputs/apk/{basic,filter}/debug/`。说明：lead 集成时修正 3 处编译错误——`RunCoreEffectsHost.kt` 补 `import android.content.Context`、`RunCoreInputs.kt` 的 `GenerationParameterState(useOpenCl = …)` 改为 `useOpenCL`、`ModelListHomeHosts.kt` 删除错误的跨包 `ModelConversionOverlay` import（实为同包函数），之后一次通过。仍仅构建/静态检查/JVM 单测，未在真机或模拟器运行（用户要求不用模拟器测试）；本轮 release R8 未重跑。
- 合并前建议：全量复跑四项任务、把官方/自编原生二进制注入 `jniLibs` 与 `assets` 后装机做一次冒烟（生成、下载续传、资产页清理、自定义 DiT/超分导入）。

---

## 1. 项目现状深度剖析

### 1.1 系统架构全景

```mermaid
flowchart TB
    subgraph AndroidApp["Android App (Kotlin + Jetpack Compose + M3 Expressive)"]
        UI["UI Screens & ViewModels"]
        Repo["ModelRepository / AssetInventory / HistoryManager (Room v3)"]
        DL["ModelDownloadService (FGS)"]
        Move["ModelMoveService + ModelStorage"]
        GenSvc["BackgroundGenerationService (FGS)"]
        BackSvc["BackendService (FGS 进程调谐)"]
        Remote["RemoteHostServer (:8808) / RemoteApiClient"]
    end

    subgraph NativeProc["Native Subprocess (ARM64 ELF)"]
        Core["libstable_diffusion_core.so (cpp-httplib :8081)"]
        QNN["Qualcomm QNN HTP (v68-v85)<br/>SD1.5 NPU / SDXL / Anima / Upscaler"]
        MNN["Alibaba MNN (CPU / OpenCL)<br/>SD1.5 CPU / SDXL MNN / CLIP / Safety / Upscaler"]
        DiT["libdit_engine.so (dlopen ABI v5)<br/>happyyzy/stable-diffusion.cpp + ggml-hexagon"]
    end

    UI --> Repo
    UI --> DL
    UI --> GenSvc
    UI --> BackSvc
    Remote --> BackSvc
    GenSvc -- "POST /generate (SSE)<br/>POST /upscale (RGB8->JPEG)" --> Core
    UI -- "GET /health, POST /tokenize" --> Core
    BackSvc -- "ProcessBuilder + Env" --> Core
    Core --> QNN
    Core --> MNN
    Core -- "dlopen RTLD_LOCAL" --> DiT
```

### 1.2 原生推理引擎能力矩阵（已核实）

| 后端 `--type` | 执行引擎 | 当前覆盖模型 | 硬件/架构要求 | 能力边界与特性 |
|---|---|---|---|---|
| `sd15cpu` | MNN CPU/OpenCL | 5 内置 + `.safetensors` 离线转换（可烘焙 LoRA） | 所有 arm64 | 128–512 动态尺寸、无限 token 分块；无 step 预览、无 UltraFix |
| `sd15npu` | QNN HTP + MNN CLIP | 5 内置 + `.zip` 导入 | 骁龙 HTP v68+ | 默认 512 + `.patch` 分辨率扩展、支持 VAE Tiling 与 UltraFix |
| `sdxl` | QNN HTP + 双 MNN CLIP | 4 内置（含 DMD2）+ `.zip` 导入 | 骁龙 8 Gen 3+（`SM8650+`） | 固定 1024 画布 + 宽高比裁切、支持 `--lowram` 与 UltraFix |
| `sdxlmnn` | MNN CPU/OpenCL | 仅自定义 `.zip` 导入 | 所有 arm64（大内存） | 固定 1024 画布、640px VAE tile、支持 `--lowram` 与 UltraFix |
| `anima` | 全 QNN HTP（双段 DiT + Wan2.1 VAE） | **原生已支持，但无内置下载入口** | 骁龙旗舰 NPU | 1024 画布、Qwen3+T5 双编码、FlowMatch、`--lowram` & `--anima_seq_dit`（12GB 省内存） |
| `zimage` | `libdit_engine.so` (Hexagon) | Z-Image Turbo (6B) | 骁龙 `SM8550+`（8550–8650 用 ConvRot INT4；8750+ 用 FP8） | RoPE 512–2048 自由尺寸、>1536² 自动 VAE Tiling |
| `klein` | `libdit_engine.so` (Hexagon) | FLUX.2 Klein 4B / 9B、FLUX.3 Image Klein | 同上 `SM8550+` | 原生多参考图编辑（`preset=flux2`）、自由尺寸 |
| `qwen21` | `libdit_engine.so` (Hexagon) | Qwen Image 2.1 / 2.1 Turbo | 同上 `SM8550+` | 原生 VLM 多图参考编辑（`preset=qwen`）、**原生 4 通道 RGBA 透明图输出** |
| `krea2turbo` | `libdit_engine.so` (Hexagon) | Krea 2 Turbo (12B) | 同上 `SM8550+` | FP4 MoE / ConvRot INT4、T2I / Img2Img / Inpaint |
| `--upscaler_mode` / `/upscale` | QNN `.bin` **或 MNN `.mnn`** | 2 内置 QNN 超分（Anime / Realistic） | QNN 芯片或任意 CPU/GPU（MNN） | 固定 4× 倍率 192px 分块；**C++ 已支持 `.mnn`，但 UI 尚未暴露导入** |

> **关键发现（C++ 能力缺口）**：`DitEngine.h`（ABI v5）仅接收单 `llm.gguf`（+ 可选 `llm_vision.gguf`），未暴露 `clip_l`/`clip_g`/`t5xxl` 与 `lora_model_dir`，因此 **FLUX.1 / Chroma / SD3.5** 与 **运行时动态 LoRA** 需在后续原生引擎阶段（Tier 2）升级 C++ 后开启；而 **Anima QNN、Z-Image / FLUX.2 Klein / Qwen / Krea 新变体与自定义 `.mnn`/`.bin` 超分模型**可依托现有原生二进制直接通过 Kotlin 层适配！

### 1.3 现有核心痛点诊断

1. **性能与稳定性隐患（高优先级）**：
   - **重组风暴**：`ModelRunScreen`（4,023 行单函数）与 `ModelListScreen`（3,969 行单函数）状态高度耦合；页内假路由设置在展开/收起时每帧触发整页重组；结果页与超分页空状态无限循环动画导致静止时 60–120fps 重组；所有缩放视图使用值参版 `.graphicsLayer()`。
   - **主线程内存分配与 OOM 风险**：`InpaintScreen` 手指每移动一像素都在主线程拷贝整张全分辨率 ARGB Bitmap（每秒 240–480 MB/s 临时分配）；`DrawScreen` 每帧全量软件重绘并反复创建 `BlurMaskFilter`；大图预览裸调 `BitmapFactory.decodeFile()` 无降采样，4K/5K 超分图易崩溃；未定制 Coil `ImageLoader` 内存上限。
   - **主线程同步 I/O 与数据安全 Bug**：`TempCleaner` 漏识别 `ANIMA`/`ZIMAGE`/`KLEIN`/`QWEN_IMAGE_2_1`/`KREA_2_TURBO` 标记，点击清理会**误删内部存储的自定义 DiT/Anima 模型**；`UpscaleScreen` 漏删 `.png` 临时图；多个对话框在组合期直接调用 `file.length()` 或主线程删文件。
2. **UI/UX 体验瓶颈**：
   - 历史、超分、设备互联、设置 4 大核心入口全藏在首页右上角三点溢出菜单；未启用已引入的 `material3-adaptive`，强制锁死竖屏。
   - `ModelRunScreen` 核心参数全藏在高级设置弹窗，无页内摘要条，滑块不支持手动输入；生图进度卡片没有页内停止按钮；模型下载/加载期间全屏阻塞遮罩锁死整个 App；本地导入图 UltraFix 仅能靠“长按超分图标”这种无提示隐藏手势触发。
   - 全局 `HistoryScreen` 与模型内历史割裂（不能复现参数/跳转模型/发起超分），存在重置不清除 `modelIds` 的 Bug 及大图预览漏删除按钮的遗漏。
   - `DrawScreen` 默认触控板模式上手门槛高且无 Redo；`InpaintScreen` 与 `DrawScreen` 图标表意混乱且不统一。
3. **模型生态与下载瓶颈**：
   - 模型清单完全硬编码在 `Model.kt`，无远程清单更新能力，也缺少 DiT 自定义导入与精度变体自选。
   - 不支持 HTTP `Range` 字节级断点续传、无下载队列与暂停/恢复、无 HF Token 认证。
   - **严重存储浪费**：DiT 模型间存在超过 **10 GB 的重复组件下载**（如 `Qwen Image 2.1` 与 `2.1 Turbo` 重复下载约 6.5GB 的 `Qwen3-VL-8B` + `mmproj` + `VAE`；`FLUX.3` 与 `Krea 2 Turbo` 重复下载 ~2.5GB 的 `Qwen3-VL-4B`；`FLUX.2 4B/9B` 与 `FLUX.3` 重复下载同一 `VAE`）。
4. **资产入口严重碎片化**：
   - Upscaler 在首页和设置中**完全没有管理入口**；Embedding 埋在 3 层设置深处；Tag 词表需先打开开关才展开导入按钮；LoRA 仅在 SD1.5 转换期存在且用完即删；没有全局存储空间可视化视图，也缺少参数/提示词预设管理。

---

## 2. 性能优先架构设计原则与预算

在手机有限 RAM（8GB / 12GB / 16GB）和存储空间下，所有升级必须满足以下可量化预算：

| 维度 | 目标基线 | 关键工程手段 |
|---|---|---|
| **JVM 堆与图片缓存** | Coil 内存缓存 <= 12% 可用堆；大图预览单张 <= 16–32 MB | 自定义 `ImageLoaderFactory`；缩略图按控件像素 `Size` 解码 + `RGB_565`；全屏预览按纹理上限安全降采样 |
| **交互帧率** | 列表滑动、设置切换、画板涂抹、双指缩放稳定无掉帧 | 拆分巨型 Screen 为 `ViewModel` + 不可变 State；动画/手势全走 lambda `graphicsLayer`；`InpaintScreen`/`DrawScreen` 双层增量绘制 |
| **主线程 I/O** | UI 线程零磁盘遍历/大文件读写 | 所有目录大小计算、模型扫描、词典/Embedding/日志读写迁至 `Dispatchers.IO` 并做结果缓存与事件驱动刷新 |
| **存储与流量效率** | 同家族多 DiT 模型共装节省 35%–50% 空间与流量 | 引入共享组件池 `shared_blobs/`（内部存储硬/软链接零空间复用；共享存储同机文件复用免重下）+ Range 字节级断点续传 |
| **后台与进程韧性** | 下载、搬迁、生图互不阻塞 UI 浏览 | 全屏阻塞层改为非阻塞顶部/底部状态条；保持 `ModelStorage.unlessMoving` 互斥锁；统一 `UpscaleScreen` 接入 `BackendService` |

---

## 3. 三大核心升级详细设计方案

### 3.1 模块 A：更加好用的 UI 与工作流重构

#### A1. 全新一级导航与响应式骨架
取消将核心入口塞入右上角溢出菜单的做法，改用基于 `material3-adaptive` 的响应式主框架（紧凑屏用 `NavigationBar`，展开屏/平板用 `NavigationRail`）：

```mermaid
flowchart LR
    Root["MainScaffold (Adaptive NavBar / NavRail)"]
    Root --> T1["模型 / 创作<br/>ModelsScreen"]
    Root --> T2["图库 / 历史<br/>GalleryScreen"]
    Root --> T3["资产中心<br/>AssetsScreen"]
    Root --> T4["工具与设置<br/>ToolsSettingsScreen"]

    T1 --> Run["ModelRunScreen<br/>(生成工作台)"]
    T2 -. "一键跳转模型并复现/编辑" .-> Run
    T2 --> Upscale["UpscaleScreen<br/>(独立超分 + 卷帘对比)"]
    T4 --> Upscale
    T4 --> Remote["RemoteScreen<br/>(局域网互联 + IP复制/二维码/历史主机)"]
    T3 --> ModelDetail["ModelAssetDetailScreen<br/>(单模型文件/缓存/Patch/参数管理)"]
```

#### A2. 模型列表页（`ModelsScreen`）升级
- **顶部快检栏**：关键词搜索 + 一级状态筛选芯片（`全部` / `已安装` / `可下载`）+ 架构过滤芯片（`DiT` / `SDXL` / `Anima` / `SD1.5` / `CPU`）。
- **继续上次创作快捷卡片**：置顶展示最近使用的已下载模型，一键直达运行页。
- **信息丰富的模型卡片**：
  - 精确区分架构与后端徽章（`DiT · FP8` / `DiT · INT4 ConvRot` / `Anima · NPU` / `SDXL · NPU` / `SDXL · MNN` / `SD1.5 · CPU`）。
  - 展示能力标签（原生编辑 / 透明通道 / 自由分辨率）与**真实磁盘占用**（未下载显示预估体积及共享复用预计节省量）。
  - 每张卡片提供显式 `MoreVert` 快捷菜单（置顶、查看资产详情、编辑默认参数、重命名、删除），同时保留长按批量管理。
  - **非阻塞下载反馈**：卡片内联波浪进度条 + 暂停/取消按钮，顶部可折叠下载胶囊条，不再锁死整个首页。

#### A3. 生图工作台（`ModelRunScreen`）解耦与体验升级
- **代码架构重构**：拆分为 `ModelRunViewModel`、`GenerationUiState`、`PromptWorkspaceTab`、`ResultWorkspaceTab`、`HistoryWorkspaceTab`、`CanvasEditorHost`。
- **核心参数一览条 + BottomSheet**：在提示词页直接展示当前参数芯片（尺寸/比例、步数、CFG、调度器、降噪、种子、批次），点选即弹出滑块 + 数字直输键盘；新增**提示词/参数预设快捷选择器**。
- **页内可控生成过程**：进度卡片内提供显式「停止生成」按钮、步耗时/预计剩余时间、可折叠实时预览图；模型加载期改为顶部状态条，允许用户同时编辑提示词或翻阅历史。
- **显性化高级功能**：
  - 结果页与历史大图统一操作条（带清晰图标 + 短标签/Tooltip）：`收藏` / `参数与复现` / `送入编辑` / `超分` / `UltraFix` / `保存` / `删除`。
  - 提供独立的「导入图片进行 UltraFix」显性入口（取代隐藏的长按手势），若当前条件不满足 UltraFix 则展示原因并提供「一键应用推荐设置」。
- **画板与超分交互统一**：
  - `DrawScreen` 默认使用**直触模式**（触控板模式移为可选开关），增加 **Redo 重做**、按抬笔分段撤销、标准语义图标与紧凑工具标签；滑块与取色器改用抬手异步落盘。
  - `InpaintScreen` 重构双层增量绘制消除卡顿，增加「清空蒙版 / 反选蒙版 / 重置视图」，色板入口加明显色环提示。
  - `UpscaleScreen` 统一走 `BackendService`（彻底移除私有裸 `ProcessBuilder` 进程），新增**左右拖拽卷帘对比模式**、一键重置缩放、直接将结果发往 UltraFix，并修复 `.png` 临时文件泄漏。
- **全局图库打通（`GalleryScreen`）**：补齐一键跳转到对应模型并复现参数 / 送入 img2img / 直接超分；修复重置筛选保留 `modelIds` 及高亮漏判；为多选底栏自动补充底部列表留白。

---

### 3.2 模块 B：新模型支持、声明式清单与下载引擎 v2

#### B1. 声明式混合模型清单（`ModelCatalog`）
1. **离线内置基线** `app/src/main/assets/model_catalog.json` + **可选远程订阅源（Remote Feed URL）**：
   - 将现有硬编码的 21 个生图模型 + 2 个超分模型迁移至标准 JSON Schema（`schemaVersion = 1`）。
   - 支持用户订阅维护者提供的远程清单（如本仓库 `catalog/models.json`，支持镜像加速）或添加自定义第三方 JSON 源，本地落盘缓存（`filesDir/catalog_cache/`）+ 严格校验合法性（仅放行本 App 原生引擎支持的 `backendType`、合法相对路径、无路径穿越）。
2. **Schema 核心字段设计**：
   ```json
   {
     "schemaVersion": 1,
     "updatedAt": "2026-12-13",
     "models": [
       {
         "id": "z_image_turbo",
         "name": "Z-Image Turbo",
         "family": "dit",
         "backendType": "zimage",
         "markerFile": "ZIMAGE",
         "minSocPartNumber": 8550,
         "defaultSize": 1024,
         "approximateBytes": 9448928051,
         "capabilities": ["freeResolution"],
         "defaults": { "steps": 8, "cfg": 1.0, "scheduler": "euler" },
         "variants": {
           "default": [
             { "role": "dit", "remote": "Kijai/.../z-image-turbo_fp8_scaled_e4m3fn_KJ.safetensors", "local": "dit.safetensors", "sharedKey": null }
           ],
           "convrot": [
             { "role": "dit", "remote": "JoaoZaokk/.../zimage_turbo_w4a4.safetensors", "local": "dit-convrot.safetensors", "sharedKey": null }
           ]
         },
         "sharedComponents": [
           { "role": "llm", "remote": "zhiyuanasad/z_image_turbo_adreno/resolve/main/llm.gguf", "local": "llm.gguf", "sharedKey": "llm_qwen3_4b_zimage_adreno" },
           { "role": "vae", "remote": "zhiyuanasad/z_image_turbo_adreno/resolve/main/vae.safetensors", "local": "vae.safetensors", "sharedKey": "vae_zimage_adreno" },
           { "role": "tokenizer", "remote": "Tongyi-MAI/Z-Image-Turbo/resolve/main/tokenizer/tokenizer.json", "local": "tokenizer.json", "sharedKey": "tok_zimage" }
         ]
       }
     ]
   }
   ```
3. **精度变体选择**：默认按芯片自动推荐（`SM8550–SM8650` 推荐 ConvRot INT4，`SM8750+` 推荐 FP8/GGUF），但允许高级用户在下载弹窗手动切换变体（例如 12GB 骁龙 8 Elite 选更轻的 ConvRot INT4 以防 OOM）。

#### B2. 下载引擎 v2（`ModelDownloadService`）
- **HTTP `Range` 字节级断点续传**：保留未完成的 `.part` 文件，续传时检测 `Accept-Ranges` 并发送 `Range: bytes=<existing>-`；处理 `206 Partial Content` 追加写入与 `416 Range Not Satisfiable` 边界；遇服务器不支持 Range 时安全回退全量下载。
- **有序下载队列**：内部维护持久化队列状态（排队中 / 下载中 / 已暂停 / 校验解压中 / 失败可重试），单活跃任务串行拉取以保护移动网络稳定性与 RAM 占用，实时计算平滑下载速度（EMA）与剩余时间（ETA）。
- **认证与网络增强**：支持可选 **HuggingFace Access Token**（存入私有加密/受保护偏好，仅发往 HF 或用户明确勾选的镜像域），支持自定义镜像源预设与连接重试（指数退避 3 次）。
- **可选 SHA-256 校验**：清单提供 `sha256` 时在落地完成后异步流式校验，损坏时提示一键重下该损坏分片而不必重下整包。

#### B3. 共享组件去重池（`SharedComponentStore`）
针对多个 DiT 模型重复下载同款 `llm.gguf` / `llm_vision.gguf` / `vae.safetensors` / `tokenizer.json` 的空间黑洞：
- **目录结构**：`<ModelStorage.root>/shared_blobs/<sharedKey>/<filename>` + 索引元数据 `shared_index.json`（记录 `sharedKey -> refModelIds[]`, `sizeBytes`, `sourceRemote`）。
- **透明映射策略（零 C++ 改动）**：
  - `Location.INTERNAL`（ext4/f2fs）：下载到 `shared_blobs/` 后，通过 `android.system.Os.link()`（硬链接，失败回退 `Os.symlink()`）映射到 `models/<modelId>/<localName>`；对 `libdit_engine.so` 完全透明，**重复组件零额外存储占用**。
  - `Location.DOWNLOADS`（FUSE 共享存储通常禁链接）：检测 `shared_blobs/` 或其他已装模型中是否存在相同组件，若存在则执行**本地直接拷贝复用**（省去数 GB 下载流量与等待时间），并在资产页提示切换至内部存储可启用零空间链接去重。
- **安全回收**：删除模型时更新引用计数，当某共享组件引用归零时提示/自动清理，或在资产页「共享组件」列表中统一查看与手动清理。
- **跨存储迁移适配**：同步扩展 `ModelStorage.MOVED_DIRS` 与 `MoveJournal` 兼容 `shared_blobs/` 与 `loras/`（跨挂载点搬迁时先迁共享池再重建目标侧链接/副本）。

#### B4. 新模型适配双阶段策略
- **Tier 1 — 零 C++ 改动即可接入（复用现有 `libstable_diffusion_core.so` & `libdit_engine.so`）**：
  1. **Anima QNN（2B 动漫特化）**：原生 `PipelineAnima` 及 `--lowram`/`--anima_seq_dit` 已完备，接入标准清单支持一键下载（待核验公开 QNN 权重源后入库）及 12GB RAM 自动提示开启分步加载。
  2. **DiT 现有引擎家族新变体**：在核验 HuggingFace 真实仓库与格式兼容性后，经由 `model_catalog.json` 扩展支持如 **Z-Image Base / De-Turbo**（复用 `zimage`）、**FLUX.2 Klein Base 4B/9B**（复用 `klein`）、**Qwen-Image-Edit / 社区量化变体**（复用 `qwen21`）等，自动复用共享 LLM/VAE。
  3. **自定义 DiT 组装与直下向导**：允许用户为自定义目录指定 `ditKind`（`zimage`/`klein`/`qwen21`/`krea2turbo`），按组件选取本地文件（或复用本机已有共享组件！）或粘贴 HuggingFace 路径直下，自动写入对应标记文件与 `config.json`。
  4. **自定义 4× 超分模型导入（`.mnn` & `.bin`）**：补齐 UI 层对 MNN CPU/OpenCL `.mnn` 与 QNN `.bin` 超分模型的导入与管理，释放原生 `/upscale` 早已有之的通用超分能力。
- **Tier 2 — 原生 C++ 引擎演进（需 Linux + QAIRT 2.51 + Hexagon SDK 6.7 + NDK r28/r29，建议建设 GitHub Actions 自动构建）**：
  1. `DitEngine` ABI 升级至 v6：扩展 `clip_l_path` / `clip_g_path` / `t5xxl_path`，解锁 **FLUX.1 (Schnell/Dev)**、**Chroma**、**SD 3.5**。
  2. 暴露 `lora_model_dir` 与请求级 LoRA 参数：实现 **DiT 运行时动态 LoRA**。
  3. 暴露 DiT 采样器、Guidance、以及 `dit_backend` CPU/OpenCL 回退开关，扩大非骁龙旗舰设备覆盖面。

---

### 3.3 模块 C：统一资产管理页面（`AssetsScreen`）

打造一级 Tab「资产」，整合此前分散在 5 个页面和 3 层弹窗中的所有端侧 AI 文件资产：

```mermaid
flowchart TD
    Assets["AssetsScreen (资产管理中心)"]
    Assets --> Header["存储概览仪表盘<br/>(总占用 / 可用空间 / 分类占比条 / 共享去重已节省)"]
    Header --> Quick["快捷操作栏<br/>一键清理 | 存储位置与搬迁 | 备份与恢复"]

    Assets --> Tabs["资产分类视图 (6 大模块)"]
    Tabs --> C1["1. 生成模型<br/>真实体积 / 架构 / 完整性 / 缓存 / Patch / 导入向导"]
    Tabs --> C2["2. 下载中心<br/>队列 / 暂停续传 / 速度ETA / 远程清单刷新"]
    Tabs --> C3["3. 超分模型<br/>内置 Anime&Realistic + 自定义 .mnn/.bin 导入"]
    Tabs --> C4["4. 扩展插件<br/>Embedding (维度识别/触发词) + 持久化 LoRA 库"]
    Tabs --> C5["5. 词表与预设<br/>Tag 补全/翻译 CSV 索引 + 提示词/参数预设库"]
    Tabs --> C6["6. 存储与缓存<br/>分项缓存清理 / 共享组件池详情 / 全量与轻量备份"]
```

- **性能保障设计**：
  - 引入单例 `AssetInventoryRepository`，维护 `StateFlow<AssetInventorySnapshot>`；所有磁盘遍历在 `Dispatchers.IO` 异步执行，页面切换直接消费内存快照，仅在文件变更事件（下载完成、删除、导入、清理、搬迁）或用户下拉刷新时增量重扫。
  - 引入持久化 `loras/` 目录（`<ModelStorage.root>/loras/`）：用户导入的 SD1.5 LoRA 不再在转换后被删除，可在多次自定义模型转换中复用，且在未来 Tier 2 动态 LoRA 上线后直接沿用。
  - 提示词/参数预设库存于 Room 数据库（`AppDatabase` 升级至 v4，新增 `generation_presets` 表，编写无损 `MIGRATION_3_4`），支持分类、收藏、剪贴板导入/导出，并在 `ModelRunScreen` 一键套用。

---

## 4. 分阶段项目更新计划（Roadmap）

每个阶段均要求做到**可编译、可测试、无回归、严格通过 `ktlintCheck` + `detekt` + 单元测试**。

| 阶段 | 名称 | 核心目标与交付物 | 预计主要改动范围 | 状态 |
|---|---|---|---|---|
| **Phase 0** | **止血修复、测试基建与性能优化底座** | 1. 启用独立包名 `io.github.spaceastra.neolocaldream` 与 Debug 签名安全回退<br>2. 修复 `TempCleaner` 误删 DiT/Anima 自定义模型的高危 Bug 与 `dit_references.json` 漏清<br>3. 修复 `UpscaleScreen` `.png` 泄漏、`clearPreferencesForModel` 漏删、`CustomModelDialog` 滚动与重复 LoRA Key 崩溃、全局历史筛选重置与高亮 Bug、预览缺删除按钮<br>4. 实现 `LocalDreamApplication` 自定义 Coil `ImageLoaderFactory`（内存预算限制 + `RGB_565`）与安全降采样大图解码器<br>5. 修复 `InpaintScreen` 每帧 Bitmap 拷贝风暴与 `DrawScreen` 重绘抖动、消除空状态与缩放动画重组风暴、清零同步主线程 I/O<br>6. 补齐核心单测（`TempCleaner`、`ImageUtilsSampleSize`、`HistoryFilter`、`ModelConfig`）并验证构建链路 | `app/build.gradle.kts`, `TempCleaner.kt`, `Preferences.kt`, `LocalDreamApplication.kt`, `InpaintScreen.kt`, `DrawScreen.kt`, `HistoryScreen.kt`, `HistoryFilterUI.kt`, `ZoomableImageOverlay.kt`, `ModelRunPages.kt`, `ModelRunScreen.kt`, `ModelListScreen.kt`, `UpscaleScreen.kt`, `CropImageScreen.kt`, `RemoteScreen.kt`, `UltrafixImportDialog.kt`, `PromptTagTextField.kt`, `test/` | `已完成 (feat/phase0-stability-perf)` |
| **Phase 1** | **新导航骨架与统一资产管理中心（MVP → 完整版）** | 1. 落地响应式一级导航（`Models` / `Gallery` / `Assets` / `Tools`，600dp 断点自动切换 `NavigationBar` / `NavigationRail`），将设置面板从 `ModelListScreen` 假路由拆出为独立路由 `SettingsScreen`（瘦身 1,565+ 行）<br>2. 建设 `AssetInventoryRepository`（`Dispatchers.IO` 异步扫描 + `StateFlow` 快照）与 `AssetsScreen` 顶部存储仪表盘<br>3. 上线六大资产模块：生成模型详情与文件/缓存管理、下载中心、超分模型统一管理（含自定义 `.mnn`/`.bin` 导入并打通 `ImageUtils`/`RemoteHostService`）、Embedding（含 safetensors 头部维度识别）与持久化 `loras/` 库（已打通自定义模型转换复用）、Tag 词表与 Room v4 预设库（`MIGRATION_3_4`）、分项缓存清理与增强备份<br>4. 清理死代码 `ui/theme/Color.kt`，补全四语种 `strings.xml`（535 条 Key 100% 对齐） | `MainActivity.kt`, `Navigation.kt`, `data/assets/*`, `data/db/*`, `data/PresetRepository.kt`, `data/Model.kt`, `data/ModelStorage.kt`, `ui/screens/assets/*`, `ui/screens/SettingsScreen.kt`, `ui/screens/ModelListScreen.kt`, `ui/screens/HistoryScreen.kt`, `res/values*/strings.xml` | `已完成 (feat/phase1-nav-asset-center)` |
| **Phase 2** | **声明式模型清单、下载引擎 v2 与新模型适配（Tier 1）** | 1. 建设 `ModelCatalog`（内置 `assets/model_catalog.json` 迁移原有 21 生图模型 + 2 超分模型 + 远程 HTTPS 清单订阅与严格 Schema/路径安全校验，缓存至 `filesDir/catalog_cache/`）<br>2. 升级 `ModelDownloadService`（拆分为 `ModelDownloadEngine` + `DownloadTransferHelpers` + `DownloadNotificationHelper`）：HTTP `Range` 字节级断点续传（206 追加 / 416 兜底 / 200 回退）、单活跃有序队列、暂停/恢复/重试/取消、EMA 网速与 ETA、可选 HuggingFace Bearer Token（仅限受信任 HTTPS 域）、流式 SHA-256 校验<br>3. 落地 `SharedComponentStore`（`<root>/shared_blobs/` + `shared_index.json` 引用计数去重池：内部存储 `Os.link` 硬链接→`Os.symlink`→拷贝回退，共享存储本地拷贝复用；`ModelStorage.MOVED_DIRS` / `MoveJournal` 兼容 `shared_blobs` 与 `loras`；删除/重命名模型同步回收与迁移引用；资产页展示去重节省空间）<br>4. 上架经 HuggingFace 树 API 实时核验并附真实 SHA-256 的 7 款 Tier 1 新模型（Anima QNN 3 款：`anima_base_v1_turbo` / `anima_novaanime_v3_turbo` / `anima_cyberrealistic_v3_turbo`；DiT Base 2 款：`flux2_klein_base_4b` / `flux2_klein_base_9b`；SDXL QNN 2 款：`illustrious_v17_dmd2` / `animagine_v4`）、下载弹窗支持精度变体切换与入队、新增 `CustomDitModelDialog` 自定义 DiT 组装向导（支持复用共享组件），四语种 `strings.xml` 572 Key 100% 对齐并补齐全部核心 JUnit 单测 | `assets/model_catalog.json`, `data/catalog/*`, `data/storage/SharedComponentStore.kt`, `service/ModelDownloadService.kt`, `service/ModelDownloadEngine.kt`, `service/DownloadTransferHelpers.kt`, `service/DownloadNotificationHelper.kt`, `ui/screens/CustomDitModelDialog.kt`, `ui/screens/ModelListScreen.kt`, `ui/screens/SettingsScreen.kt`, `ui/screens/assets/*`, `data/Model.kt`, `data/ModelStorage.kt`, `data/Preferences.kt`, `test/` | `已完成 (feat/phase2-catalog-download-v2)` |
| **Phase 3** | **生图工作台（`ModelRunScreen`）与视觉/交互全面焕新** | 1. ~~生图页参数摘要芯片条、数值直输、预设一键应用、页内停止生成/ETA、非阻塞加载、显性化 UltraFix 导入与引导~~（已交付 `3937510`/`184de74`）<br>2. ~~`UpscaleScreen` 接入 `BackendService` + 卷帘对比 + 重置缩放~~（已交付 `364086a`）；~~`DrawScreen` 默认直触/Redo/分段撤销 + `InpaintScreen` 清空/反选/重置视图~~（已交付 `a92855f`）；RemoteScreen 地址复制/主机记忆（已交付 `d044dca`），二维码未做<br>3. ~~全局图库一键跳转模型复现/编辑/超分~~（已交付 `de704f7`：超分经 `Screen.Upscale` 可选 `imagePath` 预载；复现/送入 img2img 经 `Screen.ModelRun` 可选 `action`/`historyId` 跳转，`applyReproducedParams` 统一应用字段）<br>4. ~~超分结果发往 UltraFix~~（已交付 `18b4b07`：UpscaleScreen 选择本地已安装 SDXL 模型 → 暂存 `filesDir/ultrafix_pending.png` → `action=ultrafix` 跳转；运行页仅 CFG≠1 自动置 1.0，其余阻断弹引导，满足窗口直接打开 UltraFix 确认框，否则落结果页提示先超分；仅本地模式）<br>5. ~~拆分首批：批次执行器与进度卡组件~~（已交付 `f22dac9`：抽出不可变 `GenerationBatchRequest` + 纯 `effectiveBatchCount`/`toServiceExtras` + 可注入的 `GenerationBatchRunner` + 轻量 `GenerationProgressCard`/`GenerationProgressUiState`，主函数 4,348 → 4,231 行）<br>6. ~~ModelListScreen 检索与安装状态筛选~~（已交付 `68d9f87`：`ModelListFilterState`/`filterModels`/`ModelListFilterStateHolder` + 搜索框/清除按钮/「全部/已安装/可下载」FilterChip + 空态无匹配与清除筛选）<br>7. ~~复现参数映射纯函数化~~（已交付 `72efa65`：`ReproduceParams.kt` 的 `ReproduceParameterUpdate` + `buildReproduceParameterUpdate`，`applyReproducedParams` 缩为写回 live controls，ModelRunScreen 4,231 → 4,202 行）<br>8. ~~提示词页加载/错误横幅组件化~~（已交付 `4564643`：`RunPageStatusBanners.kt` 的 `ModelLoadingBanner`/`GenerationErrorBanner`，主函数 4,202 → 4,140 行）<br>9. ~~生成门控与 UltraFix 窗口规则纯化~~（已交付 `275c1af`：`GenerationRules.kt` 的 `canStartGeneration`/`ultrafixTileSize`/`fitsUltrafixWindow`，全屏多处门控统一调用，主函数 4,140 → 4,149 行）<br>10. ~~剪贴板导入参数映射纯化~~（已交付 `fe25aec`：`ImportedParamsMapping.kt` 的 `ImportedParamsUpdate` + `buildImportedParamsUpdate`，导入对话框只写回控件，主函数 4,149 → 4,137 行）<br>11. ~~ModelListScreen 非阻塞下载~~（已交付 `819a82e`：移除下载期全屏 `BlockingProgressOverlay`，新增 `ModelDownloadStatusCard.kt` 内联进度卡——波浪进度/百分比/已下字节/下载中取消/解压中旋转指示，列表与检索筛选保持可交互）<br>12. ~~CropImageScreen 去反射~~（已交付 `1b74776`：新增 `ui/screens/crop/CropGeometry.kt` 纯几何函数并重写 `CropImageScreen` 为自绘裁剪——`ImageDecoder` 工作位图长边 ≤4096、Canvas 绘制、双指缩放 1–4×、平移夹紧盖住居中固定宽高比裁剪框、三分线/遮罩/重置缩放/缩放徽标，确认后按整数矩形裁剪回传 PNG base64+裁剪位图+`AndroidRect`；移除 cropify 依赖、catalog 条目、R8 keep 规则与反射代码，`CropGeometryTest` 8 用例）<br>13. ~~ModelListScreen 架构过滤芯片~~（已交付 `fef0b1b`：`ModelArchFilter` ALL/SD15/SDXL/ANIMA、`modelMatchesArchFilter`、`architectureFilterOptions`、`filteredForPage` 切页回退；多架构页显示 FilterChip，单架构页隐藏，`ModelListFilterTest` 7 用例）<br>14. ~~ModelListScreen 拆分~~（已交付 `e59c87b`：`ModelDownloadSession`（State/Event/纯 reducer/服务状态 holder）、`ModelSelectionStateHolder`、`ModelImportStateHolder` 三个状态容器 + `ModelListTopBar/Header/Cards/Dialogs/ConversionOverlay/ModelLogExport` 六个 UI 文件；主文件约 2,390 → 1,570 行；新增 21 个单测）<br>15. ~~ModelRunScreen 参数域迁移~~（已交付 `c33bfe3`：`GenerationParameterStateHolder.kt` 接管全部提示词页参数 + UltraFix 参数的不可变状态、初始解析、去抖持久化与写回；抽出 `PromptReferenceStrip.kt`、`UltrafixConfirmDialog.kt`；主文件 4,137 → 3,546 行；`GenerationParameterStateHolderTest` 22 用例）<br>16. ~~ModelListScreen 收尾拆分~~（已交付 `f2e55fb`：`ModelListActionsStateHolder.kt` + `ModelListPagerContent.kt` + `ModelListCustomDialogs.kt` + `ModelImportPipeline.kt` + `ModelListDialogHosts.kt` + `ModelListScreenEffects.kt`；主文件 1,570 → 364 行、主函数 588 → 283 行；新增 `ModelListActionsStateHolderTest`(7)、`ModelListPagerContentTest`(3)）<br>17. ~~ModelRunScreen 历史会话迁移~~（已交付 `713d8a3`：`HistorySessionStateHolder.kt`（不可变 State + 纯 reducer/能力门控 + 可注入 `HistorySessionStore` 的详情/批量保存删除编排）+ `HistoryDetailOverlay.kt` + `HistorySessionDialogs.kt`；主文件 3,546 → 3,383 行；新增 `HistorySessionStateHolderTest`(15)）<br>18. ~~其余巨型函数八路并行拆分~~（已交付 `70b06ed`–`dcd4a41`：ModelRun Pages/Support/ShareParams/ResultFlow、Settings、Draw、Inpaint、Upscale、Assets、ModelListCustomDialogs、Remote、HistoryFilter、PromptTag、BackendService；总新增 37 个测试类 305 用例）<br>19. ~~第二轮八路子代理 8 项大拆~~（已交付 `d499da3`–`c9d0e31`：ModelRun Cleanup 流程、`data/Model.kt`、`TagAutocompleteRepository`、`BackgroundGenerationService`、`AssetInventoryRepository`、`SharedComponentStore`、`AdvancedSettingsDialog`、`ParamShareDialogs`；新增 28 个测试类 223 用例）<br>20. ~~第三轮八路子代理 8 项大拆~~（已交付 `36a1dca`–`ad84193`：ModelRun 生成编排、GenerationParameterStateHolder、InpaintScreen、UpscaleScreen、ModelDownloadEngine、CustomDitModelDialog、ModelStorage、HistoryScreen；新增 21 个测试类 163 用例）<br>21. ~~第四轮子代理 6 项有效拆分~~（已交付 `65103e5`–`a3bb095`：RunGenerationCoordinator、ImageUtils、AssetModelsTab、ModelCatalogParser、ModelDownloadService、DrawScreen；新增 16 个测试类 99 用例；另 2 路因限流/配额未产出并被丢弃）<br>22. ~~主机端二维码 + 第五轮 4 项拆分~~（已交付 `9fee7c6` 主机端 `HostQrCodeDialog`/`encodeQrMatrix`/`hostQrPayload` + zxing 3.5.3 + 四语种 strings + `HostQrCodeTest` 4 用例；`9e70972` ModelRunScreen 对话框 Hosts（1,872 行，15 用例）；`9c795f0` SettingsHome*（SettingsScreen 25 行，18 用例）；`f0f9ab5` RunFlow 规则拆出（290 行，7 用例）；`77ec107` HistorySession 拆出（134 行，26 用例））<br>23. ~~第六轮子代理 5 项拆分~~（已交付 `b2ad14d`–`cb0bde3`：ModelRunScreen 1,432 行（RunBody 提示词页/媒体选择/结果保存）、BackendService 365 行（FlowController/Helpers）、CropImageScreen 196 行（CropSession/Editor）、AssetsScreen 144 行（AssetsHome）、RunPageSections 99 行（RunPageResult）；新增 10 个测试类 70 用例）<br>24. ~~第七轮子代理 6 项拆分~~（已交付 `d9c8146`–`70335e4`：ModelRunScreen 1,018 行（RunTailScreenHost 551/ShellStateHolder）、ModelListCards 73 行（CardParts）、ParameterQuickEditSheet 61 行（ParamSheet* 编辑器）、UpscalerDialog 214 行（Parts*）、RunBodyPromptPage 150 行（Sections*）、RemoteHostService 142 行（service/remotehost/*）；新增 9 个测试类 87 用例）<br>25. ~~第八轮子代理 4 项拆分~~（已交付 `5b963e1`–`ceb7c6d`：ModelRunScreen 680 行（RunCoreInputs/EffectsHost/SessionStateHolder）、RunTailScreenHost 165 行（RunTailSections* 10 文件）、ModelListScreen 221 行（ModelListHome*）、RunCleanupImageEditActions 213 行（RunCleanupActionParts*）；新增 5 个测试类 52 用例）<br>26. **待续**：ModelRunScreen 剩余 680 行中的主 Scaffold/面板装配接线与远程初始化迁入 StateHolder/ViewModel；ModelListScreen 入口按需迁为 AndroidX ViewModel；控制器端内嵌扫码未做（主机二维码可由系统/通用扫码工具读取）；真机冒烟（用户要求不用模拟器测试；含自绘裁剪触控/EXIF 旋转图、二维码弹窗、RunCore 效果、RunTail 分区、ModelListHome、清理动作等运行行为）；release R8 构建已含 zxing 但早于第六至八轮拆分，需时重跑；运行时冒烟未做 | `ui/screens/modelrun/*`, `ui/screens/models/*`, `data/*`, `service/*`, `utils/*`, `ui/components/{paramshare,prompttag}/*`, `ui/screens/{advancedsettings,settings,draw,remote,historyfilter,history,upscale,inpaint,customdit,crop,assets}/*`, `proguard-rules.pro` | `进行中（feat/phase3-workbench，第二十二轮已交付：第八轮 4 项拆分 + 主机端二维码 + 前七轮子代理有效拆分 + ModelListScreen 221 行 + 自绘裁剪 + 架构芯片 + 非阻塞下载）` |
| **Phase 4** | **原生 C++ 引擎与 CI 升级（Tier 2，可选独立线）** | 1. 搭建 GitHub Actions / Docker 构建流水线（QAIRT 2.51 + Hexagon SDK 6.7 + NDK r28/r29）自动化产出 `libstable_diffusion_core.so` 与 `libdit_engine.so`<br>2. 升级 `DitEngine` 至 ABI v6：支持多文本编码器（解锁 FLUX.1 / Chroma / SD 3.5）、DiT 运行时动态 LoRA、采样器/Guidance 自选与 CPU/OpenCL 回退<br>3. 扩展 `/upscale` 支持可选 PNG 无损透明输出与倍率配置 | `app/src/main/cpp/*`, `.github/workflows/*`, `data/Model.kt` | `远期规划` |

---

## 5. 环境与发布准备备忘

1. **SDK 37 对齐**：本机需安装 Android SDK Platform 37 以运行完整编译与测试任务。
2. **原生库注入策略**：在纯 Kotlin 阶段（Phase 0–3），建议在项目文档/脚本中提供一键从官方 `3.0.0-alpha.8` APK 提取 `jniLibs/`、`assets/qnnlibs/`、`assets/ditlibs/` 的辅助脚本，便于开发者直接产出可在真机完整推理的 APK，同时严守 `.gitignore` 不将大体积二进制提交至 Git 仓库。
3. **版本与包名演进**：已确立独立包名 `io.github.spaceastra.neolocaldream`（应用名 `Neo Local Dream`，首版 `3.1.0-alpha.1` / `versionCode = 75`），支持与原版 `Local Dream` 并存安装；共享存储 `Download/LocalDream` 可实现跨应用复用大模型。
