| 中文 | [EN](/docs/rfcs/2022-04-20-video-calls.md) |

# 为 SimpleX 应用添加音视频通话功能

为了扩展 SimpleX 移动应用的功能、追求支持各种通信方式，我们希望为已建立连接的用户添加以音频（可选视频）互相呼叫的能力。

## 期望功能
- [ ] 通话内容（音频/视频数据）经过加密
- [ ] 通话会话的建立安全且加密（通过 SimpleX 协议）
- [ ] 联系人之间可以互相进行音频通话
- [ ] 联系人之间可以互相进行视频通话
- [ ] 通话中用户可以静音/取消静音麦克风
- [ ] 视频通话中用户可以显示/隐藏自己的视频画面
- [ ] 用户已在通话中时，会收到其他来电的通知
- [ ] 来电触发通知，可选择接受或拒绝。接受来电会打开应用并进入通话页面。
- [ ] （待确认）通话将以不可变消息的形式写入聊天历史，样式与普通消息不同

## 建议实现

通话本身应由 [WebRTC](https://www.html5rocks.com/en/tutorials/webrtc/infrastructure) 处理。这需要一些初始消息来建立会话细节（路由、编解码器、消息优先级），然后通话数据通过会话建立后产生的 WebRTC 通道点对点传输。为保障通信安全，建立会话的初始通信将通过用户之间已有的 SimpleX 通信通道处理。通过 WebRTC 会话发送的内容也将使用密钥（通过 SimpleX 交换）加密。建立 WebRTC 通话工作流程的完整细节见[这里](https://developer.mozilla.org/en-US/docs/Web/API/WebRTC_API/Signaling_and_video_calling)。

为利用现有开发和基础设施，我们建议在应用中使用 webview 构建此功能，其中网页使用 JavaScript API 处理 WebRTC 元素。


### 建立会话

本质上，我们可以用 SimpleX [处理信令](https://developer.mozilla.org/en-US/docs/Web/API/WebRTC_API/Signaling_and_video_calling)，由 SimpleX 移动应用两端的 [ICE](https://developer.mozilla.org/en-US/docs/Glossary/ICE) agent 执行协商。这需要共享可序列化为 JSON 的[会话描述协议](https://developer.mozilla.org/en-US/docs/Glossary/SDP)信息。它们可以作为新的消息类型在 SimpleX API 中传递。

建立通话会话需要几个关键功能。
1. 生成 Offer
2. 协商 Offer
3. 在网络上建立通话
4. 向用户展示视频流

这些元素可以包含在新的 'call' 消息类型中，其中包含信息以及通话性质（即纯音频还是视频）。

用户状态等可以在通话连接/断开时更新。

### 初始原型
作为起步，我们将开发一个初始原型（不用于应用商店发布）。该原型只是建立一个视频通话，不修改 SimpleX API（我们将通过其他通道以 JSON 传递消息）。

该原型将演示如何使用 WebRTC 建立通话，并演示如何在应用中与 webview 双向传递信息。

工作流程如下
1. 
2. 
3. 

## 问题
**我们需要为额外的安全性设置和销毁虚拟 IP 地址吗？**

初始实现中，只需警告用户他们可能会向接收者暴露自己的 IP 即可。

**为媒体内容增加一层额外加密是否有益（基于零信任原则或其他考虑）？**

有。我们可以在 SimpleX API 中实现"帧加密"方法：给定密钥和内容，返回加密内容。同样会有解密调用。密钥可以是通话专属的，并通过典型的 DH 密钥交换形成。

**STUN/TURN 服务器由谁运行？**
初始原型可以使用公开可用的服务器。对于完整发布实现，SimpleX 需要运行自己的路由服务器以支持 ICE，可能还有 STUN/TURN。这些组件已有开源实现。
