| 中文 | [EN](/docs/rfcs/2023-11-21-inactive-group-members.md) |

# 不活跃的群组成员

## 问题

由于缺乏对不活跃群组成员的诊断，群组流量高于必要水平。所谓“不活跃”，我们指那些无限期离线的群组成员：未退出群组就卸载了应用、在删除连接前未能发送 x.grp.leave 消息，或以任何其他方式未能明确告知后续不再活跃。

目前其他群组成员会继续把这类成员当作活跃成员，向其连接发送消息，直到超出接收 SMP 队列的配额，而待发送消息在那之后仍会被缓慢重试。

## 解决方案

识别不活跃成员，并不向其连接发送消息。周期性上线的静默成员应继续收到消息，因此把成员标记为不活跃的决策应当保守。

Agent：
- 出现 SMP.QUOTA 错误时以 ERR CONN QUOTA 通知客户端（新的 ConnectionErrorType QUOTA）。
- 收到 QCONT 时通知客户端（新事件）。

Chat，发送侧，按成员：
- unanswered_snd_msg_count —— 连续发送且未收到该成员消息的消息数量。
- last_rcv_ts —— 最后一次收到消息的时间戳。
- inactive 标志。
- 在以下情况设置 inactive：
  - agent 报告 QUOTA 错误。
  - 发送消息时：(unanswered_snd_msg_count > K) && (last_rcv_ts 早于 Ddiff 天前)，Ddiff = 1/2/3 天？
- 重置 inactive：
  - 收到 QCONT 时。
  - 收到消息或回执时。同时重置 unanswered_snd_msg_count、last_rcv_ts。
- 若成员 inactive，则不向其发送。
  - 是只不发送内容消息（x.msg.new 等），而始终发送改变群组状态的消息？
- unanswered_snd_msg_count、last_rcv_ts 仅对版本兼容的成员进行跟踪、检查、重置。

Chat，接收侧，按成员：
- unanswered_rcv_msg_count —— 连续收到且未向该成员发送消息的消息数量。
- 在以下情况发送不可选的回执 / 另一条（新的）协议消息：
  - 收到消息时：unanswered_rcv_msg_count > M，M < K。
- 向成员发送消息或回执时重置 unanswered_rcv_msg_count。
- unanswered_rcv_msg_count 仅对版本兼容的成员进行跟踪、检查、重置。

\***

考虑上述条件：

> (unanswered_snd_msg_count > K) && (last_rcv_ts 早于 Ddiff 天前)

它仍然没有覆盖以下情形：

1. 发送成员在第 D1 天向静默成员发送几条（N1，N1 < M）消息。
2. 发送成员连续几天不发消息。
3. 发送成员在第 DI 天（DI - D1 大于上述条件中的天数差）向静默成员发送更多消息（N2，N1 + N2 > K），此时静默成员离线。
   - 发送成员检查上述条件并判定为真，把静默成员标记为不活跃。
   - 仅在发送侧记住 last_snd_ts 并在上述条件中加入“它不是几天前的”检查并不够，因为它会被当天的发送覆写，只对当天第一次发送判定为假。可行的做法是记住 prev_session_last_snd_ts 或 prev_day_last_snd_ts，但这会让逻辑更复杂，而且大概仍无法涵盖某些时区差异。
4. 发送成员发送更多消息，这些消息不会为已标记为不活跃的静默成员排队。
5. 静默成员上线，收到消息后发送回执，满足上述条件：`unanswered_rcv_msg_count > M`，并会丢失其后的消息。
   - 如果发送成员把第 4 步的消息创建为待发送、并在收到静默成员的回执后发送，静默成员要等发送成员上线后才能收到。如果他们处于不同时区，这可能发生在第二天。

即使没有第 1 步，同样的情况也会发生——只需在对方离线时发送大量消息即可。

K 与 M 的差值越大，问题越缓和，但如果把 K 设成远大于 M，整个机制就失效了，因为那时我们只需依赖 QUOTA 错误来把群组成员标记为不活跃（并在 agent 中不做慢速重试？）。

也许一个可接受的解法是给清理管理器（cleanup manager）添加一个任务，在条件 (unanswered_rcv_msg_count > 0) && (last_reply_ts 早于 1 天前) 成立时向所有成员发送回执。（在接收侧的跟踪中加入 last_reply_ts）。也许它应是独立于清理管理器的任务，只在每次启动时执行一次，或以更长间隔执行。

