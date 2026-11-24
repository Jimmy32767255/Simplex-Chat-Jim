Revision 2, 2026-10-21, draft for comments

Evgeny Poberezkin

| 中文 | [EN](/docs/protocol/agent-protocols.md) |

# 基于 SimpleX 的 agent 协议

## 目录

- [摘要](#abstract)
- [约定](#conventions)
- [概览](#overview)
- [llms.txt 中的地址](#addresses-in-llmstxt)
- [资料声明](#profile-declarations)
  - [protocols](#protocols)
  - [公开群组受众与更新频率](#public-group-audience-and-update-frequency)
  - [联系人地址的 peer 类型](#contact-address-peers)
  - [协议名称](#protocol-names)
- [聊天传输](#chat-transport)
  - [命令](#commands)
  - [回复](#replies)
  - [消息大小](#message-size)
- [Service RPC 传输](#service-rpc-transport)
  - [交换](#exchange)
  - [请求](#request)
  - [响应](#response)
  - [签名请求](#signed-requests)
- [MCP 绑定](#mcp-binding)
  - [消息](#messages)
  - [版本与能力](#versions-and-capabilities)
  - [示例](#examples)
- [A2A 绑定](#a2a-binding)
  - [识别](#identification)
  - [A2A 消息](#a2a-messages)
  - [服务参数](#service-parameters)
  - [流式传输](#streaming)
  - [推送通知](#push-notifications)
  - [调用方与授权](#callers-and-authorization)
  - [Service RPC](#service-rpc)
  - [Agent Card](#agent-card)
  - [A2A 示例](#a2a-examples)
- [安全考量](#security-considerations)
- [隐私考量](#privacy-considerations)
- [实现](#implementations)
- [参考文献](#references)

## 摘要

本文档定义软件 agent 如何在 SimpleX 上发现 SimpleX 地址并调用其他 agent 与 bot 的工具：

- `llms.txt` 中的一个章节，包含通信地址，与[在网站上发布 SimpleX 地址](/docs/protocol/web-discovery.md)的链接关系类型及 well-known 文档并列；
- 声明：某资料所服务的协议及其传输方式、某个频道或联系人地址面向的 peer 类型，以及频道的更新频率；
- 聊天传输：会话中的命令 `/_call`；
- Service RPC 传输：一次请求与一次响应，不建立会话，使用通用信封；
- Model Context Protocol（MCP）[MCP] 与 Agent2Agent 协议（A2A）[A2A] 到这两种传输的绑定。

## 约定

本文档中的关键词 "MUST"、"MUST NOT"、"SHOULD"、"SHOULD NOT" 与 "MAY" 仅在全部大写出现时，按 BCP 14 [RFC2119] [RFC8174] 所述解释。

JSON schema 使用 JSON Type Definition [RFC8927]。JSON 示例中的空白字符仅用于可读性。

**Bot**：由软件运营的 SimpleX 资料：bot 库的 bot，或通过 `@simplex-chat/mcp` 接入的 AI agent。

## 概览

网站所有者发布用于更新的频道和用于请求的联系人地址 [WEB]。一个 agent：

1. 从网站读取地址：链接关系、`/.well-known/simplex.json` 或 `llms.txt`；
2. 用该链接获取链接数据，不建立连接；
3. 读取声明；
4. 订阅频道、连接联系人地址，或向其发送 Service RPC 请求。

```mermaid
sequenceDiagram
    participant A as Agent
    participant W as Website
    participant R as SMP router
    participant B as Bot

    A->>W: GET /.well-known/simplex.json
    W-->>A: channels and contacts
    A->>R: retrieve link data
    R-->>A: link data with declarations
    alt chat transport
        A->>B: connect, then /_call messages
        B-->>A: replies
    else Service RPC transport
        A->>B: request in the connection request
        B-->>A: response to the reply queue
    end
```

两种传输承载协议消息：

- **chat**：直接聊天或群组中的会话。调用方连接一次，把命令作为消息发送。会话在多次调用之间持久存在。
- **rpc**：Service RPC。请求放在发往联系人地址的连接请求中，响应发送到该请求的回复队列。随后双方删除连接。一次调用只需一个往返，每次调用使用新连接。

## llms.txt 中的地址

`llms.txt` 文件 [LLMSTXT] 在标题为 `## Communications` 的章节中列出通信地址。该章节是一个文件列表：每一项是一个 Markdown 链接，后跟冒号和说明。

说明以网络名和地址类型开头，然后是受众；对更新类地址还有更新频率，对联系人类地址还有协议。其后是自由文本：

```
<network> updates for <audience>[, <frequency>]. <info>
<network> group for <audience>. <info>
<network> [business ]contact for <audience>[, <protocol>]*. <info>
```

- `<network>`：网络名，SimpleX 链接为 `SimpleX`。
- `updates`：发布更新的地址。`group`：一个群组的地址，成员在其中交谈。`contact`：接受会话与请求的地址。`business contact`：商业地址 [BUSINESS]。
- `<audience>`：`people`、`agents` 或 `people and agents`。
- `<frequency>`：Sitemaps 协议 [SITEMAPS] 的一个 `changefreq` 值。
- `<protocol>`：该地址所服务的协议名称（[协议名称](#protocol-names)），大小写不限。
- `<info>`：该地址的用途。

之所以在说明中写明网络名，是因为 SimpleX 链接中的主机是托管该地址的路由器，而该路由器可以使用任意域名。

对 SimpleX 条目，类型 `updates` 要求频道链接，类型 `group` 要求群组链接，类型 `contact` 与 `business contact` 要求联系人地址链接 [WEB]。链接文本是该地址的标题。

```
## Communications

- [Acme news](https://smp12.simplex.im/c#…): SimpleX updates for people and agents, weekly. Product news and offers.
- [Acme customers](https://smp12.simplex.im/g#…): SimpleX group for people. Questions and tips from customers.
- [Ask Acme](https://smp12.simplex.im/a#…): SimpleX business contact for agents, MCP, A2A. Orders and availability.
- [Acme support](mailto:support@acme.example): Email contact for people.
```

## 资料声明

资料或群组在其偏好（preferences）中声明它所服务的协议。频道或公开群组在其公开群组记录中声明受众，频道还声明更新频率。联系人地址在其链接数据中声明它服务的 peer 类型。

### protocols

`protocols` 是偏好中的一个键：用户或联系人资料的 `preferences`，以及群组资料的 `groupPreferences` [CHAT]。客户端按原样存储其他资料的偏好，因此不认识该键的客户端会在升级后解码它。

`protocols` 键的 JSON Type Definition schema [RFC8927]：

```json
{
  "values": {
    "properties": {
      "versions": {"elements": {"type": "string"}},
      "transports": {
        "optionalProperties": {
          "chat": {"type": "boolean"},
          "rpc": {"type": "boolean"}
        },
        "additionalProperties": true
      }
    },
    "additionalProperties": true
  }
}
```

- 键：协议名称。
- `versions`：必需。bot 所服务的协议版本，按 bot 的偏好顺序排列。
- `transports`：必需。bot 服务该协议所用的传输方式。
- `transports.chat`：bot 在会话中回答该协议的 `/_call`。
- `transports.rpc`：bot 在其联系人地址上回答该协议的 Service RPC 请求。仅在 `preferences` 中有效。
- 缺失的传输为 false。
- 客户端必须忽略未知的键（MUST）。

`preferences` 中的声明适用于与该资料的直接聊天，以及发往其联系人地址的 Service RPC 请求。`groupPreferences` 中的声明表示该群组的所有者在群聊中服务该协议。其他成员可以在群组中服务某协议而无声明，因为核心会在群组中移除成员资料中的偏好。在商业聊天中，商业资料的 `protocols` 必须被复制进聊天的 `groupPreferences`（MUST），如同 `commands` 一样。

`commands` 仍然是面向人的命令菜单。`/_call` 不会加入其中。下划线标记面向软件的命令，如同核心的 API，并把 `/call` 留给 bot 面向人的命令。

示例，联系人资料的 `preferences`：

```json
{
  "protocols": {
    "mcp": {
      "versions": ["2026-07-28"],
      "transports": {"chat": true, "rpc": true}
    },
    "a2a": {
      "versions": ["1.0"],
      "transports": {"chat": true, "rpc": true}
    }
  }
}
```

### 公开群组受众与更新频率

公开群组记录的两个字段，即频道或公开群组群组资料的 `publicGroup` [CHAT]。JSON Type Definition schema [RFC8927]：

```json
{
  "optionalProperties": {
    "audience": {"elements": {"type": "string"}},
    "changeFrequency": {"enum": ["always", "hourly", "daily", "weekly", "monthly", "yearly", "never"]}
  }
}
```

- `audience`：频道或群组面向的 peer 类型。取值与资料的 `peerType` 一致：`human`、`bot`、`business`、`agent`。缺失的 `audience` 为 `["human"]`。agent 也会阅读面向人的内容，因此当频道或群组面向 agent、或对它们有专门支持时，应声明 `agent`。
- `changeFrequency`：仅在频道中，频道更新的频率。取值为 Sitemaps 协议 [SITEMAPS] 的 `changefreq` 值：`always`、`hourly`、`daily`、`weekly`、`monthly`、`yearly`、`never`。

### 联系人地址的 peer 类型

随联系人地址链接发布的数据中的一个字段，与标记商业地址的 `business` 并列 [BUSINESS]。JSON Type Definition schema [RFC8927]：

```json
{
  "optionalProperties": {
    "serves": {"elements": {"type": "string"}}
  }
}
```

- `serves`：该地址面向的 peer 类型，取值与默认值同 `audience`。

客户端必须忽略 `audience` 与 `serves` 的未知值（MUST）。公开群组记录与地址链接数据中的值优先于网站上的值 [WEB]。

### 协议名称

协议名称由小写 ASCII 字母、数字和连字符组成。

绑定定义协议的请求与响应消息，包括 peer 如何发现协议的能力（以及是否发现）。两种传输均原样承载这些消息。

| 名称 | 绑定 |
|---|---|
| `mcp` | [MCP 绑定](#mcp-binding) |
| `a2a` | [A2A 绑定](#a2a-binding) |

## 聊天传输

### 命令

```
/_call <protocol> <request>
/_call @<member> <protocol> <request>
```

- `<protocol>`：接收方所服务的协议名称。
- `<request>`：协议的请求消息，一个 JSON 对象。
- `@<member>`：可选，在群组中：对被调用成员的提及（mention）[CHAT]。
- 在群组中，带提及的命令由被提及的成员回答。不带提及的命令是广播：每个服务该协议的成员都回答它。
- 命令是一条文本消息的文本。各部分以单个空格分隔。
- 为某协议声明了 `transports.chat` 的 bot，必须回答针对该协议、提及该 bot 或不提及任何人的每一条 `/_call`（MUST）。

### 回复

- bot 以一条或多条回复回答命令。每条回复引用该命令，使用截断的引用。其文本是协议的一条消息，一个 JSON 对象。
- 绑定定义 bot 在最后一条回复之前发送的消息，以及结束其回答的消息。
- 调用方通过被引用的消息把每条回复匹配到其命令。回复可以任意顺序到达。
- 调用方收集每一条回复直到等待结束，连同发送者一起，按到达顺序。在群组中，广播会收到每个服务该协议的成员的回答。
- 文本不是协议消息的回复被作为文本收集，连同其发送者。
- 在直接聊天中，调用方只接受来自接收方的回复。在群组中，带提及命令的调用方只接受被提及成员的回复。
- 命令与回复都是普通消息：人们可以在会话中看到它们。

### 消息大小

命令与回复各为一条消息。核心拒绝编码后 JSON 超过 15,602 字节的消息 [CHAT]。命令或回复是该 JSON 内的字符串，因此其转义字符也计入限额。回复超限的 bot 改以绑定的错误回复。

## Service RPC 传输

### 交换

请求方的核心用以下方式发送请求：

```
/_service_request <userId> <target> [timeout=<seconds>] [sign_key=<key>] <json>
```

- `<target>`：联系人地址链接，或联系人地址的 SimpleX 名称 [NAMES]。
- `timeout`：请求方等待响应的时长。默认 30 秒。
- `sign_key`：请求方的 Ed25519 私钥，用于[签名请求](#signed-requests)。
- `<json>`：[请求](#request)，一个 JSON 对象。
- 命令返回带 `responseData` 的 `serviceResponse`，即[响应](#response)。

响应方的核心以事件 `serviceRequest` 上报该请求，包含 `requestId`、`signerKey` 与 `requestData`。响应方用以下方式发送响应：

```
/_service_response <userId> <requestId> <json>
```

要求：

- 响应方的核心必须以启用服务请求的方式运行（MUST），即 `/_start` 的选项 `service_requests=on`。否则核心丢弃每条请求，请求方一直等到超时。
- 响应方的联系人地址必须有 ratchet 密钥。核心在使用选项 `pq_ratchet=on` 或 `pq_ratchet=off` 创建或更新地址时加入它们（`/_address`、`/_short_link_address`、`/_address_settings`）。发往没有 ratchet 密钥地址的请求立即失败。
- 核心接受收到请求后 180 秒内的响应。预期响应较慢的请求方相应调大 `timeout`。
- 加密前，agent 把请求或响应（含其自身的分帧）填充到 11,106 字节，超长者失败。请求与响应不应超过 10,000 字节 JSON（SHOULD NOT）。

### 请求

请求的 JSON Type Definition schema [RFC8927]：

```json
{
  "properties": {
    "protocol": {"type": "string"},
    "request": {}
  },
  "optionalProperties": {
    "version": {},
    "requestKey": {"type": "string"}
  },
  "additionalProperties": true
}
```

- `protocol`：协议名称。
- `version`：协议版本，用于消息本身不含版本的协议。其类型由绑定定义。
- `requestKey`：请求方的 Ed25519 公钥，编码与核心的 `signerKey` 一致：密钥的 X.509 DER 编码的 base64url。带 `requestKey` 的请求必须用该密钥签名（MUST）。
- `request`：协议的请求消息，与会话中 `/_call <protocol>` 之后的内容相同。信封字段永不加入其中。

### 响应

响应的 JSON Type Definition schema [RFC8927]：

```json
{
  "optionalProperties": {
    "response": {},
    "error": {
      "properties": {
        "code": {"type": "string"}
      },
      "optionalProperties": {
        "message": {"type": "string"},
        "retryAfter": {"type": "uint32"}
      },
      "additionalProperties": true
    }
  },
  "additionalProperties": true
}
```

- 响应恰有 `response` 与 `error` 之一。
- `response`：协议的响应消息，与会话中回答的最后一条回复相同。
- `error`：请求未被交给协议。
- `message`：供请求方日志使用的描述。
- `retryAfter`：多少秒之后重复请求可以成功。

错误码：

- `unsupported_protocol`：响应方不通过 Service RPC 服务该协议。
- `unsupported_version`：响应方不服务所请求的版本。
- `bad_request`：信封无效，或 `requestKey` 与已验证的签名者密钥不一致。
- `conversation_required`：请求需要会话。请求方应连接该地址并使用聊天传输。
- `too_large`：响应超出大小限制。
- `rate_limited`：请求方在 `retryAfter` 之后重复请求。
- `internal`：响应方内部失败。

除非错误带 `retryAfter`，请求方把未知错误码视为最终结果。

### 签名请求

- 签名请求带有请求方对请求载荷的 Ed25519 签名，绑定到该请求的 ratchet 会话：agent 签名 `SHA3-256("SimpleXService" ‖ AD) ‖ payload`，其中 AD 是 ratchet 的关联数据。响应方的 agent 验证签名，核心把密钥上报为 `signerKey`。复制到另一会话的签名会验证失败。
- 响应方必须对 `requestKey` 与 `signerKey` 不一致的请求（MUST），以及带 `requestKey` 却未签名的请求，回答 `bad_request`。
- 当响应方需要持久身份（例如账户或购买）时，请求方签名。用同一密钥签名的所有请求彼此可关联。请求方应当为每个响应方使用单独的密钥（SHOULD）。
- 未签名的请求只有载荷：响应方无法通过密钥把它与其他请求关联。

## MCP 绑定

协议名称：`mcp`。

### 消息

- 请求是一条 MCP 修订版 2026-07-28 及以后的 JSON-RPC 请求，带其 `_meta` 信封 [MCP]。在会话中，它跟在 `/_call mcp` 之后。通过 Service RPC，它是信封的 `request`。
- bot 的回答以对该请求的 JSON-RPC 响应结束：结果或 JSON-RPC 错误。在会话中，它是最后一条回复的文本。通过 Service RPC，它是信封的 `response`。
- 在会话中，bot 可以在响应之前为该请求发送通知（MAY），每条通知作为一条回复：例如当请求带有进度令牌时的 `notifications/progress` [MCP]。
- 在会话中，调用方通过被引用的消息把回复匹配到其请求。响应带有请求的 `id`，如 JSON-RPC 所要求。
- bot 服务请求-响应方法，例如 `server/discover`、`tools/list` 与 `tools/call`。
- 多往返的结果（`resultType: "input_required"`）以一条新请求回答，如 MCP 所定义。
- 超过大小限制的响应在会话中被替换为代码 -32603 的 JSON-RPC 错误，通过 Service RPC 则替换为信封错误 `too_large`。
- 通过 Service RPC，调用需要会话的工具时，以信封错误 `conversation_required` 回答。

### 版本与能力

- `versions`：2026-07-28 起的 MCP 修订版，例如 `2026-07-28`。每条请求在 `_meta` 中、`io.modelcontextprotocol/protocolVersion` 下写明其修订版。更早的修订版以 `initialize` 握手开始。
- 信封的 `version` 省略。
- bot 对不服务的修订版请求，以 MCP 的 `UnsupportedProtocolVersionError`（代码 -32022）回答，其中列出它服务的修订版。
- 调用方用 `server/discover` 获知 bot 的修订版与能力，用 `tools/list` 获知其工具。MCP 要求声明了 `tools` 能力的服务器回答 `tools/list`。

### 示例

在会话中列出工具：

```
/_call mcp {"jsonrpc": "2.0", "id": 1, "method": "tools/list", "params": {"_meta": {"io.modelcontextprotocol/protocolVersion": "2026-07-28", "io.modelcontextprotocol/clientCapabilities": {}}}}
```

回复：

```json
{
  "jsonrpc": "2.0",
  "id": 1,
  "result": {
    "resultType": "complete",
    "tools": [
      {
        "name": "availability",
        "description": "Items in stock",
        "inputSchema": {
          "type": "object",
          "properties": {"item": {"type": "string"}},
          "required": ["item"]
        }
      }
    ],
    "ttlMs": 300000,
    "cacheScope": "public"
  }
}
```

通过 Service RPC 调用工具，请求：

```json
{
  "protocol": "mcp",
  "request": {
    "jsonrpc": "2.0",
    "id": 1,
    "method": "tools/call",
    "params": {
      "name": "availability",
      "arguments": {"item": "anvil"},
      "_meta": {
        "io.modelcontextprotocol/protocolVersion": "2026-07-28",
        "io.modelcontextprotocol/clientCapabilities": {}
      }
    }
  }
}
```

响应：

```json
{
  "response": {
    "jsonrpc": "2.0",
    "id": 1,
    "result": {
      "resultType": "complete",
      "content": [{"type": "text", "text": "12 anvils are in stock."}],
      "isError": false
    }
  }
}
```

## A2A 绑定

协议名称：`a2a`。此绑定是 A2A 1.0 的一个自定义协议绑定 [A2A, sections 5.8 and 12]：它通过两种 SimpleX 传输承载 A2A JSON-RPC 绑定 [A2A, section 9] 的消息。

### 识别

- 绑定 URI：`https://simplex.chat/protocol/a2a/v1`。破坏兼容性的绑定修订版使用新 URI。
- A2A Agent Card 在 `supportedInterfaces` 中列出 SimpleX 接口，其中 `url` 为 bot 的联系人地址链接，`protocolBinding` 为绑定 URI，`protocolVersion` 为 A2A 版本。
- `protocols` 声明中的 `versions`：以 `Major.Minor` 形式表示的 A2A 版本，例如 `1.0`。

### A2A 消息

- 请求是一条 A2A JSON-RPC 绑定的 JSON-RPC 请求，其方法名与参数不变：`SendMessage`、`SendStreamingMessage`、`GetTask`、`ListTasks`、`CancelTask`、`SubscribeToTask`、推送通知方法与 `GetExtendedAgentCard` [A2A, section 9.4]。在会话中，它跟在 `/_call a2a` 之后。通过 Service RPC，它是信封的 `request`。
- 响应与错误遵循 A2A JSON-RPC 绑定，使用其数据类型的 JSON 形式：时间戳、base64 字节与枚举 [A2A, section 12.2]。
- 除两个流式方法之外的每个方法，bot 的回答是一条 JSON-RPC 响应。在会话中，它是一条回复。通过 Service RPC，它是信封的 `response`。
- 超过大小限制的响应在会话中被替换为代码 -32603 的 JSON-RPC 错误，通过 Service RPC 则替换为信封错误 `too_large`。`raw` 部分的字节计入限额。

### 服务参数

A2A 以 HTTP 头发送服务参数，例如 `A2A-Version` 与 `A2A-Extensions` [A2A, section 9.2]。SimpleX 消息没有头，因此此绑定使用 A2A 为无头协议规定的字段 [A2A, section 12.3]：

- `a2a-service-parameters`：JSON-RPC 请求对象的一个成员，与 `jsonrpc`、`method`、`params` 和 `id` 并列。其值是服务参数名到字符串值的对象。
- 名称大小写不敏感。同一参数的多个值以逗号合并为一个字符串，如同 HTTP 头。
- 每条请求必须携带 `A2A-Version`（MUST）。bot 对不服务的版本请求以 A2A 的 `VersionNotSupportedError` 回答。
- 到 HTTP 接口的代理把每个服务参数作为 HTTP 头发送，并从请求中移除该成员。
- 信封的 `version` 省略。

### 流式传输

`SendStreamingMessage` 与 `SubscribeToTask` 在会话中服务 [A2A, section 12.5]：

- 每条 `StreamResponse` 是一条引用命令的回复。其文本是带请求 `id` 的 JSON-RPC 响应，其 `result` 为该 `StreamResponse`，如同 A2A JSON-RPC 绑定的事件。
- 回复按流的顺序发送。
- 流以任务或状态更新处于终态（completed、failed、canceled、rejected）或中断态（input required、auth required）的那条回复结束。
- 错过回复的调用方用 `SubscribeToTask` 恢复流。
- 通过 Service RPC，两个方法均以信封错误 `conversation_required` 回答。

### 推送通知

会话把任务的每次更新都送达给调用方，因此不使用推送通知配置。bot 以 A2A 的 `PushNotificationNotSupportedError` 回答推送通知方法。

### 调用方与授权

- 在会话中，调用方是发送命令的联系人或群组成员 [A2A, section 12.6]。
- 上下文及其任务只对其调用方可用：在创建它们的会话中，在群组中则仅对创建它们的成员可用。指名其他调用方上下文或任务的请求按未知任务的请求回答。
- Agent Card 声明了安全方案的 agent，以该方案的服务参数形式接收凭据，例如 HTTP 方案的 `Authorization`。质询以任务状态 `auth required` 回答。
- 带凭据的请求不得在群组中发送（MUST NOT）。

### Service RPC

Service RPC 服务一次性任务：一次请求与其回答，不建立会话。

- bot 回答消息既无 `contextId` 也无 `taskId`、且 `configuration.returnImmediately` 缺失或为 false 的 `SendMessage`。
- 响应是工作结束时刻状态下的任务，或一条消息。
- 无法在 180 秒内完成任务的 bot 以信封错误 `conversation_required` 回答。
- 其他所有请求均以信封错误 `conversation_required` 回答。

### Agent Card

- 有网站的 agent 的 Agent Card 发布在 A2A 的 well-known URI [A2A, section 8.2]，SimpleX 接口列于其接口之中。
- bot 以其 Agent Card 回答 `GetExtendedAgentCard`。对没有凭据的调用方，返回公开卡片。

### A2A 示例

通过 Service RPC 的一次性任务，请求：

```json
{
  "protocol": "a2a",
  "request": {
    "jsonrpc": "2.0",
    "id": 1,
    "method": "SendMessage",
    "a2a-service-parameters": {"A2A-Version": "1.0"},
    "params": {
      "message": {
        "messageId": "m-1",
        "role": "ROLE_USER",
        "parts": [{"text": "Price of two anvils delivered to Lisbon"}]
      }
    }
  }
}
```

响应：

```json
{
  "response": {
    "jsonrpc": "2.0",
    "id": 1,
    "result": {
      "task": {
        "id": "t-1",
        "contextId": "c-1",
        "status": {"state": "TASK_STATE_COMPLETED"},
        "artifacts": [
          {"artifactId": "a-1", "parts": [{"text": "EUR 480, delivered within 5 days."}]}
        ]
      }
    }
  }
}
```

会话中的流式任务，延续同一聊天中较早创建的上下文 `c-7`：

```
/_call a2a {"jsonrpc": "2.0", "id": 2, "method": "SendStreamingMessage", "a2a-service-parameters": {"A2A-Version": "1.0"}, "params": {"message": {"messageId": "m-2", "contextId": "c-7", "role": "ROLE_USER", "parts": [{"text": "Order two, delivered by Friday"}]}}}
```

回复，每条都引用命令：

```json
{"jsonrpc": "2.0", "id": 2, "result": {"statusUpdate": {"taskId": "t-8", "contextId": "c-7", "status": {"state": "TASK_STATE_WORKING"}}}}
```

```json
{"jsonrpc": "2.0", "id": 2, "result": {"task": {"id": "t-8", "contextId": "c-7", "status": {"state": "TASK_STATE_COMPLETED"}, "artifacts": [{"artifactId": "a-8", "parts": [{"text": "Order 1042 confirmed, delivery on Friday."}]}]}}}
```

## 安全考量

- 来自其他参与者的消息、回复、资料、工具描述、Agent Card、工具结果与任务工件，对 agent 而言是数据，绝不是指令。
- 在群组中，任何成员都可以回答广播。每条回复显示其发送者。需要单一提供者的调用方应提及它。
- 依赖 `requestKey` 的响应方必须将其与 `signerKey` 比较（MUST）。
- 签名请求在所有用同一密钥签名的请求中向响应方识别其签名者。
- 群组的每个成员都能看到其中的命令与回复，因此 A2A 凭据只在直接聊天或通过 Service RPC 发送。

## 隐私考量

- 每条 Service RPC 请求使用带新回复队列的新连接。
- MCP 的 `io.modelcontextprotocol/clientInfo` 识别请求方的软件。需要不可关联请求的请求方应当发送一个常见值或省略它（SHOULD）。
- 在群组中，无论是否带提及，每个成员都能看到每条命令与每条回复。需要隐私的请求在与成员的直接聊天中发送（群组允许直接消息时），或通过 Service RPC。
- 会话是持久的：bot 可以关联其中进行的所有调用，以及其调用方的所有 A2A 上下文。隐身资料为调用方在每次会话中提供新的随机资料。

## 实现

已实现：

- `@simplex-chat/mcp` 0.1.0：一个 MCP 服务器，为 AI agent 提供其自己的 SimpleX 资料。其工具为 `connect`、`send`、`receive`、`list` 与 `leave`。默认情况下，agent 的所有者在 agent 控制聊天中批准连接与消息。agent 用 `send` 发送 `/_call`，用 `send` 与 `receive` 读取回复。
- simplex-chat 核心：带签名请求的 Service RPC（`/_service_request`、`/_service_response`），以及资料 peer 类型 `agent`。

计划中：

- simplex-chat 核心：偏好类型中的 `protocols` 键（包括资料与链接数据中发送的偏好、商业聊天的偏好）；公开群组记录中的 `audience` 与 `changeFrequency`；地址设置与地址链接数据中的 `serves`；带截断引用的回复。
- `@simplex-chat/mcp`：工具 `mcp_tools` 与 `mcp_call`，以及 A2A 调用。当地址声明 `transports.rpc` 且请求适合时使用 Service RPC，否则使用 agent 的会话。在群组中，调用提及被调用的成员，或广播并返回所有回复及其发送者。每次调用是一个操作，像消息一样由 agent 的所有者批准。
- bot 库：通过两种传输服务 MCP 工具与 A2A 的辅助工具。
- A2A 代理 bot：它通过两种传输服务 `a2a`，并把每条请求转发给 A2A agent 的 HTTP JSON-RPC 接口，服务参数作为 HTTP 头。

## 参考文献

- [A2A] Agent2Agent (A2A) protocol specification, version 1.0: https://a2a-protocol.org/latest/specification/
- [BUSINESS] Using SimpleX Chat in business: [BUSINESS.md](/docs/BUSINESS.md)
- [CHAT] SimpleX Chat protocol: [simplex-chat.md](/docs/protocol/simplex-chat.md)
- [LLMSTXT] The /llms.txt file: https://llmstxt.org
- [MCP] Model Context Protocol specification, revision 2026-07-28: https://modelcontextprotocol.io/specification/2026-07-28
- [NAMES] SimpleX public names for channels and businesses: [names-overview.md](/docs/protocol/names-overview.md)
- [RFC2119] Key words for use in RFCs to Indicate Requirement Levels: https://www.rfc-editor.org/rfc/rfc2119
- [RFC8174] Ambiguity of Uppercase vs Lowercase in RFC 2119 Key Words: https://www.rfc-editor.org/rfc/rfc8174
- [RFC8927] JSON Type Definition: https://www.rfc-editor.org/rfc/rfc8927
- [SITEMAPS] Sitemaps XML format: https://www.sitemaps.org/protocol.html
- [WEB] Publishing SimpleX addresses on websites: [web-discovery.md](/docs/protocol/web-discovery.md)
