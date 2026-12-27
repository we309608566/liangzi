# Magic.DB 与固定位置动画映射核验

## 数据来源

- 服务端仓库：`we309608566/mir2`
- 数据文件：`mirserver/Mud2/DB/Magic.DB`
- 文件大小：18,432 bytes
- 文件头记录数：56
- 字段数：46
- 固定记录宽度：200 bytes
- 字符字段：GBK；数值字段：4-byte little-endian Paradox integer（最高位符号偏置）
- Delphi 客户端基线：`lzxsz/MIR2` commit `98711dad31567d9a7e272956f6c5a2487000848`

数据库字段目录中确认存在 `MagID`、`MagName`、`EffectType`、`Effect`、`Delay` 等字段。服务端 `LocalDB.pas / TFrmDB.LoadMagicDB` 通过 `select * from Magic` 加载这些字段，其中：
- `MagId` → `TMagic.wMagicId`
- `MagName` → `TMagic.sMagicName`
- `EffectType` → `TMagic.btEffectType`
- `Effect` → `TMagic.btEffect`
- `Delay` → `TMagic.dwDelayTime`

该表的训练字段有 NeedL1..NeedL15 / L1Train..L15Train，而此 Delphi 版本的 TMagic 运行时记录只保留 0..3 四个训练级别；服务端加载代码只取前三个训练级别，并把第 3 级复制到第 4 槽。不要把整个数据库物理字段布局直接等同于 TMagic 内存记录布局。

## 字段语义

- `MagID` 是服务端技能身份编号。
- `EffectType` 是客户端 `TMagicType` 枚举序数。
- `Effect` 是客户端 `NewMagic` 的 `magnumb` / EffectNumber。
- `Delay` 是技能数据延迟字段，不是客户端动画逐帧间隔。

客户端接收链在 `Actor.pas` 中把 `SM_MAGICFIRE.msg.y` 映射到 `EffectType`，把 `msg.dir` 映射到 `EffectNumber`；服务端 `Magic.pas` / `ObjBase.pas` 通过 `MakeWord(EffectType, Effect)` 组合和拆分这两个字段。

## 已核验的固定位置映射

只有当数据库记录的 EffectType/Effect 与 Delphi 活动分支匹配，且该分支明确把 TargetActor 设为 nil 或直接使用固定坐标，才进入本目录。动画帧间隔来自客户端源码，不取数据库 Delay。

| MagID | 技能名 | EffectType | Effect | 素材库 | 起始帧 | 帧数 | 帧间隔 |
|---:|---|---:|---:|---|---:|---:|---:|
| 23 | 爆裂火焰 | 2 (mtExplosion) | 21 | Magic | 1660 | 20 | 80ms |
| 29 | 群体治疗术 | 2 (mtExplosion) | 27 | Magic | 1800 | 10 | 80ms |
| 38 | 群体施毒术 | 2 (mtExplosion) | 27 | Magic | 1800 | 10 | 80ms |
| 33 | 冰咆哮 | 2 (mtExplosion) | 31 | Magic | 3850 | 20 | 80ms |
| 47 | 火龙烈焰 | 2 (mtExplosion) | 45 | Magic2 | 920 | 20 | 100ms |
| 51 | 飓风破 | 2 (mtExplosion) | 47 | Magic2 | 1010 | 20 | 100ms |
| 11 | 雷电术 | 7 (mtThunder) | 9 | Magic2 | 10 | 6 | 50ms |
| 37 | 群体雷电术 | 7 (mtThunder) | 9 | Magic2 | 10 | 6 | 50ms |
| 202 | 雷电术 | 7 (mtThunder) | 9 | Magic2 | 10 | 6 | 50ms |

注意：数据库中的 MagID=29 和 MagID=38 使用同一个 EffectType/Effect，因此复用同一动画映射；不能因为技能身份不同就重复造不同帧组。

### Delphi 分支证据

