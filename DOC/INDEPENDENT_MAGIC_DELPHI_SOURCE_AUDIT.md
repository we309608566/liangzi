# 独立 Magic 实体：Delphi 原版源码核验

## 核验基线

- 仓库：`lzxsz/MIR2`
- 固定 commit：`98711dad31567d9a7e272956f6c5a2487000848`
- 客户端目录：`GameOfMir/Client/`
- 关键文件：
  - `Actor.pas`
  - `PlayScn.pas`
  - `magiceff.pas`

本文件记录的是固定 commit 中可直接定位的源码事实。未被源码证实的行为仍标为待核验，不以其他 Mir 客户端惯例补齐。

## 1. 调用链和真实函数签名

`Actor.pas` 的 `THumActor.Run` 在施法帧达到 `m_nSpellFrame - 1` 时，调用：

```pascal
PlayScene.NewMagic(
  self, ServerMagicCode, EffectNumber,
  m_nCurrX, m_nCurrY, TargX, TargY, Target,
  EffectType, Recusion, AniTime, bofly
);
```

调用之后，Actor 根据 `bofly` 选择施法音效，并清零 `m_CurMagic.ServerMagicCode`。

源码位置：[Actor.pas#L2585-L2620](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/Client/Actor.pas#L2585-L2620)

`TPlayScene.NewMagic` 的真实声明：

```pascal
procedure NewMagic(
  aowner: TActor;
  magid, magnumb, cx, cy, tx, ty, targetcode: integer;
  mtype: TMagicType;
  Recusion: Boolean;
  anitime: integer;
  var bofly: Boolean
);
```

重要差异：`bofly` 是 `var` 输出参数，不是传入的实体类型参数；`Target` 在这里以整数 `targetcode` 传递，并通过 `FindActor(targetcode)` 查找目标 Actor。

源码位置：[PlayScn.pas#L1497-L1528](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/Client/PlayScn.pas#L1497-L1528)

## 2. NewMagic 的实际职责和集合归属

函数先将起点、目标地图坐标转换为屏幕坐标；当 `magnumb > 0` 时，通过 `GetEffectBase(magnumb - 1, 0, wimg, effnum)` 解析图像库和帧基址，否则使用 `-magnumb` 作为帧基址。随后按 `TMagicType` 分支创建不同实体。

创建成功后，统一写入目标地图坐标（若有目标 Actor，则改用目标 Actor 当前地图坐标）、施法者 `MagOwner`，最后加入 `m_EffectList`。

**关键纠正：** `NewMagic` 不会因为 `bofly = TRUE` 就把实体加入 `m_FlyList`。它的实体最终统一加入 `m_EffectList`。`bofly` 在 Actor 调用端用于选择施法音效。另一个独立入口 `TPlayScene.NewFlyObject` 才会将飞行对象加入 `m_FlyList`。

源码位置：
- [PlayScn.pas#L1497-L1775](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/Client/PlayScn.pas#L1497-L1775)
- [PlayScn.pas#L1791-L1815](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/Client/PlayScn.pas#L1791-L1815)

场景确实维护三个不同集合：
- `m_GroundEffectList`：逐帧 Run；绘制在地图底层瓦片之后、角色主体之前。
- `m_FlyList`：逐帧 Run；在地图逐行绘制过程中按 `meff.Ry` 插入。
- `m_EffectList`：逐帧 Run；在角色绘制 pass 之后统一绘制。

三个集合分别由场景循环更新和清理。不能将所有 Magic 统统塞进人物附着层，也不能仅凭 `bofly` 将 NewMagic 产物改放到 FlyList。

源码位置：
- [PlayScn.pas#L1010-L1050](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/Client/PlayScn.pas#L1010-L1050)
- [PlayScn.pas#L1180-L1195](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/Client/PlayScn.pas#L1180-L1195)
- [PlayScn.pas#L1290-L1330](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/Client/PlayScn.pas#L1290-L1330)
- [PlayScn.pas#L1330-L1410](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/Client/PlayScn.pas#L1330-L1410)

## 3. 原版实体类型和参数含义边界

`magiceff.pas` 定义的 `TMagicType` 包括：

`mtReady, mtFly, mtExplosion, mtFlyAxe, mtFireWind, mtFireGun, mtLightingThunder, mtThunder, mtExploBujauk, mtBujaukGroundEffect, mtKyulKai, mtFlyArrow, mt12, mt13, mt14, mt15, mt16`。

`TMagicEff` 保存服务端 Magic ID、施法者、目标 Actor、图像库、帧基址、起点/目标/飞行坐标、方向、循环标志、爆炸帧数、帧间隔和动画游标等状态。存在 `TFlyingAxe`、`TFlyingBug`、`TFlyingArrow`、`TFlyingFireBall`、`TCharEffect`、`TMapEffect`、`TFireGunEffect`、`TExploBujaukEffect`、`TBujaukGroundEffect` 等派生类。

源码位置：[magiceff.pas#L155-L325](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/Client/magiceff.pas#L155-L325)

参数边界：
- `magid`：保存为 `ServerMagicId`，并用于 NewMagic 的重复实体检查；不等于已证实的资源帧编号。
- `magnumb`：EffectNumber；用于资源查找和具体分支。
- `cx, cy, tx, ty`：地图坐标，先转成屏幕坐标传给实体；实体同时保存目标地图坐标。
- `targetcode`：经 `FindActor` 得到 `TargetActor`，允许为空。
- `mtype`：决定实体类型和初始化分支。
- `Recusion`：原版拼写保留。基类在部分飞行/效果类型中将它赋给 `Repetition`（动画循环）；爆炸类型则将 `Repetition` 设为 false。因此不能直接解释成“连锁生成次级魔法”。
- `anitime`：基类保存到 `RepeatTime`。当前追踪到的核心 Run/Shift 路径没有证明它就是帧间隔或动画总时长，暂不赋予这两种含义。
- `bofly`：NewMagic 的输出标志。源码中它影响 Actor 端的音效选择；它不直接决定 NewMagic 最终进入哪个集合。

## 4. 原版运动、命中和销毁

基类构造时，按 `TMagicType` 初始化帧数、循环和是否已固定为爆炸状态；设置 `EffectBase`、`MagExplosionBase`、起点、目标、方向和时间戳。默认 `NextFrameTime` 为 50ms，默认爆炸帧基址为 `EffectBase + EXPLOSIONBASE`（常量值 170）。

`TMagicEff.Shift` 的源码行为：
1. 按 `NextFrameTime` 推进帧；循环实体回到起始帧，非循环实体播放到末帧后返回结束。
2. 尚未固定为爆炸状态时，若有 `TargetActor`，每次更新重新读取目标 Actor 屏幕坐标，调整速度并追踪目标。
3. 有目标 Actor 时，以距离阈值、距离不再缩小和 16 方向变化检测越过目标；命中后切换 `FixedEffect`，重置爆炸帧游标并播放施法者爆炸音效。
4. 没有目标 Actor 时，使用初始起点和目标坐标按时间计算飞行位置；这一路径没有同样的目标 Actor 命中分支。
5. 固定爆炸状态下，有目标 Actor 则跟随目标当前坐标；无目标 Actor 则定位到目标坐标并修正玩家视口位移。

`TMagicEff.Run` 调用 `Shift`，并以运行超过 10,000ms 作为兜底结束条件。

源码位置：
- [magiceff.pas#L405-L560](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/Client/magiceff.pas#L405-L560)
- [magiceff.pas#L703-L907](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/Client/magiceff.pas#L703-L907)

## 5. 资源库选择：已启用代码与注释代码必须区分

`GetEffectBase(mag, mtype, ...)` 的活动分支：
- `mtype = 0`：Effect 索引属于源码列出的 Magic2 特例集合时选择 `g_WMagic2Images`；其他情况选择 `g_WMagicImages`。在 `EffectBase` 表范围内再取对应基址。
- `mtype = 1`：选择命中特效表；索引达到 5 时切换到 `g_WMagic2Images`。
- `NewMagic` 的具体分支还可能覆盖 `MagExplosionBase`、`NextFrameTime`、`ExplosionFrame` 和 `ImgLib`。例如 34、40、45、47、48、49 等分支会在有返回图像库时替换为 Magic2 图像库。

**活动分支纠正：** 在本固定 commit 的 `magiceff.pas` 中，`GetEffectBase` 的 `mag=31` → `FrmMain.WMon21Img`、`mag=36` → `FrmMain.WMon22Img`、`mag=80..82/89` → `FrmMain.WDragonImg` 都是活动代码，不在注释块内。此前将这些分支误判为注释代码的记录已撤销。`PlayScn.NewMagic` 中的怪物专属 `mt13` 分支需单独按其自身源码状态判断，不能与 `GetEffectBase` 的活动分支混为一谈。

源码位置：
- [magiceff.pas#L330-L403](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/Client/magiceff.pas#L330-L403)
- [PlayScn.pas#L1520-L1750](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/Client/PlayScn.pas#L1520-L1750)

本次追踪没有证明 NewMagic 通过 Magic.ini 查询 ServerMagicCode。当前可确认的直接路径是 EffectNumber（magnumb）进入 GetEffectBase；不要先实现未经证实的 Magic.ini 映射。

## 6. 对 ybmir2-preview 的实现约束

- 保持 `HumSpellCastRuntime`、`HumSpellEffectSceneBuilder` 原样，不把独立 Magic 实体并入 Hum 附着层。
- 新建独立 Magic 运行时和场景集合；以原版 `m_EffectList`、`m_GroundEffectList`、`m_FlyList` 的职责差异为依据，而不是只按 `bofly` 分类。
- 资源解析必须显式区分活动映射、被注释的历史映射和未知映射；未知时返回未解析结果并记录诊断，不静默回退到其他库。
- 将 `Recusion` 保留为原始字段名或明确命名为 `repeatAnimation`（需保留原始输入）；不能实现未经源码支持的链式递归。
- `AniTime` 暂时只保留原始值，不擅自当成帧时间。
- 先以可注入帧组配置实现可测的动画时钟和运动状态；原版各 EffectNumber/EffectType 的配置逐项从 NewMagic 分支提取。
- Y 排序和图层归属按原版不同集合的更新/绘制 pass 实现；不要将所有实体统一放在 Actor 之后。
- 现有 Hum 施法附着 runtime 的测试和行为不得因本模块改动而回归。

## 7. 尚待追踪的工作

1. 完整整理 NewMagic 中所有 `TMagicType` / `magnumb` 分支的初始化参数表。
2. 追踪 `NewFlyObject` 的所有调用点，确认 `m_FlyList` 与 `NewMagic` 实体的实际使用边界。
3. 全仓库检索 `TCharEffect`、`TMapEffect`、`TNormalDrawEffect` 等派生类的构造和入列调用，补齐非 NewMagic 的特效入口。
4. 对照 ybmir2-preview 当前 native library ID 与缓存接口，设计独立 Magic 的帧组资源引用。
5. 实现独立实体/管理器、单元测试，再接入画布渲染。
6. Android 真机验证仍未完成；CI 通过不代表资源显示、坐标、混合和动画已在设备上验证。


## 8. 完整静态资源基址表已落入 Android 工程

新增 `DelphiMagicEffectMap.kt`，逐项录入活动源码中的 49 项 `EffectBase[0..48]` 与 8 项 `HitEffectBase[0..7]`。索引保持 Delphi 零基语义：`PlayScn.NewMagic` 将服务端 EffectNumber（magnumb）减 1 后传给 `GetEffectBase`。

活动图库选择分支也完整保留：
- 普通 Magic2 索引集合：8、27、33..35、37..39、41..48。
- 索引 31 选择 Mon21；索引 36 选择 Mon22。
- 索引 80..82、89 选择 Dragon；80、81 的帧基址受世界坐标条件影响，82 固定为 180，89 固定为 350。
- 其他索引默认选择 Magic；表外索引的 EffectBase 不伪造为已知值。
- 命中特效类型 1 使用 HitEffectBase；索引 5 及以上选择 Magic2。

该静态表只复刻源码已明确给出的资源库与帧基址，不将其扩展成未经逐分支追踪的帧数、帧间隔、循环或绘制层级。对应单元测试覆盖全部 49+8 个表项及 Mon21/Mon22/Dragon 坐标分支。


## 9. 固定坐标爆炸效果表扩展

继续逐项对照 `TPlayScene.NewMagic` 的活动 `mtExplosion` 分支后，静态预览表新增三项固定坐标效果：

| EffectNumber | MagExplosionBase | ExplosionFrame | NextFrameTime |
|---:|---:|---:|---:|
| 40 | 620 | 20 | 100 ms |
| 48 | 1060 | 40 | 50 ms |
| 49 | 1110 | 10 | 100 ms |

三项均在对应分支中将 `TargetActor := nil`，因此按目标地图坐标播放；其 EffectNumber - 1 索引分别命中 Magic2 选择集合。帧基址、帧数与间隔均来自 `PlayScn.NewMagic` 的显式赋值，不使用 Magic.DB 的 Delay 字段推算。当前静态表仍只收录固定坐标且帧参数完整明确的分支；目标 Actor 跟随、飞行和命中后爆炸的动态效果暂不伪装成静态帧组。

对应源码：[PlayScn.pas#L1424-L1585](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/Client/PlayScn.pas#L1424-L1585)


## 10. 特殊 EffectType 分派表（不等同于静态帧组）

新增 `DelphiMagicDispatchTable`，将 `PlayScn.NewMagic` 中非普通固定爆炸分支转成可测试的源码分派元数据。它只记录源码明确赋值的字段；未从对应派生类构造函数确认的帧数、帧间隔和运动参数保持 null，不虚构可播放动画。

| TMagicType ordinal | 分支 | 源码确认内容 | 运行模式 |
|---:|---|---|---|
| 4 | mtFireWind | `meff := nil`，无效果 | NO_EFFECT |
| 5 | mtFireGun | `TFireGunEffect.Create(930,...)` | FIRE_GUN |
| 6 | mtLightingThunder | `TLightingThunder.Create(970,...,target)` | LIGHTING_THUNDER / 跟随目标 |
| 7 | mtThunder | `TThuderEffect.Create(10,...)`，6帧，Magic2 | THUNDER |
| 8 | mtExploBujauk, Effect 10/17 | 起始基址1160；爆炸基址1360/1540 | EXPLO_BUJAUK / 跟随目标 |
| 9 | mtBujaukGroundEffect, Effect 11/12/46 | 基址1160；帧数16/16/24 | BUJAUK_GROUND |
| 13 | 怪物专用 Effect 32/37 | Mon21基址3580、Mon22基址3520；20ms；Light 3/5 | MONSTER_TARGET_EFFECT |
| 14 | mt14 | Thunder基址140，10帧，Magic2 | THUNDER |
| 15 | mt15 | `TFlyingBug`，目标Actor | FLYING_BUG / 投射物跟随目标 |

注意：所有这些 `NewMagic` 创建的实体在该函数末尾仍加入 `m_EffectList`；`mt15` 的 `bofly := TRUE` 并不会把它移入 `m_FlyList`。真正加入 `m_FlyList` 的是独立入口 `NewFlyObject`。这一区别在 Kotlin 分派元数据中保留为运行类型/目标模式，而不是错误地按 `bofly` 改集合。

单元测试覆盖上述分支、EffectNumber 子分支、明确的无效果分支，以及未知编号拒绝解析。该表仍不是完整运行时；下一阶段需要逐个移植 `TFireGunEffect`、`TThuderEffect`、`TLightingThunder`、`TExploBujaukEffect`、`TBujaukGroundEffect`、`TFlyingBug` 的构造、Run/Shift 与 DrawEff。

源码：[PlayScn.pas#L1497-L1775](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/Client/PlayScn.pas#L1497-L1775)、[magiceff.pas](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/Client/magiceff.pas)


### 10.1 分阶段资源与火焰喷射时间线补充

进一步追踪派生类的 `DrawEff` / `Run` 后，修正分派模型：一个实体在飞行阶段与爆炸阶段可能切换图库，不能只保留单个 `libraryKey`。

- `TBujaukGroundEffect`：飞行阶段使用基类默认 Magic 图库和起始基址 1160；Effect 11/12 爆炸分别使用 `1160 + 16*10 = 1320`、`1160 + 18*10 = 1340`；Effect 46 爆炸阶段调用 `GetEffectBase(45, 0)`，切换到 Magic2，帧基址为 `940 + 10 = 950`。三者爆炸帧数分别 16/16/24，构造器帧间隔 50ms。
- `TExploBujaukEffect`：飞行阶段帧组为 3 帧，帧间隔 50ms；命中后爆炸帧数取基类默认 `ExplosionFrame=10`，爆炸帧基址由 NewMagic 覆盖为 1360/1540。分派对象记录的是爆炸阶段 10 帧，不把飞行帧组混为同一帧数。
- `TFireGunEffect`：构造器明确设置 50ms 更新间隔；`FIREGUNFRAME=6` 是喷火轨迹节点数量，不是普通顺序帧组；持续喷射超过 800ms 或施法者与当前实体距离达到源码阈值后停止生成新节点，再等待轨迹节点消退。

Kotlin 分派元数据因此增加独立的 `explosionLibraryKey`、`explosionFrameBase`、`trailNodeCount` 和 `emissionDurationMs`，避免把分阶段图库和喷火轨迹错误压扁成一个静态动画。源码：[magiceff.pas#L1150-L1450](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/Client/magiceff.pas#L1150-L1450)


## 10. 特殊 EffectType 的分阶段参数

特殊分支元数据现将初始投射阶段与固定爆炸/命中阶段的帧数分开记录，避免把子类构造器的 `frame` 与 `ExplosionFrame` 混成一个值。

| EffectType | EffectNumber | 初始帧数 | 爆炸/固定阶段帧数 | 帧间隔 | 说明 |
|---|---:|---:|---:|---:|---|
| mtThunder (7) | 9 | — | 6 | 50 ms（基类默认） | Magic2，固定地图坐标 |
| mtExploBujauk (8) | 10 / 17 | 3 | 10 | 50 ms | 追踪目标，爆炸基址分别 1360 / 1540 |
| mtBujaukGroundEffect (9) | 11 / 12 | 3 | 16 | 50 ms | 飞向固定地图坐标后爆炸，基址 1320 / 1340 |
| mtBujaukGroundEffect (9) | 46 | 3 | 24 | 50 ms | 爆炸阶段改用 Magic2，基址 950 |
| mt13 (13) | 32 / 37 | 20 | — | 20 ms | 分别使用 Mon21 / Mon22，跟随目标 Actor |
| mt14 (14) | 任意非负值 | — | 10 | 50 ms（基类默认） | Magic2，基址 140 |

火焰喷射 `mtFireGun` 的 50ms 是节点更新间隔；6 个尾迹节点不是单个精灵动画的帧数。源码中的 800ms 是停止发射的时间门限，之后尾迹仍继续衰减，因此代码字段命名为 `emissionDurationMs`，不代表整个实体生命周期。

`mtLightingThunder` 使用基类默认的 50ms、10 帧状态时钟；其 `DrawEff` 只在 `curframe < 6` 时绘制可见帧，状态帧数和可见帧数不可混为一谈。

源码依据：
- [magiceff.pas#L1-L155](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/Client/magiceff.pas#L1-L155)（常量、类型与 FIREGUNFRAME）
- [magiceff.pas#L405-L475](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/Client/magiceff.pas#L405-L475)（基类初始化分支）
- [magiceff.pas#L1080-L1260](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/Client/magiceff.pas#L1080-L1260)（火焰喷射、雷电、步步高及地面特效子类）
- [PlayScn.pas#L1520-L1750](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/Client/PlayScn.pas#L1520-L1750)（NewMagic 分派参数）

本节只记录静态 dispatch 元数据；尚未实现这些动态子类的完整移动、碰撞、跟随、尾迹衰减与绘制逻辑。


## 11. 首个可执行投射状态机

新增 `DelphiProjectileRuntime`，实现 `TMagicEff.Shift` 的一段可独立验证子集，适用于已具备完整帧元数据的 `TExploBujaukEffect` 与 `TBujaukGroundEffect`：

- 固定地图目标按 Delphi 的初始速度向量和 `900` 时间分母推进。
- Actor 目标每次 tick 更新目标屏幕坐标，按 `700` 时间分母推进，并按源码的十分之一差值平滑速度向量。
- Actor 命中判定包括 15 像素范围、距离不再缩短以及 16 方向穿越判定；0/15 方向环绕不算穿越。
- 地面特效按源码的到达/越过条件切换爆炸阶段。
- 初始投射帧循环；爆炸帧单向推进并停留在最后一帧后结束。
- 帧时钟沿用 Delphi 严格大于 `NextFrameTime` 的判断；Delphi Round 使用 ties-to-even 语义。
- 每个阶段单独携带素材库 key，Effect 46 爆炸阶段可从 Magic 切换到 Magic2。

`fromDispatch` 只接受两阶段帧基址、帧数、帧间隔和目标模式均已明确的分派行；资料不完整时返回 null，不补造参数。

测试覆盖固定目标速度、Actor 跟踪、命中/越过判定、方向环绕、阶段帧时钟、结束帧保持以及 Magic → Magic2 库切换。

边界：该状态机尚未接入游戏场景实体管理器；调用者仍需提供真实的屏幕坐标、Actor 当前坐标及 Delphi 方向计算结果。尚未实现地图碰撞、音效、火焰六节点尾迹、FlyingBug/Dragon 特效和完整绘制偏移。它是源码驱动的独立逻辑模块，不应描述为完整游戏特效复刻。

源码依据：
- [magiceff.pas#L405-L475](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/Client/magiceff.pas#L405-L475)
- [magiceff.pas#L620-L910](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/Client/magiceff.pas#L620-L910)
- [magiceff.pas#L1220-L1265](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/Client/magiceff.pas#L1220-L1265)


## 12. 火焰喷射六节点尾迹运行时

新增 `DelphiFireGunTrailRuntime`，移植 `TFireGunEffect.Run` 的六节点状态：固定 6 个节点；每次严格超过 50ms 更新；喷射时间门限为 `now - firetime > 800`；施法者与当前效果地图单元的 X/Y 距离达到 5 格也停止喷射。首次触发停止条件的 Run 仍生成最后一个节点，因为原版在进入 `if not OutofOil` 分支后才设置 `OutofOil`。停止后节点继续按 `FireNumber` 衰减，可见范围为 1..6，帧号为 `FireNumber - 1`；原版循环只遍历节点 0..4 并向后移位，本实现保留该边界。

单元测试覆盖严格 50ms、800ms 门限、施法者距离、帧号映射及尾迹结束。

**集成边界：** 当前是独立可测试的运行时状态，还未接入 `MagicEntityManager` 多类型实体列表或 Native 绘制命令，不能称为已在画布中显示。

源码：[magiceff.pas#L1-L155](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/Client/magiceff.pas#L1-L155)、[magiceff.pas#L1130-L1198](https://github.com/lzxsz/MIR2/blob/98711dad31567d9a7e272956f6c5a2487000848/GameOfMir/Client/magiceff.pas#L1130-L1198)
