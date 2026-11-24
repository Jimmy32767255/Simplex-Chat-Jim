| 中文 | [EN](/docs/rfcs/2023-05-30-rotation-improvements.md) |

# 连接切换改进

## 问题

- chat 不知道切换的状态，导致无法判断切换是在进行中还是卡住了。

- 在第一次切换完成前可能触发多次连接切换，留下未使用的队列。

## 方案

通过扩展的 `ConnectionStats` 把切换状态传播到 UI。UI 将在切换进行中时显示切换状态，发起切换的按钮将根据切换状态决定是否禁用。

### Agent 后端

给 `connections` 表添加以下字段：

```sql
ALTER TABLE connections ADD COLUMN rcv_switch_status TEXT;
ALTER TABLE connections ADD COLUMN snd_switch_status TEXT;
```

我们可以使用现有的 `SwitchPhase` 类型作为状态，或为 rcv 和 snd 切换分别使用更详细的新类型。

```haskell
data RcvSwitchStatus
  = RSSQueuingSwch      -- set in beginning of switchConnectionAsync' before queueing SWCH command
  | RSSSwchStarted      -- set in beginning of switchConnection'
  | RSSQueuingQADD      -- set in switchConnection' before queuing QADD
  | RSSSentQADD         -- set in runSmpQueueMsgDelivery after receiving Right in response to sending QADD
  | RSSReceivedQKEY     -- set on receiving QKEY, in beginning of qKeyMsg
  | RSSQueueingSecure   -- set before queueing ICQSecure in qKeyMsg
  | RSSSecureStarted    -- set in beginning of ICQSecure processing in runCommandProcessing
  | RSSQueueingQUSE     -- set in ICQSecure processing before queueing QUSE
  | RSSMessageReceived  -- set after receiving first message in the new queue (processSMPTransmission, setRcvQueuePrimary)
  | RSSQueueingDelete   -- set before queuing ICQDelete in processSMPTransmission
  | RSSDeleteStarted    -- set in beginning of ICQDelete processing in runCommandProcessing

-- after ICQDelete processing rcv_switch_status is set back to NULL, on internal errors as well

canStopRcvSwitch :: RcvSwitchStatus -> Bool
canStopRcvSwitch = \case
  RSSSentQADD -> True
  _ -> False
```

我还不知道大多数状态的用途，除调试以及更细粒度地把切换状态转换为 UI 表示之外。至少，记录切换的最开始（异步命令、同步命令）、发送 QADD 和接收 QKEY 的时点，以及 ICQDelete 后的重置似乎是必要的。`SwitchPhase` 类型似乎不够。

当切换进行中时，在 UI 中反复切换连接只允许在 RSSSentQADD 状态下进行——以避免与内部命令处理和发送方处理的竞态条件。

重复切换连接的逻辑可以在客户端层面拆分为 stopSwitchConnection 和现有的启动切换命令（基本上是 chat 替用户自动化两个按钮）。

```haskell
stopSwitchConnection :: AgentErrorMonad m => AgentClient -> ConnId -> m ConnectionStats
stopSwitchConnection c = do
  -- in transaction:
  --   if rcv_switch_status is RSSSentQADD:
  --     - deleteConnRcvQueue
  --     - reset rcv_switch_status to NULL
  --   else: throw error
  -- deleteQueue on server
```

重复切换会向发送方重复发送 QADD，发送方应删除之前设置为替换现有队列的 snd 队列（在 qAddMsg 中检查）。

Snd 切换状态：

```haskell
data SndSwitchStatus
  = SSSReceivedQADD     -- set on receiving QADD, in beginning of qAddMsg
  | SSSQueueingQKEY     -- set in qAddMsg before queuing QKEY
  | SSSReceivedQUSE     -- set on receiving QUSE, in beginning of qUseMsg
  | SSSQueueingQTEST    -- set in qUseMsg before queuing QTEST
  | SSSSentQTEST        -- set in runSmpQueueMsgDelivery after receiving Right in response to sending QTEST

-- after processing AM_QTEST_ in runSmpQueueMsgDelivery, snd_switch_status is set back to NULL
```

对于发送方，知道"snd 切换进行中"就够了，因为发送方无法对接收方的切换做任何动作，所以状态粒度不是必需的，但它对调试和 UI 表示可能有用。

---
问题：
如果新队列中的永久性错误阻止切换完成，切换将永远卡住，且不允许重复切换。这种情况下如何在切换进行中中止切换？

方案：
- 接收方出现永久错误时，删除队列（在服务器上 deleteQueue，捕获错误；数据库中 deleteConnRcvQueue），把 rcv_switch_status 重置为 NULL。但是，如果 rcv_switch_status 是 RSSMessageReceived、RSSQueueingDelete、RSSDeleteStarted 之一，说明发送方已删除原始队列且无法回退，所以接收方必须无视永久错误完成切换。
- 发送方出现永久错误时（例如尝试发送 QTEST 时的 AUTH 错误），接收方无从得知切换永远不会完成——一个选项是发送方在原始队列中发送新消息 "QERR SMPQueueInfo"（/ QFAIL）并从数据库删除队列；收到 QERR 后接收方尝试在服务器上删除队列，在数据库中删除队列，把 rcv_switch_status 重置为 NULL。

可能需要新的 SPFailed SwitchPhase 来通知客户端，使切换失败作为新的聊天条目在客户端可见。

如果反正都要添加这个新的 QERR 消息——为什么还要允许停止/重新触发切换？发送方 agent 在尝试发送 QKEY 出现永久错误时也可以发送 QERR。这样可以减少所需的状态数量，并无需在 agent 中引入 stopSwitchConnection API / 停止逻辑。
---

向 chat 和 UI 传达切换状态的类型：

```haskell
-- rename:
--   ConnectionStats -> ConnectionInfo,
--   getConnectionServers -> getConnectionInfo

data ConnectionInfo = ConnectionInfo
  { rcvServers :: [SMPServer],
    sndServers :: [SMPServer],
    rcvSwitchStatus :: Maybe RcvSwitchStatus,
    sndSwitchStatus :: Maybe SndSwitchStatus
  }
```

现有连接：

- 对于已有切换进行中的现有连接，是否应允许切换？
- 如果不允许，如何区分切换是否进行中——通过连接有多个队列来判断？
- 如果允许，如何处理带有未完成切换产生的额外队列的连接？

最简单的做法是允许对已有切换进行中和/或带多个切换队列的现有连接进行切换。目前这是允许的，所以不会破坏任何新东西。