- `PlayScn.pas / TPlayScene.NewMagic` 的 `mtExplosion`：
  - Effect 21：`MagExplosionBase=1660`、`TargetActor=nil`、80ms、20 帧。
  - Effect 27：`MagExplosionBase=1800`、`TargetActor=nil`、80ms、10 帧。
  - Effect 31：`MagExplosionBase=3850`、`TargetActor=nil`、80ms、20 帧。
  - Effect 45：`MagExplosionBase=920`、`TargetActor=nil`、100ms、20 帧。
  - Effect 47：`MagExplosionBase=1010`、`TargetActor=nil`、100ms、20 帧。
- `GetEffectBase` 对 Effect 45/47 的索引分别使用 `mag=44/46`；活动分支选择 `g_WMagic2Images`。虽然索引超过当前活动 EffectBase 表范围，NewMagic 对这两项显式覆盖了爆炸帧基址。
- `mtThunder` 分支创建 `TThuderEffect.Create(10, sctx, scty, nil)`，随后设置 6 帧并显式指定 `g_WMagic2Images`。基类默认帧间隔为 50ms。

## 明确排除

- EffectType=1 / mtFly：飞行效果。
- EffectType=6 / mtLightingThunder：按 Dir16 取方向帧组，且绘制位置依赖施法者。
- EffectType=8 / mtExploBujauk：移动后爆炸。
- EffectType=9 / mtBujaukGroundEffect：移动后地面爆炸。
- EffectType=2 但 NewMagic 分支把 TargetActor 设为具体 target 的条目（例如 Effect 18、26、30、34）：目标跟随，不属于固定坐标播放。
- EffectType=2 的默认分支没有显式清空 TargetActor；即使当前某条数据可能传入空 target，也不据此擅自扩展映射。
- 数据库中存在、但没有活动 NewMagic 初始化分支或没有确定素材/帧组的效果编号：保持未映射。

## 项目实现

- `MagicAnimationCatalog.kt` 保存固定位置动画映射。
- `ServerMagicRecord` 分离服务端技能身份与效果编号。
- `MagicAnimationCatalog.resolve` 只按 `(EffectType, Effect)` 查找，不按 MagID 或 Delay 推算动画。
- 当前不把 layer 数值塞进映射，因为尚未核实 Magic 与 Actor 图层的原版数值对应。
- 当前不实现 Paradox DB 文件读取器；本次数据来自仓库中的真实 DB 样本人工/结构化核验，运行时导入流程仍待后续确定。

## 尚未完成

1. 对 Magic.DB 的 Paradox 页面/记录解析实现自动化单测，避免以后手工抄录数据。
2. 对照完整数据库所有 56 条记录，建立“固定位置 / 目标跟随 / 飞行 / 未知”分类清单。
3. 获取 Git LFS 的 Magic.wil / Magic2.wil 实体内容，核对真实帧图像、热区偏移和帧组边界。
4. 使用 Android 真机验证帧播放和锚点；CI 通过不代表真机画面验收。

## 服务端成品参考边界（后续研究约束）

本项目仓库中的 `mirserver/` 是已经完成的 Mir2 服务端成品部署目录，不是服务端源码工程。不得把其中的 EXE、DLL、配置、数据库或目录结构描述为可供源码级分析的服务端实现。

允许使用的证据：
- `mirserver/Mud2/DB/Magic.DB` 等数据库：证明该成品所携带的技能/物品/怪物记录、字段和值；字段语义仍需结合已核实的数据字典或客户端协议定义。
- `Config.ini` 等配置：证明该成品部署时配置的参数和组件关系，不自动证明运行时所有分支行为。
- `LoginSrv`、`RunGate`、`Mir200` 等目录与可执行文件：证明发行包包含这些运行组件，可用于设计实际运行观察与联调步骤；不能据目录名推断内部实现。
- 实际运行观察、日志、网络交互和用户提供的测试记录：可作为运行行为证据，必须注明观察条件和版本。

不允许的推断：
- 不从数据库字段值直接推导服务端内部算法或执行顺序。
- 不把配置项名称直接当成已验证的运行行为。
- 不把服务端技能 `MagID`、`EffectType`、`Effect` 直接等同于客户端 WIL 帧索引。
- 不用服务端成品替代 Delphi 客户端源码对动画帧组、帧间隔、锚点、图层和播放生命周期的核验。

