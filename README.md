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
- 素材目录通过系统 SAF 文件夹选择器授权，授权会持久保存；`SafAssetFileManager` 可扫描顶层 WIL/WIX 配对，并通过 `ContentResolver.openInputStream()` 打开文件流。无需申请宽泛的媒体/全部文件权限。
- 默认素材位置约定仍为 `/storage/emulated/0/mir2/Data/`，但用户需要在系统选择器中选中该目录；应用不会绕过系统授权直接读取路径。
- 当前 GL View 只清屏并显示扫描状态；没有真实精灵画面，不能视为素材播放完成。
- Activity 的 `onResume/onPause` 已同步管理 GLSurfaceView 生命周期，避免应用切入后台后继续运行渲染循环。

## 素材目录

默认约定：`/storage/emulated/0/mir2/data/`。文件名大小写不敏感地扫描顶层 .wil/.wix 文件并核对同名索引；不会递归扫描子目录。
