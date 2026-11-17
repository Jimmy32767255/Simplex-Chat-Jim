# 修复输入框右侧留白未随预览/翻译按钮增长，长文本被压在按钮下

## 1. 问题

聊天页输入框（`SendMsgView` → `PlatformTextField`）把发送键、预览键、翻译键画在输入框右下角之上，靠给文本加右侧内边距来避开它们。

这个内边距在两端都是写死的 50dp：

- `PlatformTextField.desktop.kt`：`startEndPadding = ... 95.dp else 50.dp`；
- `PlatformTextField.android.kt`：`PaddingValues(0.dp, 7.dp, 50.dp, 0.dp)`、`paddingEnd = 50.dp`。

50dp 只够一个 36dp 圆形按钮。本仓库先后在同一行加了预览键（PC46）和翻译键（PC47），二者与发送键同时出现时按钮行宽约 108dp。文本仍只避开 50dp，于是长文本换行后最后几行落在按钮下面——用户报告的「文字被埋在按钮下面」。

## 2. 方案

不再猜按钮宽度，而是测量真实的按钮行。

1. `SendMsgView` 给右下角按钮容器加 `onSizeChanged`，把实测宽度换算成 dp 写入 `actionAreaWidth` 状态。
2. 新增纯函数 `textEndPadding(measuredActionArea)`：`maxOf(50dp, measured + 14dp)`。50dp 是原有的最小留白（单按钮时的视觉效果不变），14dp 是文字与按钮之间的呼吸间距。
3. 把该值作为 `endPadding` 参数传给 `PlatformTextField`（expect + 两个 actual），替换两处写死的 50dp；平台实现不再自己决定宽度。
4. 桌面端保留 RTL+空文本+语音按钮时的 95dp 特殊值，改为 `maxOf(endPadding, 95.dp)`，不缩小已有行为。
5. Android 的 `EditText` 内边距原先只在 `factory` 里设置一次，按钮行随输入变化后不会更新；因此在 `AndroidView` 的 update 块里同步 `setPaddingRelative`。

为什么不按按钮个数算：按钮行在不同状态下内容不同（进度圈、举报确认、语音、直播消息、预览/翻译/发送），逐个枚举既易漏也与实际布局脱节；直接测量在新增按钮时自动生效。

## 3. 技术细节

- `textEndPadding()` 放在 `SendMsgView.kt` 顶层，`internal`，可被 `commonTest` 直接测。
- 状态初值为 `MIN_TEXT_END_PADDING`，首帧与旧行为一致，测量完成后才变化，不会闪烁空白。
- `endPadding` 在 expect 声明里带默认值 `50.dp`，保持既有调用点语义；两个 actual 不重复默认值。
- 桌面端参数名 `endPadding` 与原先局部变量同名会遮蔽，故局部变量改名为 `textEndPadding`（值仍是 `startEndPadding`）。
- 未改核心、未改 `AppSettings`、未新增偏好或 MR 字符串；纯 UI 布局修正。

## 4. 实施步骤

1. `PlatformTextField.kt`：新增 `endPadding: Dp = 50.dp`。
2. `PlatformTextField.desktop.kt`：接收参数，RTL 分支取 `maxOf(endPadding, 95.dp)`，局部改名。
3. `PlatformTextField.android.kt`：接收参数，`padding`/`paddingEnd` 用它，并在 update 块同步到 `EditText`。
4. `SendMsgView.kt`：常量、`textEndPadding()`、`actionAreaWidth` 状态、`onSizeChanged` 测量、传参。
5. 新增 `ComposeTextEndPaddingTest`（4 用例）。
6. 编译 desktop + android，跑 `:common:desktopTest`。
7. 同步 spec/product/TODO，保存 `diff/0035-compose-action-buttons-inset.patch`。

## 5. 影响文档

- `spec/client/compose.md`（Layout 的 PlatformTextField/Action area、源文件表新增 Android actual）
- `spec/impact.md`（`PlatformTextField.kt`、两个 actual、`SendMsgView.kt` 行）
- `product/views/chat.md`（Compose Bar 的 Text field 行）
- `TODO.md`（bug fix 条目）
