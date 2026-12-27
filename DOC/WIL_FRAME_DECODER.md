# Delphi WIL 帧记录解析依据与限制

依据固定版本 `lzxsz/MIR2` commit `98711dad31567d9a7e272956f6c5a2487000848`：
- `GameOfMir/Client/wmUtil.pas` 定义 `TWMImageHeader`：ShortString[40]占41字节；Delphi默认4字节record对齐使后续整数从偏移44开始（前面补3字节）。四个32位整数依次是 ImageCount、ColorCount、PaletteSize、VerFlag，现代头部共60字节。
- `WIL.pas` 在 `Initialize` 中读取完整头部；VerFlag=0时回退4字节，旧头部为56字节。调色板按256个 `TRgbQuad`、每项4字节读取。已观察的WIX首偏移1080恰好等于旧头56+调色板1024，支持该布局，但不替代对具体WIL文件的核验。
- `TWMImageInfo` 是四个SmallInt（宽、高、px、py）加32位指针槽；32位客户端记录头12字节。
- 默认DirectDraw路径按 `WidthBytes(width)=(((width*8)+31) div32)*4` 读取4字节对齐行跨度，并倒序行复制；DIB分支读取紧密的 width×height 数据。因此行布局作为显式参数，默认实现普通DirectDraw路径。
- 源码将透明色设为索引0；px/py作为图像锚点保存。

## 当前帧缓存策略

- 以选中原始WIX索引为中心，窗口半径为2，最多保留当前索引及前后各两条有效记录。
- 缓存权重按解码后的索引像素字节数计算（`Frame.indices.size`），总预算为32 MiB；缓存不计入Bitmap副本。
- 超出预算时优先淘汰距离中心更远的邻帧；中心帧在预算内时优先保留。
- 单帧自身超过预算时不放入缓存，但调用方仍可继续使用已解码帧完成当前显示。
- 邻近损坏记录仍按单条跳过，不阻断当前帧显示。

当前仅完成受边界检查的头部、调色板、索引帧像素和热点解析；尚未接入完整场景Canvas，也未通过真实十周年WIL验证。帧记录结构使用32位Delphi指针槽这一事实仅适用于该32位客户端。不同资源版本和行布局仍须用对应真实文件核验。
