# 固定坐标 Magic 动画运行时：第一阶段实现记录

## 本阶段严格范围

本阶段只实现独立、固定坐标、按帧组播放的 Magic 动画实例。明确不实现：
- 飞行、位移、路径插值、目标跟踪、碰撞；
- 朝向计算、多段投射物状态机；
- 连锁/递归创建子 Magic；
- 对 `HumSpellCastRuntime` 的修改或依赖。

## 已新增代码

- `logic/MagicDef.kt`：帧组配置数据结构和字段合法性检查。
- `logic/MagicEntity.kt`：单实例帧时钟、帧索引、循环和结束状态。
- `logic/MagicEntityManager.kt`：添加、创建、统一 tick、完成实例清理、排序渲染列表和清空。
- `logic/MagicResourceLookup.kt`：仅接受显式注册的完整配置；未知 ID 直接报错，不生成猜测帧组。
- `MagicEntityTest.kt`、`MagicEntityManagerTest.kt`：覆盖时序、循环、结束、索引、排序、创建位置覆盖、未知 ID。

帧推进遵照当前任务给定的规则：每次达到帧间隔只前进一帧，延迟 tick 不跳帧；非循环实例在最后一帧完整保留一个帧间隔后标记结束，由 Manager 删除。

## 配置阻塞：当前不能伪造 MagicDef

检查了当前 `ybmir2-preview-foundation` 仓库完整文件树，没有发现 `Magic.ini` 或 Magic 专用配置样本。当前 Delphi 固定 commit 的源码追踪也没有证明 `NewMagic` 会通过 `ServerMagicCode` 查 Magic.ini；已确认的直接资源查找入口是 `magnumb` 进入 `GetEffectBase`，并且部分效果会选择 Magic2 图库。

因此目前：
- `MagicResourceLookup` 是配置注册表，不声称已经实现 Magic.ini 解析；
- 仓库没有内置任何虚构的 MagicId、名称、起始帧、帧数、帧间隔、循环或图层；
- `createMagic(id, x, y)` 只有在调用前注册了经核验的完整 `MagicDef` 后才能成功；
- 尚未把它接入场景渲染或 UI 自动播放，避免把未知配置渲染成貌似正确的结果。

## 渲染接入前必须解决的两个真实问题

1. 当前 `MagicDef` 任务字段缺少资源库标识。Delphi `GetEffectBase` 在活动分支中可能选择 Magic 或 Magic2；只保存 `startIndex` 不足以唯一确定 native library。接入前需从原版活动分支生成明确的 library key + frame base 映射，或将资源库键作为配置字段。
2. 当前 native `nativeRenderLibraryScene` 一次调用接收多个 library/frame 和统一 anchor，并将 `offsetsXY` 作为相对绘制偏移；native GL 层读取 sprite hotX/hotY 并修正锚点。多实例按图层/Y排序的场景 pass 尚未建立，不能仅把多个 Magic append 到 Hum 的 Actor 部件列表，否则会错误地把独立 Magic 混进人物附着层。

## 验收状态

- Kotlin 运行时和测试源文件：已提交。
- CI：提交后触发，结果待 GitHub Actions 完成。
- Magic.ini/配置映射：未核实，等待真实样本或逐项提取的原版映射。
- 场景画布渲染接入：暂缓，原因见上。
- Android 真机验证：未进行。
- `HumSpellCastRuntime`：本阶段未修改。
