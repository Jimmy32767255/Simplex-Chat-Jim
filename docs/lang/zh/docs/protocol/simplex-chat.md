---
title: SimpleX Chat Protocol
revision: 08.08.2022
---
Revision 2, 2024-06-24

| 中文 | [EN](/docs/protocol/simplex-chat.md) |

Evgeny Poberezkin

| 中文 | [EN](/docs/protocol/simplex-chat.md) |

# SimpleX Chat 协议

## 摘要

SimpleX Chat 协议是 SimpleX Chat 客户端用于交换消息的协议。该协议依赖更低层的 SimpleX 协议——SimpleX Messaging Protocol（SMP）与 SimpleX Messaging Agent 协议。SimpleX Chat 协议描述了消息的格式，以及客户端在收到此类消息时应执行的操作。

## 范围

SimpleX Chat 协议的范围是应用层消息，既包括与客户端之间会话相关的聊天功能，也可扩展用于任何其他应用功能。当前支持的聊天功能：

- 直接消息与群组消息，
- 消息回复（引用）、消息编辑、转发消息与消息删除，
- 消息附件：图片、视频、语音消息与文件，
- 创建和管理聊天群组，
- 音频/视频 WebRTC 通话的邀请与信令。

## 通用消息格式

SimpleX Chat 协议支持以下消息格式：

- 基于 JSON 的格式，用于聊天消息和应用消息。
- 压缩格式，用于把较大的消息适配到更小的消息信封中——由于在 SMP agent 消息信封中加入了 PQ 加密密钥，信封尺寸有所缩减。
- 二进制格式，用于发送文件或其他二进制数据。

基于 JSON 的消息格式支持在单个容器消息内进行批处理，方式是把消息列表编码为 JSON 数组。

SimpleX Chat 中聊天协议的当前实现使用 SimpleX File Transfer Protocol（XFTP）传输文件，将文件描述作为聊天协议消息传递，而不是通过 SMP 连接以二进制格式传递文件。

### 聊天消息与应用消息的 JSON 格式

