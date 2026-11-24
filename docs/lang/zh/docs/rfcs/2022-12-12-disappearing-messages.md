| 中文 | [EN](/docs/rfcs/2022-12-12-disappearing-messages.md) |

# 阅后即焚消息

- 可以按会话开启/关闭阅后即焚消息功能，指定 ttl

- 使用偏好框架，偏好影响已发送与已接收消息的本地删除

- 变更时显示特殊聊天条目

- 在直接聊天中——可以与聊天条目交互以同意或不同意偏好变更，并相应更新偏好

  - 提出偏好变更的一方如何得知对方不同意？（也许只要联系人没有更新偏好即可接受，因为若不是双方一致就不会生效）

  - 它如何得知 ttl 上的不同意？（功能已开启——所以对双方都有效，但若未达成一致则行为不同）

  - 单个更新聊天条目还是每个事件一个？（每个事件一个可能更好，因为它们在时间上可以间隔开）

- 在群组中——由所有者设置

- 是否应允许全局配置？

- 设置变更不应阻止之前已设置的阅后即焚消息被删除

## 设计

- 给 `chat_items` 表添加 `delete_at` 字段，索引 `idx_chat_items_delete_at`

- 在 ChatController 中添加 `disappearingItems :: TMap ChatItemId (Async ())`（使用 `Weak ThreadId`？）

- 新的后台进程，定期扫描未来 30 分钟内将被删除的阅后即焚消息：

  - 在 ChatController 中添加 `cleanupManager :: TVar (Async ())`

  - 基于 delete_at 字段定期获取需要安排删除的条目

  - 对未来 30 分钟内要删除的条目——向 disappearingItems 添加线程——线程延迟到 deleteAt 日期，然后删除并向视图发送 CRChatItemDeleted

  - 对已过当前时间的条目——批量删除

  - 启动时批量删除过期条目与打开包含它们的会话之间的竞态条件——条目一旦删除就应从聊天视图中移除——是否不为批量删除优化并创建线程？批量删除后创建多个 CR？创建包含所有 id 的单个聊天响应？

- 当聊天条目被本地删除时——无论是用户删除还是通过"对所有人删除"功能——终止线程并从 map 中移除

- 当 MsgContent 聊天条目被发送或标记为已读时，根据聊天偏好向 disappearingItems 添加线程

- UI 根据聊天条目的 createdAt 日期和 deleteAt 日期显示计时器

\***

偏好一致：

- 新偏好类型？

  ``` haskell
  data DisappearingMessagesPreference = DisappearingMessagesPreference
  {
    allow :: FeatureAllowed,
    ttl :: Int
  }

  data DisappearingMessagesGroupPreference = DisappearingMessagesGroupPreference
  {
    enable :: GroupFeatureEnabled,
    ttl :: Int
  }

  -- requires changing functions and types using Preference and GroupPreference
  ```
- 聊天条目包含旧的和新的偏好值

\***

也许一致不应通过偏好框架达成，而是临时机制？例如：

- 新协议消息 `XMsgTtlOffer ttl`、`XMsgTtlAgree ttl`、`XMsgTtlOff`

- 对于直接聊天，收到 XMsgTtlOffer 时联系人 `disappearingMessages` 字段更新为

- 对于直接聊天，收到 XMsgTtlAgree 时检查 ttl 与提供的一致，然后开启

- 对于群组聊天，只需发送 XMsgTtlAgree，且应只接受来自所有者的

- XMsgTtlOff 无条件关闭，对于群组聊天应只接受来自所有者的

- 类型：

  ``` haskell
  data DisappearingMessagesState
    = DMSOff
    | DMSOffered ttl
    | DMSAgreed ttl

  data Contact = Contact
  { ...
    disappearingMessagesState :: DisappearingMessagesState,
    ...
  }

  data GroupInfo = GroupInfo
  { ...
    disappearingMessagesState :: DisappearingMessagesState,
    ...
  }

  -- make part of ChatSettings?
  ```