后续每项结论标记为以下一种：
1. **数据事实**：可由成品数据库/配置直接读取。
2. **运行观察**：在明确版本和条件下实际观察到。
3. **客户端源码事实**：由固定 Delphi commit 的具体代码分支确认。
4. **待验证推断**：尚未获得上述证据，不得进入默认动画映射。

当前 `MagicAnimationCatalog` 只收录有客户端源码分支证据的映射；服务端数据库只用于关联技能身份和效果参数。此边界优先于本文件中任何容易被误读为“服务端源码已核验”的表述。

## 2026-12-27 二进制与源码复核记录

本轮直接重新读取 GitHub 上的 `mirserver/Mud2/DB/Magic.DB`（不是根据旧报告复述）：
- 实际解码字节数：18,432 bytes。
- 文件头 little-endian WORD：offset 0 = 200（记录宽度）；offset 6 = 56（记录数）。
- Git blob SHA：`fa8effc231bb77dee26a345e8c3a8df35e555155`。
- 这次复核确认文件长度、记录宽度和记录数；没有据此声称已完成全部 56 条记录的 Paradox 字段解析。

Delphi 客户端固定 commit 的具体位置：
- `PlayScn.pas`：`TPlayScene.NewMagic` 从第 1497 行开始；第 1516 行先以 `magnumb - 1` 调用 `GetEffectBase`。这里的 Effect 编号不是 WIL 帧起点。
- `mtExplosion` 分支：Effect 21 在第 1558 行设置起点 1660、20 帧、80ms、`TargetActor := nil`；Effect 27 在第 1576 行设置起点 1800、10 帧、80ms、`TargetActor := nil`；Effect 31 在第 1594 行设置起点 3850、20 帧、80ms、`TargetActor := nil`；Effect 45 在第 1627 行设置起点 920、20 帧、100ms、`TargetActor := nil`；Effect 47 在第 1638 行设置起点 1010、20 帧、100ms、`TargetActor := nil`。
- 同一分支中 Effect 18、26、30 明确把 `TargetActor` 设为实际目标，因此即使有明确帧起点，也不属于固定位置映射。
- `mtThunder` 分支在第 1683 行附近创建 `TThuderEffect.Create(10, sctx, scty, nil)`，随后设置 6 帧并指定 `g_WMagic2Images`；它使用的是 Thunder 专用效果类，不是按普通 `mtExplosion` 分支处理。
- `magiceff.pas`：`TMagicEff.Create` 从第 405 行开始；基础帧间隔在构造初始化中设为 50ms（第 685 行）。`TThuderEffect.Create` 位于第 1210 行，继承传入的 effect base，并把目标设为传入对象（此处为 nil）。

以上行号均对应 `lzxsz/MIR2` commit `98711dad31567d9a7e272956f6c5a2487000848`。数据库复核是数据事实；动画参数与生命周期判断是客户端源码事实。尚未完成完整 Paradox 自动解析和全部 56 条记录分类。

### 播放生命周期补充核验

继续检查 `magiceff.pas` 后，固定位置判定与播放结束条件也有了直接源码证据：
- `TMagicEff.Create` 对 `mtExplosion`、`mtThunder`、`mtLightingThunder` 统一初始化 `FixedEffect := TRUE`、`Repetition := FALSE`（第 470 行附近）。
- 同一构造函数将基础 `NextFrameTime` 设为 50ms（第 685 行）。
- `TMagicEff.Update` 在非循环分支按 `NextFrameTime` 推进帧；越过最后一帧时把当前帧钳制到末帧并返回 `FALSE`（第 721–735 行）。因此这些映射是单次播放，不应默认循环。
- 固定效果更新时，如果 `TargetActor = nil`，使用保存的目标屏幕坐标并扣除主角视口偏移来定位效果；若目标不为空，则改用目标角色当前坐标/偏移（第 817–840 行）。
- `TMagicEff.DrawEff` 的固定效果分支从 `MagExplosionBase + curframe` 取图，并以 `px - UNITX div 2`、`py - UNITY div 2` 绘制（第 866–891 行）。这说明当前目录记录的起始帧是图像库索引基址；锚点仍受每帧缓存图像返回的 `px/py` 影响，不能仅凭动画表推断统一中心锚点。
- Thunder 的专用 `TThuderEffect.DrawEff` 则从 `EffectBase + curframe` 取图（第 1223 行附近），同样使用图像返回的偏移绘制；不要把普通爆炸分支的 `MagExplosionBase` 公式套到 Thunder。

