| 中文 | [EN](/docs/rfcs/2024-07-09-group-snd-status.md) |

# 群组消息发送状态

## 问题

目前在 UI 的聊天条目（chat item）信息中：
- 已发送的消息与待发送的消息没有区分。
- 待发送消息的原因没有区分（正在建立连接，或成员不活跃）。
  - 由于群组转发通常不会出现前一种情况，这一项可以忽略。
- 等待管理员转发的消息未被统计在内。

## 解决方案

在聊天条目信息中为群组发送引入新的状态加以区分：
- forwarded（已转发）
- inactive / pending（不活跃 / 待发送）

方案 1 是在 CIStatus / ACIStatus 类型中添加这些状态。

优点：
- 简单。

缺点：
- 进一步混淆聊天条目的状态类型，引入不可能出现的状态 / 不同维度的状态，因为它们并不直接适用于聊天条目，而是群组发送过程的技术性细节。

方案 2 是创建一个新类型 GroupSndStatus。

```haskell
data GroupSndStatus
  = GSSNew
  | GSSForwarded
  | GSSInactive
  | GSSSent
  | GSSRcvd {msgRcptStatus :: MsgReceiptStatus}
  | GSSError {agentError :: SndError}
  | GSSWarning {agentError :: SndError}
  | GSSInvalid {text :: Text}
```

大多数状态与 CIStatus 的发送状态相同，只是为群组发送过程额外增加了 forwarded 和 inactive。

优点：
- 把聊天条目的展示与群组发送过程分离。
- 允许未来扩展而不会进一步混淆 CIStatus 类型。

缺点：
- 工作量更大。
- 需要与 ACIStatus 保持向后兼容的解码，才能从数据库读取先前的数据。
