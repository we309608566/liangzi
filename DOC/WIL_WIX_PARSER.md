# WIL/WIX 解析阶段边界

当前 JVM WixIndexParser 只接受已经核实的 WEMADE #INDX v1.0-WEMADE Entertainment inc. 索引头布局：44 字节签名、offset 44 的 little-endian u32 项数、offset 48 起的 u32 WIL 偏移数组。它只返回原始索引偏移，不解释帧组、动画动作或绘制参数。

校验包括头部长度、签名、项数上限、索引表完整性、偏移不超过配对 WIL 文件长度、偏移单调性。未知签名明确拒绝，不尝试猜测其他 WIX 变体。

已观察到的 Magic.WIX 文件项数为 4010、首偏移为 1080；这些只是该文件样本的观察结果，不是所有 WIX 文件的固定常量。实际 WIL 像素解码和帧记录结构仍须逐格式实现并以真实文件核验。