这补齐了固定/单次播放的源码依据，但没有替代 WIL/WIX 实体帧核验；实际像素锚点、透明区域和资源边界仍需在素材加载后验证。

## 2026-12-27 完整 Magic.DB 结构扫描与效果分类

本轮重新按 Paradox 7 文件结构解析了实际数据库的字段目录和 8 个数据块，不再只根据文件头推算记录数。

### 已确认的实际表结构

| 项目 | 实际值 |
|---|---:|
| 文件大小 | 18,432 bytes |
| Paradox 版本码 | 0x0C（7.0） |
| HeaderSize | 2,048 bytes |
| FileType | 2（未索引 DB） |
| 数据块大小 | 2,048 bytes |
| RecordSize | 200 bytes |
| RecordCount | 56 |
| FieldCount | 46 |
| 数据块数 | 8 |
| 字段描述符起点 | 0x78 |
| Paradox 7 字段名起点 | 661（0x295） |

46 个字段的宽度合计正好 200 bytes：44 个 Long（字段类型 0x04，每个 4 bytes），以及两个 Alpha（字段类型 0x01，每个 12 bytes）。字段顺序为：

`MagID, MagName, EffectType, Effect, Spell, Power, MaxPower, DefSpell, DefPower, DefMaxPower, Job, NeedL1, L1Train, NeedL2, L2Train, NeedL3, L3Train, NeedL4, L4Train, NeedL5, L5Train, NeedL6, L6Train, NeedL7, L7Train, NeedL8, L8Train, NeedL9, L9Train, NeedL10, L10Train, NeedL11, L11Train, NeedL12, L12Train, NeedL13, L13Train, NeedL14, L14Train, NeedL15, L15Train, MaxTrainLv, Delay, Penetrate, PenetrateRate, Descr`.

实际数据块链为 1 → 2 → 3 → 4 → 5 → 6 → 7 → 8。各块末记录偏移及记录数分别为：
- 1,800 → 10 条
- 1,800 → 10 条
- 1,800 → 10 条
- 1,200 → 7 条
- 600 → 4 条
- 200 → 2 条
- 800 → 5 条
- 1,400 → 8 条

总计 56 条，和头部声明一致。字段值的 Long 编码按 Paradox 格式读取：大端 32 位有符号值，首字节最高位反转；Alpha 按 GBK 解码。

### 56 条记录的 EffectType / Effect 完整分组

下列分组来自实际数据库全部 56 条记录；括号内为 MagID。重复 MagID 没有被去重或覆盖。

| EffectType / Delphi 类型 | Effect → MagID |
|---|---|
| 0 / mtReady | 0→3,4,179；5→7；13→12,201；23→25,95；24→26；25→27；53→56 |
| 1 / mtFly | 1→1,39；3→5 |
| 2 / mtExplosion | 2→2；4→6；18→20；21→23；26→28；27→29,38；30→32；31→33；42→96；45→47；47→51；51→58；65→65 |
| 4 / mtFireWind | 6→8；15→17；16→18；19→21；20→22；22→24；28→30；29→31；36→48；41→97；43→41 |
| 5 / mtFireGun | 7→9,35 |
| 6 / mtLightingThunder | 8→10 |
| 7 / mtThunder | 9→11,37,202 |
| 8 / mtExploBujauk | 10→13；17→19 |
| 9 / mtBujaukGroundEffect | 11→14,1；12→15,110 |
| 10 / mtKyulKai | 14→16；42→46,70,248,249 |

枚举序数来自固定 Delphi commit 的 `magiceff.pas` 第 155 行附近的 `TMagicType` 定义。各类型的实际分发来自 `PlayScn.pas / TPlayScene.NewMagic`（第 1497–1755 行）：

