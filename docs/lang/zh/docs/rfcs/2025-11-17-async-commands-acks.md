| 中文 | [EN](/docs/rfcs/2025-11-17-async-commands-acks.md) |

# 异步命令响应的确认（acknowledgments）

## 问题

异步命令的 continuation 若执行失败（例如因崩溃）可能永久丢失。这可能导致建立连接失败、发送连接后自动回复失败等，取决于异步命令的其他应用场景。

## 方案

一个思路是：在 agent 中持久化事件，直到 chat 确认已处理，然后在下次启动命令处理时重放它们。

### Agent 持久化

在通知 chat 之前（chat 通过 subQ 收到事件）先把响应保存到命令上。

```sql
ALTER TABLE commands ADD COLUMN event BLOB;
```

类型为 `AEvent`，需要编码以支持 To 和 FromField 实例。

Chat continuation 的应用范围非常有限，所以并非所有事件都需要保存。实际上当前只需要记录 2 类事件——见下文。这打破了 chat 与 agent 之间的分离（agent 知道该记录哪些事件），不过这一抽象早已被破坏。它可以作为 agent 与 chat 之间的约定：保留并确认哪些事件。

待定（TBC）：为只存储必要事件设计单独的类型：

```haskell
data AEventDB where
  ... -- only necessary constructors

-- AEventDB encoding, instances

toDBEvent :: AEvent -> AEventDB

fromDBEvent :: AEventBD -> AEvent
```

另一种做法是保存所有事件并要求 chat 确认所有事件。这看起来是过度设计，属于不必要的工作和泛化。

### Agent 事件处理

目前 agent 在处理完成后删除命令记录。改为：
- 保留记录，直到收到对事件的确认；
- 在收到 chat 对事件的确认时删除命令记录；
- 取下一条待处理命令时，过滤掉已处理过的命令（已保存事件的命令）；
- 在启动异步命令处理时（`resumeAllCommands`？）向 chat 重放未确认的事件。

用于命令的同一 correlation id 也可用于确认事件。

Agent API：

```haskell
ackCommandEvent :: AgentClient -> UserId -> ACorrId -> AE ()
```

### 命令 continuation

Chat 在以下事件上使用命令 continuation：
- 群组连接中的 INV - XGrpMemIntro continuation（发送带新建连接链接的 XGrpMemInv）；
- 直接连接和群组（商业聊天）连接中的 JOINED - 发送自动回复。

因此 agent 只需记录 INV 和 JOINED 事件，chat 也只需对这些事件确认处理。不过，由于 agent 不区分该保存哪些 INV，chat 应确认所有 INV。另一种方案是 chat 在发起命令时告知 agent 是否应保留该事件，例如：

```haskell
createConnectionAsync :: AgentClient -> ... -> Bool -> ...

-- Bool is flag whether to keep INV event for this command until acknowledged
```

群组中继（relay）协议可能新增 continuation，例如 owner 将中继链接加入群组链接时（setConnShortLink api 的新的异步版本）。

Chat continuation 应当是幂等的。
- 对 INV 事件更重要，以避免重复发送 XGrpMemIntro。
- 对 JOINED，最坏情况是自动回复被重发，不理想但损害不大。
- Chat 可以跟踪额外的状态，帮助确定事件处理的哪部分需要重放。
- 例如对群组 INV continuation，chat 可以在群组记录上跟踪 XGrpMemIntro 已发送。每个 continuation 待定（TBC）。
