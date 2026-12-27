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
