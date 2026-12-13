# Agent.md — Neo-Local-Dream 工程协作与开发规范

本文件面向参与 `Neo-local-dream`（基于 `xororz/local-dream` `3.0.0-alpha.8` 的维护与演进分支）开发的所有 AI Agent 与人类开发者。在修改任何代码前，请先阅读本手册及 [Project.md](./Project.md)。

---

## 1. 项目概况与运行模型

- **仓库定位**：Android 端侧 AI 图像生成应用，支持 Snapdragon NPU（Qualcomm QNN HTP & Hexagon `ggml-hexagon`）、CPU/GPU（MNN / OpenCL）推理与局域网远程协同。
- **核心架构**：
  - **Android UI & 服务层（Kotlin + Jetpack Compose + Material 3 Expressive）**：位于 `app/src/main/java/io/github/xororz/localdream/`。
  - **原生推理后端（C++ 独立子进程）**：位于 `app/src/main/cpp/`，编译为 `libstable_diffusion_core.so`（实际为独立 ARM64 ELF 可执行文件，通过 `ProcessBuilder` 启动）与按需 `dlopen` 的 `libdit_engine.so`（基于 `happyyzy/stable-diffusion.cpp`）。两者通过本地 HTTP + SSE（端口 `8081`）通信。
- **技术栈基线**：
  - `applicationId = "io.github.spaceastra.neolocaldream"`（可与原版 `io.github.xororz.localdream` 并存安装；代码 `namespace` 保持 `io.github.xororz.localdream` 以避免破坏性全量改包），应用名 `Neo Local Dream`，当前版本 `3.1.0-alpha.1` (`versionCode = 75`)
  - AGP `9.1.1` / Gradle `9.3.1` / Kotlin `2.3.21` / Compose BOM `2025.10.01` / Material3 `1.5.0-alpha20`
  - Room `2.8.4` + KSP `2.3.8` / Paging `3.3.6` / OkHttp `4.12.0` / Coil `2.4.0`
  - `minSdk = 28`、`compileSdk = 37`、`targetSdk = 37`、仅支持 `arm64-v8a`
  - Product Flavors：`basic`（GitHub 版，声明 `MANAGE_EXTERNAL_STORAGE`）与 `filter`（内置 `safety_checker.mnn`，不声明全盘存储权限）

---

## 2. 关键路径速查

| 模块 | 路径 | 说明 |
|---|---|---|
| 应用入口与导航 | `app/src/main/java/io/github/xororz/localdream/MainActivity.kt`<br>`navigation/Navigation.kt` | Edge-to-Edge、历史迁移门控、NavHost 路由 |
| 模型与配置 | `data/Model.kt`, `data/ModelConfig.kt`, `data/DitEngine.kt`, `data/DitResolution.kt`, `data/GenerationDefaults.kt` | 模型定义、芯片兼容判定、ConvRot 分流、默认参数合并 |
| 存储与迁移 | `data/ModelStorage.kt`, `service/ModelMoveService.kt`, `utils/TempCleaner.kt` | 双根路径（`INTERNAL` / `Download/LocalDream`）、崩溃可恢复原子搬迁 |
| 下载服务 | `service/ModelDownloadService.kt`, `utils/Http.kt` | 前台下载服务（单文件 ZIP / Upscaler / 多文件 DiT） |
| 推理与远程服务 | `service/BackendService.kt`, `service/BackgroundGenerationService.kt`, `service/RemoteHostService.kt`, `remote/*` | 子进程期望态调谐、SSE 生成流、8808 控制面 + 8081 数据面 |
| 历史数据库与备份 | `data/db/*`, `data/HistoryManager.kt`, `data/HistoryFilter.kt`, `data/HistoryBackup.kt` | Room v3、RawQuery 动态筛选、Paging 3、ZIP 备份恢复 |
| 界面与组件 | `ui/screens/*`, `ui/components/*`, `ui/theme/*` | 模型列表、生图工作台、历史、超分、涂鸦、局部重绘、资产中心（规划） |
| C++ 原生核心 | `app/src/main/cpp/src/*`, `app/src/main/cpp/dit/*`, `app/src/main/cpp/include/DitEngine.h` | QNN/MNN/Anima/DiT 推理管线与 ABI v5 桥接 |
| 代码检查配置 | `app/detekt.yml`, `.editorconfig`, `app/build.gradle.kts` | ktlint `1.8.0` + Detekt `1.23.7`（`NoUnusedImports` 自动修正） |

