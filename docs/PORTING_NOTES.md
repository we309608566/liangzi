# 量子方盒移植说明

- 应用名称：量子方盒
- Android applicationId：`com.quantum.android`
- Expo slug：`quantum-box`
- 技术栈：Expo SDK 57 / React Native 0.86 / TypeScript / Expo Router / 自定义 Kotlin Expo Module
- 桌面图标采用用户提供的量子锁图。Adaptive Icon 前景需等比缩放并居中放入透明安全区，不能拉伸或裁切主体。
- 本项目不复用原 Manus/EAS project ID；首次构建前执行 `eas init` 关联新项目。

## 功能模块

文件管理、隐私解锁、记录、扩展名搜索、媒体预览、加密/解密任务队列、真实处理进度、暂停/恢复/终止、私有 data/video/pic 目录。

## Android 权限

主文件管理流程使用 `MANAGE_EXTERNAL_STORAGE`。Android 11+ 需用户在系统设置中授权；Android/data 与 Android/obb 仍受系统限制。Google Play 发布需要完成 All files access 权限声明审核。

## 构建

```bash
pnpm install
pnpm check
pnpm lint
pnpm test
eas login
eas init
eas build --platform android --profile preview
```

构建成功的 EAS preview 产物为 APK。当前源码迁移不等同于 Kotlin 编译或真机验收通过。
