# 量子方盒

Android 文件管理与文件加解密工具，移植自用户提供的 Expo 项目源码。

## 应用信息

- 应用名称：量子方盒
- Android 包名：`com.quantum.android`
- Expo slug：`quantum-box`
- 版本：`1.0.0`
- 技术栈：Expo SDK 57、React Native 0.86、TypeScript、Expo Router、自定义 Kotlin Expo Module
- 图标：采用用户提供的量子锁图。标准图标完整等比缩放；Adaptive Icon 前景图居中缩小并保留透明安全区，避免系统圆形/圆角蒙版裁切主体。

## 原项目功能结构

- 文件：共享存储浏览、文件属性、导入/导出、删除
- 记录：加密/解密任务记录
- 搜索：按扩展名递归搜索
- 预览：私有图片/视频媒体索引与播放
- 隐私：隐私密码解锁与页面保护
- 任务：流式加解密、真实进度、暂停/恢复/终止
- Kotlin 模块：Android All files access、目录读取、流式文件重写与任务事件

## 构建

需要 Node.js 20/22 LTS 与 pnpm：

```bash
pnpm install
pnpm check
pnpm lint
pnpm test
npm install --global eas-cli
eas login
eas init
eas build --platform android --profile preview
```

本仓库不沿用原 Manus/EAS project ID。首次执行 `eas init` 时应关联新建的 EAS 项目；`preview` 输出侧载 APK，`production` 输出 AAB。

## Android 权限

核心文件管理流程需要 `MANAGE_EXTERNAL_STORAGE`（所有文件访问）权限，Android 11+ 需用户在系统设置中授权。Android/data 与 Android/obb 仍受系统限制。Google Play 发布需提交 All files access 权限声明并通过审核。

## 安全提示

原代码使用 SHA-256 派生 Java Random 种子并进行 XOR，以兼容既有文件格式；该格式没有认证标签，不属于现代认证加密。源码中存在默认口令常量，正式发布前应更换为用户设置的口令策略。请先用副本测试，勿直接覆盖唯一原件。

**状态：** 仓库当前包含新应用身份配置与构建说明；完整移植源码包已单独打包提供。尚未完成 EAS 原生构建或真机验收，不能将源码检查等同于 APK 可运行验证。
