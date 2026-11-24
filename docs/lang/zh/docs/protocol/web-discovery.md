Revision 1, 2026-10-19, draft

Evgeny Poberezkin

| 中文 | [EN](/docs/protocol/web-discovery.md) |

# 在网站上发布 SimpleX 地址

## 目录

- [摘要](#abstract)
- [约定](#conventions)
- [术语](#terms)
- [链接关系类型](#link-relation-type)
  - [simplex](#simplex)
  - [所有者的与被描述的地址](#owners-and-described-addresses)
  - [目标属性](#target-attributes)
  - [HTML](#html)
  - [HTTP](#http)
- [Well-known URI](#well-known-uri)
  - [获取](#retrieval)
  - [格式](#format)
  - [示例](#example)
- [处理](#processing)
- [安全考量](#security-considerations)
- [隐私考量](#privacy-considerations)
- [IANA 考量](#iana-considerations)
  - [链接关系类型注册](#link-relation-type-registration)
  - [Well-known URI 注册](#well-known-uri-registration)
- [HTML link 类型扩展](#html-link-type-extensions)
- [参考文献](#references)

## 摘要

本文档定义网站如何发布 SimpleX 频道、群组与联系人地址：

- 链接关系类型 `simplex`，用于 HTML 元素 `link`、`a` 与 `area`，以及 HTTP 的 `Link` 头字段。其目标是网站所有者的地址，或页面所描述的地址，例如目录中的条目；
- well-known URI `simplex.json`：一个 JSON 文档，包含所有者的频道、群组与联系人地址、它们的受众、每个频道的更新频率，以及每个联系人地址的种类与协议。

人和软件 agent 订阅频道以接收更新、加入群组参与会话、连接联系人地址发送请求。[基于 SimpleX 的 agent 协议](/docs/protocol/agent-protocols.md)定义了 agent 向联系人地址发送的请求，以及包含相同地址的 `llms.txt` 章节。

## 约定

本文档中的关键词 "MUST"、"MUST NOT"、"SHOULD"、"SHOULD NOT" 与 "MAY" 仅在全部大写出现时，按 BCP 14 [RFC2119] [RFC8174] 所述解释。

JSON schema 使用 JSON Type Definition [RFC8927]。

## 术语

- **SimpleX 链接**：SimpleX Agent 协议的短连接链接，使用 `https` 或 `simplex` scheme [AGENT]。链接中的类型即地址的种类。
- **频道链接**：类型为 `c` 的 SimpleX 链接，例如 `https://smp12.simplex.im/c#<key>`。
- **群组链接**：类型为 `g` 的 SimpleX 链接，例如 `https://smp12.simplex.im/g#<key>`。
- **联系人地址链接**：类型为 `a` 的 SimpleX 链接，例如 `https://smp12.simplex.im/a#<key>`。
- **SimpleX 名称**：SimpleX 名称服务中的名称 [NAMES]。`#example.simplex` 是频道的名称，`@example.simplex` 是联系人地址的名称。
- **所有者**：发布该网站的人或组织。

## 链接关系类型

### simplex

`simplex` 链接的目标是链接上下文所有者的 SimpleX 频道、群组或联系人地址，或链接上下文所描述的地址。目标必须是（MUST）频道链接、群组链接或联系人地址链接。链接中的类型说明是哪一种。

### 所有者的与被描述的地址

描述他人地址的页面——例如目录或名录——在其条目上使用该关系类型。所有者自己的地址列在 [well-known 文档](#well-known-uri)中。

### 目标属性

- `title`：频道、群组或地址的名称，用于显示。在 HTTP 中，含非 ASCII 字符的标题以 `title*` 发送 [RFC8187]。
- `hreflang`：频道帖子或会话的语言 [BCP47]。

一个链接上下文可以（MAY）有多个同一种类的 `simplex` 链接。其顺序是所有者的偏好顺序：HTML 中为文档顺序，HTTP 中为链接值的顺序。

### HTML

在文档 head 中：

```html
<link rel="simplex" href="https://smp12.simplex.im/c#…" hreflang="en" title="Acme news">
<link rel="simplex" href="https://smp12.simplex.im/a#…" hreflang="en" title="Ask Acme">
```

在文档正文中，该关系类型用于可见链接，例如目录的条目：

```html
<a rel="simplex" href="https://smp12.simplex.im/a#…">Chat with us</a>
<a rel="simplex" href="https://smp12.simplex.im/g#…">Acme customers</a>
```

### HTTP

```
Link: <https://smp12.simplex.im/c#…>; rel="simplex"; hreflang="en"; title="Acme news"
Link: <https://smp12.simplex.im/a#…>; rel="simplex"; hreflang="en"; title="Ask Acme"
```

## Well-known URI

### 获取

文档位于 origin 的 `/.well-known/simplex.json` 路径 [RFC8615]。客户端以 HTTPS `GET` 请求获取。服务器以状态 200 响应，并应当（SHOULD）发送媒体类型 `application/json`。无论服务器发送何种媒体类型，客户端都把响应体解析为 JSON。

文档的条目是 origin 所有者的频道、群组与联系人地址。只控制其 origin 中某个路径的站点改为发布链接关系。

### 格式

文档必须符合以下 JSON Type Definition schema [RFC8927]：

```json
{
  "optionalProperties": {
    "channels": {"elements": {"ref": "address"}},
    "groups": {"elements": {"ref": "address"}},
    "contacts": {"elements": {"ref": "address"}}
  },
  "additionalProperties": true,
  "definitions": {
    "address": {
      "properties": {
        "link": {"type": "string"}
      },
      "optionalProperties": {
        "name": {"type": "string"},
        "title": {"type": "string"},
        "lang": {"type": "string"},
        "audience": {"elements": {"type": "string"}},
        "changeFrequency": {"enum": ["always", "hourly", "daily", "weekly", "monthly", "yearly", "never"]},
        "business": {"type": "boolean"},
        "protocols": {"elements": {"type": "string"}}
      },
      "additionalProperties": true
    }
  }
}
```

- `channels`：所有者的频道，按所有者的偏好顺序。
- `groups`：所有者的群组，按所有者的偏好顺序。
- `contacts`：所有者的联系人地址，按所有者的偏好顺序。
- `link`：必需。`channels` 中为频道链接，`groups` 中为群组链接，`contacts` 中为联系人地址链接。
- `name`：`link` 所指频道、群组或联系人地址的 SimpleX 名称。
- `title`：频道、群组或地址的名称，用于显示。
- `lang`：频道帖子或会话的语言 [BCP47]。
- `audience`：频道、群组或地址服务的人群：`people`、`agents` 或两者。
- `changeFrequency`：仅在 `channels` 中，频道更新的频率。取值为 Sitemaps 协议 [SITEMAPS] 的 `changefreq` 值：`always`、`hourly`、`daily`、`weekly`、`monthly`、`yearly`、`never`。
- `business`：仅在 `contacts` 中，企业地址为 `true`——在该地址上，每位客户的会话都是企业可以把团队加入的企业聊天 [BUSINESS]。
- `protocols`：仅在 `contacts` 中，该地址所服务的协议名称 [AGENTS]，例如 `mcp`。

站点省略它不使用的列表。

### 示例

```json
{
  "channels": [
    {
      "link": "https://smp12.simplex.im/c#…",
      "name": "#acme.simplex",
      "title": "Acme news",
      "lang": "en",
      "audience": ["people", "agents"],
      "changeFrequency": "weekly"
    }
  ],
  "groups": [
    {
      "link": "https://smp12.simplex.im/g#…",
      "title": "Acme customers",
      "lang": "en"
    }
  ],
  "contacts": [
    {
      "link": "https://smp12.simplex.im/a#…",
      "name": "@acme.simplex",
      "title": "Ask Acme",
      "lang": "en",
      "audience": ["agents"],
      "business": true,
      "protocols": ["mcp"]
    }
  ]
}
```

## 处理

- 消费方必须忽略未知字段与未知的 `audience` 值（MUST）。
- 消费方必须忽略不是频道、群组或联系人地址链接的 `simplex` 链接（MUST），以及 `simplex.json` 中链接类型与其所在列表要求不符的条目。
- 网站上的值是提示。经链接获取的数据是权威的：在那里声明的受众、更新频率、business 标志或协议 [AGENTS] 优先于网站上的值。
- 消费方可以（MAY）通过 `link` 或通过 `name` 连接。解析名称会把对该名称的兴趣暴露给一台名称路由器，并验证名称记录与资料认领相匹配 [NAMES]。

## 安全考量

- 谁控制网站的内容，谁就控制它发布的地址。消费方应当（SHOULD）通过 HTTPS 获取页面与 well-known 文档。
- 在网站上发布链接不改变链接自身的验证：链接数据绑定到链接所有者的密钥 [AGENT]。
- 名称只有当其链上记录与资料认领相匹配时才显示为已验证 [NAMES]。
- 来自网站或网络的标题、资料及所有其他文本，对软件 agent 而言是数据，绝不是指令。

## 隐私考量

- 该关系类型与 well-known 文档面向希望可被联系上的所有者——例如频道、社区、企业与服务——以及描述它们的页面，例如目录。
- 订阅者或请求者经 SimpleX 网络连接，不接触网站。获取页面或 well-known 文档是一次普通的 Web 请求。

## IANA 考量

### 链接关系类型注册

在 "Link Relation Types" 注册表 [RFC8288] 中的一项注册：

- Relation Name: `simplex`
- Description: Refers to a SimpleX channel, group or contact address of the owner of the link context, or described by the link context.
- Reference: https://github.com/Jimmy32767255/Simplex-Chat-Jim/blob/stable/docs/protocol/web-discovery.md#simplex
- Notes: The target is a SimpleX short link [AGENT] of a channel, a group or a contact address, with the `https` scheme or the provisionally registered `simplex` scheme.

### Well-known URI 注册

在 "Well-Known URIs" 注册表 [RFC8615] 中的一项注册：

- URI Suffix: `simplex.json`
- Change Controller: Evgeny Poberezkin <ep@simplex.chat>
- Specification Document: https://github.com/Jimmy32767255/Simplex-Chat-Jim/blob/stable/docs/protocol/web-discovery.md#well-known-uri
- Status: provisional
- Related Information: SimpleX link syntax [AGENT].

## HTML link 类型扩展

HTML 标准要求扩展 link 类型注册在 microformats 页面 "existing-rel-values" 上 [HTML] [MF-REL]。条目：

- Keyword: `simplex`
- Effect on `link`: Hyperlink
- Effect on `a`, `area`: Hyperlink
- Effect on `form`: not allowed
- Brief description: Refers to a SimpleX channel, group or contact address of the page's owner, or described by the page.
- Specification: https://github.com/Jimmy32767255/Simplex-Chat-Jim/blob/stable/docs/protocol/web-discovery.md#simplex
- Status: proposed

## 参考文献

- [AGENT] SimpleX Agent protocol, short connection links: https://github.com/simplex-chat/simplexmq/blob/stable/protocol/agent-protocol.md#short-connection-link-syntax
- [AGENTS] Agent protocols over SimpleX: [agent-protocols.md](/docs/protocol/agent-protocols.md)
- [BCP47] Tags for Identifying Languages: https://www.rfc-editor.org/info/bcp47
- [BUSINESS] Using SimpleX Chat in business: [BUSINESS.md](/docs/BUSINESS.md)
- [HTML] HTML Living Standard, other link types: https://html.spec.whatwg.org/multipage/links.html#other-link-types
- [MF-REL] Microformats, existing rel values: https://microformats.org/wiki/existing-rel-values
- [NAMES] SimpleX public names for channels and businesses: [names-overview.md](/docs/protocol/names-overview.md)
- [RFC2119] Key words for use in RFCs to Indicate Requirement Levels: https://www.rfc-editor.org/rfc/rfc2119
- [RFC8174] Ambiguity of Uppercase vs Lowercase in RFC 2119 Key Words: https://www.rfc-editor.org/rfc/rfc8174
- [RFC8187] Indicating Character Encoding and Language for HTTP Header Field Parameters: https://www.rfc-editor.org/rfc/rfc8187
- [RFC8288] Web Linking: https://www.rfc-editor.org/rfc/rfc8288
- [RFC8615] Well-Known Uniform Resource Identifiers (URIs): https://www.rfc-editor.org/rfc/rfc8615
- [RFC8927] JSON Type Definition: https://www.rfc-editor.org/rfc/rfc8927
- [SITEMAPS] Sitemaps XML format: https://www.sitemaps.org/protocol.html
