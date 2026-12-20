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
