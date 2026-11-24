| 中文 | [EN](/docs/rfcs/2022-09-20-chat-history-deletion.md) |

# 聊天历史删除

## 问题

目前聊天历史会无限期保留，只能手动清除——清除单条消息或按会话清除。这带来隐私问题，也会导致内存占用不断增长。

## 方案

添加一个开启定时删除聊天历史（聊天条目和文件）的选项。最初仅作为全局设置，但我们也可以考虑按会话设置。

## 实现计划

定时删除的实现计划：

- 枚举 ChatItemTTL - None、Day、Week、Month 等。

- 把 ChatItemTTL 转换为秒数的函数，用于 chatItemTTL 和 expireChatItemsInterval

- 间隔可以是：

  - TTL / 2
  - 依赖 TTL（例如 TTL 为 1 周时间隔为 1 天）（复用 ExpirationConfig 并使用固定配置？）
  - 固定 - 30 分钟？

- iOS 不是长期运行的进程，所以我们必须在启动后检查

- 为防止 NSE 运行此过程，参数化 startChat，使其即使配置了定时删除也可以在不启用的情况下启动

- 不更新 chats 和 previews？

### 聊天全局过期

API：

  - API 命令 - SetChatItemTTL ChatItemTTL，响应为 CRCmdOk
  - API 命令 - GetChatItemTTL，响应为 CRChatItemTTL

UI：

  - 在设置中新增视图，启动时调用 GetChatItemTTL 加载进模型
  - 在 UI 中更改时 - SetChatItemTTL，并更新模型
  - UI 选项与 ChatItemTTL 对应

核心：

  - 在 ChatController 中添加 expireChatItems：TVar (Maybe (Async ()))，与 agentAsync 类似？
  - 线程在运行时创建/停止，因为 TTL 更改时间隔必须动态确定（例如从 1 周改为 30 分钟，而 1 周对应的间隔是 1 天时，不应等待 1 天后才读取新间隔）
  - 添加 settings 表，字段 chat_item_ttl
  - 聊天启动时 - 读取设置，把 chat_item_ttl 转换为 chatItemTTL 和 expireChatItemsInterval（可能为 Nothing）；若不为 Nothing - 运行 expireMessages 线程并放入 controller
  - 收到 SetChatItemTTL 时 - 更新设置
    - 若为 Nothing - 取消 expireMessages，从 controller 移除，更新 store 中的设置
    - 若为 Just - 启动 expireMessages，放入 controller，更新 store 中的设置
  - expireMessages 线程：
    forever $ do
      threadDelay interval
      expiration logic
  - 过期逻辑：
    - 选择所有早于（当前时间 - TTL）的（聊天引用, 聊天条目 id），以 updated_at（created_at？）比较
    - 复用 APIDeleteChatItem 的逻辑删除每个条目（消息应被删除还是更新为 XMsgDeleted？）

#### 问题

- 单线程（更改时不重建），每轮循环及每个聊天条目都读取标志
- 若 ttl 从 none 改为某个值 - 首次同步运行，首次运行时聊天条目之间不延迟
- API / 后端用秒而不是枚举
- 作为 APISetChatSettings API 的一部分？- 不明确，首次删除可能长时间阻塞
- 固定间隔
- 若 ttl 变小，把标志设为 false，然后执行一次同步循环

### 按会话过期

API：

  - API 命令 - SetChatCITTL ChatRef ChatItemTTL，响应为 CRCmdOk
  - API 命令 - GetChatCITTL ChatRef，响应为 CRChatItemTTL
  - 如果同时做全局和联系人 API，可以是 SetChatItemTTL (Maybe ChatRef) ChatItemTTL 或 SetChatItemTTL GlobalOrChatRef ChatItemTTL，Get 同理

UI：

  - 在 UI 中 - 在 ChatInfo 视图中，打开时加载

核心：

  - 在 ChatController 中添加 expireChatCIs：map [ChatRef, Async ()]
  - 按 chatRef 添加并启动/取消
  - 保存在 contacts/groups 表中
  - 聊天启动时 - 从 contacts/groups 读取
  - 过期逻辑：按会话选择
