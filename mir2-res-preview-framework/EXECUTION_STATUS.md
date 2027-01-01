# mir2-res-preview-framework 执行状态

目标仓库：`we309608566/liangzi`  
目标分支：`ybmir2-preview-rebuild`  
工程目录：`mir2-res-preview-framework/`

## 证据优先级与边界

1. `we309608566/mir2` 十周年客户端 Android 移植仓库（branch `android-client-rebuild`，pinned commit `1e306daad5c380ed41c20e3cb40b6f80bf9091c`，最高优先级）
2. `lzxsz/MIR2` 原版客户端源码（pinned commit `98711dad31567d9a7e272956f6c5a2487000848`）
3. `we309608566/mir2-heroes`、`we309608566/mir2-applem2`（只用于交叉检查，不覆盖前两者）。另：`we309608566/mir2-debug@a74dd05f` 是 Android168 C++/JNI/Kotlin 架构基线，不替代上述行为证据优先级

不确定的原版行为不得补默认值。服务端只下发业务指令；客户端动作解析器负责帧索引与时序。Swappy 只负责 EGL frame pacing，不决定动画帧号。

根目录固定为 `/storage/emulated/0/mir2/`。素材从 `Data/` 读取；`Monster.DB`、`Magic.DB` 是可选文件，会扫描 `Data/` 与 `Server/<版本>/...`，不作为启动依赖。源资源文件只读，不转换、不覆盖。

## 已实现

