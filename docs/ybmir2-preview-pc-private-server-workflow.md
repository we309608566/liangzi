# ybmir2-preview：PC 私服版本包直读工程规范

> 本文是版本包接入与素材预览的统一约定。目标是拿到第三方原版服务端目录和配套客户端补丁后，原样复制到 Android 规定目录，由 App 扫描并只读加载；不转换、不改写第三方 DB、INI、脚本、WIL/WIX/PAL。

## 1. 交付边界与当前状态

- 1.76 / 1.80 / 1.85 常见 DBC（Monster.DB、Magic.DB、StdItems.DB）通常不依赖 DBT memo sidecar。Memo 分支保留，但当前缺少真实带 memo 的样本，标记为**未验证**；不能承诺特殊 memo 版本可用。
- DBF/DBC 必须以只读模式打开。解析过程不得创建、覆盖、重写、修复或转换源文件。
- Android 构建、Android 真机 DBF 解析、不同版本 DBC 兼容、WIL/WIX 真正解码播放、补丁覆盖、多层渲染及内置服务端读取 Mir.ini 均须以实际测试结果为准。源码存在加载入口不等于功能已验证。
- 当前阶段只交付具备加载链路的源码；不得宣称 APK 已验证可播放。
- DBC 字段为玩法/展示数据来源；Appr/Effect 到素材帧组的关系必须来自独立映射表，不得根据编号猜测。

## 2. 外部目录约定

```text
/storage/emulated/0/mir2/
├── client/                         # 公共基础客户端素材
│   ├── *.wil
│   ├── *.wix
│   ├── *.pal
│   └── ...                         # UI、地图、声音等原始资源
├── server/
│   ├── 1.76/
│   │   ├── DBC/
│   │   │   ├── Monster.DB
│   │   │   ├── Magic.DB            # 可选
│   │   │   └── StdItems.DB         # 可选，后续接入
│   │   ├── Mir.ini                 # 可选，按原文读取
│   │   ├── ...                     # 原始服务端配置和脚本
│   │   ├── client_patch/           # 该版本客户端补丁
│   │   │   ├── *.wil
│   │   │   ├── *.wix
│   │   │   └── *.pal
│   │   └── override_appearance.json # 可选，仅 App 自有映射覆盖
│   ├── 1.80/
│   └── 1.85/
└── app_cache/                      # App 私有缓存和日志
```

**禁止事项：** 不把第三方目录复制后再转换成 App 私有格式；不在源目录写索引、缓存、修复文件或映射文件；App 自身缓存只能写入 app_cache 或应用私有目录。

## 3. 加载优先级

### 3.1 素材：逐文件覆盖

对每个素材文件分别解析，顺序为：

1. `server/<version>/client_patch/<relative-path>`
2. `client/<relative-path>`

补丁目录存在但缺少某个文件时，必须回退公共客户端的同名相对路径。**不能只判断补丁目录存在就把整个素材根切换到补丁目录**。WIL、WIX、PAL 应按相同相对路径成组解析；同名 WIL 与 WIX 必须来自同一优先级来源，避免跨目录混配。文件名大小写处理应兼容常见 Android 文件系统行为。

### 3.2 DBC

- 固定从所选版本的 `DBC/` 读取。
- `Monster.DB` 是版本识别必需文件；`Magic.DB`、`StdItems.DB` 缺失只告警，不应导致版本整体不可用。
- DBT 不作为版本识别条件。存在 memo 字段或 sidecar 时可以尝试读取；不存在时跳过，不应因缺少 DBT 而拒绝普通无 memo 表。
- 保留所有字段的原始文本值，同时提供标准化 ID、名称和 Appr/Effect 等快捷字段。
- 删除记录应跳过；字段缺失、数值异常、编码异常应返回可诊断错误，不得静默伪造记录。

### 3.3 INI 与脚本

- 原版 `Mir.ini` 只读解析；不规范化、不重写、不另存转换版。
- 保留原始 section/key/value 和原始路径语义；后续内置服务端启动参数从同一只读配置模型读取。
- 脚本、行会、刷怪、传送等文件本阶段只保留原样，不擅自解析或执行。

## 4. 版本识别规则

- 扫描 `/storage/emulated/0/mir2/server/*/`。
- 目录内存在可读的 `DBC/Monster.DB` 即列为候选版本。
- `Magic.DB`、`StdItems.DB`、`Mir.ini`、`client_patch` 缺失时分别产生告警，不拦截版本识别。
- 路径大小写应兼容 DBC/dbc 等目录命名。
- 加载版本失败时不得覆盖当前已加载版本的有效状态；版本切换成功后必须清理旧版本帧组缓存、位图缓存及 GL 纹理，并在 GL 线程释放 GPU 资源。

## 5. 工程模块职责

- `version/VersionManager.kt`：扫描版本、选择版本、解析 DBC/INI 路径、补丁和公共客户端路径。
- `dbc/`：JNI 封装与 Monster/Magic/Item 行模型；保留 raw fields。
- `config/IniReader.kt`：只读读取 Mir.ini。
- `mapping/AppearanceMapping.kt`：内置基准映射 + 版本 override；override 优先，未命中回退基准表。
- `playback/AnimationGroupFrameCache.kt`：当前组 ±2 的五组窗口、内存预算、共享帧去重计重。
- `render/MirCanvasRenderer.kt`：按原版层级和锚点渲染，负责 GPU 纹理生命周期。
- `ui/PreviewControlPanel.kt`：上一个/下一个、播放/暂停、倍速、循环等控制。
- Native DBF loader：只读解析 DBC；WIL/WIX decoder 独立实现，不得把索引读取或签名识别称为像素解码。