---

## 3. 必须遵守的架构红线（Hard Rules）

### 3.1 性能与内存红线（RAM 是端侧推理的生命线）
端侧 DiT / SDXL 推理子进程会占用数 GB 至 10+ GB 物理内存，JVM 堆每浪费几十 MB 都可能触发系统 LMKD 强杀推理进程。所有 UI 与数据变更必须遵守：
1. **严禁主线程同步 I/O**：文件扫描、`file.length()`、`walkTopDown()`、`SharedPreferences` 频繁写入、流解码、`NetworkInterface` 遍历必须放到 `Dispatchers.IO`；不得在 `@Composable` 组合阶段直接读磁盘。
2. **严禁高频状态在组合期读取**：
   - 缩放/平移/呼吸动画/抽屉位移动画**必须**使用 lambda 重载 `.graphicsLayer { ... }` 或 `.offset { ... }`，禁止值参重载 `.graphicsLayer(scaleX = state.value)`。
   - 禁止在顶层巨型 Composable 中直接读取 `Animatable.value` 或 `collapsedFraction` 引发整屏重组。
3. **严禁触控每帧拷贝全分辨率 Bitmap**：
   - 涂鸦/局部重绘（`InpaintScreen`、`DrawScreen`）必须采用“已提交底层缓存 + 当前活动路径实时叠加”的双层架构，不得在指针移动事件中执行 `bitmap.copy()` 或重建 `BlurMaskFilter` / `PorterDuffXfermode`。
4. **严格约束图片解码与 Coil 缓存**：
   - 显示历史大图或超分图（最高可达 4K–8K）前必须做尺寸降采样（不超过安全展示上限及硬件纹理上限），禁止裸调 `BitmapFactory.decodeFile()` 直接送入 Compose Canvas 触发 `RecordingCanvas: trying to draw too large bitmap` 或 OOM。
   - Coil 内存缓存比例必须保持保守（建议 <= 12% 可用堆），列表项与缩略图必须指定目标尺寸与 `ContentScale.Crop` 并 `remember` `ImageRequest`；非透明缩略图优先使用 `RGB_565`。
5. **保持状态容器与 ViewModel 边界**：
   - 新增或重构页面禁止继续向 `ModelRunScreen`（当前 4,023 行）或 `ModelListScreen`（当前 3,969 行）堆砌代码；必须拆分为独立 `ViewModel` / `StateHolder` + 不可变 `@Immutable` UI State + 无状态子 Composable。
   - Paging 3 流必须通过 `cachedIn(viewModelScope)` 托管；多选集合必须用不可变 `Set<Long>`（$O(1)$ 查找）而非 `SnapshotStateList`。

### 3.2 原生二进制与 C++ 边界红线
1. **`app/build.gradle.kts` 不包含 `externalNativeBuild`**：Gradle 打包不会编译 C++。原生二进制（`libstable_diffusion_core.so`、`libdit_engine.so`、`assets/qnnlibs/*`、`assets/ditlibs/*`）被 `.gitignore` 忽略且未提交到仓库。
2. **明确区分“纯 Kotlin 能力”与“需改 C++ 能力”**：
   - **纯 Kotlin 可实现**：UI/导航/资产页、声明式模型清单与远程源、Range 断点续传与队列下载、共享组件去重、自定义 DiT / 自定义 `.mnn`/`.bin` 超分模型导入、Anima 及现有 DiT 家族（`zimage`/`klein`/`qwen21`/`krea2turbo`）新权重变体适配。
   - **必须改动并重编 C++**：接入多文本编码器新架构（FLUX.1 / Chroma / SD3.5）、DiT 运行时动态 LoRA、开放 DiT 自定义采样器/Guidance/CPU 回退、修改 HTTP 端点或 JSON 协议。
   - 严禁在 Kotlin 层向 C++ 发送后端未解析的假参数或指向不存在的 `--type` 枚举值。