- Android 工程固定 AGP 8.2.2、Kotlin 1.9.0、JDK 17、Gradle Wrapper 8.2.1、compile/target SDK 34、minSdk 24、NDK 26.1.10909125、CMake 3.22.1；ABI 为 arm64-v8a 和 armeabi-v7a。`gradlew`、`gradlew.bat`、wrapper JAR 与 properties 已提交，CI 通过 wrapper 自身验证版本。
- 全文件访问权限检查、`/storage/emulated/0/mir2/Data` 扫描、WIL/WIX 配对列表与单帧浏览。
- WIL/WIX `#ILIB/#INDX` 读取、内嵌 RGBQUAD 调色板、8-bit indexed 与 16-bit RGB565 帧解码、按每帧物理记录边界选择 packed/DWORD 行跨度、排序后的物理 WIX 偏移边界检查；WIX 空槽、超出 WIL 文件长度和不足一个完整记录头的偏移统一视为无图像（已覆盖 42 组真实素材，其中 6 个库存在非单调逻辑偏移）；显式拒绝 WILI/WIXI。
- Hum 待机、行走、跑步三组客户端动作常量；`MirActionResolver` 为纯查表。扩展 Hum 动作使用原版 `Actor.pas:HA` 表；受击动作虽记录 HA ftime=70，但 `SM_STRUCK` 实际按角色等级计算 `max(80, 200 - Level×5)`，UI 增加明确等级输入，未输入时阻止播放，不使用默认等级。按最高优先级 `we309608566/mir2` `android-client-rebuild` 分支的 `MirMapRenderer.kt`/`VirtualJoystick.kt` 核验：待机 start=0/4帧/200ms，行走 start=64/6帧/120ms，跑步 start=64/6帧/72ms；移动步进另为行走240ms/跑步125ms，方向步长均为 8；Hum 按 elapsed/frameDuration 计算完整步数并保留时间戳（`PortFrameClock`）；移植端未实现的扩展动作、怪物与固定 Magic 效果按原版 `GetTickCount delta > ftime` 严格边界单步推进并重置时间戳（`OriginalFrameClock`）。Hum 待机/行走/跑步按客户端连续动作循环；扩展攻击、施法、受击、冲刺、坐下和死亡按原版动作指令单次播放到末帧后停止，不再错误循环。Choreographer 只提供重绘机会，不决定帧号。
- Hum 身体、Hair 与 Weapon 分层预览；Hum.WIX 实样本为 14,400 项，UI 根据 WIL/WIX 实际完整帧槽动态提供衣装特征；当前 Data/Hum 实样本提供 24 个槽（`600 × dress + humFrame`），同时支持原版 `Graphics/Human/{FileIdx}.wil/.wix` 路径，配对存在且所需 600 帧完整时才启用；Hair.WIX 为 3,600 项，原版按 `600 × (hairStyle×2 + sex) + currentHumFrame` 取帧，style 0 无头发，实样本支持三个发型槽位（0..2）及男女各自 600 帧区段；主移植端的 `1200+frame` 对应 style1/sex0。Weapon 按第二优先级原版 `ClMain.pas:GetWWeaponImg`：`FileIdx=(Weapon-sex) div 2`；FileIdx<100 使用 `Data/Weapon.wil` 和 `600×Weapon+nFrame`；FileIdx>=100 使用 `Graphics/Weapon/FileIdx.wil` 和 `600×sex+nFrame`。当前 Data/Weapon 样本 45,600 帧，仅开放通过完整 600 帧槽位检查的特征 0..75；Weapon2/Weapon3 可单独浏览，但不属于该原版函数的活动映射。真实动态 Graphics/Weapon WIL/WIX 配对存在时才开放高特征。原版 WORDER 表按性别/当前帧决定身体前后层，1,200 值已逐项比对。单层/多层解码预算限制，逐行解码；解码帧 LRU 以 Bitmap allocationByteCount 计权，32 MiB 硬上限，按原版 WIL 缓存策略每隔严格大于 10 秒扫描一次、空闲严格超过 5 分钟淘汰。
- OpenGL ES 3.0 纹理绘制；SwappyGL 仅替代 EGL swap 做 frame pacing。动画帧号仍由动作时间间隔推进。 Gradle 使用 Google 官方当前 AndroidX AGDK 分发坐标 `androidx.games:games-frame-pacing:2.1.3`（Prefab 包 `games-frame-pacing::swappy_static`），而非旧计划中的 `com.google.android.games:agdk-swappy:1.5.0`；Android 官方 Games/AGDK 文档目前推荐通过 Jetpack AndroidX 分发 Frame Pacing，并明确给出该稳定坐标。此替代只改变依赖坐标/版本，不改变 SwappyGL 的职责边界。预览速度控件覆盖 0.25×..4.00×，同步缩放 Hum、怪物与固定 Magic 的播放间隔，但不修改原版 `start/frame/skip/ftime` 常量；Magic 使用独立速度比例计算有效间隔。Activity 进入后台时停止播放，避免后台继续消耗动画/渲染资源。解码帧 LRU 有独立 32 MiB 硬预算；交给 GL 上传的当前 body/hair/weapon/overlay Bitmap 副本再由 `ActiveFrameSetBudget` 施加第二个 32 MiB 总预算，超限时按 overlay→weapon→hair 顺序释放可选层并保留 body，避免多个单帧各自合规却叠加导致 OOM。帧解码统一使用单线程、容量 1 的有界队列；新帧到达时丢弃尚未执行的旧帧任务，执行中的旧任务在解码阶段检查序列并回收结果，防止高频播放产生无界线程/任务堆积。
- 只读 libdbf 静态库，用于真正的 dBASE DBF 文件；Paradox .DB 使用 BSD-3-Clause 的 ParadoxReader 核心，不误交给 libdbf。
- 实际 `Monster.DB`、`Magic.DB` 测试样本已更正为用户指定的服务端部署仓库 `we309608566/mir2-heroes/MirServer/Mud2/DB`（Monster 28,672 bytes，Magic 12,288 bytes；固定 Git blob SHA 写入 `ParadoxDbReaderTest`）。单元测试验证 Paradox 声明记录数与解析行数一致；Monster 字段 `Name/Race/RaceImg/Appr/Lvl` 映射到 `EntityItem`，原始字段保留；Magic.DB 仅作可选属性表读取，不作为客户端动作表。`OptionalDbDiscovery` 扫描 Data 与版本化 Server 目录；唯一 Server Monster.DB 优先于 Data 副本；多 Server 版本同时存在时拒绝猜测；Data 缺失也不会阻止可选 DB 扫描。
- 本地双端命令边界已接通：`SELECT_ENTITY`、人物 `PLAY_ACTION`、人物 `SET_HUM_DIRECTION(0..7)`、怪物 `PLAY_MONSTER_ACTION`、怪物 `SET_MONSTER_DIRECTION(0..3)`、固定位置 `SPAWN_MAGIC_EFFECT`；客户端 `PreviewClientState` 接收语义命令，再自行查动作表和帧时钟。命令对象不携带 WIL 路径、素材索引、帧号或帧时序。
- 怪物预览的 Race→MA dispatch 与 Appr→WIL component/offset 已改按第二优先级原版仓库 `lzxsz/MIR2` 的 `Actor.pas`/`ClMain.dfm` 核验：GetRaceByPM 的 36 个实际分发表项启用；38 个 Kotlin MA 表定义已与第二优先级原版 `Actor.pas` 逐字段核对：7 个动作字段共 266 条记录全部一致（包含 MA19 的零帧 ActCritical）；GetRaceByPM 实际分发 36 个唯一表 ID；仅 Race 50 有 Appr 特殊分支。MShare.pas:GetMonImg 与 Share.pas 的文件模板已确认完整分支：Appr<1000 使用 Data/Mon{unit+1}.wil；unit 80→Data/Dragon.wil；unit 90→Data/Effect.wil；Appr>=1000 使用 Graphics/Monster/{unit}.wil；unit 超出 0..9999 回退到 unit 0。此为原版源码明示路径，不代表本机文件存在；缺少配对 WIL/WIX 时不绘制。路径解析支持 Android 文件系统大小写差异，并拒绝路径穿越、缺失配对与大小写冲突的歧义文件；新增 `WilWixLibraryScanner`，Data 目录配对遇到缺失或重复 WIL/WIX 时明确跳过并显示，不再用 associateBy 任意挑选；Hum/Weapon/Monster 动态 Graphics 路径统一使用精确原版相对路径解析器。GetOffset 仅采用原版仓库明示的 0..27、80、90 分支，GetOffset 在 Appr>=1000 返回零，但 GetMonImg 仍按原版动态文件模板加载 Graphics/Monster/{Appr}.wil。SM_NOWDEATH 播放完整 ActDie 序列；SM_DEATH 单独显示 ActDie 最后一帧（DIE_FINAL）；SM_SKELETON 使用 ActDeath.start+direction+frameInAction 的原版特殊帧公式，不套用普通 frame+skip 方向步长。MA9/10/11/12 中 ActDeath.frame=1、ftime=0 的原版静态骨架帧按一次性绘制处理，不虚构播放间隔；异步解码完成后保留最终帧。ActCritical 保留原始表数据但因 Actor.pas 无实际分发分支而从可播放列表排除。Race 50 按 NPC 路径排除；RaceImg 保留但不替代 Appr。方向链路在十周年移植仓库未实现该普通怪物消息路径的前提下，按第二优先级原版仓库 `lzxsz/MIR2` 固定提交 `98711dad31567d9a7e272956f6c5a2487000848` 核验；Android168 `mir2-debug@a74dd05f` 仅交叉确认：`PlayScn.pas` 2411/2442 将 `Lobyte(cdir)` 传给 actor；`Actor.pas` 1564/1581 普通 TActor 直接 `m_btDir := msg.dir`；`TActor.CalcActorFrame` 1378/1387/1412/1422/1430 使用 `m_btDir × (frame + skip)`。只有 `TNpcActor.CalcActorFrame` 2900 对方向做 `mod 3`，Race 50 已从怪物预览排除。普通怪物不存在客户端 0..3→0..7 换算。本地模拟服务端按既定需求保留 0..3 输入值域，并将值原样传入客户端方向槽；不猜测 0..3 的方位顺序，也不把它扩展或映射成 0..7。UI 仅提供数字方向值 0..3。
- 怪物专属死亡叠加层的原版 Race 36/37 映射、WIL 帧区间、时序和偏移已解析并保留在 `MonsterDeathEffectResolver`；Race 36 `TExplosionSpider` 通过 `TGasKuDeGi.DrawEff` 使用效果帧自身 `ax/ay`，相对 Actor 绘制原点不额外减 tile 半宽/半高；Race 37 `TFlyingSpider` 创建 `TNormalDrawEffect`，其 `DrawBlend` 分支与普通 `Draw` 分支共用 `nRx+nPx-UNITX/2, nRy+nPy-UNITY/2`，即额外偏移 `(-24,-16)`。两条路径都调用 `DrawBlend(...,1)`，但其像素混合方程仍未从可读源码核实；为避免用普通 GL alpha 混合冒充原版，Android 运行时暂不绘制这两种叠加层，并在状态栏说明阻塞原因；身体 ActDie 仍可独立播放。`MonsterDeathEffectResolverTest` 覆盖 Race36/37、帧范围、同步间隔、偏移与未知Race/零时长拒绝；`MonsterDeathEffectAssetIndexTest` 使用最高优先级仓库真实 Mon12/Mon14 WIX 二进制索引，验证 Mon14 410–415、730–739 与 Mon12 1420–1439 全部为非空槽位（只验证 WIX 索引，不冒充 WIL 像素数据解码）。
- 固定位置 Magic 特效已接入 `MagicEntity` 与本地 `SPAWN_MAGIC_EFFECT` 命令；真实 `Magic2.WIX` 样本的 670–679、690–699 索引槽已由 `Magic2WixIndexTest` 核验为非空。Resource Inspection Bundle run `52806278488` 实际包含配对 `Magic2.wil/.WIX`；两组 670–679、690–699 已对真实 WIL 记录头、尺寸和物理 payload 边界逐帧核验，首帧 670 为 60×82/px=-14/py=-46，首帧 690 为 140×142/px=-38/py=-117。现有 `Magic2WixIndexTest` 仍是 WIX 索引单测；真实 WIL payload 的复核记录见 `WIL_FORMAT_VALIDATION.md`。运行时仍要求设备本地有配对 WIL/WIX 和完整帧范围才可播放。第二优先级原版 `lzxsz/MIR2` 的 `ClMain.pas` 已确认 Magic type 0/1 都调用 `WMon14Img` frame 410/6帧/120ms，type 2/3 调用 Magic2 frame 670/690、各10帧/150ms。`magiceff.pas:TNormalDrawEffect.DrawEff` 明确将 tile 屏幕坐标减去 `UNITX/2`、`UNITY/2` 后叠加 WIL px/py；ClMain 四组固定特效现按原版锚点偏移 (-24,-16) 绘制，并由 `MagicEntityTest` 验证。`AxeMon.pas` 的 WMon12Img frame1420/20帧/Actor提供时长使用 `DrawBlend(...,1)`；其混合方程未能从可读原版源码核实，因此运行时暂时跳过 Race36/37 死亡叠加层并显示原因，不用普通 GL alpha blending 冒充。原版 `ClMain.dfm` 已核验 WMon12Img→`Data/Mon12.wil`、WMon14Img→`Data/Mon14.wil`。
- 第三方许可证已放入 APK assets。

