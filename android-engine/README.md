# Mir2 十周年 4×4 动画帧组预览播放器

Android168 基准：`a74dd05f0030015932fe78caea9d68f1c4ac635a`。

本工程仅提供人物、怪物和 Prguse 技能动画帧组预览，不包含登录、地图或服务端逻辑。每页 16 格（4×4），支持上一组、下一组、2 秒自动翻页及 0.5x/1x/2x/3x/5x 倍速。

## 素材目录
将配对的 WIL/WIX 文件放入 `/storage/emulated/0/mir2/Data/`，例如 `Hum.wil + Hum.wix`、`m001.wil + m001.wix`、`Prguse.wil + Prguse.wix`。素材根目录为 `/storage/emulated/0/mir2`，解码器沿用基准项目的目录扫描实现。

## JNI 返回格式
基准 JNI 的 `nativeDecodeWilImage` 返回 `IntArray?`，内容为 `[width, height, ARGB pixels...]`。Kotlin 包装层将其转换为 Bitmap。NativeEngine.cpp 与 CMakeLists.txt 从基准提交原样复制。

## 构建
在 `android-engine` 目录使用 Gradle 8.9、JDK 17 和 Android SDK 35 执行 `gradle assembleRelease`。CI 工作流会上传 unsigned release APK 构建产物。
