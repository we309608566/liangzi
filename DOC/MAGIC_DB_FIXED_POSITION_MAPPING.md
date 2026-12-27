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