## WIL 实样本核验

使用十周年 Android 移植仓库 `we309608566/mir2` 的真实 LFS 样本（workflow run `52845517524`；代码优先级锁定 `android-client-rebuild` 分支 commit `01043bc8557d29cdc2fb4d520bdaf6c7e752e160`）：
- Hum.wil SHA-256：`d66f7b4cf1d69d713a8e12f66b5c90e7fa7634be0f6fedb1145a9deae3f24604`
- Hum.WIX SHA-256：`384f3f1a85b1c1e5c1a68006a5a837a80a742918143d5bfd3bb4ea413099492a`
- 14,400 帧全部通过 WIX 边界核验；每帧的 `offset + header + width × height` 正好到达下一个 WIX offset。
- 4-byte BMP/DIB 行对齐会使 552 帧越过下一条 WIX 边界；因此 Android 端已改为 WIL 紧密行距，并对每帧检查下一 WIX offset。
- 可复核脚本：`tools/verify_wil_wix.py`；完整记录见 `WIL_FORMAT_VALIDATION.md`。
- 16-bit RGB565 已按十周年 Android 移植端解码逻辑实现，并核验 HumEffect2、magic7、Magic8、npc2、Weapon3、stateitem、ui1 七组真实样本；其他 16-bit 编码未推断。