## 6. DBC 与 JNI 约束

- Native DBF 只读打开，当前仓库 dbf-c 接口应使用其真实的只读打开参数，不得照搬其他 DBF 库的 `dbf_open(path, "rb")` 伪接口。
- JNI 导出函数、Kotlin external 函数签名、CMake 共享库名称必须一致。
- DBC 快捷字段建议别名：
  - Monster：Appr / Appearance；MonName / Name。
  - Magic：Effect / EffectId / MagicID；MagName / Name。
  - Items：Idx / ItemID；Name。
- 别名只是兼容候选，不代表每个版本都存在；实际字段结构必须由表头探测确认。
- GBK 转 UTF-8 失败时保留可诊断原始值，避免越界或截断；JSON 输出必须正确转义。
- DBT memo 解码保留为独立能力，当前标注“缺少真实样本，未验证”。

## 7. 外观映射与模拟协议链

完整预览触发链路应为：

```text
DBC 列表点击
  → 读取该行 Appr / Effect
  → AppearanceMapping（版本 override 优先，其次内置基准表）
  → 构造进程内模拟协议包
  → 原协议解析器解析
  → 得到动画参数
  → 资源缓存调度
  → WIL/WIX 解码
  → 多层画布渲染
```

- 不启动服务端、不建立 Socket；模拟协议必须走与正式协议相同的解析入口，不能绕过 parser 直接构造最终渲染结果。
- 基准映射仅能录入已核验数据。示例编号和示例帧范围不得当作真实数据提交。
- 未命中映射必须显示“映射缺失”，不得自动猜测 WIL 文件、起始帧或帧数。
- `override_appearance.json` 是 App 专用覆盖文件，不得写回第三方 DBC/INI。

## 8. 缓存与资源释放

- 预加载窗口固定为当前帧组及前后各两组，共五组。
- 总内存预算按解码后 RGBA 位图实际字节数统计；同一共享帧只计一次。
- 超预算时拒绝加载新帧组或按明确策略延迟加载，不得淘汰正在播放的帧。
- 切换版本、清空缓存、窗口滑动时，释放不再被任何缓存组引用的位图；GPU 纹理必须通过 GL 线程删除。
- 版本切换不得残留上一版本的映射、解码结果或纹理。

## 9. Android 权限与构建

- 数据根目录：`/storage/emulated/0/mir2`。
- Android 11+ 按需申请 MANAGE_EXTERNAL_STORAGE；低版本使用适用的旧存储权限。
- 双 ABI：`arm64-v8a`、`armeabi-v7a`。
- 工具链以当前分支锁定配置为准；构建日志和 Gradle 配置必须保持一致，不能只在文档里写版本号。
- 每次交付应分别记录：单元测试、Native host 测试、双 ABI 构建、APK 产物、真机安装、DBC 真机读取、WIL/WIX 实际播放。某项未执行就明确写“未验证”。

## 10. 测试与验收

1. 将第三方版本目录原样复制到 `mir2/server/<version>/`。
2. 将配套补丁原样复制到 `client_patch/`。
3. App 扫描版本；只要求 Monster.DB 存在即可识别。
4. 只读加载 Monster/Magic/StdItems（缺失可告警）；对比加载前后源文件 SHA-256，证明文件未被修改。
5. 对补丁独有文件、补丁覆盖文件、补丁缺失回退文件分别验证逐文件优先级。
6. 验证 Mir.ini 读取结果与原文件一致，且源文件哈希不变。
7. 验证 DBC 点击进入模拟协议包和正式解析器，映射缺失时显示明确状态。
8. 在真实素材样本上验证 WIL/WIX 解码、帧组播放、层级、锚点、缓存预算和版本切换释放。
9. 只有上述相应测试实际通过，才可以宣称对应能力已验证；只有真实 WIL/WIX 播放在真机验证后，才可发布“可播放 APK”。

## 11. 当前仓库已知差距（不得隐藏）

- 已接入 dbf-c 只读加载器及 Monster/Magic JSON 行数据；StdItems.DB 尚未接入。
- DBT memo 分支保留，但无真实 sidecar 样本，未验证。
- 当前版本素材根目录尚未实现 client_patch 的逐文件覆盖与公共客户端回退。
- Mir.ini 只读解析模块尚未落地。
- 当前协议模拟入口已存在；必须继续验证 DBC 点击是否端到端走该入口及真实资源调度。
- 真实 WIL/WIX 索引/帧像素解码与播放仍未完成，不能宣称可播放。
- Android 构建和 DBF host/真实样本测试必须以当前 CI 最新结果为准；历史 APK 不代表当前分支。

## 12. PC 私服理念对齐总结

PC 的核心是保留服务端原始目录与客户端补丁覆盖关系。Android 侧同样直接读取第三方版本目录，按补丁优先、公共客户端回退的方式定位素材；DBC 和 INI 只读解析；映射、缓存、索引等 App 自有数据与第三方文件隔离。整个流程不转换、不修改第三方原始文件。