3. **ABI 版本强一致**：若修改 `app/src/main/cpp/include/DitEngine.h`，必须同步递增 `DIT_ENGINE_ABI_VERSION` 并同时重编 `libstable_diffusion_core.so` 与 `libdit_engine.so`。
4. **保持 SDK 37 + `android.hardware.npu` 声明**：切勿随意降级 `targetSdk = 37` 或移除 `AndroidManifest.xml` 中的 `<uses-feature android:name="android.hardware.npu" android:required="false" />`，否则 Snapdragon 8 Elite Gen 6（SM8975 / HTP v85）会触发 FastRPC `error: 3`。

### 3.3 存储、目录与数据安全红线
1. **统一通过 `ModelStorage` 获取模型域路径**：所有模型、共享组件、Embedding、LoRA、临时下载路径必须基于 `ModelStorage.root(context)` 派生，严禁硬编码 `context.filesDir` 拼接 `models/`。
2. **保持兄弟目录契约**：`models/` 与 `embeddings/` 必须位于同一父目录下（原生后端从 `--model_dir` 向上两级定位 `embeddings/`）。
3. **兼顾大小写不敏感存储与跨挂载点**：
   - `Location.DOWNLOADS`（`Download/LocalDream`）位于共享存储，文件系统忽略大小写（`ModelStorage.ignoresCase(context) == true`）且通常不支持 POSIX 硬链接/软链接；所有去重/链接逻辑必须提供面向共享存储的安全降级路径。
   - `temp_downloads/` 必须与 `models/` 位于同一挂载点以保证 `renameTo()` 原子提交。
   - 任何涉及 `models/` 的读写必须遵守 `ModelStorage.unlessMoving` / `isBusy()` 并发互斥门控。
4. **模型识别标记保持全局同步**：新增或修改任何模型目录标记（如 `ZIMAGE`/`KLEIN`/`QWEN_IMAGE_2_1`/`KREA_2_TURBO`/`ANIMA`/`SDXL`/`finished`/`npucustom`）时，必须同步更新：
   - `ModelRepository.scanCustomModels()`
   - `TempCleaner.isRecognizedModelEntry()`（**防止误删自定义模型！**）
   - 资产扫描器与 `Model.isDitPackageDownloaded()` / 完整性校验器
5. **Room 数据库严禁破坏性迁移**：`AppDatabase` 禁用 `fallbackToDestructiveMigration()`；每次表结构变更必须递增版本号并编写可测试的 `Migration(old, new)`（同时兼容 Android 9 / SQLite < 3.35 限制）。
6. **尊重 Flavor 差异**：涉及 `MANAGE_EXTERNAL_STORAGE` 的功能仅在 `ModelStorage.isPublicStorageAvailable(context)` 为真时开放，不得污染 `filter` Flavor 的权限清单。

---

## 4. 已知历史缺陷清单（优先修复 / 严禁复发）

改动相关文件时请重点核对以下已确认的问题（详见 `Project.md` Phase 0）：
1. **`TempCleaner` 高危误删**：`TempCleaner.isRecognizedModelEntry()` 仅识别 `finished`/`npucustom`/`SDXL`，漏掉 `ANIMA`/`ZIMAGE`/`KLEIN`/`QWEN_IMAGE_2_1`/`KREA_2_TURBO`，会误删内部存储中的自定义 DiT/Anima 模型；另漏清 `dit_references.json`。
2. **`InpaintScreen` 卡顿与内存抖动**：触控移动每帧全图 `Bitmap.copy()`。
3. **`UpscaleScreen` 泄漏与绕过服务**：清理临时缓存漏删 `.png`；绕过 `BackendService` 自管裸 `ProcessBuilder` 进程与裸线程。
4. **全局历史页交互 Bug**：`HistoryFilterSheet` 重置不清除 `modelIds`；`hasAdvancedFilters()` 漏判 `modelIds`；`ModelRunScreen` 历史大图预览缺少删除按钮；多选底栏遮挡最后一行。
5. **其他边界缺陷**：`GenerationPreferences.clearPreferencesForModel()` 漏删 `ultrafix_quality_denoise`；`CustomModelDialog` 缺少 `verticalScroll` 且允许重复选同一 LoRA 引发 Compose `key` 崩溃；`CropImageScreen` 反射读取 `cropify` 私有字段在 Release R8 混淆下有崩溃风险；多处 UI 文案硬编码未走 `strings.xml`（四语种 `en`/`zh`/`ja`/`ko` 必须保持 100% Key 对齐）。