## 最近构建与交付

- 最新已完成 CI run：`53189569409`，最终结论 `success`；job `164711611195`；Build commit `da64cd3b64aa9c62f3f13deeeed6b7decd1a52e6`；run number `600`。
- CI 顺序通过：真实 WIL/WIX 校验脚本 Python 编译与单测、固定 Gradle Wrapper 检查、Android 单元测试、Debug APK 构建、APK 包名/标签/minSdk/targetSdk/全文件权限/versionCode/zipalign/签名/双 ABI 检查、Artifact 上传与 GitHub Release 发布。
- Android APK：package=`com.ybmir2.preview`，label=`Mir2FramePreview`，minSdk=`24`，targetSdk=`34`，versionCode=`600`，versionName=`0.1.600`；APK 6,204,740 bytes；SHA-256 `f0660648e65cbc19ae4ccc2ea7d934aed27870145d4060d921a065b4e0133e12`。
- APK 签名使用稳定的 preview-only JKS key（alias `mir2preview`）；此前由临时 runner debug key 签署的旧 APK 需要卸载一次再安装本版本。此 key 仅用于预览测试，不可用于正式发布。
- APK v2 签名校验、zipalign 校验通过；APK 同时包含 `arm64-v8a` 与 `armeabi-v7a` 的 `libmir2preview.so`；Manifest 全文件访问权限已由 AAPT 实际验证。
- Release tag：`preview-da64cd3b64aa9c62f3f13deeeed6b7decd1a52e6`。
- APK 直链：https://github.com/we309608566/liangzi/releases/download/preview-1e8fbbbc4230f272264faf7683499e958ddadfaa/app-debug.apk
- SHA-256 文件：https://github.com/we309608566/liangzi/releases/download/preview-1e8fbbbc4230f272264faf7683499e958ddadfaa/SHA256SUMS.txt
- GitHub Actions：https://github.com/we309608566/liangzi/actions/runs/53189569409
- Artifact：`mir2-res-preview-framework-debug`，run `53176766498` 上传成功，7 天保留。
- Monster action dispatch 使用原版 `GetRaceByPM`；Monster asset 使用原版 `GetMonImg` Data/Graphics 路径模板。原版 `ClMain.dfm` 的二进制 `FileName` 属性进一步确认 WMon12Img→Data/Mon12.wil 与 WMon14Img→Data/Mon14.wil，故固定地刺类型 0/1 与 WMon12 死亡特效不再因库文件名未核验而禁用；运行时仍要求本机有真实配对 WIL/WIX 和完整帧范围。
- 怪物素材路径测试覆盖原版 `GetMonImg` 的 Data/Mon{unit+1}、unit 80 Dragon、unit 90 Effect、Graphics/Monster 动态路径、0..9999 数组边界和负 Appr 的 Delphi div/mod 行为；WMon12/WMon14 固定效果组件另由原版 DFM 绑定验证。
- MonsterDeathEffectAssetIndexTest 使用第一优先级仓库固定版本的真实 Mon12.WIX/Mon14.WIX 索引，验证 Mon12 1420–1439、Mon14 730–739 和 WMon14 固定效果 410–415 均为有效非空索引槽；像素 payload 仍由运行时用户本地 WIL 预检。
- Magic2WixIndexTest 使用第一优先级十周年客户端仓库真实 Magic2.WIX，验证固定效果帧槽 670–679 与 690–699 非空；另已从 Resource Inspection Bundle 实际拉取配对 Magic2.WIL，逐帧核验上述 20 帧的真实记录头、尺寸和 payload 边界。单元测试仍只验证 WIX 索引，WIL 复核属于独立实样本检查。
- 服务端 Paradox DB 测试样本已更正为用户指定的 `we309608566/mir2-heroes/MirServer/Mud2/DB`：Monster.DB 28,672 bytes / 278 records，Magic.DB 12,288 bytes / 130 records；固定 Git blob SHA 写入 `ParadoxDbReaderTest`。测试验证声明记录数与解析行数一致、必需字段和非空名称存在，Monster 字段映射到 `EntityItem`，Magic.DB 只作为可选属性表，不作为客户端动作表。
- 两个真实 DB 文件的 Paradox v7 header 在偏移 `0x6A` 声明 DOS code page 949。Paradox reader 默认按 IBM-437 解码 Alpha 字段；适配层按一字节可逆映射还原原始 bytes，再严格按 MS949 解码。当前明确支持常见 Paradox code page；未知代码页拒绝猜测并报告，不会静默显示乱码。
- 帧解码线程现限制为 1 个执行中任务 + 1 个待处理任务；新请求会淘汰最旧待处理帧，避免存储解码落后时无限堆积过期动画帧。
- 怪物方向：本地模拟服务端和 UI 使用用户锁定的 0..3 值域，调度器将越界输入钳位到 0..3，随后原值直通方向槽；UI 不标注未经证实的方位名称。原版 TActor 的普通 Actor 路径将 msg.dir 直接赋给 m_btDir；具体 0..3 槽位的方位含义仍不猜测。
- CMake 显式固定 C++17：`CMAKE_CXX_STANDARD=17`、`CMAKE_CXX_STANDARD_REQUIRED=ON`、关闭编译器扩展。
- Kotlin 编译警告已清理；当前 CI 仅有 Android SDK XML schema 版本提示（SDK tooling 环境提示），不影响构建/测试。

