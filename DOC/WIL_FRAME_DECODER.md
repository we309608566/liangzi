# Delphi WIL 帧记录解析依据与限制

依据固定版本 Delphi 源码：
- `GameOfMir/Client/wmUtil.pas` 定义 `TWMImageHeader`：Delphi ShortString[40]（41字节）后接 ImageCount、ColorCount、PaletteSize、VerFlag 四个32位整数，因此现代头部57字节。
- `GameOfMir/Client/WIL.pas` 在 `Initialize` 中读取头部；当 VerFlag=0 时回退4字节，后续调色板偏移按53字节处理。调色板读取256个 `TRgbQuad`，每项4字节。
- 同一单元定义 `TWMImageInfo`：四个SmallInt（宽、高、px、py）加32位Delphi指针槽，32位客户端记录头为12字节。
- `LoadDxImage` 默认路径用 `WidthBytes(width)=(((width*8)+31) div32)*4` 计算4字节对齐行跨度，读取 stride×height 字节；随后按倒序行复制到DirectDraw surface。DIB分支则读取 width×height 紧密像素。解析器因此把行布局作为显式参数，默认对应普通DirectDraw路径，不把两种路径混为一谈。
- 源码把透明色设为索引0；帧记录中的 px/py 被存为图像锚点。

当前实现只完成受边界检查的头部、调色板、索引帧字节与热点解析；尚未接入 Bitmap/Canvas 多层场景，也未通过真实十周年 WIL 文件验证。不同WIL版本、异常头部、实际资源行布局仍须以对应文件及客户端分支核验。不得将测试fixture描述为真实素材测试。
