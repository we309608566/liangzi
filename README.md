# Mir2 素材帧组预览器

全新重建分支：`ybmir2-preview-rebuild`。

目标是 Android 本地素材预览器：从 `/storage/emulated/0/mir2/Data/` 读取配对 WIL/WIX，按原版帧组定义播放，并以多层场景画布呈现。无服务端、无网络权限。

当前阶段是干净的可构建基础骨架。素材解码、真实帧组映射和完整多层合成按 `DOC/REBUILD_SPEC.md` 分阶段实现；未验证的素材映射不得标成原版事实。

## Build

GitHub Actions runs native/JVM tests and builds Debug/Release APKs. Device acceptance is separate from CI.