## 尚未完成 / 不得冒充完成

- 怪物方向：第二优先级原版普通 `TActor` 的 `msg.dir` 原值直通 `m_btDir` 和帧方向槽；仅 `TNpcActor` 使用 `mod 3`。十周年 Android 移植端没有实现普通怪物方向消息路径。本地模拟服务端按用户锁定契约限制为 0..3，并原值传入方向槽；原版真实服务器消息是否仅发送 0..3，以及四个槽位对应的方位顺序，尚未由最高优先级源码/真实消息样本证明。
- 武器原版分支已核验；当前真实 Data/Weapon 对完整特征 0..75 开放。`Graphics/Weapon/{FileIdx}.wil/.wix` 是原版 `ClMain.pas` 明示的动态路径，但当前设备数据是否包含这些高特征配对仍未核验，未发现前保持禁用。Weapon2/Weapon3 只作为独立资源浏览，不冒充原版 `GetWWeaponImg` 映射。原版 WORDER 两行 1,200 值已逐项比对。Hum 24 个衣装槽按 `600 × dress` 选择；Hair 按原版 `600 × (hairStyle×2 + sex)` 独立索引。
- Magic/技能效果帧序列：目前仅实现真实样本核验的 Magic2 固定位置两组效果；Magic.DB 只作可选服务端属性表读取，不当作客户端帧映射表。
- 完整双端调度与移动/攻击/技能业务命令：当前已接通实体选择、人物/怪物动作、怪物方向与固定 Magic 效果语义命令；移动、目标攻击及更多技能协议字段仍需十周年高优先级源码/样本确认，未编造命令结构。
- PAL fallback 已有实际 WilLibrary 构造路径的集成单测：无内嵌 palette 时接受同名 768-byte RGB 与 1024-byte RGBQUAD，拒绝 769-byte；当前仍未找到真实客户端 .pal 样本，因此不宣称真机 PAL 文件已核验。
- 真机安装、横竖屏适配、GPU/内存 soak 与长时间播放验收。Manifest 已取消强制 portrait 锁定，并声明要求 OpenGL ES 3.0；但旋转后的真机布局与渲染仍未做设备验收。

所有未核验项继续保持显式阻塞，不使用虚构动作、帧号或映射填充。


## Optional DB discovery

Optional `Monster.DB` and `Magic.DB` discovery now checks the top-level `Data/` directory and recursively checks versioned `Server/` trees (bounded depth). Missing files are non-fatal. A unique server-version Monster.DB takes precedence over a Data copy; multiple server-version copies remain ambiguous and are not auto-selected. A Data-root Monster.DB is used only when no server copy exists. This avoids silently mixing server versions. Tests cover Data + Server discovery, ambiguous multiple-version selection, and the no-file case.


## 最新 CI 细节

- `53182525303`（构建提交 `da076f95231ede1f38c528f12dd3ea51d4c92b82`）在新增 `ActiveFrameSetBudget` 后再次全绿：Python 校验器、全部 Android 单元测试、Debug APK、包名/签名/zipalign/权限/ES3.0/双 ABI 校验、Artifact 与 Release 发布均成功。当前解码 LRU 和活动渲染帧组分别受同一 32 MiB 常量约束；活动帧组超限时按 overlay→weapon→hair 顺序回收可选层。Release：`preview-da076f95231ede1f38c528f12dd3ea51d4c92b82`，APK SHA-256 `fdc68536981ef75da9775fcd769a88cfba3ce1ef42e02f2fef6ffb1fd66178d0`。
- `53181594158`（构建提交 `9943ed0051bca48ef9176dc510b9c13e516c8154`）的 Python WIL/WIX 校验器单测、Gradle Wrapper、Android 单元测试（含真实 Weapon3 样本的 Kotlin `WilLibrary.frameInfo` 集成测试、ClMain 固定 Magic 原版锚点偏移测试、Race36/37 死亡叠加层锚点测试）、Debug APK、签名、zipalign、包名/版本、全文件访问权限、OpenGL ES 3.0 feature、双 ABI、Artifact 和 Release 发布步骤全部成功。Release：`preview-9943ed0051bca48ef9176dc510b9c13e516c8154`。GL 纹理混合使用 Android ARGB_8888 premultiplied-alpha 对应的 `GL_ONE, GL_ONE_MINUS_SRC_ALPHA`；原版 `DrawBlend(...,1)` 的死亡叠加层仍明确禁用，未猜混合方程。
- 单独的真实 LFS 六库复核 workflow `53174921194` 及其重跑（job `164690457161`）均未能 checkout 私有源仓库 `we309608566/mir2`；日志明确返回 `Repository not found`，该 workflow 的下载步骤因此跳过。之后已通过 GitHub Actions artifacts `52845517524` 与 `52806278488` 实际拉取并复核 Hum、Hair、Weapon、Magic2 的真实 WIL payload；Mon12/Mon14 的 WIL payload 随后已由源仓库 workflow run `53192869003` 的 artifact `mir2-mon12-mon14-real-lfs-samples` 实际取得并逐帧核验（Mon12 3,610 帧、Mon14 780 帧，均为 0 个无效帧）；详见 `WIL_FORMAT_VALIDATION.md`。当前跨私有仓库自动 checkout workflow 因 Actions 未配置可读源仓库的 PAT 而安全跳过，不再用无权限的 `github.token` 重试；已有真实样本 artifact 和逐帧核验记录不受影响。


