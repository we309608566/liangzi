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
