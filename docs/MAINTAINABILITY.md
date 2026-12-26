# 维护与开发指南（Maintainability Guide）

本文记录 N:Local Dream 构建、验证、原生负载注入、模型清单维护与依赖刷新约定。面向维护者的详细历史见 `Agent.md` / `Project.md`。

## 1. 工具链基线

| 项 | 版本 / 说明 |
|---|---|
| JDK | 17（本机 `C:\Tools\Java\jdk-17`） |
| Gradle | 9.6.0（`gradle/wrapper/gradle-wrapper.properties`） |
| AGP / Kotlin | 9.5.3 / 2.3.21（Kotlin Compose 编译器插件跟随 Kotlin） |
| Android SDK | `compileSdk = 37` + `compileSdkMinor = 1`（Android 37.1 平台包），`targetSdk = 37`，`minSdk = 28`，仅 `arm64-v8a`；本机已通过 sdkmanager 安装 `platforms/android-37.1` |
| Compose | BOM `2026.12.00`，Material3 `1.5.0` 稳定版，Navigation Compose `2.10.2` |
| Lifecycle / Activity / Core | `2.11.1` / `1.13.1` / `1.20.0` |
| CameraX / ZXing | `1.7.0` / `3.6.0` |
| OkHttp / DataStore / Coil / Room / Paging | `5.5.1` / `1.3.0` / `2.7.0` / `2.8.5` / `3.5.3` |
| 静态检查 | ktlint Gradle 插件 14.2.0（引擎 1.8.0）、detekt 1.23.8（`maxIssues = 0`） |

所有依赖版本集中在 `gradle/libs.versions.toml`，不要分散硬编码到模块脚本。升级依赖后至少跑第 2 节的全量验证。**Compose BOM 2026.12.00 要求 compileSdk 37.1 与新版 R8**：AGP 9.1.1 的 D8 在 dexing 新版 Compose 生成的类时会抛 `IllegalArgumentException`，因此同步升级到 AGP 9.5.3 + Gradle 9.6.0 + `compileSdkMinor = 1`。Material3 1.5.0 将 `ExposedDropdownMenu` 改为需要显式导入的扩展函数（见 `DownloadSourceSection.kt`）；新版本 Compose 对 `Slider`、`VisualTransformation`、`ListItem` 旧重载给出弃用警告，后续可分批迁移到 `SliderState`、`OutputTransformation`、新 `ListItem` 签名，目前行为不受影响。

## 2. 本地验证命令

```powershell
$env:JAVA_HOME = 'C:\Tools\Java\jdk-17'
.\gradlew.bat ktlintFormat
.\gradlew.bat ktlintCheck detekt testBasicDebugUnitTest testFilterDebugUnitTest assembleBasicDebug assembleFilterDebug --console=plain
# 发布前强制复跑所有任务
.\gradlew.bat --rerun-tasks ktlintCheck detekt testBasicDebugUnitTest testFilterDebugUnitTest assembleBasicDebug assembleFilterDebug --console=plain
```

- JVM 单测覆盖双变体（basic / filter）；XML 报告在 `app/build/test-results/`，detekt 在 `app/build/reports/detekt/`。
- CI 工作流模板（`ci/android-ci.yml`；因当前 OAuth 凭据缺少 `workflow` scope 未放入 `.github/workflows/`，需维护者用具备权限的凭据复制为 `.github/workflows/android-ci.yml` 后启用）在 Ubuntu + JDK 17 上运行相同检查，但**不包含原生推理负载**（仅源码/单测/debug 编译验证）；完整 release APK 需在本机注入负载后构建。
- 发布签名：仓库根 `keystore.properties` 与 `.signing/` 被 `.gitignore` 忽略，`assembleBasicRelease assembleFilterRelease` 自动读取；模板见 `keystore.properties.example`。不要把密钥或口令提交到仓库。

## 3. 原生推理负载（ignored，不入库）

C++ 原生层不在 Gradle 中编译；自 v3.2.1 起，APK 使用 **yukkuri-Dev/local-dream 的 DiT 修复测试版 `v3.0.0-alpha.9-anima-dit-test19`** 中的预编译核心与 DiT 引擎（ABI v6 成对替换，带内存预算/图分段/INT4 ConvRot 结果修复等更新；安全过滤器模型仍取上游 alpha.8 filter）：

- `app/src/main/jniLibs/arm64-v8a/libstable_diffusion_core.so`（12,002,416 字节，SHA-256 `9441284ffadbd0fd56edd4192c5bcb918aa9d1bd4adf279c6251e9ad13b12e1a`）
- `app/src/main/jniLibs/arm64-v8a/libdit_engine.so`（55,982,888 字节，SHA-256 `a72770a0307e4deb7c823df52f131eedc650c8be93d62cc5d2700a5b9e3ea8b9`）
- `app/src/main/assets/qnnlibs/`（23 个 QNN 2.51.0.260929 文件，含 V81/V85 Skel/Stub）
- `app/src/main/assets/ditlibs/`（5 个更新后的 Hexagon skel：v73/v75/v79/v81/v85；v73 1,197,640 / v75 1,003,080 / v79 1,023,624 / v81 1,019,592 / v85 1,019,592 字节）
- `app/src/main/assets/licenses/qnn-2.51.0.260929/`（4 个许可/NOTICE 文件）
- `app/src/main/assets/safety_checker.mnn`（11,919,816 字节，来自上游 `xororz/local-dream` `v3.0.0-alpha.8` filter APK）