## 2027-01-01 pinned-source reconciliation and build

- Highest-priority migration source pin is `we309608566/mir2@1e306daad5c380ed41c20e3cb40b6f80bf9091c`; `android/app/src/main/java/com/mir2/android/WilLibrary.kt`, `MirMapRenderer.kt`, and `VirtualJoystick.kt` blobs were compared with the later sample-export commit `01043bc8557d29cdc2fb4d520bdaf6c7e752e160` and match exactly (blob SHAs: `4e66784b10c973eef99e562de3f42208836bb57a`, `1d2c9ee54719c8787138e35d74a107ac76a6f28d`, `37bd6687fdc4949f0aef9ae0f6c136d9b5b40cd4`). The relevant Data WIL/WIX pointer/index blobs were also checked at both commits.
- 第一优先级 `MirSceneView.kt` 的 `ChrSel`/`Prguse` 固定素材索引已用真实 WIL/WIX 逐帧核验：ChrSel 22、23–32、40–55、60–63、80–95、100–103；Prguse 65、66–70、72、256，全部为有效帧，像素负载均未越过下一物理 WIX 边界；尺寸与移植端场景布局引用一致。详见 `WIL_FORMAT_VALIDATION.md`。
- 十周年资源检查包 `mir2-client-sample-assets`（run `52806278488`，artifact SHA-256 `74357f449914b24669baff3f31375f3e0be908e5e27f0ba6b190f6d7e2ddf222`）已从 GitHub Actions artifact 实际拉取；其 `SHA256SUMS.txt` 共 104 个文件，104/104 哈希全部匹配。对包内 42 组 WIL/WIX 重新逐帧检查：0 个签名/计数/尺寸/帧头/像素边界错误；发现 6 组 WIX 逻辑索引顺序非单调（HumEffect2、Prguse2、Prguse3、Weapon3、stateitem、ui1），物理边界必须按排序后的文件偏移确定。
- CI run `53189569409` completed successfully: real WIL/WIX validator, Gradle Wrapper, Android unit tests, Debug APK build, APK package/signature/alignment/ABI verification, artifact upload and Release publication all passed. Release `preview-da64cd3b64aa9c62f3f13deeeed6b7decd1a52e6` contains `app-debug.apk` (6,204,740 bytes; SHA-256 `f0660648e65cbc19ae4ccc2ea7d934aed27870145d4060d921a065b4e0133e12`).
## 2027-01-01 WIL validation hardening and release

- `WilLibrary` now accepts only the two validated header families: `#ILIB/#INDX` (anniversary port) and `WEMA1/WEMA1` (standard WIL/WIX). Unknown five-byte signatures are rejected before header interpretation; `WILI/WIXI` remain explicitly rejected.
- Hum body and weapon group discovery no longer accepts a WIX slot solely because its offset leaves room for a record header. It now validates every frame's dimensions, physical next-record boundary, row stride and complete pixel payload via `WilLibrary.hasValidFrame` before exposing a 600-frame group. This prevents a partially truncated final image from making an incomplete action group appear playable.
- Added regression tests for unknown WIL/WIX signatures and a synthetic two-frame group where the second slot has a valid header but truncated pixel payload. The full Android unit-test suite passed.
- CI run `53192133272` completed successfully: source/sample validator, Gradle Wrapper, Android unit tests, Debug APK, package/permission/ES3.0/ABI/signature/zipalign checks, artifact upload and Release publication all passed.
- Release: `preview-63f64f7dd8a59e87baf31472dbd9039b286edb89`; APK SHA-256: `4e7a4e9a28c213513f4c0dbd31493ae32a52481b3988150964b65a5431531ad3`.
- Remaining non-CI acceptance: install and exercise on the user's Android device; verify live orientation changes, actual phone Data folder inventory, full playback under memory pressure, and long-running GPU/thermal behavior. Remote CI cannot substitute for this device validation.

## 2027-01-01 host validator and emulator verification

