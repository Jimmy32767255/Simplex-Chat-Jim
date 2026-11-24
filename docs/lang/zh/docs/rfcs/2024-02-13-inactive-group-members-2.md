| 中文 | [EN](/docs/rfcs/2024-02-13-inactive-group-members-2.md) |

# 不活跃的群组成员（简化版）

[原文档](/docs/rfcs/2023-11-21-inactive-group-members.md)

## 问题

由于会向不活跃的群组成员发送消息，群组流量高于必要水平。

## 解决方案

### 改进连接删除

- 退出或删除群组时，批量执行数据库操作以优化性能。
- 在 agent 中，修复连接尚有未决消息时可能被删除的竞态。
  - 当前 agent 的逻辑是：如果连接没有剩余的接收队列，就立即删除该连接。
  - 最简单的做法是为这一改进实现一个智能版 `deleteConn`，检查 `snd_messages` 表中是否还有剩余消息，如有则保留该连接。
  - 虽然这可以改善群组退出和删除消息的投递，但对其他用例也可能产生不理想的副作用，因为所有待发送消息都会在删除连接之前发出。例如，用户在糟糕的网络下发送了几条消息，然后决定删除联系人；消息可能在用户处于良好网络时、在删除之前就被送达，即便这与用户的意图相悖，而且消息在删除时还没离开用户的设备。考虑到这种竞态一旦发生，其效果等同于直接删除应用来退出群组，或只在本地删除用户资料，因此为这个用例影响普通的联系人删除可能不是个好主意。

### 跟踪成员不活跃

- 在 QUOTA 错误时把成员标记为不活跃，收到 QCONT 时重置为活跃
  - 为每个群组成员跟踪 `group_members.inactive` 标志
  - 出现 SMP.QUOTA 错误时，agent 向客户端通知 ERR CONN QUOTA（新的 ConnectionErrorType QUOTA）
  - 收到 QCONT 时，agent 通知客户端（新事件）
  - 除 QCONT 之外，任何消息或回执也会重置该状态
- 如果成员不活跃，则不向其发送消息
  - 是只不发送内容消息（x.msg.new 等），而始终发送改变群组状态的消息？
  - 还是不发送任何消息？
- 跟踪每个成员被跳过的消息数量以及第一条被跳过的消息
  - 计数 `group_members.skipped_msg_cnt`
  - 只统计计入历史的相同类型/标准的消息
  - 跟踪 `group_members.skipped_first_shared_msg_id`（只算内容消息，还是包括服务消息？）
- 在下一条消息之前发送 XGrpMsgSkipped
  - 检查 `skipped_msg_cnt` > 0 且 `skipped_first_shared_msg_id` 不为空，以便只发送一次，发送后重置

```haskell
XGrpMsgSkipped :: SharedMsgId -> Int64 -> ChatMsgEvent 'Json -- from, count
```
