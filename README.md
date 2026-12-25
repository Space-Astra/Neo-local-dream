<div align="center">

# N:Local Dream <img src="./assets/icon.png" width="32" alt="N:Local Dream">

**Android Stable Diffusion with Snapdragon NPU acceleration**  
_Also supports CPU/GPU inference_

**N:Local Dream** is the maintained fork of Local Dream by [Space-Astra](https://github.com/Space-Astra), with the Phase 3 workbench refactor, UltraFix / upscaler / gallery hand-off improvements, and host QR + built-in controller QR scanner.

<img src="./assets/demo1.jpg" alt="App Demo" width="800">

</div>

## 下载与项目地址 / Project & Downloads

- **项目地址（本维护分支）**: https://github.com/Space-Astra/Neo-local-dream
- **应用下载（GitHub Releases）**: https://github.com/Space-Astra/Neo-local-dream/releases
- **魔搭社区（ModelScope）相关模型下载**:
  - Stable Diffusion 1.5: https://modelscope.cn/models/AI-ModelScope/stable-diffusion-v1-5
  - Stable Diffusion XL: https://modelscope.cn/models/AI-ModelScope/stable-diffusion-xl-base-1.0
  - Real-ESRGAN: https://modelscope.cn/models/AI-ModelScope/Real-ESRGAN
- **上游项目 / Original upstream**: https://github.com/xororz/local-dream
- **上游文档 / Guide**: https://ld.chino.icu

安装包为 `arm64-v8a`（Android 9+），由本项目的正式 release 签名密钥签名（`.signing/release-signing.jks`，RSA 3072，APK Signature Scheme v3；`./gradlew assembleBasicRelease assembleFilterRelease` 会自动读取不入库的 `keystore.properties`，密钥与口令均不入库，字段模板见 `keystore.properties.example`）。这是本维护分支自己的正式 Android 发布签名，**不是** Google Play 或上游官方签名；与上游官方版签名不同，如已安装其他签名版本请先卸载并备份数据。当前版本没有在真机上做运行时冒烟，安装前请自行评估。

## About this Repo

This project is **now open sourced and completely free**. Hope you enjoy it!

If you like it, please consider [sponsor](#-support-this-project) this project.

> [!NOTE]
> Currently focused on SD1.5 and SDXL models. SD2.1 is no longer maintained due to poor quality and limited popularity.
>
> **NPU support:**
>
> - SD1.5 models are supported on Snapdragon NPUs with Hexagon V68 architecture or newer.
> - SDXL models are supported on Snapdragon 8 Gen 3 and newer devices.
>
> CPU/GPU inference supports SD1.5 and imported SDXL MNN packages. Large SDXL
> models require substantially more memory than SD1.5.
>
> You can join our [telegram group](https://t.me/local_dream) for discussion or help with testing.

## 模型库与近期更新 / Model Library & What's New

- **内置模型库扩充到 40 个生图模型 + 2 个超分模型**，新增 12 个已在 HuggingFace 仓库核验的下载选项（v3.2.0）：
  - **SD1.5 NPU（按 `{chipset}` 自动选择 `8gen1` / `8gen2` / `min` 包）**：DreamShaper V8、MajicMix Realistic V7、MeinaMix V12、Realistic Vision Hyper、NAI Anime V2、DarkSushi V4。
  - **SDXL NPU（骁龙 8 Gen 3+，写入真实 SHA-256）**：RealVisXL V5 DMD2、Juggernaut DMD2、NovaAnime v19 DMD2。
  - **Anima QNN（骁龙 8 Gen 3+，写入真实 SHA-256）**：WAI Anima v1 Turbo、Animayume v1 Turbo、SAM Anima Realistic v2.3 Turbo。
- 下载源仍可选 **Hugging Face / hf-mirror 国内镜像 / 自定义源**，并支持在设置中订阅 HTTPS 远程模型清单热更新；模型库下载的选项说明见 [维护指南](docs/MAINTAINABILITY.md)。
- **技术栈焕新**：Gradle `9.6.0` + AGP `9.5.3` + Android 编译 SDK `37.1`（`compileSdkMinor = 1`）、Compose BOM `2026.12.00`、Material3 `1.5.0` 稳定版、Navigation `2.10.2`、Lifecycle `2.11.1`、Activity `1.13.1`、Core KTX `1.20.0`、CameraX `1.7.0`、OkHttp `5.5.1`、DataStore `1.3.0`、Coil `2.7.0`、Room `2.8.5`、Paging `3.5.3`、ZXing `3.6.0`、detekt `1.23.8`。

## 开发与维护 / Development

```powershell
$env:JAVA_HOME = 'C:\Tools\Java\jdk-17'
# 首次或清理 build/ 后：从上游 v3.0.0-alpha.8 官方 APK 还原被 gitignore 的原生推理负载（校验固定 SHA-256）
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/fetch-native-payload.ps1
# 样式 / 静态分析 / 双变体单测 / 调试 APK
.\gradlew.bat ktlintCheck detekt testBasicDebugUnitTest testFilterDebugUnitTest assembleBasicDebug assembleFilterDebug --console=plain
# 正式签名 release（读取本地 ignored 的 keystore.properties）
.\gradlew.bat assembleBasicRelease assembleFilterRelease --console=plain
```

- 新增 CI 工作流模板 [ci/android-ci.yml](ci/android-ci.yml)：在 Ubuntu + JDK 17 上运行与本地一致的样式、静态分析、双变体单测和 debug 构建检查（不含大体积原生负载）。当前托管仓库的 OAuth 凭据缺少 GitHub `workflow` scope，模板暂存于 `ci/`；具备权限的维护者把它复制为 `.github/workflows/android-ci.yml` 后即可启用（尚未在托管 runner 实际运行）。
- 架构、依赖刷新边界、原生负载清单与新增模型核验流程见 [docs/MAINTAINABILITY.md](docs/MAINTAINABILITY.md)。

## User Guide

For certain reasons, all guides and documentation have been moved to [Guide Site](https://ld-guide.chino.icu).

## Credits & Acknowledgments

Local Dream is built on top of many excellent open-source projects. Sincere thanks to all the authors and contributors whose work made this project possible.

### C++ Libraries

- **[Qualcomm QNN SDK](https://www.qualcomm.com/developer/software/qualcomm-ai-engine-direct-sdk)** - NPU model execution
- **[alibaba/MNN](https://github.com/alibaba/MNN/)** - CPU model execution
- **[happyyzy/stable-diffusion.cpp](https://github.com/happyyzy/stable-diffusion.cpp)** - Deep performance optimizations for on-device DiT inference
- **[xtensor-stack](https://github.com/xtensor-stack)** - Tensor operations & scheduling
- **[mlc-ai/tokenizers-cpp](https://github.com/mlc-ai/tokenizers-cpp)** - Text tokenization
- **[yhirose/cpp-httplib](https://github.com/yhirose/cpp-httplib)** - HTTP server
- **[nothings/stb](https://github.com/nothings/stb)** - Image processing
- **[facebook/zstd](https://github.com/facebook/zstd)** - Model compression
- **[nlohmann/json](https://github.com/nlohmann/json)** - JSON processing

### Android Libraries

- **[square/okhttp](https://github.com/square/okhttp)** - HTTP client
- **[coil-kt/coil](https://github.com/coil-kt/coil)** - Image loading & processing
- **[MoyuruAizawa/Cropify](https://github.com/MoyuruAizawa/Cropify)** - Image cropping
- **AOSP, Material Design, Jetpack Compose** - UI framework

### Models

- **[CompVis/stable-diffusion](https://github.com/CompVis/stable-diffusion)** and all other model creators
- **[xinntao/Real-ESRGAN](https://github.com/xinntao/Real-ESRGAN)** - Image upscaling
- **[Kim2091/UltraSharpV2](https://huggingface.co/Kim2091/UltraSharpV2)** - Image upscaling
- **[bhky/opennsfw2](https://github.com/bhky/opennsfw2)** - NSFW content filtering

---

## 💖 Support This Project

If you find Local Dream useful, please consider supporting its development:

### What Your Support Helps With:

- **Additional Models** - More AI model integrations
- **New Features** - Enhanced functionality and capabilities
- **Bug Fixes** - Continuous improvement and maintenance

<a href="https://ko-fi.com/xororz">
    <img height="36" style="border:0px;height:36px;" src="https://storage.ko-fi.com/cdn/kofi2.png?v=3" border="0" alt="Buy Me a Coffee at ko-fi.com" />
</a>
<a href="https://afdian.com/a/xororz">
    <img height="36" style="border-radius:12px;height:36px;" src="https://pic1.afdiancdn.com/static/img/welcome/button-sponsorme.jpg" alt="在爱发电支持我" />
</a>

Your sponsorship helps maintain and improve Local Dream for everyone!
