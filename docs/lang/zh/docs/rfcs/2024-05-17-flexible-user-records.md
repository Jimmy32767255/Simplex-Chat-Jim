| 中文 | [EN](/docs/rfcs/2024-05-17-flexible-user-records.md) |

# 灵活的用户记录

## 问题

目前用户记录是会话的刚性容器。新会话只能为活跃用户创建。用户希望能在连接界面（即扫描二维码或粘贴链接时）直接为新会话选择用户记录。类似问题此前在 Incognito 模式上解决过：最初需要更改全局设置，后来把它作为开关移到连接界面，再后来改为在扫描链接后提供。

## 解决方案

## UI

连接 UI 将提供以其他用户身份加入连接的选项。

当前加入时的选项：

```
- "Use current profile"
- "Use new incognito profile"
```

将变为：

如果只有 2 个用户：

```
- "Use current profile"
- "Use new incognito profile"
- "Use <user 2 name> profile"
```

如果用户多于 2 个：

```
- "Use current profile"
- "Use new incognito profile"
- "Use other profile"（打开用户列表的 sheet）
```

需要考虑的事项：

- 隐藏用户应排除在此选择之外
- 选择其他用户应将其设为活跃并打开该用户的聊天列表，然后在那里创建待处理连接
- 连接规划 api 是否应考虑所有用户？

## 其他想法

### 独立用户“配置文件”中的隐身聊天

隐身会话与“主配置文件”会话交织在一起是另一个困惑点：隐身配置文件被当作主配置文件的替代品提供，但会话仍然“附加”在主配置文件上，并继承它的某些设置（例如服务器）。我们可以把所有隐身聊天统一到一个新的虚拟“隐身”用户配置文件之下。它在 UI 中有特殊呈现——不是普通用户配置文件，而是隐身模式。这可以为所有隐身聊天定制专属主题、服务器、偏好和其他设置。

``` haskell
-- Types

data User = User
  { ...
    incognitoUser :: Bool,
    ...
  }

-- Controller

APIConnect UserId IncognitoEnabled (Maybe AConnectionRequestUri)
-- -> changed to ->
APIConnect UserId (Maybe AConnectionRequestUri)
-- since conversation being incognito would be defined by user
```

考虑事项 / 问题：

- 迁移现有隐身会话并不简单：除了迁移其他聊天实体，还需要把 agent 和 chat 的连接记录迁移到新的用户记录。
  - 需要在聊天启动时进行某种程序化的一次性迁移，例如：
    - 在 agent 中创建新用户；
    - 在 chat 中创建 incognito_user 为 true 的新用户；
    - 对每个（非隐藏的，见下文）用户读取聊天列表，为所有聊天实体更新 user_id：
      - contacts、
      - groups、
      - group_members、
      - contact_profiles、
      - chat_items 等。
  - 这个新用户的服务器将包含所有有过隐身会话的用户的服务器（?）。
  - 这看起来相当复杂且容易出错。
- 更务实的做法可能是不把旧会话迁移到新用户记录，而是在各自用户的聊天列表中过滤它们，并在隐身用户配置文件中过滤它们。
  - 这种情况下，“旧式”隐身会话将由其用户记录标识（聊天列表内的头像/名称；聊天视图内注明此类设置继承自用户 x）。
  - 我们仍然可以做一个 hack，为“旧式”隐身会话应用同样的隐身用户主题。
- 另一方面，第二种做法需要为隐身用户加载所有聊天（这可能与“All chats view”有关，见下文）。
- 为隐藏用户创建隐身会话时，它仍应附加到该用户。
  - 或者我们可以创建一个“隐身隐藏用户”。
- 考虑到复杂性，这整件事看起来像个无底洞，也许不值得……
- MVP 可能是对旧式隐身联系人不做处理，只在应用里解释。类似“新的隐身会话会出现在这里，之前创建的隐身会话将继续保留在创建它们的用户配置文件中”。

### 在用户之间转发消息

在后端应该比较容易：

``` haskell
APIForwardChatItem {toChatRef :: ChatRef, fromChatRef :: ChatRef, chatItemId :: ChatItemId, ttl :: Maybe Int}
-- -> changed to ->
APIForwardChatItem {toUserId :: UserId, toChatRef :: ChatRef, fromUserId :: UserId, fromChatRef :: ChatRef, chatItemId :: ChatItemId, ttl :: Maybe Int}
-- or include UserId into ChatRef
```

在 UI 中更复杂——需要“知道”其他 / 所有用户的会话：
- 要么在模型中保存所有用户的全部会话。
- 要么让其他用户在转发列表中可展开，并在那时请求其聊天列表。

### 按用户的网络设置

需要在 agent 和后端中做修改。

在 agent 中，需要把网络设置存入 UserId 到设置的映射，类似于服务器：

``` haskell
data AgentClient = AgentClient
  { ...
    useNetworkConfig :: TVar (NetworkConfig, NetworkConfig),
    -- -> changed to ->
    useNetworkConfig :: TMap UserId (NetworkConfig, NetworkConfig), -- slow/fast per user
  }
```

Chat API：

``` haskell
APISetNetworkConfig NetworkConfig
APIGetNetworkConfig
-- -> changed to ->
APISetNetworkConfig UserId NetworkConfig
APIGetNetworkConfig UserId
```

### 所有聊天合并到一个列表

我们可以添加一个视图，让所有用户的聊天可以在单一列表中查看 / 按用户过滤。

我们可以：
- 要么始终加载所有用户的全部聊天（见上文 Incognito 用户、用户间转发），只用一个 api，然后在 UI 中按用户过滤会话
- 要么修改/复制 APIGetChats api 和查询。
- 无论如何都可能需要重做分页查询，因为索引可能变得低效。

``` haskell
APIGetChats {userId :: UserId, pendingConnections :: Bool, pagination :: PaginationByTime, query :: ChatListQuery}
-- -> changed to ->
APIGetChats {pendingConnections :: Bool, pagination :: PaginationByTime, query :: ChatListQuery}
-- or
APIGetChats {userId :: Maybe UserId, pendingConnections :: Bool, pagination :: PaginationByTime, query :: ChatListQuery}
-- with Nothing meaning all
-- or
APIGetChats {userIds :: [UserId], pendingConnections :: Bool, pagination :: PaginationByTime, query :: ChatListQuery}
-- to filter for multiple users? or only filter in UI?
```

### 在用户配置文件之间移动聊天

这会进一步加深“用户记录是会话的标签而非刚性容器”的错觉。

它有一些与迁移隐身会话设置相同的问题。

“被移动”的会话仍会使用为原用户配置的服务器。
也许在实现自动队列轮换之后再做更有意义。
