| 中文 | [EN](/docs/rfcs/2025-02-17-member-send-limits.md) |

# 成员发送限制

## 问题

对成员发送消息进行速率限制，以防止群组中的滥用行为。

## 方案

每个成员记录增加 `rateLimit :: Maybe MemberRateLimit`，默认为 Nothing。Nothing 表示常规成员使用默认速率限制（`MRLWindow`），owner/admin/moderator 则不限制（`MRLNone`）。默认速率限制在配置中定义，例如 60 秒窗口内最多 15 条消息，也可以在群组资料中定义。

可以按成员覆盖速率限制：由同角色或更高级别成员发送带更新后 `rateLimit` 的 `XGrpMemRestrict`，方式类似于更改角色。`APIRateLimitMember` 允许为成员启用或禁用速率限制，我们也可以在其中提供更细粒度的控制（传入 `WindowLimit`），但对 UI 来说似乎过于复杂。

```haskell
data MemberRateLimit
  = MRLNone -- default for owners, admins, moderators
  | MRLWindow WindowLimit
  deriving (Eq, Show)

data WindowLimit = WindowLimit
  { window :: Int, -- seconds
    limit :: Int
  }
  deriving (Eq, Show)

-- sent in XGrpMemRestrict
data MemberRestrictions = MemberRestrictions
  { restriction :: MemberRestrictionStatus,
    rateLimit :: Maybe MemberRateLimit -- Nothing means use default
  }
  deriving (Eq, Show)

-- new api in ChatCommand
| APIRateLimitMember GroupId GroupMemberId

-- new response in ChatResponse
| CRMemberRateLimit {user :: User, groupInfo :: GroupInfo, member :: GroupMember}

-- new field in GroupMember
data GroupMember = GroupMember {
  ...
  rateLimit :: Maybe MemberRateLimit,
  ...
}
```

速率限制覆盖需要持久化在群组成员记录上。

```sql
ALTER TABLE group_members ADD COLUMN rate_limit TEXT; -- MemberRateLimit JSON encoded
```

对发送和接收都可以在固定窗口内跟踪限额。

```haskell
data ChatController = ChatController {
  ...
  memberLimits :: TMap (GroupId, MemberId) (TVar MemberRateLimitWindow),
  ownLimits :: TMap GroupId (TVar MemberRateLimitWindow),
  ...
}

data MemberRateLimitWindow = MemberRateLimitWindow {
  startedAt :: UTCTime,
  windowLimit :: WindowLimit,
  messages :: Int
}
```

客户端在状态中为每个可发言成员跟踪限额——`memberLimits`。若当前窗口的时间间隔已过（对照 `MemberRateLimitWindow` 的 `startedAt` 检查），重置 `messages` 计数器。

按群组跟踪自身限额——`ownLimits`。当达到群组限额时，向 UI 发送 `CRGroupSendingLimited blocked = True` 事件以阻止在群组中发送。之后通过调度后台进程，在间隔结束后发送 `CRGroupSendingLimited blocked = False` 来解除 UI 中的发送限制？

```haskell
-- new event in ChatResponse
| CRGroupSendingLimited {user :: User, groupInfo :: GroupInfo, blocked :: Bool}
```

### 接收受限成员的消息

收到超出限额成员的消息时，将其作为被禁止（prohibited）而处理失败。我们可以限制内容消息、更新、reaction 等。实际上只有常规成员会被限制，因此无需限制服务消息。删除（deletes）要不要限制？

问题：

- 发送端与接收端窗口跟踪可能不一致 -> 改为基于 item_ts 跟踪？；
- 订阅（subscription）会造成消息洪峰；
- 服务器停机（或网络中断）导致发送端积压大量待发消息 -> item_ts 跟踪无法解决。问题与订阅类似：短时间内合法收到大量消息。
- 这种方法并不能减少取回消息的负载，也减少不了消息从 agent 传到 chat 的全部机制开销。

订阅问题可以这样解决：在订阅期间（客户端"知道"自己在订阅中）及其后一段时间内不跟踪限额。多长时间——30 秒 / 1 分钟？——任意定，离线时间越长，未取回的消息越多，释放的配额导致更多待发消息被发出。

更好的做法是完全不丢弃（禁止）消息，而是在一段时间内暂停每个连接的接收。可能的途径：

- 不发送（延迟）ACK —— 坏主意，会导致客户端重启后重复处理，以及其他可能的投递失败。
- ACK 带参数 `wait` 给服务器 —— 服务器在发送下一条消息前先等待。
- 取消订阅（杀掉客户端？）一段时间后再重新订阅 —— 开销更大。
- 通知 agent 暂缓下一条消息 —— 类似延迟 ACK，但至少我们不处理消息。（例如也通过 ACK 实现，只是等待参数是给 agent 的）
- 重做 chat 与 agent 之间的通信，改为按连接队列传递（目前是单一的 `subQ`）—— 复杂，但能得到开销更低的"取消订阅"？本质上 agent 仍然像前一方案那样暂存消息。
