| 中文 | [EN](/docs/rfcs/2026-05-21-public-namespaces.md) |

# SimpleX 网络的公共命名空间

## 动机

SimpleX 没有用户标识符——用户在带外交换邀请链接来建立连接。短链接有所帮助但难以记忆。公共命名空间把人类可读的名称映射到 SimpleX 地址。

名称还在两个层面解决审查问题。短链接由一个 SMP 路由器控制——该路由器可以删除它。链上名称无法被任何路由器删除。若链接被移除，owner 可以把名称指向另一个路由器上的新链接。在网络层面，链接可能被 URL 过滤，但名称通过 SMP 代理链解析——审查一个名称需要控制用户可达的所有解析器。

基于 DNS 的命名容易遭受域名查封，且需要 WHOIS 记录。区块链提供抗审查的全局唯一名称。

## 产品需求

### MVP

- **名称**：TLD `.simplex`（如 `privacy.simplex`、`my-channel.simplex`）。子域名：`support.acme.simplex`。在 markdown 中可省略 `.simplex`：`#privacy` = `privacy.simplex`。
- **名称规则**：见[名称规则](#name-rules)。
- **两种地址类型**：每个名称存储频道链接（集合）和联系人链接（集合）。客户端使用前者；集合提供向前兼容的冗余。两者都可以为空。
- **可选元数据**：admin SimpleX 地址、admin 邮箱。
- **注册**：commit-reveal 防抢注。按长度计价的 ETH 定价。年度续期。过期后荷兰式拍卖。
- **上线门槛**：需要 SimpleX 测试 NFT。每个持有者最多 5 个付费 + 5 个测试名称。测试名称免费，3 个月后自动移除，使用 `testing` 命名空间。
- **保留名称**：常见垂直领域（books、games、music、movies、news 等）保留给由 SimpleX Network Consortium 管理的社区运营频道。
- "上线阶段"只允许注册 7+ 字符名称。
- **解析**：客户端通过两个 SMP 代理查询两个独立名称服务器（以太坊轻客户端）。结果一致 = 可信。不一致 = 警告。
- **双重解析**：名称 -> 短链接（链上），短链接 -> 连接数据（现有协议）。
- **验证**：若链上链接与资料地址匹配，则名称已验证。手动"验证"按钮 + 打开资料时可选自动验证。
- **Markdown**：`#name`（隐含 `.simplex`）、`#name.simplex`（显式）、`#name.testing` 用于测试命名空间。CLI 中，`#` 在群组命令中为本地，在 `/c` 和消息正文中为全局。
- **搜索**：`#name.simplex` 自动解析。可在"更多隐私"设置中关闭。
- **路由器角色**：`names` 加入 `ServerRoles`。并非所有路由器都支持。
- **合约**：以太坊主网上的 ENS 分叉。ETH 支付。可升级。

### MVP 之后

- **多链接**：每个名称的冗余条目。MVP 中在实际可行处采用向前兼容的 schema。
- **联系人语法**：`:name.simplex`、`:my-name.simplex`。同一命名空间，不同链接类型。MVP 解析器支持该语法；解析可用；UI 支持属 MVP 之后。
- **社区信用额度（Community Credits）**：以私密注册替代 ETH 支付。
- **Unicode 扩展**：随用户增长增加文字系统。

## 第 1 部分：区块链合约

### 概述

以太坊主网上的 ENS 分叉。保留 commit-reveal、定价、过期、荷兰式拍卖。与 ENS dApp 兼容。可升级。

ENS 源码：
- 合约：https://github.com/ensdomains/ens-contracts
- dApp：https://github.com/ensdomains/ens-app-v3
- JS 库：https://github.com/ensdomains/ensjs

### 合约状态

```
Name record (ENS structure + SimpleX resolver fields):
  owner          : address
  channelLinks   : string[]
  contactLinks   : string[]
  adminAddress   : string       -- optional
  adminEmail     : string       -- optional
  expiry         : uint256
  isTest         : bool

Global state:
  reservedNames  : mapping(string => bool)
  testNFT        : address
  registrationLimit : uint8     -- 5
  testLimit      : uint8        -- 5
```

必须有按 owner 跟踪名称的映射，但具体合约设计应以 ENS 为基础。

### 名称规则

ENS 规范化（ENSIP-15），并在 dApp（注册）和解析器（解析）中施加额外限制。合约按 ENS 原样执行。

ENSIP-15 之外的额外限制：
- 不允许连续连字符。
- 不允许带变音符号的字符。拉丁文仅限 `a-z`（与 DNS LDH 规则相同）。
- 允许的文字系统：拉丁、西里尔、阿拉伯、希伯来、天城文、孟加拉、泰文、希腊、CJK、谚文、假名。随用户增长可扩展。

### 注册流程

1. NFT 检查
2. 限额检查（5 付费 / 5 测试）
3. `commit(hash(name, owner, secret))`
4. 等待（至少 1 分钟）
5. `reveal(name, owner, secret)` + ETH（测试名称为零）
6. 校验：格式正确、未被占用、未被保留、费用已付
7. 存储记录

### 定价

按名称长度的年费：

| 长度 | 费用 |
|---|---|
| 7+ | base |
| 6 | 4x |
| 5 | 16x |
| 4 | 64x |
| 3 | 256x |

测试名称：免费，3 个月后过期。

### 续期与过期

年度续期。宽限期，之后荷兰式拍卖衰减至基础价格。

### 更新

Owner 可以更新链接、admin 地址、admin 邮箱。转让遵循 ENS 机制。

### 保留名称

社区频道列表（如 `books`、`games`、`music`、`news`）：
- 用户不可注册
- 收益与网络分成

### 保留的 ENS 特性

- **Resolver 模式**：注册表映射 name -> (owner, resolver)。SimpleX Resolver 合约存储频道链接、联系人链接、admin 字段。无需更改注册表即可在未来扩展。
- **多币种地址记录**：每个名称的 BTC/ETH/XMR 捐赠地址。订阅者通过名称解析看到捐赠选项。
- **文本记录**：通用键值存储，无需合约升级即可容纳未来元数据。
- **反向解析**：按地址查名称。实现验证与发现。
- **子域名注册器**：`acme.simplex` 的 owner 可以创建 `support.acme.simplex`、`sales.acme.simplex`，无需额外的链上注册。

### 移除的 ENS 特性

- 头像/图片记录。
- `.eth` TLD 及 ENS 名称导入。
- DNS 名称注册（DNSSEC 导入）。

### 治理

测试和上线阶段由 SimpleX Chat 负责，之后迁移到 SimpleX Network Consortium。

## 第 2 部分：SMP 协议扩展

### 新路由器角色

```haskell
data ServerRoles = ServerRoles
  { storage :: Bool,
    proxy :: Bool,
    names :: Bool
  }
```

支持名称的路由器运行以太坊轻客户端。

### 解析协议

使用现有 SMP 代理基础设施。客户端通过代理发送查询，不直接连名称服务器。

#### 命令

```
Client -> Proxy -> Name Server:
  RSLV <namehash>

Name Server -> Proxy -> Client:
  NAME <name_record>
  ERR AUTH
```

经 `PRXY`/`PFWD`/`RRES` 机制转发。

#### 双运营者解析

```
Client -> Proxy A (Op 1) -> Name Server X (Op 1)
Client -> Proxy B (Op 2) -> Name Server Y (Op 2)
```

两者读取相同的以太坊状态。

- 一致：可信
- 不一致：警告，不使用
- 一个失败：用另一个服务器重试，或以降低可信度的方式显示单一结果

代理看到客户端 IP 和会话，但看不到查询。名称服务器看到查询，看不到客户端 IP 或会话。

#### 名称服务器实现

1. 运行以太坊轻客户端（如 Helios），跟踪 SNRC
2. 经 SMP 代理接收 `RSLV`
3. 从本地状态返回记录

状态证明可在 MVP 之后添加。

#### 配置

```haskell
data NamesConfig = NamesConfig
  { ethereumEndpoint :: String,
    snrcAddress :: EthAddress,
    cacheSeconds :: Int
  }
```

#### 版本化

新的 SMP 协议版本。旧路由器/客户端不声明该能力。

### 默认路由器

默认路由器列表更新为包含支持名称的路由器。

## 第 3 部分：UI 集成

### Markdown

- `#name` 或 `#name.simplex` ——原生名称（无点 = 隐含 `.simplex`）
- `#my-name` 或 `#my-name.simplex` ——带连字符名称
- `#sub.name.simplex` ——子域名（显式 TLD）
- `#name.testing` ——测试命名空间
- 渲染为可点击的"解析并连接"链接

CLI：`#` 在群组命令中为本地，在 `/c` 和消息中为全局。

`:name.simplex`、`:my-name.simplex` ——联系人地址（同一命名空间，不同链接类型）。MVP 解析器支持该语法；解析可用；UI 支持属 MVP 之后。

### 解析流程

1. 按 ENSIP-15 规范化，计算 namehash
2. 经两个代理向两个名称服务器发送 `RSLV`
3. 比较结果
4. 第一个频道链接 -> 短链接解析 -> 连接数据
5. 呈现给用户以加入

### 搜索

`#...simplex` 触发解析。可在"更多隐私"设置中关闭。

### 验证

链上链接与资料地址匹配 = 已验证。只有名称 owner 能设置链上链接。

- 手动："Verify"按钮解析并比较
- 自动：可选设置，打开资料时解析

### 显示

显示名称与验证状态。`#` 是语法，不是名称的一部分。

## 开放问题

1. **合约升级机制**：带时间锁的代理模式？未来社区信用支付与域名支持的迁移路径。
