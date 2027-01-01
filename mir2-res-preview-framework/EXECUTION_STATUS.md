# mir2-res-preview-framework 执行状态

目标仓库：`we309608566/liangzi`  
目标分支：`ybmir2-preview-rebuild`  
工程目录：`mir2-res-preview-framework/`

## 证据优先级与边界

1. 十周年客户端移植仓库（最高优先级）
2. 原版仓库
3. 辅助分析仓库（只用于交叉检查，不覆盖前两者）

不确定的原版行为不得补默认值。服务端只下发业务指令；客户端动作解析器负责帧索引与时序。Swappy 只负责 EGL frame pacing，不决定动画帧号。

根目录固定为 `/storage/emulated/0/mir2/`。素材从 `Data/` 读取；`Monster.DB`、`Magic.DB` 是可选文件，不作为启动依赖。源资源文件只读，不转换、不覆盖。

## 已实现

- Android 工程固定 AGP 8.2.2、Kotlin 1.9.0、JDK 17、compile/target SDK 34、minSdk 24、NDK 26.1.10909125、CMake 3.22.1；ABI 为 arm64-v8a 和 armeabi-v7a。
- 全文件访问权限检查、`/storage/emulated/0/mir2/Data` 扫描、WIL/WIX 配对列表与单帧浏览。
- WIL/WIX `#ILIB/#INDX` 读取、内嵌 RGBQUAD 调色板、8-bit indexed 与 16-bit RGB565 帧解码、按像素格式分别计算行跨度、排序后的物理 WIX 偏移边界检查（已覆盖 42 组真实素材，其中 4 个库存在非单调逻辑偏移）；显式拒绝 WILI/WIXI。
- Hum 待机、行走、跑步三组客户端动作常量；`MirActionResolver` 为纯查表，帧号由客户端动作时钟计算。
- Hum 身体、Hair 与 Weapon 分层预览；Hum.WIX 实样本为 14,400 项，UI 提供 24 个衣装槽（`600 × dress + humFrame`）；Hair.WIX 为 3,600 项，按原版 `ImageCount / 600 / 2` 得到三种发型，UI 提供发型与性别选择，头发帧按 `600 × (hairStyle × 2 + sex) + humFrame` 解析；Weapon.wil 基础库按原版 WORDER 表置于身体前/后。单层/多层解码预算限制，逐行解码。
- OpenGL ES 3.0 纹理绘制；SwappyGL 仅替代 EGL swap 做 frame pacing。动画帧号仍由动作时间间隔推进。
- 只读 libdbf 静态库，用于真正的 dBASE DBF 文件；Paradox .DB 使用 BSD-3-Clause 的 ParadoxReader 核心，不误交给 libdbf。
- 实际 `Monster.DB`、`Magic.DB` 样本已通过单元测试：Monster 570 条记录，Magic 56 条记录；Monster 字段 `Name/Race/RaceImg/Appr/Lvl` 映射到 `EntityItem`，原始字段保留。
- 本地双端命令边界已接通：`SELECT_ENTITY`、人物 `PLAY_ACTION`、怪物 `PLAY_MONSTER_ACTION`、怪物 `SET_MONSTER_DIRECTION(0..3)`、固定位置 `SPAWN_MAGIC_EFFECT`；客户端 `PreviewClientState` 接收语义命令，再自行查动作表和帧时钟。命令对象不携带 WIL 路径、素材索引、帧号或帧时序。
- 怪物预览已接入原版 `GetRaceByPM` MA 动作表、`GetOffset` 与 `aGetMonImg` 活跃分支；依据仅来自固定提交的原版 Delphi 客户端，明确标记为原版基线，不冒充十周年 Android 移植端已验证。`Monster.DB` 的 Race 选 MA 表，Appr 选 WIL 库与帧偏移，RaceImg 保留但不擅自替代 Appr。可播放单次动作；服务器方向 0..3 到原版 0..7 的转换仍未核验。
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

- CI run：`53124823129`，最终结论 success。
- Build commit：`ceeca20ab0fac8ec27dcb558bb25b69cc8038bf3`
- Debug unit tests：通过；`gradle testDebugUnitTest`，覆盖动作时序、Monster.DB/EntityItem、WIL/WIX 格式与非单调物理偏移、RGB565、人物/怪物/武器图层、固定 Magic 特效实体清理。
- Debug APK：通过；`gradle assembleDebug`。
- APK 校验：package=`com.ybmir2.preview`、label=`Mir2FramePreview`、zipalign 检查通过、APK 签名验证通过，且 APK 同时包含 `arm64-v8a` 与 `armeabi-v7a` 的 `libmir2preview.so`。
- 编译警告修复：JNI DBF 字段名 NUL 比较修正为真实 `'\\0'`；libdbf 的 unsigned-byte 字段名转换显式 cast；构建日志未再出现此前的 pointer-sign / multi-character / tautological-compare 警告。
- APK 大小：5,276,348 bytes；SHA-256：`a2bd93b9b82d833962ef96b683f38106994287b568dda9a0c721b18241e839c5`
- Release tag：`preview-ceeca20ab0fac8ec27dcb558bb25b69cc8038bf3`
- APK 直链：https://github.com/we309608566/liangzi/releases/download/preview-ceeca20ab0fac8ec27dcb558bb25b69cc8038bf3/app-debug.apk
- GitHub Actions：https://github.com/we309608566/liangzi/actions/runs/53124823129

## 尚未完成 / 不得冒充完成

- 怪物方向映射：`AxeMon.pas` 已确认原版客户端 `m_btDir` 使用 0..7；服务端 0..3 到原版 0..7 的转换仍无十周年高优先级证据，当前由独立诊断选择器直接选原版槽，不把服务端方向自动映射。
- 武器基础库已核验：`Share.pas` 指定 `Data/Weapon.wil`，真实 WIL/WIX 为 45,600 帧（76×600）；UI 提供武器特征选择，按原版 `GetWWeaponImg` 取帧，并使用 WORDER 表按性别/当前帧决定身体前后层。原版 `ClMain.pas` 明确将 `WeaponImageDir` 定义为 `'.\\Graphics\\Weapon\\'`，现按固定外部根目录映射到 `/storage/emulated/0/mir2/Graphics/Weapon/`，扫描数字 FileIdx 的 WIL/WIX 配对并按 `600 × sex + currentHumFrame` 取帧；十周年仓库尚无动态库真实样本，运行时仅对实际存在且能解析的配对启用。Hum 24 个衣装槽已按原版身体偏移选择，Hair 已按原版偏移公式与独立锚点合成。
- Magic/技能效果帧序列：Magic.DB 只作可选服务端属性表读取，不当作客户端帧映射表。
- 完整双端调度与移动/攻击/技能业务命令；当前只接通本地 SELECT_ENTITY 命令路径。
- PAL fallback 验证；当前所有已验证样本均有内嵌 1024-byte RGBQUAD palette。
- 真机安装、横竖屏适配、GPU/内存 soak 与长时间播放验收。

所有未核验项继续保持显式阻塞，不使用虚构动作、帧号或映射填充。
