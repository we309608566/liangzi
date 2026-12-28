# ybmir2-preview-full

独立 Android 工程，只负责 Mir2 WIL/WIX 素材帧组预览；与 tinyasr 无关，不包含语音识别、服务端、登录或网络模块。

## 固定工具链

- JDK 17
- Gradle Wrapper 8.2
- AGP 8.2.2
- Kotlin 1.9.0
- compileSdk / targetSdk 34，minSdk 24
- NDK 26.1.10909125
- CMake 3.22.1
- ABI：arm64-v8a、armeabi-v7a

## 构建

```sh
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

## 当前基线边界

- C++ JNI、WIL parser、GL 画布均为可编译存根，不解码真实 WIL/WIX。
- SpriteSession.decodeFrame 当前返回 null。
- FrameGroupIndex 故意不生成 hum/mon/magic 的虚构帧组范围。WIL 文件保存精灵帧，不足以单独证明动作组边界；必须先有经原版数据核验的映射。
- 动画帧组缓存采用当前组前后各两组的五组窗口，默认 RGBA 内存预算 32 MiB，并保护仍被引用的帧。
- AssetFileManager 目前使用 File 直接扫描 `/storage/emulated/0/mir2/data/`。Android 11+ 分区存储及 Android 13/14 的媒体权限并不保证允许直接读取任意 .wil/.wix；此版本尚未接入 SAF/持久目录授权，故目录扫描成功与否取决于设备权限环境。
- 当前 GL View 只清屏并显示扫描状态；没有真实精灵画面，不能视为素材播放完成。

## 素材目录

默认约定：`/storage/emulated/0/mir2/data/`。文件名大小写不敏感地扫描顶层 .wil 文件；不会递归扫描子目录。
