# 固定坐标 Magic 动画运行时与独立渲染通道

## 本阶段范围

只实现独立、固定坐标、按帧组播放的 Magic 动画实例。明确不实现：
- 飞行、位移、路径插值、目标跟踪、碰撞；
- 朝向计算、多段投射物状态机；
- 连锁/递归创建子 Magic；
- 将独立 Magic 并入 `HumSpellCastRuntime` 人物附着层。

## Kotlin 运行时

- `MagicDef.kt`：包含 `magicId/name/wilAssetKey/startIndex/frameCount/frameTimeMs/loop/layer`。
- `MagicEntity.kt`：实例独立持有固定 `x/y`；使用 nullable tick 时间戳，0 是合法时间值。
- `MagicEntityManager.kt`：只负责生命周期，不负责排序。
- `HumActorSceneRenderer.collectMagicDrawList()`：收集独立实例；最终排序在合并场景绘制列表时完成。
- 非循环实例在最后一帧完整保留一个帧间隔后结束，Manager 在 tick 后删除。
- `MainActivity` 已接入每帧 tick、Magic 定义 Spinner、尝试加载按钮、播放按钮和自动下一项开关。自动播放只按已加载定义列表顺序运行。

## 资源库标识与真实资源注册

`MagicDef.wilAssetKey` 是必填项，当前资源注册侧支持：
- `Magic` → `HumLibraryRegistry` 的 `WMagicImages` → 已打开的 `Data/Magic.wil + Magic.wix`；
- `Magic2` → `WMagic2Images` → 已打开的 `Data/Magic2.wil + Magic2.wix`。

Native ID 不在 MagicDef 中硬编码。渲染时只使用已经成功打开的对应库；缺失或未打开的 key 不会回退到其他库。

## Magic.ini 加载策略

当前仓库没有 `mir2/Data/Magic.ini` 样本，也没有已核验的原版字段顺序。Delphi 固定 commit 的源码追踪亦未证明 `NewMagic` 通过 ServerMagicCode 读取 Magic.ini。

因此：
- UI 的“尝试加载 Magic.ini”读取约定路径 `/storage/emulated/0/mir2/Data/Magic.ini`；
- 单参数 `loadFromIni(path)` 检查文件存在后明确抛出“格式尚未核验”，不会假设逗号分隔或伪装加载成功；
- `loadFromIni(path, parseVerifiedLine)` 提供解析器注入入口，只有按真实样本核验的解析函数才能加载；解析成功后整体替换 registry，失败时保留旧 registry；
- `registerTestDef` 仅供少量调试/临时校验使用，注释明确标记“待原版INI真实数据替换”；仓库不附带虚构魔法数据；
- 未知 magicId 抛出明确的 `NoSuchElementException`。

因此在拿到真实 INI 前，UI 会明确显示加载失败，不会自动填充虚构技能列表。

## 独立 Magic 与 Actor 合并绘制

已增加 `nativeRenderCombinedScene`，Kotlin 将当前 Hum Actor Scene parts 与独立 Magic 实例转换成同一绘制命令列表：
1. Actor parts 使用 `HumLayerComposition.Layer.ordinal` 作为 layerOrder；
2. Magic 使用 `MagicDef.layer` 作为 layerOrder，位置使用 MagicEntity 的固定 x/y；
3. Kotlin 按 layerOrder 升序、Y 升序稳定排序；
4. JNI 一次性提交库 ID、帧索引、坐标偏移、layerOrder 和 sortY；
5. C++ `MirCanvas.renderScene` 再按 layerOrder/Y 稳定排序，并复用现有 WIL 解码缓存和 GL 精灵绘制。

Magic 仍然是独立场景实体，不加入 Hum parts，也不访问 `HumSpellCastRuntime`。Magic-only 预览使用相同合并绘制入口，只是 Actor parts 为空。

**尚待核验的图层语义：** 当前实现按用户要求把 MagicDef.layer 与 HumLayerComposition.Layer.ordinal 放在同一个数值排序域中，但没有真实 Magic 配置或原版映射证据证明两者数值含义完全一致。数据到手后需核对实际层级映射；在此之前只能确认“合并排序代码已接入”，不能宣称游戏内遮挡已与原版完全一致。

## Delphi Magic 锚点公式（源码核对）

不能直接把 `drawX - hotX` 套入现有 GL 接口：当前 `drawSpriteAtOrigin` 的行为是 `left = originX + hotX`、`top = originY + hotY`。

Delphi 固定 commit 的 `GameOfMir/MirClient/magiceff.pas` 中：
- `TMapEffect.DrawEff` 通过 `GetCachedImage(EffectBase + curframe, px, py)` 取得帧偏移；
- 绘制位置是 `FlyX + px - UNITX div 2`、`FlyY + py - UNITY div 2`；
- `TMagicEff.DrawEff` 的固定爆炸分支也采用相同的中心格偏移。
- `Grobal2.pas` 定义 `UNITX=48`、`UNITY=32`、`HALFX=24`、`HALFY=16`。

因此 Magic pass 的 GL origin 为：
`originX = drawX - anchorX - 24`，
`originY = drawY - anchorY - 16`。
GL 再加 WIL 帧记录的 hotX/hotY，对应 Delphi 的 `FlyX + px - 24`、`FlyY + py - 16`。这里的 drawX/drawY 表示 Delphi 屏幕锚点坐标，不是 bitmap 左上角。

源码：
- [magiceff.pas / TMapEffect.DrawEff](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/MirClient/magiceff.pas)
- [Grobal2.pas / UNITX, UNITY](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/MirClient/Grobal2.pas)

