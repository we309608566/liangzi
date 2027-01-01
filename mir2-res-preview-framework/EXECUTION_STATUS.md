# mir2-res-preview-framework 执行状态
目标分支：we309608566/liangzi:ybmir2-preview-rebuild

## 证据优先级
1. 十周年客户端移植仓库
2. 原版仓库
3. 两篇辅助分析仓库（仅辅助，不得覆盖前两者）

## 强制边界
- 根目录：/storage/emulated/0/mir2/
- Monster.DB、Magic.DB 是可选服务端配置；存在则读取，不存在则跳过。
- 未有高优先级源码证据的逻辑只留占位并上报。
- Swappy 只负责 frame pacing；动画序号由原版动作时钟推进，禁止按屏幕刷新次数递增。
- AGP 8.2.2、Kotlin 1.9.0、JDK 17、NDK 26.1.10909125、CMake 3.22.1、compileSdk/targetSdk 34、minSdk 24。

## 开发顺序
权限扫描 → 可选DBF列表 → WIL读取/缓存 → 动作时序 → OpenGL分层绘制 → Swappy pacing → 测试。

## 当前提交范围
仅建立 Android 工程入口、权限检查和可选 DB 文件存在性检查。WIL/DBF/动作/渲染均未宣称完成，必须依据十周年优先级证据实现。

## CI诊断记录
2027-01-01：首轮CI失败原因为Runner未将sdkmanager加入PATH（exit 127）。工作流已改为通过 android-actions/setup-android@v3 指定命令行工具及固定SDK/NDK/CMake包；等待该配置的重新触发构建验证。
