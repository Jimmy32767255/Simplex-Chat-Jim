| 中文 | [EN](/docs/rfcs/2022-01-26-mobile-app.md) |

# 将 SimpleX Chat 移植到移动端

## 背景与动机

我们已有"能跑"的代码，目标是把平台差异尽量保持在核心中最小，并让应用更快上市。

### SimpleX 平台设计

整体平台设计与目标见[概述](https://github.com/simplex-chat/simplexmq/blob/master/protocol/overview-tjr.md)，其引言值得一读。下图复制自该文档：

```
  User's Computer                 Internet                    Third-Party Server
------------------     |   ----------------------     |   -------------------------
                       |                              |
   SimpleX Chat        |                              |
                       |                              |
+----------------+     |                              |
|    Chat App    |     |                              |
+----------------+     |                              |
|  SimpleX Agent |     |                              |
+----------------+    -------------- TLS ----------------    +----------------+
| SimpleX Client | ------ SimpleX Messaging Protocol ------> | SimpleX Server |
+----------------+    -----------------------------------    +----------------+
                       |                              |
```

- SimpleX 服务器只传递消息，应用不需要改动它们
- SimpleX 客户端与服务器通信，我们不会直接使用它们
- SimpleX agent 由 chat 使用，我们不会在应用中直接使用它
- Chat 应用会向应用暴露 API，用于与一切通信，包括数据库和网络。

### 重要应用模块

simplex-chat 从 simplexmq 包中使用的模块：
  - [Agent.hs 中的函数式 API]([Agent.hs](https://github.com/simplex-chat/simplexmq/blob/master/src/Simplex/Messaging/Agent.hs#L38))，用于发送消息和命令
  - TBQueue，用于接收消息和通知（具体来说是 [Agent/Client.hs 中 AgentClient 记录的 subQ 字段](https://github.com/simplex-chat/simplexmq/blob/master/src/Simplex/Messaging/Agent/Client.hs#L72)）
  - [Agent/Protocol.hs 中的类型](https://github.com/simplex-chat/simplexmq/blob/master/src/Simplex/Messaging/Agent/Protocol.hs)）。

该包有自己的 [sqlite 数据库文件](https://github.com/simplex-chat/simplexmq/tree/master/migrations)——由于 v1 不向后兼容，迁移从头重新开始——它存储所有加密与签名密钥、共享密钥、服务器和队列地址——实际上它把网络完全从聊天应用中抽象掉了，提供管理逻辑双工连接的 API。

Simplex-chat 库是我们将在应用中使用的：
  - 命令类型 [Chat.hs 中的 ChatCommand](https://github.com/Jimmy32767255/Simplex-Chat-Jim/blob/master/src/Simplex/Chat.hs#L72)，UI 可以向它发送命令
  - UI 通过 TBQueue 发送这些命令，`inputSubscriber` 在 forever 循环中读取它们并发送给 `processChatCommand`。这里有一个技巧：`inputSubscriber` 不仅读取命令，还会根据命令将其显示在视图中。
  - [Chat/View.hs 中的视图函数集合](https://github.com/Jimmy32767255/Simplex-Chat-Jim/blob/master/src/Simplex/Chat/View.hs)，用于在视图中反映所有事件。

该包还创建自己的[数据库文件](https://github.com/Jimmy32767255/Simplex-Chat-Jim/tree/master/migrations)，存储由 agent 管理的 agent 连接的引用，以及它们如何映射到联系人、群组和文件传输。

## 应用设计选项与问题

### 从 UI 发送聊天命令并在 Haskell 中接收

可选方案：
- 通过 FFI 导出的函数，从 UI 接收字符串并解码为 ChatCommand 类型，然后把该命令发送给 `processChatCommand`。此方案只需 C 头文件中的一个函数，但也需要在 UI 中编码、在 Haskell 中解码。
- 通过 FFI 导出多个函数，每个函数向 `processChatCommand` 发送不同命令。此方案需要头文件中的多个函数和 Haskell 中的多个导出。

总体来看，第二个方案似乎更简单干净一些；如果我们同意走这条路，我们会重构 `processChatCommand`，把处理不同命令的部分暴露为独立函数。

另一方面，如果 API 通过单个函数传递并以字符串序列化（例如 JSON，使其更通用），聊天 API 可能更容易扩展——这也可能为将来一个面向纯 UI 瘦客户端的聊天服务器提供 API。

无论哪种情况，我们都应把 `processChatCommand`（或它调用的函数）拆分到独立模块，使其不包含应用中未使用的代码。

**提议**

使用方案 2 从 UI 向 chat 发送命令，把命令以字符串编码/解码，并在开头带一个标记（待确认用二进制、文本还是 JSON——编码将不得不在 UI 侧复刻；Haskell 侧同时需要编码和解码，以便把终端聊天也重构为使用这一层，从而为所有实现提供标准 API）。

这个函数的类型为：

```haskell
sendRequest :: CString -> IO CString
```

以便立即响应。

另一个想法。这个函数可以做成符合 REST 语义的形式，以简化把 chat 变成 REST 聊天服务器 API：

```haskell
sendRequest :: CString -> CString -> CString -> CString -> IO CString
sendRequest verb path qs body = pure ""
```

### 从 Haskell 向 UI 发送消息和通知

首先，我们必须重构现有代码，把 [View.hs](https://github.com/Jimmy32767255/Simplex-Chat-Jim/blob/master/src/Simplex/Chat/View.hs) 中的所有函数作为一个包含全部视图函数的记录传给 `processChatCommand`（或如果我们采用逐命令函数的方式，则传给各自的函数）。

View.hs 中现有代码不会在移动应用中使用，它是终端专属的；我们将创建一个单独的 UI 连接器，其记录中有相同的函数——这些函数与 UI 通信。

同样，这种通信有两种类似的实现方式：
- UI 以各平台允许的方式导出多个 C 函数，并在 Haskell 中全部导入。这个方案明显更差：导出要在 iOS 和 Android 各自维护，导入要在 Haskell 维护，产生大量样板代码。
- UI 导出一个接收字符串（例如 JSON 编码）的函数来传递消息和通知，Haskell 中有一个函数发送这些 JSON。Haskell 侧所有需要的视图函数只需把不同字符串发送进同一个函数。

这种情况下第二个方案显然更容易，因为即使是简单的终端 UI，视图事件也比聊天命令多（虽然考虑不同的移动 UI 范式，某些事件可能不需要，但很可能还会新增一些对终端应用毫无用处的事件）。

**提议**

把消息和通知编码为 JSON，但不是从 UI 导出函数（那在不同平台上做法不同），而是让 Haskell 导出阻塞式的 `receiveMessage` 函数，直到下一个通知或消息可用才返回。UI 在单独线程上用一个简单的循环处理它：

```haskell
-- CString is serialized JSON (ToJSON serialized datatype from haskell)
receiveMessage :: IO CString ()
```

在 Haskell 与 C 接口之间转换：

```haskell
type CJSON = CString

toCJSON ToJSON a => a -> CJSON
toCJSON = ...

-- Haskell interface
send :: ToJSON a => String -> IO a
recv :: ToJSON a => IO a

-- C interface
c_send :: CString -> IO CJSON
c_recv :: IO CJSON
```

### 从 UI 访问聊天数据库

与不提供任何访问聊天历史能力的终端 UI 不同，移动 UI 需要访问聊天历史。

两种实现方式：
- UI 通过自己的数据库库直接访问数据库。优点是保持 Haskell 核心更小；缺点是 sqlite 对并发访问支持较差。在 Haskell 代码中我们最初允许一定并发，把连接池限制为几个并发连接，但后来移除了并发（把池大小限制为 1），否则需要以难以设定的时间限制重试获取事务锁，并会在某些情况下导致死锁。另外移动版 sqlite 似乎编译时禁用了并发，所以我们必须随应用自带 sqlite（出于全文搜索支持，本来可能也得这么做）。我们可以在 Haskell 中用某个共享信号量获取数据库锁，但这增加了额外复杂度……
- UI 通过 Haskell 函数访问数据库。优点是没有并发问题，且 chat schema 由 Haskell 核心"拥有"，但要么需要单独的可序列化数据库访问协议，要么需要导出多个函数（与之前同样的两个选项）。

尽管第二个选项不尽如人意，它似乎略好一些，因为至少不必在 iOS 和 Android 中重复 SQL 查询。但这是我最没有把握的权衡……

**提议**

使用同一个 `sendRequest` 函数访问数据库。

补充想法：这些调用不应修改聊天数据库，只应查询状态；由于终端 UI 不需要这些函数，我认为可以把它导出为单独的函数，把所有必要的查询/函数放在单独的模块中，例如：

```haskell
-- params and result are JSON encoded
chatQuery :: CString -> IO CString
chatQuery params = pure ""
```

另一方面，如果我们采用类 REST 的 `sendRequest`，那它肯定应该是访问聊天和数据库状态的唯一函数。

### UI 数据库

UI 需要自己的存储，用于存放应用中的用户设置信息，可能还包括用户拥有哪些聊天资料（每个资料有自己的 chat/agent 数据库）。

### 聊天数据库初始化

目前它是在应用启动时以临时方式完成的（[`getCreateActiveUser` 函数](https://github.com/Jimmy32767255/Simplex-Chat-Jim/blob/master/src/Simplex/Chat.hs#L1178)），我们可以暴露该函数以接受数据库名，或者只在启动时检查，若不存在则以默认名初始化数据库。

### 应用中的多资料

所有用户资料都存储在同一个数据库中。当前 schema 允许多个资料，但当前 UI 不支持。应用 MVP 不需要做这一点。

## 通知

第一版不需要——它不在可发布的 MVP 范围内——但我们需要稍微提前考虑它的实现方式，以免使我们最终确定的设计失效。

没有可靠的后台执行，所以应用关闭时接收消息的唯一途径是通知。我们已在低层协议中加入了通知订阅，以便通知到达原生部分时 Haskell 核心收到函数调用，接收并处理消息，再回传给本地部分，由其在设备上显示本地通知：

```
Push notification -> Native -> Haskell ... process ... -> Native -> Local notification
```

通知是我们需要在同一个数据库文件中存储多个资料的主要原因——通知到达时我们不知道它属于哪个资料，它只有服务器地址和队列 ID；如果不同资料在不同数据库中，我们要么需要一张把队列映射到资料的表，要么查找多个数据库——这两种方案都比使用多资料单数据库更差。

其余部分我们只需沿用 UI/Haskell 通信的相同方式——大概用一个单独的函数向 Haskell 接收通知，并用相同的事件回传。
