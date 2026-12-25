# 素材测试（MaterialTester）

Android 本地素材文件管理与处理工具。应用显示名称为「素材测试」，工程标识为 `material-tester`，Android applicationId 为 `com.materialtester.app`。

## 当前工程能力

- Android 共享存储访问权限检查与系统设置跳转。
- 共享存储目录浏览、文件属性读取、按扩展名递归搜索。
- 应用私有目录分区：`data`、`video`、`pic`。
- 文件复制、删除与流式字节变换接口。
- 原生任务进度事件，以及暂停、恢复、终止控制。
- Expo Router / React Native Android 应用壳。

## 字节变换兼容说明

当前原生处理器按项目原始 TypeScript 算法适配：密码 UTF-8 字节做 SHA-256，摘要前 8 字节按大端组成 Java long，再以 `java.util.Random` 生成 XOR 字节流。它的目标是与既有 `.vmp` 文件格式保持兼容。

**这不是现代安全加密方案**：该格式没有认证标签，不能检测篡改，也不应被当作保护高敏感数据的密码学加密。不要擅自替换为 AES 等不同算法，否则会破坏旧文件兼容性。

## Android 构建

GitHub Actions 工作流位于 `.github/workflows/android-apk.yml`，执行：

1. Node.js / pnpm / JDK / Android SDK 环境准备。
2. 安装 JavaScript 依赖。
3. TypeScript 检查。
4. `expo prebuild --platform android --clean`。
5. `gradlew assembleRelease` 生成独立 APK，并上传为 Actions artifact。

仓库不提交生成的 `android/` 工程；它由 CI 在构建时生成。

## 权限说明

应用使用 `MANAGE_EXTERNAL_STORAGE` 满足共享存储文件管理与扩展名搜索的核心用途。Android 仍会限制部分系统目录及其他应用私有目录。通过 Google Play 分发时，所有文件访问权限需按 Play 政策单独申报和审核。

## 验收状态

源码提交、CI 构建、APK 产物和真机验收是不同状态。只有在 Gradle Release 构建成功并确认 APK artifact 存在后，才会发布 APK 下载地址；真机安装与文件读写仍需单独验收。
