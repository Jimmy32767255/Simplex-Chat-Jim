| 中文 | [EN](/docs/rfcs/2022-08-26-group-connections-recovery.md) |

# 异步命令后的群组连接恢复

## 问题

与直接聊天连接类似，群组连接也可能因 IO 失败而无法建立，例如网络不佳时。此时 agent 会抛出错误。对于直接连接，把错误传播到 UI 以提示失败是可行的，用户可以重试。对于群组连接，这不可行，因为每当有新成员加入时会自动建立多个连接（除主持人外每个现有成员各 2 个），用户无法重试。

## 方案 2

- 在 agent 中使用单独的命令处理队列

- Chat 为命令创建关联 ID（correlation id）

- Chat 有表示可能续延（continuation）的数据结构

- Chat 把关联 ID 和续延保存到数据库

- Agent 在命令完成后以关联 ID 异步响应

- Chat 通过关联 ID 恢复续延并处理

## 方案

- 添加命令 `createConnection`、`joinConnection`（以及 `allowConnection`？）的特殊版本，agent 以连接 ID 和状态同步响应它们；

- 添加新连接类型 `NewConnection` / `NoQueueConnection`；

- 添加表示这些命令异步完成的 agent 响应，例如 `CREATE_SUCCESS`、`JOIN_SUCCESS`（？）；

- 在订阅时返回连接状态；

在 chat 中：

- 事件驱动处理——群组连接使用带同步响应的命令，保存中间连接状态，处理成功响应；

- 订阅时检查连接状态是否变化，若变化则运行相应的续延——与成功事件的处理相同。

### 命令的使用

群组连接中 `joinConnection` 用于：

- #779 ：加入群组时 - `APIJoinGroup`；
- #2147 ：收到针对群组和直接连接的 `XGrpMemFwd` 消息时；-- 从邀请成员到现有成员

`allowConnection`：

- #1419 ：在直接连接内的 `CONF` 中收到 `XGrpMemInfo` 时；-- XGrpMemFwd 之后从现有成员到被邀请者
- #1486 ：在群组连接内的 `CONF` 中收到 `XGrpAcpt` 时；-- 从被邀请者到主持人
- #1495 ：在群组连接内的 `CONF` 中收到 `XGrpMemInfo` 时；-- XGrpMemFwd 之后从现有成员到被邀请者

`createConnection`：

- #756 ：邀请新成员时 - `APIAddMember`，可能无需恢复——可以通过错误提示；
- #2112 ：收到针对群组和直接连接的 `XGrpMemIntro` 消息时，对每个被引入的成员各一次；-- 从主持人到被邀请者

## 其他

Chat.hs #1419 - 为什么发送的是 XOk 而不是 XGrpMemInfo？