- Python host validator `tools/verify_wil_wix.py` now uses the same strict signature allowlist as Android `WilLibrary`: only `#ILIB/#INDX` and `WEMA1/WEMA1`; unknown five-byte WIL or WIX signatures fail closed. Added two host regression tests for unknown WIL and WIX signatures.
- CI run `53194820149` passed host validator tests, all Android unit tests, Debug APK build, APK package/signature/zipalign/permission/ES3.0/ABI checks, artifact upload and Release publication.
- Release `preview-d0253852a7781bad786d2776313818b47c05ba8a`; direct APK `https://github.com/we309608566/liangzi/releases/download/preview-d0253852a7781bad786d2776313818b47c05ba8a/app-debug.apk`; API-reported APK SHA-256 `dbcedae85277d5f70242043d80b40b1fc1e207b789b3a6b59658b23e8eb77aca`.
- Added a separate Android 11 emulator startup smoke workflow. It installs the signed APK, grants the all-files app-op, creates the expected empty Data root, launches `com.mir2.preview.MainActivity`, checks the process/activity and fatal logcat signatures, and uploads a screenshot. Run `53195155292` is still executing at the time of this entry; this is an empty-Data startup/lifecycle smoke test, not a real-resource playback acceptance test.
- The private-source LFS workflow is configured to skip cleanly with a notice when no cross-repository read token is present; it does not treat the current repository's `GITHUB_TOKEN` as permission to read the private `we309608566/mir2` repository.

## 2027-01-01 WIL reader reuse and locale-safe DB discovery

- Added `WilLibraryHandleCache`: a four-entry access-order pool of open WIL/WIX readers. Repeated animation frames from the same library reuse its parsed WIX offset table and open file handle rather than reopening the pair and sorting the physical offset list for every frame. LRU eviction closes the oldest handle; Activity destruction closes the pool. `WilLibraryHandleCacheTest` verifies reuse, eviction bound and close behavior.
- `OptionalDbDiscovery` now normalizes filenames and sort keys with `Locale.ROOT`; a Turkish-default-locale regression test confirms uppercase `MAGIC.DB` remains discoverable.
- CI run `53196378686` passed Python validator tests, all Android unit tests (including the new reader-cache and Turkish-locale tests), Debug APK build, package/signature/zipalign/permission/ES3.0/ABI verification, artifact upload and Release publication.
- Release `preview-d5565bf86d63bbb91b0553121902c1f48cb03545`; direct APK `https://github.com/we309608566/liangzi/releases/download/preview-d5565bf86d63bbb91b0553121902c1f48cb03545/app-debug.apk`; API-reported APK SHA-256 `d943f8abca7e6ea33320600b2438412f0f5d07e59e7759e1ae0eb3e899c8ec15`.
- Android 11 emulator smoke run `53196378695` has installed/build steps ready and is currently executing the app-launch test after a successful explicit emulator-package preinstall. It is checking the app's empty-Data startup path and fatal process logs; no result is claimed until the job completes.

## 2027-01-01 current reproducible build

- Source commit built: `ebfd68c84d917b054a8e1152454e851a453900a5`.
- Workflow run `53201066143` completed successfully: Python WIL/WIX validator, Gradle wrapper verification, complete Android unit-test suite, Debug APK build, package/permission/ES3.0/ABI/signature/zipalign verification, artifact upload and GitHub Release publication all succeeded.
- APK release asset: `https://github.com/we309608566/liangzi/releases/download/preview-ebfd68c84d917b054a8e1152454e851a453900a5/app-debug.apk`.
- APK size: 6,208,832 bytes. SHA-256: `2560a7c6690a980029b5ee2d50f76004b07f1bdcf450f053730aace6f661eafd`. The independently downloaded Actions artifact ZIP was extracted and its APK hash matched the published release asset digest exactly.
- Android 11 emulator startup smoke run `53201066080` is separate and must complete before marking emulator launch validation passed. This does not replace testing on the user's physical device.


## 2027-01-01 high-priority anniversary port cross-check

- The highest-priority ten-anniversary Android client port is `we309608566/mir2`, branch `android-client-rebuild`, pinned commit `1e306daad5c380ed41c20e3cb40b6f80bf9091c`. Its `android/app/src/main/java/com/mir2/android/WilLibrary.kt` is the authoritative `#ILIB/#INDX` decoder. `we309608566/ybmir2` PR #17 is not treated as a higher-priority authority.
- Downloaded and inspected the real `mir2-hum-lfs-real-sample` Actions artifact from the pinned client repository. The actual #ILIB header has version flag 4209961 and therefore uses an 8-byte frame header; the WIX has 14,400 entries. Independent parsing validated all 14,400 records against physical next-offset boundaries and complete pixel payloads.
- Added an exact first-frame regression fixture from the real Hum sample and Kotlin/Python tests for the decoded dimensions, anchor, row stride, palette color and transparency. CI is rebuilding and running these regressions now.

- Additional real Hum edge case: 552 of 14,400 records are 1×1 with a one-byte payload and nine-byte total record span. The Android reader now has a direct regression fixture/test for this exact boundary and pixel; the high-priority port's fixed DWORD row formula would read beyond that record (although only the first pixel contributes to the visible 1×1 output).

## 2027-01-01 exact mir2/mirserver DB regression and build

