# LyoCrystal Android 移植工程

本分支用于把 LyoCrystal 已有的 Android 客户端移植成果集中到本仓库，并构建 ARM64 APK。

## 工程来源

- 上游源码：`we309608566/LyoCrystal`
- 固定源码版本：`8e7ec1d590dcaae35e121b3b6744eeff029a9576`
- Android 工程：`Client_MonoGame.Android`
- 游戏核心：`Client_MonoGame.Shared`
- 构建目标：Android ARM64 APK（不是 Windows EXE）

## 构建

GitHub Actions 工作流 `LyoCrystal Android APK` 会先把上游 Android 客户端和共享游戏核心同步到本分支，再执行 .NET MAUI Android 发布，最后上传 APK 与构建诊断日志。

## 验收边界

APK 构建成功只代表完成打包。还必须在 Android 真机验证启动、资源目录识别、地图/人物/动画显示和触屏连续移动。Windows 模拟服务端仅作为后续协议联调工具，不是客户端交付物。