- **EffectType 2 / mtExplosion**：固定位置的已确认子集只有 Effect 21、27、31、45、47。Effect 18、26、30、34 显式绑定目标；未列出专用分支的 Effect 走默认分支并绑定 `target`，不能视为固定位置。数据库中的 Effect 2、4、18、26、30、42、51、65 均归入目标绑定/默认爆炸分支。
- **EffectType 7 / mtThunder**：创建 `TThuderEffect`，目标参数为 nil，使用 `g_WMagic2Images`，6 帧，基类帧间隔 50ms；数据库 MagID 11、37、202 共用此效果映射。
- **EffectType 1 / mtFly**：走通用飞行效果分支，不进入固定爆炸映射。
- **EffectType 5 / mtFireGun** 和 **EffectType 6 / mtLightingThunder**：分别创建专用 `TFireGunEffect` 与 `TLightingThunder`，不应套用普通爆炸动画表。
- **EffectType 8 / mtExploBujauk**：NewMagic 仅对 Effect 10、17 创建移动后爆炸效果；本表两条记录分别对应 MagID 13、19。
- **EffectType 9 / mtBujaukGroundEffect**：创建地面移动效果；本表 Effect 11、12 分别对应 MagID 14、1、MagID 15、110。
- **EffectType 4 / mtFireWind** 和 **EffectType 10 / mtKyulKai**：NewMagic 当前活动分支将 `meff` 设为 nil，不创建此处的魔法效果对象。
- **EffectType 0 / mtReady**：NewMagic 与 mtFly、mtFlyAxe 共用创建分支；其具体构造初始化还需结合 TMagicEff 的完整状态初始化核验，不在此臆断为普通飞行。

### 代码实现进度

新增：
- `ParadoxMagicDbReader.kt`：读取 Paradox 7 头部、字段描述符、字段名、GBK Alpha、Paradox Long 和双向数据块链；检查记录宽度、块边界、链路和总记录数。
- `ParadoxMagicDbReaderTest.kt`：使用合成 Paradox 7 数据验证多块链、中文 GBK、正负 Long、字段宽度错误和断链拒绝。
- `Table.toServerMagicRecords()`：将每一条物理记录投影成 `ServerMagicRecord`；保留重复 MagID，不做 map 去重。

边界说明：当前单测使用合成小表，尚未把 18 KB 的真实 Magic.DB 文件复制进客户端仓库或 CI 测试资源。真实文件的 46 字段、8 块链和 56 条记录已在本轮独立字节扫描中核对；待 CI 通过后，再增加真实样本的自动回归方式。

因此，之前“尚未完成 Paradox 自动解析和全部 56 条记录分类”的状态已更新为：解析器和分类代码/文档已补齐；仍待 CI 验证、真实 DB 自动回归，以及 WIL/WIX 图像资源核验。


## 2026-12-27 GetEffectBase 资源库选择实现

本轮将 Delphi 客户端 `magiceff.pas / GetEffectBase` 落为 Kotlin 逻辑：

- `DelphiMagicLibrarySelector.select(effectIndex, magicType)` 的 `effectIndex` 对应 `PlayScn.NewMagic` 传入的 `magnumb - 1`，不是 WIL 帧起点。
- `magicType=0` 时，索引 8、27、33..35、37..39、41..48 选择 Magic2，其余有效索引选择 Magic。
- `magicType=1` 时，先选 Magic；索引大于等于 5 再切换 Magic2。
- 其他 magicType 或负索引返回 null。
- `MagicAnimationCatalog` 的固定位置爆炸条目现在通过该选择器确定图库，不再手工硬编码 Magic/Magic2。雷电术仍按 `NewMagic` 的专用 `TThuderEffect` 分支显式选择 Magic2。

自动化测试覆盖 Effect 21/27/31 对应的 Magic，以及 Effect 45/47 经 `Effect - 1` 得到索引 44/46 后选择 Magic2；同时覆盖 hit effect 的库切换边界。

源码依据：`magiceff.pas` 的 `GetEffectBase`（334–402 行）；调用点为 `PlayScn.pas` 的 `NewMagic`（1516 行），专用覆盖分支位于 mtExplosion（1534 行以后）。此逻辑只负责图库选择，不代替各技能分支对动画起点、帧数和帧间隔的赋值。
