| 中文 | [EN](/docs/rfcs/2022-12-17-user-profiles.md) |

# 用户资料

## 问题

在单个客户端中拥有不同通信上下文且互不共享元数据的便利性。

目前需要更换聊天数据库并重启聊天。

当前数据库以外的事件（通知）无法接收。

## 方案

在单个数据库中支持多个用户资料。

与相同服务器的传输连接在各资料之间不共享。

## 设计

### API

- 使用现有的 CreateActiveUser API 创建新用户

- APIListUsers

- APISetActiveUser UserId

- CRUsersList {users :: [User]}

- 终端 API

### 订阅

- 获取所有用户的连接，订阅所有——以接收非活跃用户的事件

- 把订阅映射到用户？

- 是否可以只订阅一个用户的连接？`StartChat {allUsers :: Bool}` API

- 如果有多个用户资料——以最后活跃的用户启动（持久化？），还是总是先加载用户列表并等待选择？终端是否相同？

### 聊天条目过期

- store 支持按用户进行此配置

- 对所有用户以不同 ttl 过期聊天条目

  - 在 `runExpireCIs` 中获取用户列表，对每个用户——获取 `getChatItemTTL` 并运行 `expireChatItems`

### 阅后即焚消息

- `cleanupManager` - 移除按 User 的参数化

- 要么用 `getTimedItems` 为所有用户启动删除线程，要么与过期处理类似获取用户列表并对每个用户运行 `cleanupTimedItems`

### 事件

- 事件需要包含它们针对哪个用户发生的信息

  ```haskell
  data UserChatResponse = UserChatResponse
    { user :: User,
      chatResponse :: ChatResponse
    }
  ```

- 在 APIResponse、toView 等中把 ChatResponse 替换为 UserChatResponse

- 在 `agentSubscriber` 中不从 controller 获取 currentUser，而是：

  - 通过 agent 连接 ID 从数据库获取用户

  - 从订阅的 user-connections 映射中获取——要么需要扫描，要么必须反转键和值，而且键必须是 agent 连接 ID 而不是数据库连接 ID——从数据库读取可能更容易/更好

- 非活跃用户资料可以显示在通知中

- 通过通知交互——为简单起见禁止？或修改 API 以允许指定 User？

- 对聊天模型的更改仅应用于当前用户

### ChatController

- currentCalls：

  - 更改 `currentCalls` 的键？`currentCalls :: TMap (UserId, ContactId) Call`

  - `restoreCalls` - 对所有用户？

  - 通过通知交互——对非活跃用户禁止？在接受前切换当前用户？

- `incognitoMode` - 保存设置还是在用户间共享？

- 切换活跃用户时重置 `activeTo`？

- 在 `newChatController` 中创建 smpAgent 时 - `getSMPServers` 必须为所有用户获取服务器，或取决于 StartChat 中的 allUsers 标志；// 移除 known_servers 表？

- `AgentConfig` 应取决于每用户的网络配置？

- 再检查其他状态

### 存储

- schema 已支持多个用户

- 持久化最后活跃的用户？

- 持久化用户设置？（见下文）

### 前端

- 从设置可进入用户资料列表视图，从那里切换活跃用户

- 该视图中是否需要额外信息？例如未读消息数量

- 网络配置存储在应用偏好中——若未更改，则在用户之间相同

  - 按用户持久化到数据库并加载？

  - 不同平台的配置不同

  - 为每个用户把网络设置以 json 保存为单独偏好？动态偏好还是预定义用户数？

- 其他设置同理 - 自动接受图像、发送链接预览等。

### 终端视图

- 对非活跃用户，视图响应应标明它属于另一个用户资料，例如 `[<user_name>]`、`[user: <user_name>]`

- 不为非活跃用户资料设置 `activeTo`

- 在其他用户资料中回复消息的唯一方式是先手动切换当前活跃用户？