- Added byte-exact read-only test fixtures from `we309608566/mir2@main`: `mirserver/Mud2/DB/Monster.DB` (Git blob `a38b6c8b78b5093efe86781f1bde252b5af03522`, 75,776 bytes) and `mirserver/Mud2/DB/Magic.DB` (Git blob `fa8effc231bb77dee26a345e8c3a8df35e555155`, 18,432 bytes). Both are Paradox tables with DOS code page 1252.
- `Mir2RepositoryMonsterDbTest` now parses the exact deployment Monster.DB through `ParadoxDbReader`, projects records through `EntityItem`, and verifies Race/Appr values remain identical to their raw source fields. Its Magic.DB test verifies optional server metadata only; no client animation mapping is inferred from it.
- CI run `53207345841` completed unit tests, Debug APK build, package/permission/ES3.0/ABI/signature/zipalign checks, artifact upload and Release publication successfully.
- Release `preview-fc69c1c889ad7f129ded7dcf0c22422873ef41b4`; direct APK `https://github.com/we309608566/liangzi/releases/download/preview-fc69c1c889ad7f129ded7dcf0c22422873ef41b4/app-debug.apk`; APK SHA-256 `1446a47dcb2577dec9612b707b227e1eab33e36e96fc033001083e3695d08cc4`. The downloaded Actions artifact APK independently matched the published asset digest and contains both `arm64-v8a` and `armeabi-v7a` native libraries.
- Android 11 emulator startup smoke run `53207345743` is still in progress; no emulator pass is claimed until its UI-dump/frame-dimension assertions complete.

## Emulator smoke harness correction

- Emulator run `53207345743` booted Android 11, installed the APK successfully, then stopped before app launch because the smoke script's embedded Python had one extra closing parenthesis while writing the WIX fixture. This was a harness syntax error, not an app/build failure.
- Corrected `.github/scripts/mir2-emulator-smoke.sh` in commit `f7f28598ea0e179505f984da1e4958083da25d48`. Replacement smoke run `53208309845` is in progress; no emulator result is claimed until it completes.

## 2027-01-01 Magic dispatch regression and Android build

- Rechecked the original `magiceff.pas:GetEffectBase` dispatch: mtype 0 explicitly selects `Magic2` for IDs 33–48, while the active 1.5–1.76 `EffectBase` array only covers 0–30 and the extended 1.80 table is commented out. For those explicit Magic2 IDs, the original initializes `idx=0` and leaves it at zero. `MagicEffectResolver` now preserves that exact active fallback rather than rejecting the Magic2 branch or enabling commented offsets.
- Regression suite now passes. CI run `53209594711` completed successfully: WIL/WIX sample validator, Gradle unit tests, Debug APK build, package metadata, target/min SDK, MANAGE_EXTERNAL_STORAGE, ES 3.0 declaration, both ARM ABIs, APK signature verification, zipalign, artifact upload and GitHub Release publication.
- APK release tag: `preview-6ffb95893f0269efbb3e30142c4f4a7793407120`; asset SHA-256 reported by GitHub: `dbbc009dc495e1658ddef29b62d62d33a78a96219ced82d9e04bd0a731653f2f`.
- Android 11 emulator startup smoke for the same commit completed successfully in CI run `53209594724`: built and installed the x86_64 APK, pushed the real anniversary Hum one-frame WIL/WIX fixture to `/sdcard/mir2/Data`, granted all-files access, launched `MainActivity`, confirmed the app process/activity/window focus, verified the rendered `60×71` frame label in UIAutomator XML, captured the screenshot and logcat, and found no app ANR or fatal signal. Evidence artifact `mir2-emulator-startup-smoke` (artifact ID `18430255654`, 200,741 bytes) was uploaded.

## 2027-01-01 WIL stride evidence correction and verified APK

- Corrected the Hum sample explanation: the 60×71 frame has width divisible by four and cannot distinguish packed from DWORD-aligned 8-bit rows. The real 1×1 Hum frame 604 fixture is the evidence for the one-byte packed 8-bit edge case; no broader packed-row claim is made from frame 0.
- Tightened 16-bit handling: `colorCount=65536` now requires the anniversary decoder's DWORD-aligned row stride. A packed RGB565 layout is rejected because no primary-source sample validates it. Added a regression test for this fail-closed behavior.
- CI run `53211043034` passed the WIL/WIX validator, Gradle wrapper verification, full Android unit-test task, Debug APK build, package/SDK/ES3.0/ABI checks, APK v2 signature verification, zipalign, artifact upload and Release publication.
- Release tag: `preview-d0e6f33344610749e408da61f63a3a424001cdd0`; direct APK: `https://github.com/we309608566/liangzi/releases/download/preview-d0e6f33344610749e408da61f63a3a424001cdd0/app-debug.apk`; APK SHA-256: `c8ce704fb59e2895209e53a02cc65fa0097c9c9ca3dad9c55c2fe40eb41e4e10`.
- A cross-repository checkout attempt for the private primary `we309608566/mir2` LFS object was denied to the separate `liangzi` Actions token (`Repository not found`); that harness attempt was discarded rather than weakening repository permissions. The current Android 11 smoke uses the compact real anniversary Hum frame fixture plus exact `we309608566/mir2/mirserver` Monster.DB and Magic.DB fixtures, and asserts the rendered frame and entity navigation/`SELECT_ENTITY` UI. Run `53212974248` is executing; no result is claimed until the emulator job completes. The full primary Hum LFS artifact was independently inspected in this session: WIX slots 0–599 contain 600 unique valid physical records (1,923,044 bytes), as recorded in `WIL_FORMAT_VALIDATION.md`; this is source-level group validation, not an emulator full-action playback claim.