`BackendStartPlanner` 会为 DiT 进程设置 `LOCALDREAM_FAST_KERNELS=1`（与新引擎默认一致）并通过 `--lib_dir` 指向 nativeLibraryDir、`--qnn_lib_dir` 指向运行时目录。由于 ABI 从 v5 升到 v6，核心与引擎必须成对取自同一个发布包，不能混用旧 alpha.8 的某一个 `.so`。

一键重建（校验固定归档的 SHA-256 后解压，已有完整归档会跳过下载）：

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/fetch-native-payload.ps1
# 或 PowerShell 7+
pwsh -File scripts/fetch-native-payload.ps1 -ForceDownload
```

脚本固定使用 yukkuri-Dev `v3.0.0-alpha.9-anima-dit-test19` 的 `LocalDream_armv8a_3.0.0-alpha.9.apk`（106,370,805 字节，SHA-256 `cb6aae1c6e6d4e0f227347ae9eb72b6878bc99ef6c8afe3691f9c13c1d6e772a`）提供原生负载，并保留上游 `v3.0.0-alpha.8_with_filter.apk`（116,896,756 字节，SHA-256 `3162092fd6d84085fd87e5186a9c55173c1938942fa3a39727aaa9c90f2a443e`）仅用于 `safety_checker.mnn`；两者都通过并行 Range 分块下载（最多 8 轮补片）并逐个核对解压长度。写入的目录全部被 `.gitignore` 忽略。QNN/引擎二进制与许可文件版权归 Qualcomm/上游各权利人，仅供本地合规构建；换机器或清理 `build/` 后重新运行脚本即可，不要把任何 `.so` / `.mnn` 提交进 git。升级该负载时需同时核对新引擎所需的 Kotlin 启动参数/环境变量与 ABI。

## 4. 模型库清单维护

内置基线：`app/src/main/assets/model_catalog.json`（`schemaVersion = 1`，当前 `catalogId = neo-local-dream-builtin`，`updatedAt = 2026-12-25`，**40 个生图模型 + 2 个超分模型**）。

- 字段由 `data/catalog/ModelCatalogParser` 严格校验：`backendType` 白名单、ID 合法、`fileUri` 必须是 HuggingFace 相对路径（无 scheme、无 `..`、占位符仅 `{chipset}`）、`sha256` 必须为 64 位十六进制。
- `fileUri` 相对于设置里的下载源（HuggingFace 官方 / hf-mirror / 自定义）拼接；`{chipset}` 由 `SocRules.chipsetSuffix(DeviceSoc.current())` 展开（`8gen1` / `8gen2` / `min`）。
- 新增模型必须先在真实仓库核验文件存在与真实 SHA-256。上游 `xororz/{sd-qnn,sdxl-qnn,anima-qnn}` 的 HuggingFace Tree API 会为 LFS 文件返回 `lfs.oid`（即文件 SHA-256）和 `size`：

```powershell
curl.exe -s "https://huggingface.co/api/models/xororz/sdxl-qnn/tree/main?recursive=true&expand=true"
```

- 单文件定长包（SDXL/Anima 的 `..._8gen3.zip`）把真实 `lfs.oid` 写入 `sha256`，下载器会在完成后校验；带 `{chipset}` 的 SD1.5 包每个芯片档是不同文件，不写顶层 `sha256`。
- 新条目需要在四个 `values*/strings.xml` 里同时添加 `<id>_description` 文案，`ModelCatalogParserTest` 会检查新条目的 `descriptionResKey`、SOC 门、尺寸、固定哈希长度与总数。
- 如需在线增量更新，可在设置「远程模型清单订阅」填入 HTTPS JSON（schema 同内置；合并规则：同 ID 覆盖基线、新 ID 追加），不要求重新发版。
- 2026-12-25 新增 12 个已在 HuggingFace Tree API 核验的选项：
  - SD1.5 NPU（`{chipset}`）：DreamShaper V8、MajicMix Realistic V7、MeinaMix V12、Realistic Vision Hyper、NAI Anime V2、DarkSushi V4。
  - SDXL NPU（固定 `8gen3` + SHA-256）：RealVisXL V5 DMD2、Juggernaut DMD2、NovaAnime v19 DMD2。
  - Anima QNN（固定 `8gen3` + SHA-256）：WAI Anima v1 Turbo、Animayume v1 Turbo、SAM Anima Realistic v2.3 Turbo。

## 5. 发布检查清单

1. 更新 `app/build.gradle.kts` 的 `versionCode` / `versionName`（单调递增）。
2. 运行 `scripts/fetch-native-payload.ps1` 确保固定版本的原生负载存在（DiT 修复负载来自 yukkuri-Dev test19，ABI v6 成对核心/引擎；仅在测试过的芯片上由上游 fork 验证，其他 SoC 需真机冒烟）。
3. 全量强制验证通过，记录套件/用例数与耗时。
4. `assembleBasicRelease assembleFilterRelease`，用 `apksigner verify --verbose --print-certs` 与 `aapt2 dump badging` 核对 v3 签名、版本号、包名与 `arm64-v8a`，并解包确认 `libdit_engine.so`、`libstable_diffusion_core.so`、`assets/qnnlibs/`、`assets/ditlibs/`、`safety_checker.mnn` 均在。
5. 生成 `SHA256SUMS.txt`，推送 tag 与 GitHub Release，记录到 `Agent.md` / `Project.md`。

> 本仓库按所有者要求不使用模拟器/真机自动探测；每次发布都应在说明里如实写明哪些只是编译/单测/包内容验证，哪些尚未在真机运行验证。
