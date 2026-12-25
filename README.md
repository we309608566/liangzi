# 素材测试（MaterialTester）

Android 素材文件浏览、预览与批量处理工具。

## 技术栈
- Expo SDK 57 / React Native 0.86 / TypeScript
- Expo Router
- Kotlin Expo Module：共享存储访问、文件遍历、流式 XOR 变换及任务控制

## Android 构建
项目通过 Expo Prebuild 生成 Android 工程。GitHub Actions 将运行依赖安装、TypeScript 检查、Expo Android prebuild 和 Gradle Release APK 构建。

> 注意：MANAGE_EXTERNAL_STORAGE 属于受限制权限。应用需仅在确有文件管理核心用途时申请，并遵守目标分发渠道政策。

## 当前状态
项目源码正在恢复并修复原生 Android 模块。APK 只有在 CI 完成真实 Gradle Release 构建后才会发布。
