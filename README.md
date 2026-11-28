# 量子方盒 Android

本仓库用于构建量子方盒 Android APK。

## 应用信息

- 应用名称：量子方盒
- Android 包名：`com.quantum.android`
- Expo slug：`quantum-box`
- 技术栈：Expo SDK 57、React Native 0.86、TypeScript、Expo Router、自定义 Kotlin Expo Module
- 图标：用户提供的量子锁图，标准图标等比缩放，Adaptive Icon 保留安全边距。

## 功能

文件管理、扩展名递归搜索、加解密任务记录、私有图片/视频预览、隐私解锁，以及 Kotlin 原生流式加解密和任务进度/暂停/恢复/终止。

保留原 Java/E4A 兼容文件格式和默认口令。默认口令只适用于使用该口令加密的文件；其他文件须使用其加密时对应的口令。

## 首次 APK 构建

1. 将源码包 `quantum-box-android-source.zip` 上传到仓库根目录（源码包由项目维护者单独提供）。
2. 在 Expo 账号中创建一个新的 EAS 项目，取得 Project ID。
3. 在 GitHub 仓库 Settings → Secrets and variables → Actions 中添加：
   - Repository secret：`EXPO_TOKEN`（Expo Access Token）
   - Repository variable：`EAS_PROJECT_ID`（新 EAS 项目的 UUID）
4. 打开 Actions → Android APK (Expo EAS) → Run workflow。
5. 构建成功后，使用 Expo 输出的 Build URL 下载 APK。

```bash
pnpm install --frozen-lockfile
pnpm check
pnpm lint
pnpm test
npx eas-cli@latest build --platform android --profile preview --non-interactive
```

`preview` 生成可侧载 APK，`production` 生成 AAB。当前项目不沿用原 Manus/EAS project ID。

## Android 权限

文件管理核心功能需要 `MANAGE_EXTERNAL_STORAGE`（所有文件访问）权限。Android 11+ 需用户在系统设置中授权；Android/data 与 Android/obb 仍受系统限制。

## 加密兼容性与限制

原文件格式使用 SHA-256 派生 Java Random 种子并执行 XOR，保留兼容性；格式不含认证标签，错误口令无法靠认证标签可靠识别。先用文件副本验证，不要覆盖唯一原件。

**状态：** 已添加 EAS APK 工作流；源码 ZIP 需上传到仓库后才能运行工作流。尚未完成 EAS 原生构建和真机验收。