---

## 5. 开发、检查与构建工作流

### 5.1 本机环境检查（Windows PowerShell 5.1）
- 当前已探测本机工具链：JDK `17`（`C:\Tools\Java\jdk-17`）、Android SDK（`C:\Tools\Android\Sdk`，当前含 `platforms/android-35`、`build-tools 34/35`、`ndk 27.2.12479018`）。
- **构建前置缺口提醒**：
  1. 项目 `compileSdk = 37` / `targetSdk = 37`，本地运行 Gradle 编译前需通过 Android SDK Manager 安装 `platforms;android-37`（及对应新版 `build-tools`）。
  2. 若要构建可真机推理的 APK，需将预编译原生二进制放置到：
     - `app/src/main/jniLibs/arm64-v8a/libstable_diffusion_core.so`
     - `app/src/main/jniLibs/arm64-v8a/libdit_engine.so`
     - `app/src/main/assets/qnnlibs/*.so`
     - `app/src/main/assets/ditlibs/libggml-htp-v{73,75,79,81,85}.so`
     （可从对应 `3.0.0-alpha.8` 官方 Release APK 解压提取，或在 Linux + QAIRT 2.51 + Hexagon SDK 6.7 + NDK r28/r29 环境下执行 `app/src/main/cpp/build.sh` 与 `dit/build.sh` 编译。）

### 5.2 每次改动后的必跑验证命令
在具备对应 Android SDK Platform 后，任何 Kotlin 代码提交前必须保证以下任务全绿：
```powershell
# 1. Kotlin 代码格式检查（ktlint 1.8.0）
.\gradlew.bat ktlintCheck

# 2. 静态分析与未使用 import 检查（Detekt maxIssues = 0）
.\gradlew.bat detekt

# 3. 本地 JVM 单元测试（basic 与 filter 变体）
.\gradlew.bat testBasicDebugUnitTest testFilterDebugUnitTest

# 4. 校验可编译性（basicDebug / filterDebug）
.\gradlew.bat assembleBasicDebug assembleFilterDebug
```
> 若遇到格式问题，可先运行 `.\gradlew.bat ktlintFormat` 与 Detekt autoCorrect，再复跑检查。

### 5.3 编码与测试约定
- **多语言同步**：任何新增用户可见文本必须同时写入 `values/strings.xml`、`values-zh/strings.xml`、`values-ja/strings.xml`、`values-ko/strings.xml`，禁止在 Kotlin 代码中硬编码业务文案或 Toast。
- **单测补齐要求**：每新增核心逻辑模块（`ModelCatalog` 解析与校验、共享组件去重、Range 下载与队列、资产空间扫描、`HistoryFilter`、Preset 序列化、Room Migration）必须配套编写 JUnit 4 单元测试放于 `app/src/test/`。
- **外部模型 URL 核实原则**：写入 `model_catalog.json` 或代码中的任何模型下载地址，**必须经过真实仓库核验确认文件存在且与原生后端格式匹配**，严禁猜测或虚构 HuggingFace 路径。

---

## 6. 分支与提交协作约定

- 建议采用特性分支开发（如 `feat/phase0-stability`、`feat/asset-center`、`feat/model-catalog-v2`、`feat/ui-refresh`），单次 PR / Commit 聚焦一个阶段内的单一目标。
- Commit 信息沿用 Conventional Commits：`feat:`、`fix:`、`perf:`、`refactor:`、`docs:`、`test:`、`chore:`。
- 每次阶段完成时同步更新 [Project.md](./Project.md) 中的进度状态表，保持文档与代码真实状态一致。
