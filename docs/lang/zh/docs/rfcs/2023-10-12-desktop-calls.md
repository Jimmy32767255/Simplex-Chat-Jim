| 中文 | [EN](/docs/rfcs/2023-10-12-desktop-calls.md) |

# 桌面端通话

要在桌面端进行音频和视频通话，有几种可选方案：
- 改造 Google 的 [libwebrtc](webrtc.googlesource.com/)，这会是最可靠、性能最好、最无缝的方案；
- 通过库在应用中引入某种 WebView；
- 在应用中实现一个信令服务器，让用户使用 Android 上已有的带 WebRTC 代码的 HTML 页面。

## WebRTC 库

要改造 libwebrtc，我们需要制作与 Java 兼容的 SDK（JNI 层 + VideoCodecs 等功能的桌面实现）。目前已有两个 SDK：Android 版和 Objective-C 版。把 Android SDK 改造成仅支持 Java 的 SDK 会带来很多问题，需要 5 名以上专业 C++ 开发者投入数周/数月的开发。这并不理想。

曾考虑的另一个选项是采用 Jitsi Java SDK，但它的状态不太明朗，而且无论如何工作量都大得多。

## WebView

引入 WebView 是可行的，但需要在这样的库上浪费大量 MB 的存储。因为只有类 Chromium 的 WebView 才支持 WebRTC 功能。这意味着在现有 200+ MB 的基础上，安装包还要再增加 100+ MB。

## 独立浏览器 + WebRTC HTML 页面

最后一种方案能带来最有用的结果：安装包体积与之前相同 + 已有代码稍加修改即可复用 + 结果的质量取决于 Chromium/Firefox/Safari 的开发者（这是好事，他们有兴趣让所有功能对所有人都可用）。

# 实现细节

由于 WebView 的代码已经写好（https://github.com/Jimmy32767255/Simplex-Chat-Jim/tree/0e4376bada2d0c4ec2ade7f30b0048dc8b13abd8/apps/multiplatform/android/src/main/assets/www），它也可以用于在桌面浏览器中通话。区别只有以下几点：
- 需要修改 UI —— 添加控制通话的按钮，例如挂断、禁用摄像头/麦克风。这些会添加到单独的 HTML 和 JS 文件中，通过现有功能 API 与现有的 WebRTC JS 代码通信。
- 需要启动信令 WebSocket 服务器，让 Haskell 后端能与 HTML 页面对话，并在各方之间交换消息。这是服务器与网页之间的双向通信，因为双方都要向对方发送消息。

服务器与网页之间不需要 TLS 加密连接，因为它只在本地使用。而且浏览器对自签名证书也不友好。

接受通话后，网页会在默认浏览器中打开。URL 形如 `https://localhost:123/simplex/call/`（为了减少疑问并对其他文件进行命名空间隔离 —— 主 UI 页面是 index.html，通过文件夹路径加载）。之后内部机制会把双方连接起来，与 Android 上相同，只是信令通道不同，这里使用 WebSocket。

用户结束通话时，也会向信令服务器发送一个新的动作，让后端通知对方。

该方案还允许未来实现屏幕共享，只要用户浏览器支持，它就能在所有操作系统和图形环境中使用。