本文档使用 JTD schema [RFC 8927](https://www.rfc-editor.org/rfc/rfc8927.html) 来定义聊天消息的属性，并在 JTD schema 的 metadata 成员中附加了若干对消息属性的限制。当 JSON 示例与 JTD schema 之间存在任何矛盾时，以后者为准（MUST）。

JSON 示例中的空白字符仅用于可读性，SimpleX Chat 协议客户端在编码 JSON 消息时必须避免使用空白字符（MUST）。

通用消息格式由以下 JTD schema 定义：

```JSON
{
  "properties": {
    "event": {
      "type": "string"
    },
    "msgId": {
      "type": "string",
      "metadata": {
        "format": "base64url-encoded 12 bytes random message ID"
      }
    },
    "params": {
      "optionalProperties": {}
    }
  }
}
```

例如，下面这条消息定义了一条简单文本消息 `"hello!"`：

```JSON
{
  "event": "x.msg.new",
  "msgId": "abcd",
  "params": {
    "content": {
      "type": "text",
      "text": "hello!"
    }
  }
}
```

`msgId` 属性是 12 字节的 base64url 编码随机消息 ID，客户端可以用它来在未来引用该消息，例如编辑、引用或删除时。

`event` 属性是消息的类型，它定义了消息的语义以及 `params` 属性允许的格式。

`params` 属性包含消息数据，取决于 `event`，具体定义见下文以及 [JTD schema](/docs/protocol/simplex-chat.schema.json)。

### 压缩格式

压缩消息的语法由以下 ABNF 记法定义：

```abnf
compressedMessage = %s"X" 1*15780 OCTET; compressed message data
```

压缩消息必须能放入 15602 字节内；对于启用了 PQ 加密的连接，则必须放入 13380 字节内，这一尺寸已计入 agent 开销（见 Protocol 的 maxEncodedMsgLength 与 maxEncodedMsgLengthPQ）。

实际的 JSON 消息必须能放入 15610 字节内，以计入群组消息转发（x.grp.msg.forward）的开销（见 Protocol 的 maxEncodedMsgLength）。

### 发送文件的二进制格式

> 注：计划弃用。SimpleX Chat 的聊天协议实现中已不再用于文件传输。

SimpleX Chat 客户端使用单独的连接以二进制格式发送文件。每条消息中发送的文件块大小不得超过 15,780 字节，以便放入 16kb（16384 字节）的传输块。

用于发送文件的每条消息的语法由以下 ABNF 记法定义：

```abnf
fileMessage = fileChunk / cancelFile
fileChunk = %s"F" chunkNo chunk
cancelFile = %s"C"
chunkNo = 4*4 OCTET ; 32bit word sequential chunk number, starting from 1, in network byte order
chunk = 1*15780 OCTET ; file data, up to 15,780 bytes
```

第一个块编号必须是 1。

## 消息与聊天条目

虽然用户通常用“消息”一词来指代会话中呈现的对象，但这些对象所具备的功能使其成为一个不准确的术语。“消息”应当是不可变的；一旦发送就不能修改或删除。而会话中的对象应是可变的。本文档与实现使用“聊天条目”（chat item）一词指代这些对象，以区别于客户端之间发送的消息。

## 受支持的 JSON 消息类型与 SimpleX Chat 子协议

消息类型以字符串形式放在 JSON 消息的 `event` 属性中发送。event 字符串的通用语法由以下 ABNF 定义：

```abnf
event = namespace "." subprotocol *("." eventWord)
namespace = eventWord ; 1-letter recommended
subprotocol = eventWord
eventWord = 1* ALPHA
```

所有与聊天功能相关的 SimpleX Chat 协议消息都定义在 `x` 命名空间中。

子协议是一组面向相关消息功能的消息——例如发送文件、管理群组或协商 WebRTC 通话。

SimpleX Chat 协议支持在 `event` 属性中传递以下消息类型：

- `x.contact` - 联系人资料及附加数据，作为向长期联系人地址发送联系人请求的一部分。
- `x.info*` - 用于发送、更新和去重联系人资料的消息。
- `x.msg.*` - 用于创建、更新和删除内容聊天条目的消息。
- `x.msg.file.descr` - 用于传输 XFTP 文件描述的消息。
- `x.file.*` - 用于接受与取消发送文件的消息（见文件子协议）。
- `x.direct.del` - 用于通知联系人删除的消息。
- `x.grp.*` - 用于管理群组与群组成员的消息（见群组子协议）。
- `x.call.*` - 用于邀请 WebRTC 通话和发送信令消息的消息。
- `x.ok` - 在连接握手期间发送的消息。

定义所有聊天功能消息的 JTD schema 见[此文件](/docs/protocol/simplex-chat.schema.json)——消息 `params` 的全部属性请参考该文档。

## x.contact - 发送连接请求

该消息作为向用户长期地址发送连接请求的一部分。`contactReqId` 属性用于识别重复的联系人请求——接收方客户端可以将重复的请求在 UI 列表中置顶显示。

## 联系人资料子协议

### x.info - 联系人资料

该消息由连接双方在连接握手期间发送，之后在联系人资料更新时也可再次发送。

### 探测重复联系人

由于不存在全局唯一的用户标识符，当用户已连接的联系人被某个其他群组成员添加进群组时，该联系人会作为一个新联系人加入用户的联系人列表。为允许合并此类联系人，应当（SHOULD）以 `x.info.probe` 消息向所有新成员发送“探针”（随机 base64url 编码的 32 字节），并且当存在具有相同资料的联系人时，可将探针的哈希以 `x.info.probe.check` 消息发送给该联系人。如果新成员与既有联系人确实是同一位用户（他们会同时收到探针及其哈希），该联系人会通过既有的联系人连接以 `x.info.probe.ok` 消息返回原始探针——向发送方证明这个新成员与既有联系人是同一用户，此时发送方应当（SHOULD）合并这两个联系人。

发送方客户端可以禁用此功能，接收方客户端也可以忽略探针消息。

如果发送方客户端使用 `x.info.probe` 消息，必须（MUST）将其发送给所有新成员，而不是只在存在匹配的联系人资料时才发送。这是为了避免泄露“存在匹配联系人资料”这一信息。

## 内容消息子协议

### x.msg.new - 新的内容消息

聊天客户端接收或发送此消息时，必须在会话中创建新的聊天条目（MUST）。顶层 `msgId` 属性的用途是允许未来引用该聊天条目或消息，例如删除、更新或引用聊天条目，或接受文件。

该消息把消息的 `params` 属性用作内容消息容器，容器没有任何顶层属性。消息容器（`params`）包含消息的 `content` 属性、可选的文件或图片附件接收“邀请”（`file` 属性，其解释取决于消息内容类型），以及可选的指示——该消息是被转发的（容器的 `"forward": true` 属性）还是对其他消息的回复（`"quote": {<quoted message>}`）。消息容器格式见 [JTD schema](/docs/protocol/simplex-chat.schema.json) 中的 `/definition/msgContainer`。

消息内容可为以下类型之一：

- `text` - 此格式不应有文件附件，`text` 属性必须非空（MUST）。
- `file` - 必须有附件文件，`text` 属性可以为空（MAY）。
- `image` - 必须有附件文件，`text` 属性可以为空（MAY）。
- `video` - 必须有附件文件，`text` 属性可以为空（MAY）。
- `voice` - 必须有附件文件，`text` 属性可以为空（MAY）。
- `link` - 不应有文件附件，`text` 属性必须非空（MUST）。`preview` 属性包含链接预览的信息。

消息容器格式见 [JTD schema](/docs/protocol/simplex-chat.schema.json) 中的 `/definition/msgContent`。

### x.msg.update - 更新先前发送的消息

该消息用于更新先前创建的聊天条目。其 `params` 属性包含被更新消息的 `msgId` 以及 `content`——客户端必须用后者替换原始聊天条目的内容。

如果被引用的消息不存在，客户端必须以被引用消息的 ID 创建新的聊天条目。如果被引用的消息不是内容消息，客户端必须忽略此消息。

### x.msg.del - 删除先前发送消息的请求

该消息用于删除先前发送的聊天条目。接收方客户端必须将其实现为软删除——用一个指示“消息已删除”的特殊聊天条目替换原始聊天条目，用户可以再将该条目彻底删除。如果被引用的消息不存在，或并非由发送 `x.msg.del` 的用户所发送，接收方客户端必须忽略此消息。还建议（RECOMMENDED）客户端对允许删除消息的时间窗口加以限制，对发送方和接收方均如此。

## 发送与接收文件子协议

当内容消息 `x.msg.new` 包含文件附件（即接收文件的邀请）时，使用此子协议来接受该文件，或通知接收方文件发送已被取消。

文件附件可以可选地包含接收文件的连接地址——在向直接连接发送文件时客户端必须包含它（MUST），而在向群组发送文件附件时不得包含（MUST NOT，因为不同的成员需要不同的连接来接收文件）。

`x.file.acpt` 消息用于在消息中包含文件连接地址的情况下接受文件（即文件邀请通过直接消息发送的情况）。它作为文件连接握手的一部分通过文件连接发送，因此该消息不包含对文件的引用——所使用的连接已为发送方提供了足够的上下文。

`x.file.acpt.inv` 消息用于在群组会话中接受文件，它包含连接地址。它在提供文件的同一连接中发送，且必须引用原始消息。

`x.file.cancel` 消息用于通知接收方文件发送已被取消。它作为对 `x.file.acpt.inv` 消息接受文件的响应发送。它在提供文件的同一连接中发送。

`x.msg.file.descr` 消息用于发送 XFTP 文件描述。放不进单条聊天协议消息的文件描述会分部分发送，消息中包含部分编号（`fileDescrPartNo`）和描述完成标记（`fileDescrComplete`）。接收方客户端累积各部分，并在文件描述完成后开始文件下载。

## 聊天群组子协议

### 聊天群组的去中心化设计

SimpleX Chat 群组是完全去中心化的，没有任何全局唯一的群组标识符——它们只在客户端设备上定义，表现为一个群组资料和一组与其他群组成员的双向 SimpleX 连接。当新成员接受群组邀请或通过群组链接加入时，邀请成员将新成员介绍给所有既有成员，并转发连接地址，以便他们建立直接连接与群组成员连接。

这里存在一种可能的攻击：由于介绍成员负责转发地址，他们可以用其他地址替换这些地址，对既有成员与被介绍成员之间的通信实施 MITM 攻击——这类似于通信运营商能够在用户之间的任何连接上实施 MITM。为缓解这种攻击，该群组子协议将扩展为允许通过带外方式发送连接验证来校验连接的安全性。

建议（RECOMMENDED）客户端在 UI 中指明与群组成员或联系人的连接是直接建立的，还是经由另一用户中转的。

群组中的每个成员由群组范围内唯一、且被群组中所有成员使用的标识符标识。这是为了允许在消息中引用成员，并支持群组消息完整性校验。

下图展示了用户客户端之间为向群组添加新成员而发送消息的时序。

在被介绍成员在群组内建立连接期间，邀请成员通过发送 `x.grp.msg.forward` 消息在他们之间转发消息。当被介绍成员完成连接后，他们通过 `x.grp.mem.con` 消息通知邀请成员停止转发。

![向群组添加成员](/docs/protocol/diagrams/group.svg)

### 成员角色

目前成员可以具有四种角色之一——`owner`、`admin`、`member` 和 `observer`。创建群组的用户自任 owner 角色，新成员由添加他们的成员赋予角色——只有 `owner` 与 `admin` 成员可以添加新成员；只有 `owner` 成员可以添加具有 `owner` 角色的成员。`Observer` 成员只接收消息，不允许发送消息。

### 管理群组与添加成员的消息

`x.grp.inv` 消息通过联系人的直接连接发送，用于邀请联系人加入群组，其中包含群组成员连接地址。此消息只能由具有 `admin` 或 `owner` 角色的成员发送（MUST）。当该消息发送给通过用户群组链接连接的联系人时，会包含可选的 `groupLinkId`。该标识符是一个随机字节序列，没有全局甚至本地的唯一性——它仅用于用户对给定群组的邀请，为联系人提供确认：该群组邀请正是联系人通过群组链接所连接的同一个群组，从而邀请可被联系人自动接受——联系人会将它与群组链接 uri 的 data 字段中包含的群组链接 id 进行比较。

`x.grp.inv` 消息也可以通过成员连接发送给某个群组成员，以邀请该成员加入另一个群组。此时，该消息只能在该成员连接所在群组允许发送者发送直接消息时发送（MUST），否则接收方客户端必须忽略它。

`x.grp.acpt` 消息作为群组成员连接握手的一部分发送，只发送给邀请用户。它可选地包含被邀请成员的群组资料。邀请用户以 `x.grp.mem.info` 回复，其中包含邀请成员的群组资料。

`x.grp.link.inv` 消息作为连接握手的一部分发送给通过群组链接加入的成员，包含群组资料以及关于邀请成员和加入成员的初始信息。

`x.grp.link.mem` 消息作为连接握手的一部分发送给通过群组链接加入的成员，包含关于邀请成员的其余信息。

`x.grp.mem.new` 消息由邀请用户发送给所有已连接的成员（并作为待发消息调度给所有已宣布但尚未连接的成员），向既有成员宣布新成员。此消息只能由具有 `admin` 或 `owner` 角色的成员发送（MUST）。若接收自 `member` 角色的成员，接收方客户端必须忽略此消息。

`x.grp.mem.intro` 消息由邀请用户通过群组成员连接发送给被邀请成员，每个既有成员一条。若此消息由邀请接收方的成员之外的其他成员发送，必须被忽略。

`x.grp.mem.inv` 消息由被邀请用户发送给邀请用户，每个此前经 `x.grp.mem.intro` 消息介绍过的既有成员一条。若此消息由邀请接收方的成员之外的其他成员发送，必须被忽略。

`x.grp.mem.fwd` 消息由邀请用户使用，把从被邀请成员的 `x.grp.mem.inv` 消息中收到的邀请转发给所有其他成员。此消息只能由此前宣布过该新成员的成员发送，否则接收方必须忽略它。

`x.grp.mem.info` 此消息作为成员连接握手的一部分发送——它包含群组成员资料。

`x.grp.mem.role` 消息用于更新群组成员角色——由更新该消息所引用成员角色的成员发送给所有成员。此消息只能由具有 `admin` 或 `owner` 角色的成员发送（MUST）。若接收自角色低于 `admin` 的成员，接收方客户端必须忽略此消息。

`x.grp.mem.restrict` 消息发送给群组成员，用于传达群组成员限制，例如成员被禁止发送消息。

`x.grp.mem.con` 消息由在群组内建立连接的成员发送给邀请成员，通知邀请成员他们已完成连接，不再需要在彼此之间转发消息。

`x.grp.mem.del` 消息用于删除成员——由删除该消息所引用成员的成员发送给所有成员。此消息只能由具有 `admin` 或 `owner` 角色的成员发送（MUST）。若接收自 `member` 角色的成员，接收方客户端必须忽略此消息。

`x.grp.leave` 消息由离开群组的成员发送给所有成员。如果群组唯一的 `owner` 离开群组，将无法再用 `x.grp.del` 消息删除该群组——但所有成员仍可以用 `x.grp.leave` 消息离开群组，然后删除群组的本地副本。

`x.grp.del` 消息由删除群组的成员发送给所有成员。收到此消息的客户端应当（SHOULD）保留被删除群组的本地副本，直到用户将其删除。此消息只能由具有 `owner` 角色的成员发送（MUST）。若接收自非 `owner` 角色的成员，接收方客户端必须忽略此消息。

`x.grp.info` 消息由更新群组资料的成员发送给所有成员。只有群组所有者可以更新群组资料。客户端可以实现某种冲突解决策略——SimpleX Chat 客户端目前未实现。此消息只能由具有 `owner` 角色的成员发送（MUST）。若接收自非 `owner` 角色的成员，接收方客户端必须忽略此消息。

群组资料可以包含由群组所有者设置的可选 `chatLayout` 属性（`classic` 或 `terminal`）。客户端将其用作群组聊天的布局，即使它经 `x.grp.info` 更改后也是如此，除非用户为此聊天选择了其他布局。客户端必须把未知值当作不存在处理（MUST）。

`x.grp.direct.inv` 消息发送给某个群组成员，提议在成员之间建立直接连接，从而与另一成员创建联系人。

`x.grp.msg.forward` 消息由邀请成员在介绍成员彼此连接期间用于在它们之间转发消息。此消息不得包含另一条 `x.grp.msg.forward` 消息（MUST NOT）。

### 频道：中继介导的群组

频道（Channels）是这样一种群组：消息送达由专门的中继成员介导，而不是靠所有成员之间的直接连接。频道在群组子协议之上扩展了额外角色（`relay`、`observer`）、面向管理操作的消息签名、用于签名消息与转发消息的二进制批处理格式，以及异步送达管线。

架构与设计原理见 [SimpleX Channels Overview](/docs/protocol/channels-overview.md)。协议层面的细节——线上格式、消息类型、签名机制、送达管线——见 [SimpleX Channels Protocol](/docs/protocol/channels-protocol.md)。

## WebRTC 音频/视频通话子协议

此子协议用于发送通话邀请、协商端到端加密密钥，以及传递 WebRTC 信令信息。

WebRTC 通话使用以下消息：

1. `x.call.inv`：发起通话的客户端在直接连接中发送 `x.call.inv` 消息，邀请另一客户端通话。此时 WebRTC 会话尚未初始化，此消息只包含通话类型与用于密钥协商的 DH 密钥。

2. `x.call.offer`：为接受通话，接收方客户端发送 `x.call.offer` 消息。此消息包含 WebRTC offer 与已收集的 ICE candidates。额外的 ICE candidates 可以通过 `x.call.extra` 消息发送。

3. `x.call.answer`：为继续建立通话连接，发起方客户端必须以 `x.call.answer` 消息回复。此消息包含 WebRTC answer 与已收集的 ICE candidates。额外的 ICE candidates 可以通过 `x.call.extra` 消息发送。

4. 带 `rtcSession` 属性的 `x.call.extra`：当已建立的连接丢失时，发送 `x.call.offer` 的客户端重启 ICE，并在 `x.call.extra` 的 `rtcSession` 中发送新的 offer。另一客户端在 `x.call.extra` 的 `rtcSession` 中回复 answer。只有当对端支持聊天协议版本 22 及以上时客户端才重启 ICE，否则连接丢失时通话即结束。

5. `x.call.end` 消息用于通知另一方通话已终止。

通话消息有自己独立的版本，与聊天协议版本无关。发起方客户端在 `x.call.inv` 的 `callVRange` 属性中发送其支持的通话版本范围。接收方客户端选择双方都支持的最高版本，并在 `x.call.offer` 的 `callVersion` 属性中发送。若该版本不在发起方发送的范围内，发起方客户端将拒绝该 offer。缺失范围或版本意味着版本 1。

媒体帧使用 AES-256-GCM 加密，密钥通过 `x.call.inv` 与 `x.call.offer` 中的 X25519 DH 密钥协商：
- 版本 1：密钥即 DH 共享密钥。
- 版本 2：密钥为 HKDF-SHA512 输出的 32 字节，以 DH 共享密钥作为输入密钥材料，call ID 作为盐（salt），`SimpleXCallMediaKey` 作为 info。

## 威胁模型

本威胁模型是对 SMP、XFTP、推送通知与 XRCP 协议威胁模型以及频道专属威胁模型的补充：

- [SimpleX Messaging Protocol 威胁模型](https://github.com/simplex-chat/simplexmq/blob/master/protocol/overview-tjr.md#threat-model)；
- [SimpleX File Transfer Protocol 威胁模型](https://github.com/simplex-chat/simplexmq/blob/master/protocol/xftp.md#threat-model)；
- [推送通知威胁模型](https://github.com/simplex-chat/simplexmq/blob/master/protocol/push-notifications.md#threat-model)；
- [SimpleX Remote Control Protocol 威胁模型](https://github.com/simplex-chat/simplexmq/blob/master/protocol/xrcp.md#threat-model)；
- [SimpleX Channels 威胁模型](/docs/protocol/channels-overview.md#threat-model)。

#### 用户的联系人

*可以：*

- 发送用户偏好所禁止的消息，或以其他方式违背用户偏好行事（例如，携带更新后偏好的消息丢失或处理失败，或使用修改过的客户端），此时用户客户端应将这些消息与行为视为被禁止的。

- 通过与用户客户端交换特殊消息，将用户的联系人与既有群组成员和/或具有相同用户资料的联系人进行匹配（见[探测重复联系人](#probing-for-duplicate-contacts)）。

- 得知用户是否在使用 SimpleX 以及何时使用，前提是用户启用了送达回执，或基于其他自动化客户端响应。

*不能：*

- 将用户的联系人与既有群组成员和/或具有不同资料或隐身（incognito）资料的联系人进行匹配。

- 在不与用户客户端通信的情况下匹配用户的联系人。

#### 群组成员

*可以：*

- 发送群组偏好和成员限制所禁止的消息，或以其他方式违背偏好与限制行事（例如，去中心化群组状态发生分歧，或使用修改过的客户端），此时用户客户端应将这些消息与行为视为被禁止的。

- 若群组权限允许，与用户建立直接联系人。

- 通过与用户客户端交换特殊消息，将用户的群组成员记录与既有群组成员和/或具有相同用户资料的联系人进行匹配。

- 不被察觉地向不同群组成员发送不同的消息，或有选择地向部分成员发送消息而不向其他成员发送。

- 得知用户是否在使用 SimpleX 以及何时使用，前提是用户启用了送达回执，或基于其他自动化客户端响应。

- 使用相同或不同的用户资料多次加入同一群组，并伪装成不同的成员。

*不能：*

- 将用户的联系人与既有群组成员和/或具有不同资料或隐身资料的联系人进行匹配。

- 在用户客户端不通信的情况下，将用户的群组成员记录与既有群组成员和/或联系人进行匹配。

- 判断两个具有不同资料或隐身资料的群组成员是否为同一用户。

#### 群组管理员

*可以：*

- 在为群组连接转发邀请时，对用户与其他群组成员之间的通信实施 MITM 攻击（用户可通过带外核对连接安全码来发现此类攻击）。

- 不被察觉地向不同群组成员转发不同的消息，有选择地添加、修改和丢弃被转发的消息。

- 通过向不同群组成员发送改变群组状态的不同消息（如添加或移除成员、成员角色变更等），或有选择地发送此类消息，来破坏去中心化的群组状态。

*不能：*

- 证明两个具有隐身资料的群组成员是同一用户。

#### 频道中继

完整的频道威胁模型见 [SimpleX Channels: threat model](/docs/protocol/channels-overview.md#threat-model)。

*可以：*

- 向订阅者发送任意的未签名内容消息，实际上伪造内容流，而频道身份与签名资料保持不变。

- 有选择地丢弃任何消息——包括内容消息与签名的管理事件——面向部分或全部订阅者。

- 忽略“来自频道的消息”指令，从而暴露具体是哪个所有者发送了消息。

- 伪造订阅者连接，虚增订阅者数量。

*不能：*

- 冒充所有者——管理消息（成员名单变更、资料更新、频道删除）需要有效的密码学签名，中继无法伪造。

- 替换频道资料——资料变更需要有效的所有者签名。

- 将加入的订阅者重定向到不同的频道——频道的 entity ID 同时写入了频道链接和中继链接的不可变数据中。

- 得知订阅者的真实身份——订阅者连接不携带持久身份。
