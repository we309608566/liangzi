# mir2-res-preview-framework 执行状态

目标仓库：`we309608566/liangzi`  
目标分支：`ybmir2-preview-rebuild`  
工程目录：`mir2-res-preview-framework/`

## 证据优先级与边界

1. 十周年客户端移植仓库（最高优先级）
2. 原版仓库
3. 辅助分析仓库（只用于交叉检查，不覆盖前两者）

不确定的原版行为不得补默认值。服务端只下发业务指令；客户端动作解析器负责帧索引与时序。Swappy 只负责 EGL frame pacing，不决定动画帧号。

根目录固定为 `/storage/emulated/0/mir2/`。素材从 `Data/` 读取；`Monster.DB`、`Magic.DB` 是可选文件，会扫描 `Data/` 与 `Server/<版本>/...`，不作为启动依赖。源资源文件只读，不转换、不覆盖。

## 已实现

- Android 工程固定 AGP 8.2.2、Kotlin 1.9.0、JDK 17、Gradle Wrapper 8.2.1、compile/target SDK 34、minSdk 24、NDK 26.1.10909125、CMake 3.22.1；ABI 为 arm64-v8a 和 armeabi-v7a。`gradlew`、`gradlew.bat`、wrapper JAR 与 properties 已提交，CI 通过 wrapper 自身验证版本。
- 全文件访问权限检查、`/storage/emulated/0/mir2/Data` 扫描、WIL/WIX 配对列表与单帧浏览。
- WIL/WIX `#ILIB/#INDX` 读取、内嵌 RGBQUAD 调色板、8-bit indexed 与 16-bit RGB565 帧解码、按像素格式分别计算行跨度、排序后的物理 WIX 偏移边界检查（已覆盖 42 组真实素材，其中 4 个库存在非单调逻辑偏移）；显式拒绝 WILI/WIXI。
- Hum 待机、行走、跑步三组客户端动作常量；`MirActionResolver` 为纯查表。`OriginalFrameClock` 按原版 `GetTickCount delta > ftime` 严格边界推进，推进后重置当前帧时间戳；Choreographer 只提供重绘机会，不按回调次数累计帧。
- Hum 身体、Hair 与 Weapon 分层预览；Hum.WIX 实样本为 14,400 项，UI 提供 24 个衣装槽（`600 × dress + humFrame`）；Hair.WIX 为 3,600 项，按原版 `ImageCount / 600 / 2` 得到三种发型，UI 提供发型与性别选择，头发帧按 `600 × (hairStyle × 2 + sex) + humFrame` 解析；Weapon.wil 基础库按原版 WORDER 表置于身体前/后。单层/多层解码预算限制，逐行解码。
- OpenGL ES 3.0 纹理绘制；SwappyGL 仅替代 EGL swap 做 frame pacing。动画帧号仍由动作时间间隔推进。
- 只读 libdbf 静态库，用于真正的 dBASE DBF 文件；Paradox .DB 使用 BSD-3-Clause 的 ParadoxReader 核心，不误交给 libdbf。
- 实际 `Monster.DB`、`Magic.DB` 样本已通过单元测试：Monster 570 条记录，Magic 56 条记录；Monster 字段 `Name/Race/RaceImg/Appr/Lvl` 映射到 `EntityItem`，原始字段保留。`OptionalDbDiscovery` 扫描 Data 与版本化 Server 目录；唯一 Server Monster.DB 优先于 Data 副本；多 Server 版本同时存在时拒绝猜测；Data 缺失也不会阻止可选 DB 扫描。
- 本地双端命令边界已接通：`SELECT_ENTITY`、人物 `PLAY_ACTION`、怪物 `PLAY_MONSTER_ACTION`、怪物 `SET_MONSTER_DIRECTION(0..3)`、固定位置 `SPAWN_MAGIC_EFFECT`；客户端 `PreviewClientState` 接收语义命令，再自行查动作表和帧时钟。命令对象不携带 WIL 路径、素材索引、帧号或帧时序。
- 怪物预览已接入原版 `GetRaceByPM` MA 动作表、`GetOffset` 与实际调用链 `TActor.LoadSurface → MShare.GetMonImg`；依据仅来自固定提交的原版 Delphi 客户端，明确标记为原版基线，不冒充十周年 Android 移植端已验证。`Monster.DB` 的 Race 选 MA 表，Appr 选 WIL 库与帧偏移，RaceImg 保留但不擅自替代 Appr；Race 50 按原版 NPC 路径排除。除 Data 内 Mon/Dragon/Effect 库外，已按原版 `Graphics/Monster/{FileIdx}.wil` 扫描 1000..9999 动态 WIL/WIX 配对，仅对实际存在且索引有效的库启用单次动作。UI 将服务端方向 0..3 与原版诊断槽 0..7 分开呈现，绝不自动猜测映射。
- 固定位置 Magic 特效已接入 `MagicEntity` 与本地 `SPAWN_MAGIC_EFFECT` 命令；`Magic2` 帧 670–679、690–699 已由真实样本核验并可单次播放。原版地刺 `WMon14Img` 与怪物死亡 `WMon12Img` 的 Delphi 调用时序已记录，但 Data 文件路径未被十周年仓库/DFM 证实，相关 UI 控件保持禁用，不猜 `Mon14.wil`/`Mon12.wil`。
- 第三方许可证已放入 APK assets。