这是源码静态核对，不等于已用真实 Magic 帧完成真机画面对照。

## 当前阻塞与验证边界

- 缺真实 Magic.ini，尚不能加载原版技能定义和帧组数据。
- MagicDef.layer 与 HumLayerComposition.Layer.ordinal 的原版数值映射尚无证据。
- 尚未用真实 Magic 帧验证 WIL hotX/hotY 与场景坐标的最终视觉位置。
- CI 必须以最新 commit 的完整 Actions 结果为准；Android 真机验证尚未完成。


## 安全推进策略与工具人执行规则

### 1. Magic.ini 未核验策略

- 当前无原版 Magic.ini 样本，解析骨架不代表格式已核验。应用启动时不自动加载、不自动填充任何技能数据。
- 保留 loadFromIni 与字段拆分/解析器注入占位。单参数入口在格式未核验时继续明确拒绝解析；不得把文件存在误报为加载成功。
- INI_VALIDATED 默认为 false。显式解析器成功解析完整文件后，如标记仍为 false，必须输出警告：

  Magic.ini loaded, format not validated against original client source. Frame timing / wil mapping may be wrong.

- 预览界面持续显示“Magic.ini 未核验”。测试仅允许手动 registerTestDef 少量可信定义；每条定义旁必须写明“来源：xxx 样本 / 逆向核对”。来源不明不得注册，禁止批量编造。
- 拿到原版样本后，先对照 Delphi 客户端核对字段顺序、分隔符、注释和空行规则，再修正解析器并加入样本测试；只有核验完成才将 INI_VALIDATED 改为 true 并移除警告。
- 未核验报告只能写“骨架加载成功，行为待核验”，不得写“和原版一致”。

### 2. Layer 图层映射策略

- 保留 Actor + Magic 合并绘制列表，按内部 layer 升序、Y 升序稳定排序。这是通用 painter/Y-Sort 管线，不代表原版图层语义已复原。
- MagicDef.layer 和 Actor 层枚举值只是内部排序键；尚未证明数值与原版图层编号一一对应。代码注释使用“内部排序 key，待原版源码/素材测试确认语义”，禁止写成原版地面层、原版上层特效等未经证实的名称。
- 预留 MagicLayerRemap.originalToInternal，初始必须为空。获得原版绘制顺序源码证据或可重复素材测试后再填表；映射只转换排序键，不重写通用排序算法。
- 未填映射前只能报告“统一数字排序 + Y-Sort 已接入”。

### 3. 真机画面校验清单

以下项目必须使用真实 WIL/WIX 素材在 Android 真机验证；源码静态分析不能代替实测。

- [ ] 技能帧播放时序：逐帧间隔是否与原版一致，有无跳帧、慢放、快放。
- [ ] hotX/hotY 锚点：爆炸中心、法术发起点等基准是否与原版对齐。
- [ ] 图层遮挡：人物是否正确覆盖/被地面魔法覆盖，飞行特效与人物前后关系是否正确。
- [ ] 生命周期：非循环特效最后一帧是否保留规定时长后正常销毁。
- [ ] 多魔法叠加：多个 Magic 同时播放时排序正常，无闪烁、丢帧。
- [ ] 多 WIL 库切换：Magic、Magic2 均正确读取调色板和透明色键。

实机对照流程：
1. 用一个来源明确的 Magic ID 固定坐标播放并截图，记录库名、帧索引、帧间隔和设备信息。
2. 在电脑原版客户端用同一魔法/素材和可比坐标、帧时刻、缩放条件截图对比。
3. 若锚点偏移，先定位是该 MagicDef 基准偏移还是资源库 hotX/hotY 读取问题，只修正有证据的问题；不得因单一样本偏移直接改通用绘制公式。当前 GL origin/hot 语义须结合 Delphi 公式判断，不能机械套用 drawX-hotX。
4. 若图层顺序反了，依据原版绘制顺序填 MagicLayerRemap，不硬改通用排序代码。
5. 全部清单有原版对照证据和真机记录后，才解除“待真机验证”标记。

### 工具人强制执行规则

- 不得编造样本、技能定义、帧参数、WIL 映射、原版图层编号或实测结论。
- 不得把编译成功、解析器返回成功、静态源码相似逻辑写成“原版一致”或“真机通过”。
- 修改前检查当前分支和相关文件；只改本任务范围，不重构无关模块。
- 每条测试 MagicDef 必须在定义旁注明可追溯来源；来源不明时停止添加并报告证据缺口。
- 不确定内容必须标记“未核验 / 待样本 / 待真机验证”，不得静默猜值。
- 校验失败须报告具体文件、函数/字段、输入样本和观察结果；CI 未完成或失败时不得宣称通过。

## 当前状态与开发顺序

当前范围：固定坐标 Magic 动画运行时；无飞行、碰撞、追踪、递归。

1. Magic.ini：解析骨架就绪，缺少原版样本核验；仅手动注册可信测试条目，不自动加载或填充。
2. Layer：统一数字排序 + Y-Sort 已接入；数值语义未证明与原版对齐，预留空的 MagicLayerRemap。
3. 画面输出：合并渲染通路已接入；hotX/hotY、透明色键、调色板、遮挡和时序等待真机真实素材校验。

开发顺序不变：①合并渲染 pass；②用少量可信 MagicDef 真机验证基础画面；③取得原版 Magic.ini 样本并核验；④取得原版图层绘制顺序证据并填 LayerRemap；⑤完成校验清单后逐项解除待核验标记。

源码锚点公式属于静态源码证据；真实素材视觉效果仍为“待真机验证”。
