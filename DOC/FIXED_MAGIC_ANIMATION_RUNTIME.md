# 固定坐标 Magic 动画运行时与独立渲染通道

## 本阶段范围

只实现独立、固定坐标、按帧组播放的 Magic 动画实例。明确不实现：
- 飞行、位移、路径插值、目标跟踪、碰撞；
- 朝向计算、多段投射物状态机；
- 连锁/递归创建子 Magic；
- 将独立 Magic 并入 `HumSpellCastRuntime` 人物附着层。

## Kotlin 运行时

- `MagicDef.kt`：技能定义包含 `magicId/name/wilAssetKey/startIndex/frameCount/frameTimeMs/loop/layer`。
- `MagicEntity.kt`：实例独立持有 `x/y`，定义不再存放实例坐标；使用 nullable tick 时间戳，0 是合法时间值。
- `MagicEntityManager.kt`：只管理添加、创建、tick、结束实例清理和生命周期快照；不负责排序。
- `HumActorSceneRenderer.collectMagicDrawList()`：收集实例并按 layer、Y、X 排序为独立 `MagicDrawCmd`。
- 非循环实例在最后一帧完整保留一个帧间隔后结束，Manager 在 tick 后删除。

## 资源库标识与真实资源注册

`MagicDef.wilAssetKey` 是必填项，当前允许由资源注册侧解析的 key：
- `Magic` → `HumLibraryRegistry` 的 `WMagicImages` → 已打开的 `Data/Magic.wil + Magic.wix`；
- `Magic2` → `WMagic2Images` → 已打开的 `Data/Magic2.wil + Magic2.wix`。

Native ID 不在 MagicDef 中硬编码。渲染时由 `HumLibraryRegistry.resolveMagicAssetKey` 查询已成功打开的库；缺失或未打开的 key 不会被猜测为其他库。

## Magic.ini 加载策略

当前仓库没有 `mir2/Data/Magic.ini` 样本，也没有已核验的原版字段顺序。Delphi 固定 commit 的源码追踪亦未证明 `NewMagic` 通过 ServerMagicCode 读取 Magic.ini。

因此：
- `loadFromIni(path)` 检查文件存在后明确抛出“格式尚未核验”，不会假设逗号分隔或悄悄返回空表；
- `loadFromIni(path, parseVerifiedLine)` 提供解析器注入入口，只有调用方提供按真实样本核验的解析函数后才会加载；解析成功后整体替换 registry，失败时保留旧 registry；
- `registerTestDef` 仅供少量调试/临时校验使用，注释明确标记“待原版INI真实数据替换”；仓库不附带虚构魔法数据；
- 未知 magicId 抛出明确的 `NoSuchElementException`。

## Native 绘制通道现状

已新增 `nativeRenderMagicScene` 独立 JNI 入口，并扩展 `MirCanvas.renderScene(..., clearBeforeDraw)`：
- 复用现有 WIL parser、多图库帧缓存、DecodedSprite、GL 纹理及 hotX/hotY 绘制函数；
- Magic 批次由 Kotlin 按 layer/Y/X 排序，JNI 保留该顺序；
- Magic pass 不清屏，避免擦除同一帧已绘制的 Hum 场景；
- Magic 不追加到 Hum parts，也不访问 `HumSpellCastRuntime`。

**当前渲染排序边界：** 现有 Hum 渲染器把一个角色的全部部件作为单次批次绘制，Magic pass 随后叠加在 Hum 批次之上。虽然 Magic 批次内部已按 layer/Y/X 排序，但当前架构尚未把 Actor 世界实体和 Magic 实例转换为同一个全局可交错队列，因此还不能宣称已实现“Actor 与 Magic 全局 layer/Y 合并排序”。若要达到该验收，需要先把 Actor 的场景实体边界/层级绘制命令暴露出来，而不是把 Magic 塞进人物部件列表。

## 当前未完成项 / 实测边界

- 没有真实 Magic.ini 样本，不能填入原版技能清单和帧组数据。
- 当前 UI 尚未增加 Magic.ini 加载按钮、技能 Spinner、自动连续播放开关；没有真实配置时不会展示虚构技能列表。
- 已接入 Magic-only 画布渲染入口：当没有 Hum Actor 预览、但管理器存在 Magic 实例时，先清画布再绘制独立 Magic 批次。Hum 场景存在时仍在 Actor 批次后绘制 Magic。
- GL 的 hotX/hotY 复用现有 Sprite 绘制实现；尚未用原版 Magic 实际帧验证锚点方向和坐标基准。
- CI 和 Android 真机验证需要以最新提交对应的 Actions 结果及手机实际运行结果为准；本文件不把源码实现等同于通过验收。

## Delphi Magic 锚点公式（已按源码核对）

原先提出的简单 `drawX - hotX` 不能直接套到当前 GL 接口：当前 `drawSpriteAtOrigin` 的行为是 `left = originX + hotX`、`top = originY + hotY`。

固定位置效果的 Delphi 原版绘制公式可在固定 commit 的 `GameOfMir/MirClient/magiceff.pas` 中核验：
- `TMapEffect.DrawEff` 先调用 `GetCachedImage(EffectBase + curframe, px, py)`；
- 随后绘制位置为 `FlyX + px - UNITX div 2`、`FlyY + py - UNITY div 2`。
- `TMagicEff.DrawEff` 的固定爆炸分支同样采用这套中心格偏移。
- `Grobal2.pas` 定义 `UNITX=48`、`UNITY=32`、`HALFX=24)、`HALFY=16`。

因此当前 Magic pass 传给 GL 的 origin 已调整为：
`originX = drawX - anchorX - 24`，
`originY = drawY - anchorY - 16`。
GL 再加 WIL 帧记录中的 hotX/hotY，最终对应 Delphi 的 `FlyX + px - 24`、`FlyY + py - 16`。这里的 `drawX/drawY` 表示 Delphi 屏幕锚点坐标，不是已经计算好的 bitmap 左上角。

源码：
- [magiceff.pas / TMapEffect.DrawEff](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/MirClient/magiceff.pas)
- [Grobal2.pas / UNITX, UNITY](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/MirClient/Grobal2.pas)

该公式是源码静态核对结果，仍需真实 Magic 帧与原版运行画面对照，不能写成真机验证通过。