## WIL 实样本核验

使用十周年仓库 LFS 样本（workflow run `52845517524`）：
- Hum.wil SHA-256：`d66f7b4cf1d69d713a8e12f66b5c90e7fa7634be0f6fedb1145a9deae3f24604`
- Hum.WIX SHA-256：`384f3f1a85b1c1e5c1a68006a5a837a80a742918143d5bfd3bb4ea413099492a`
- 14,400 帧全部通过 WIX 边界核验；每帧的 `offset + header + width × height` 正好到达下一个 WIX offset。
- 4-byte BMP/DIB 行对齐会使 552 帧越过下一条 WIX 边界；因此 Android 端已改为 WIL 紧密行距，并对每帧检查下一 WIX offset。
- 可复核脚本：`tools/verify_wil_wix.py`；完整记录见 `WIL_FORMAT_VALIDATION.md`。
- 16-bit RGB565 已按十周年 Android 移植端解码逻辑实现，并核验 HumEffect2、magic7、Magic8、npc2、Weapon3、stateitem、ui1 七组真实样本；其他 16-bit 编码未推断。

## 最近构建与交付

- CI run：`53129342716`，最终结论 success。
- Build commit：`5b551771dd8c5d1245e634a25d7621e8994d1c8d`
- Gradle Wrapper：`./gradlew --no-daemon --version` 通过，固定 Gradle 8.2.1。
- Debug unit tests：通过；`./gradlew --no-daemon testDebugUnitTest`，覆盖原版严格 ftime 边界、延迟 tick 不跳帧、时钟回拨、MagicEntity 单帧步进、Monster.DB/EntityItem、Data/Server DB 发现与版本歧义、WIL/WIX 格式与非单调物理偏移、RGB565、人物/怪物/武器图层、固定 Magic 特效实体清理。
- Debug APK：通过；`./gradlew --no-daemon assembleDebug`。
- APK 校验：package=`com.ybmir2.preview`、label=`Mir2FramePreview`、zipalign 检查通过、APK 签名验证通过，且 APK 同时包含 `arm64-v8a` 与 `armeabi-v7a` 的 `libmir2preview.so`。
- 编译警告修复：JNI DBF 字段名 NUL 比较修正为真实 `'\\0'`；libdbf 的 unsigned-byte 字段名转换显式 cast；构建日志未再出现此前的 pointer-sign / multi-character / tautological-compare 警告。
- APK 大小：5,280,444 bytes；SHA-256：`d1063abecd5833e6a3427da9aa579f4ec9a0f8d8bd6e7dc92ec53ad524f7a2cd`
- Release tag：`preview-5b551771dd8c5d1245e634a25d7621e8994d1c8d`
- APK 直链：https://github.com/we309608566/liangzi/releases/download/preview-5b551771dd8c5d1245e634a25d7621e8994d1c8d/app-debug.apk
- GitHub Actions：https://github.com/we309608566/liangzi/actions/runs/53129342716

## 尚未完成 / 不得冒充完成

- 怪物方向映射：`AxeMon.pas` 已确认原版客户端 `m_btDir` 使用 0..7；服务端 0..3 到原版 0..7 的转换仍无十周年高优先级证据，当前由独立诊断选择器直接选原版槽，不把服务端方向自动映射。
- 武器基础库已核验：`Share.pas` 指定 `Data/Weapon.wil`，真实 WIL/WIX 为 45,600 帧（76×600）；UI 提供武器特征选择，按原版 `GetWWeaponImg` 取帧，并使用 WORDER 表按性别/当前帧决定身体前后层。原版 `ClMain.pas` 明确将 `WeaponImageDir` 定义为 `'.\\Graphics\\Weapon\\'`，现按固定外部根目录映射到 `/storage/emulated/0/mir2/Graphics/Weapon/`，扫描数字 FileIdx 的 WIL/WIX 配对并按 `600 × sex + currentHumFrame` 取帧；十周年仓库尚无动态库真实样本，运行时仅对实际存在且能解析的配对启用。Hum 24 个衣装槽已按原版身体偏移选择，Hair 已按原版偏移公式与独立锚点合成。
- Magic/技能效果帧序列：目前仅实现真实样本核验的 Magic2 固定位置两组效果；Magic.DB 只作可选服务端属性表读取，不当作客户端帧映射表。
- 完整双端调度与移动/攻击/技能业务命令：当前已接通实体选择、人物/怪物动作、怪物方向与固定 Magic 效果语义命令；移动、目标攻击及更多技能协议字段仍需十周年高优先级源码/样本确认，未编造命令结构。
- PAL fallback 验证；当前所有已验证样本均有内嵌 1024-byte RGBQUAD palette。
- 真机安装、横竖屏适配、GPU/内存 soak 与长时间播放验收。

所有未核验项继续保持显式阻塞，不使用虚构动作、帧号或映射填充。


## Optional DB discovery

Optional `Monster.DB` and `Magic.DB` discovery now checks the top-level `Data/` directory and recursively checks versioned `Server/` trees (bounded depth). Missing files are non-fatal. A unique server-version Monster.DB takes precedence over a Data copy; multiple server-version copies remain ambiguous and are not auto-selected. A Data-root Monster.DB is used only when no server copy exists. This avoids silently mixing server versions. Tests cover Data + Server discovery, ambiguous multiple-version selection, and the no-file case.
