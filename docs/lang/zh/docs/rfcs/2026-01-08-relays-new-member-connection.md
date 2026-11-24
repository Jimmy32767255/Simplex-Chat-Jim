| 中文 | [EN](/docs/rfcs/2026-01-08-relays-new-member-connection.md) |

# 新成员与聊天中继的连接

## 问题

把新成员连接到聊天中继（chat relay）的朴素实现可能导致部分失败（部分中继连接失败），或需要恢复或清理流程。

从短链接准备好群组记录后，朴素的流程如下（APIConnectPreparedGroup）：

```
User clicks "Connect"
  -> Fetch relay links from group link (sync getConnShortLink)
  -> For each relay:
      -> Fetch ConnectionRequestUri from relay link (sync getConnShortLink)
      -> Join connection (sync joinConnection)
```

另一个正交的较小问题：

如果新成员选择以隐身（incognito）方式连接群组，同一隐身资料应发送给所有群组中继。

## 方案

### Join Connection 步骤

"加入连接"是主要步骤，我们先考虑它。

#### 方案 1：同步方式 + 捕获异常 + 恢复

所有中继连接保持同步，失败时捕获并继续处理其余中继，失败的中继再走恢复流程。所有中继都失败意味着整个命令失败，向用户提供重试。

对于部分失败，需要跟踪哪些中继成功/失败，然后触发恢复——这基本是重新实现异步命令处理已经具备的能力。

#### 方案 2：第一个中继同步，其余异步

同步连接第一个中继，其余异步连接（使用 joinConnectionAsync）。

"第一个"中继的选择是任意的，我们可能恰好选中网络较差的那个。

混合（双重）实现——"第一个"中继与其余中继分开处理。

#### 方案 3：所有中继异步

这种情况下 agent 已经处理连接可靠性；缺点是当所有中继因临时网络错误（例如客户端离线）失败时，用户无法立即看到失败。

UI 已处理"connecting..."状态，因此除上述场景外，异步路径对 UX 影响不大。UI 保持"connecting..."状态直到至少一个中继连接成功。

如果所有中继连接永久失败，需更新 UI 状态——这需要在 continuation 中对连接创建做永久错误处理（Subscriber 中的 agent 响应）。跟踪各中继连接状态以检测"全部失败"，可能基于连接状态，实现时待定（TBC）。

优点：
- 流程简单：遍历中继，启动异步连接。
- Agent 的异步命令自带恢复能力。

### 链接获取

我们考虑过为 Join 步骤处理重试，但链接获取没有重试机制。如果它是同步的且对某个中继失败，将导致到该中继的连接永久失败，除非添加额外的恢复逻辑。

#### 方案 1：带 continuation 的异步命令

新增 agent 异步命令 + chat Subscriber 逻辑的复杂度。似乎过度设计。

#### 方案 2：每个中继一个"中继连接" worker

额外的状态机，可能以中继成员记录为工作项。同样过度设计。

#### 方案 3：先同步完成所有链接获取，再继续

为避免给每个中继的链接获取添加后台恢复机制，我们可以同步获取所有链接数据，然后再异步连接各中继。

任一中继链接获取失败时，给用户重试选项。（整个操作失败并重试）

群组链接的获取也是同步的（取回中继链接列表），同样导致立即的用户重试。

### 关于隐身资料问题

无论选择哪种连接方案，都应解决这个问题。隐身资料应当：

1. 在开始任何中继连接之前创建一次；
2. 在每次连接尝试时传给所有中继。

在同步方案及复用现有逻辑的情况下，这意味着 `connectViaContact` 应接受可选的资料（而不只是标志位）。

### 建议的总体连接流程

```
User clicks "Connect"
  -> Fetch relay links from group link (sync getConnShortLink)
  -> For each relay: Fetch ConnectionRequestUri from relay link (sync getConnShortLink)
  -> Once all links are resolved, proceed - create incognito profile ONCE for all relays, if needed
  -> For each relay: Start async connection attempt (joinConnectionAsync)
  -> Agent handles connection retries internally
  -> Subscriber handles JOINED events and errors for each relay
     - At least one relay JOINED -> group becomes functional
     - All relays permanently fail -> show failure to user
```

链接获取为同步、与异步中继连接相结合，可获得与当前单连接流程相似的 UI 响应性：
- 链接获取阶段的网络失败需要用户重试；
- 连接尝试由 agent 在网络失败时自动重试；
- 链接获取成功即可确保启动异步连接尝试时客户端不处于离线状态（除非用户在此间隙离线，但该窗口极小，且连接本来就会重试）。