\***

此外，我们可以考虑用更小的 AUTH 错误计数把群组成员连接视为已禁用。目前是 10 条消息，可以是 1 条。

### 投递暂停通知

接收侧重新上线、回复并继续收消息时，它无从得知来自发送成员的消息出现过空缺。为通知接收成员投递被暂停，发送成员应向其发送包含最后一条已发送消息的 shared message id 的通知（新的协议事件）：

```haskell
XGrpMemSuspended :: SharedMsgId -> ChatMsgEvent 'Json
```

发送侧额外跟踪：
- xgrpmemsuspended_sent 标志——以便只发送一次。

处理它时，接收成员创建一个“空缺”聊天条目（例如事件提示“成员 x 因你不活跃而暂停了向你投递，消息可能出现空缺”）。

在接收成员通过发送任何回复表示活跃之后，发送成员可以先发送消息历史，再继续正常投递。

消息历史的起点：要么接收成员用另一个新的协议事件请求从特定 shared message id（在 XGrpMemSuspended 中收到）开始的历史，要么发送成员记住这个起点而不只是标志。

### 发送消息历史

新的协议事件：

```haskell
XGrpMsgHistory :: [ChatMessage 'Json] -> ChatMsgEvent 'Json
```

发送成员从被请求/被记住的 shared message id 开始构建消息历史：
- `messages` 表会被周期性清理，因此消息要从 `chat_items` 中取回。
- 如果找不到起始 shared message id 对应的聊天条目（它可能被手动删除，或是阅后即焚消息），中止？
  - 发送成员可以按成员跟踪被跳过的消息数量，但同样，如果任何聊天条目被删除，取回的将是更旧的（此前成功发送的）聊天条目，导致消息重复。如果接收成员也清理了 `messages` 表中的记录，这些消息不会被去重。
  - 发送成员可以改为跟踪第一条未发送消息的时间戳，而不是 shared msg id。
- 发送成员大概应限制作为历史发送的消息最大数量（100 条？）。
- XGrpMsgHistory 中只应发送 XMsgNew 事件（聊天条目将被转换回文本消息）。
  - 更新、删除会体现在聊天条目列表中。
  - 表情回应会被省略。
  - 到发送历史时文件多半已过期，因此 FileInvitation 中可能只发送文件名和大小，邀请实际上无法被接受。
    - 为 CIFile 添加新标志 "expired"，让接收成员据此标记基于此类邀请创建的聊天条目。
    - MsgContainer 中的 FileInvitation 也可以可选地包含该标志，明确表示只发送了文件元数据。
    - 或者发送成员可以重新上传文件，但这看起来过于繁琐。
  - XMsgNew 事件不包含消息时间戳（通常从 agent 消息 meta 中取 broker ts），因此接收成员无法从历史中恢复时间戳。也许历史应改为包含内嵌 XMsgNew 事件的 XGrpMsgForward 事件。
- XGrpMsgHistory 很可能超过消息块大小限制。
  - 要么把构成历史的多条消息在聊天层批量成一条消息，直到超出块大小。
  - 要么在 agent 层批量发送大的历史消息。

\***

所有者在发送介绍之后，也可以向新成员发送同样的 XGrpMsgHistory 协议事件。

---

2024-02-12 更新：

### 群组“ping”

作为替代，与其按成员跟踪未回复消息计数（复杂且如上所述在某些情况下无效），群组成员可以周期性发送群组级 ping，表明自己在线活跃。

```haskell
XGrpPing :: ChatMsgEvent 'Json
```

成员跟踪：

- inactive 标志（如上——QUOTA 错误时也设置）
- 群组上的 last_snd_ts
- 群组成员上的 last_rcv_ts

客户端为每个群组运行一个检查 last_snd_ts 的工作进程，并周期性向群组发送 ping。

- 是清理管理器的一部分还是单独进程？
- 每个工作步骤中，对每个满足发送条件的群组，以随机延迟发送 ping，以降低群组间的关联性（为每个群组派生一个带随机延迟的独立线程）
- 发送条件：last_snd_ts 早于 group_ping_interval 之前
- 把 group_ping_interval 配置为例如 23 小时（这样如果用户每天同一时间打开应用，客户端每天都会满足发送条件）

收到 ping 的客户端：

- 更新 last_rcv_ts
- 向群组发送消息时，只检查时间戳差值（不再有上述 unanswered snd msg count 逻辑）
