| 中文 | [EN](/docs/rfcs/2022-03-02-number-chat-items.md) |

# 消息回复与聊天条目序号

## 问题

许多聊天功能需要引用同一会话中之前的聊天条目：

- 条目编辑
- 条目删除
- 条目回复（带引用）
- 送达/已读回执
- 任何会修改聊天条目状态的交互功能
- 通过 DAG 实现群组消息完整性

需求最多的是回复功能。

## 建议方案

由于群组消息完整性需要的不是针对聊天条目，而是针对消息，更新后的方案是引入随机、非顺序的消息 id，在每个会话、每个发送者范围内唯一。

上述所有功能都将依赖这个 ID，例如回复将使用创建该条目的消息的 ID。

我们将在所有聊天消息中添加可选属性 `msgId`（不仅是对用户可见的消息），并在需要引用其他消息的消息中添加 `msgRef`。

`msgId` 属性是 base64 编码的 12 字节二进制数据。

用于引用消息的 JTD：

```yaml
definitions:
  msgRef:
    discriminator: type
    mapping:
      direct:
        properties:
          msgId: type: string
          sentAt: type: datetime
          sent: type: boolean # true if it is in reference to the item that the sender of the message originally sent, false for references to received items
      group:
        properties:
          msgId: type: string
          sentAt: type: datetime
          memberId: type: string # base64 member ID of the sender known to all group members for group chats
  content:
    properties:
      type: type: string
      text:  type: string
properties:
  msgId: string
  event: enum: ["x.msg.new"]
  params:
    properties:
      content: ref: content
      quote:
        properties:
          content: ref: content
          msgRef: ref: msgRef
```

该格式确保带引用的回复在不支持显示引用的客户端上显示为普通消息（`quote` 属性将被忽略）。

在缺少 chatItem/chatItemRef 时唯一不可用的功能是导航到被回复的消息。
