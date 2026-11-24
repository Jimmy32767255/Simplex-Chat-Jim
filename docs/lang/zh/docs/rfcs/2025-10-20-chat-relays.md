| 中文 | [EN](/docs/rfcs/2025-10-20-chat-relays.md) |

# 聊天中继

## 安全目标

群组中继协议应达成以下目标：
1. 群组成员之间稳定可靠的消息投递。
2. 中继不可能替换群组。
3. 中继不可能冒充 owner。
4. 防止中继篡改成员名单（移除成员、更改角色等）。
5. 防止中继通过停止服务而彻底破坏群组。同时允许 owner 移除（最后一个）中继，并保留恢复群组功能的可能。
6. 允许 owner 以"消息来自频道"的方式发送消息，向成员隐藏多个 owner 中的具体发送者。
7. 防止中继篡改/丢弃消息。

## 把聊天中继加入群组的协议

带环形箭头的激活条（执行条）表示内部调用/步骤。

```mermaid
sequenceDiagram
    participant O as Owner
    participant OSMP as Owner's<br>SMP server
    participant R as Chat relay(s)
    participant RSMP as Chat relays'<br>SMP server(s)

note over O, RSMP: Owner creates new group, adds chat relays

activate O
O ->> O: 1. Create new group<br>(user action)
O ->> O: 2. Prepare group link,<br>owner key,<br>group ID (agent)
O ->> O: 3. Add link, owner key<br>to group profile, sign
O ->> OSMP: 4. Create group link,<br>signed profile as data
deactivate O
OSMP -->> O: Group link created
activate O
O ->> O: 5. Choose chat relays<br>(automatic/user choice)
note left of O: Relay status: New
par With each relay
    O ->> R: 6. Contact request<br>(x.grp.relay.inv<br>incl. group link)
    deactivate O
    activate R
    note left of O: Relay status: Invited
    note right of R: Relay status: Invited
    R ->> OSMP: 7. Retrieve group link data
    deactivate R
    OSMP -->> R: Group link data
    activate R
    R ->> R: 8. Validate group profile,<br>verify profile signature
    opt Bad profile or signature
      R -x R: Abort (reject)
    end
    R ->> RSMP: 9. Create relay link,<br>set group ID<br>in immutable data
    deactivate R
    RSMP -->> R: Relay link created
    activate R
    R ->> O: 10. Accept request<br>(x.grp.relay.acpt<br>incl. relay link)
    deactivate R
    activate O
    note right of R: Relay status: Accepted
    note left of O: Relay status: Accepted
    note over O, R: RPC connection<br>with relay is ready
    opt Protocol extension - 2 connections
        O ->> R: * Connect via relay link<br>(share same owner key)
        deactivate O
        R -->> O: Accept messaging connection
        activate O
        note right of R: Relay status: Accepted,<br>"Connected" implied from<br>messaging connection
        note left of O: Relay status: Accepted,<br>"Connected" implied from<br>messaging connection
        note over O, R: Owner: Messaging connection with relay is ready,<br>relay link is tested
    end
    create participant M as Member
    R --> M:
    note over R, M: At this point relay can accept<br>connection requests from members
    O ->> RSMP: 11. Retrieve relay link data
    deactivate O
    RSMP -->> O: Relay link data
    activate O
    O ->> O: 12. Validate group ID<br>in relay link data
    opt Bad group ID
      O -x O: Abort for relay (don't add)
    end
    O ->> OSMP: 13. Update group link<br>(add relay link)
    deactivate O
    OSMP -->> O: Group link updated
    note left of O: Relay status: Active
end

note over O, M: Chat relay checks link - monitoring

loop Periodically
    R ->> OSMP: Retrieve group link data for served gorup
    OSMP -->> R: Group link data
    activate R
    R ->> R: Check relay link present
    deactivate R
    note right of R: Relay status: Active
end

note over O, M: New member connects

O -->> M: 14. Share group link<br>(social, out-of-band)
M ->> OSMP: 15. Retrieve short link data
par RPC connection
    M ->> R: 16a. Connect via relay link
and
    opt Protocol extension - Messaging connection
        M ->> R: 16b*. Connect via relay link<br>(share same member key/<br>identifier to correlate)
    end
end

note over O, M: Message forwarding

O ->> R: 17. Send message
R ->> M: 18. Forward message
activate M
M ->> M: 19. Deduplicate message
deactivate M
```

说明：

- 群组 ID——群组唯一标识符（非全局唯一），写入群组链接数据的不可变部分，并由聊天中继在各自中继链接的不可变部分重复。

  Owner 可以验证他们添加的中继链接确实是针对自己群组的群组链接。

  成员可以验证他们加入的中继链接与所连接的群组链接相对应。

- 协议扩展：在中继与成员之间建立连接对，区分优先级——一用于传递常规消息，一用于中继响应成员请求。

  步骤 12 发送的邀请应包含与群组链接相同的密钥，供中继把连接匹配到同一 owner 和"活跃"的中继链接（加入 `XContact` 消息）。

  新增连接实体，专用于带中继的群组，引用成员记录——与第一个成员连接并列。

- 客户端可以在服务器上创建链接之前就"知道"将创建的链接——因此我们可以先把链接加入资料，再把资料加入群组短链接数据。

  Agent 在准备连接记录时返回将要创建的链接。

- 关于把群组短链接加入群组资料。

  加强链接与资料之间的关联。链接已在附加数据中包含资料，但从群组资料的角度看，链接本身是游离的。所有成员在群组资料中"看到"的都是自己加入时经由的同一链接。聊天中继"看到"它们为之创建中继链接的同一链接，并可随时检查其中是否存在自己的中继链接。

  链接可以从资料中恢复，例如用于通过新的聊天中继恢复与群组的连接。

  总体上，这似乎是为所有成员存储群组链接的自然且便利的方式，而不是单独保存。

- 关于一次向群组链接数据添加一个中继链接 vs 等待所有链接。

  开销极小——每个中继对 owner 的 SMP 服务器发一次请求。

  等待某个中继发送中继链接可能无限期。

  在提议的协议中，为简单和缩短等待时间，owner 不必等待所有中继的链接——这允许 owner 更早完成群组创建，以防某些中继卡住或离线（owner 可以稍后在其成功发送链接时补充）。

- 在 SMP 服务器上锁定 owner 群组链接、拒绝接受连接，可能有实现缺口。

  Owner 代码中拒绝，作为保险。

- 中继链接用户数据中应包含什么：

  - 群组的中继密钥。
  - 中继身份（若提供）。
    运营者中继希望提供身份以建立信任。
    用户中继可能不想提供身份。
    中继身份：资料、证书、中继身份密钥（跨群组全局）。

## 把聊天中继移出群组、恢复群组连接的协议

```mermaid
sequenceDiagram
    participant O as Owner
    participant OSMP as Owner's<br>SMP server
    participant R as Chat relay
    participant RSMP as Chat relay<br>SMP server
    participant M as Member

note over O, M: Owner deletes chat relay, notifies relay

O ->> OSMP: Remove relay link<br>(update group link data)
O ->> R: Delete chat relay<br>(x.grp.mem.del)<br>over RPC connection
par Chat relay to SMP
    R ->> RSMP: Delete relay link
and Chat relay to members
    R ->> M: Forward relay is deleted<br>over RPC connection
end

note over O, M: Scenario 2. Owner deletes chat relay, fails to notify relay

O ->> OSMP: Remove relay link<br>(update group link data)
O --x R: Fail to notify relay
opt Chat relay identifies<br>connection with owner is deleted
    par Chat relay to SMP
        destroy RSMP
        R ->> RSMP: Delete relay link 
    and Chat relay to members
        destroy R
        R ->> M: Notify relay is deleted<br>over RPC connection
    end
end

note over O, M: Last relay is deleted

O --x M: Owner can't send messages to members
activate M
M ->> M: Attempt to restore<br>connection to group (manual)
M ->> OSMP: Retrieve group link data
deactivate M
OSMP -->> M: Group link data
activate M
M -x M: Members can't restore connection to group
deactivate M

note over O, M: Restore connection to group

create participant NR as New chat relay
O <<->> NR: Add new relay, relay creates and sends link
O <<->> OSMP: Update group link<br>(add relay link)
activate M
M ->> M: Attempt to restore<br>connection to group (manual)
M ->> OSMP: Retrieve group link data
deactivate M
OSMP -->> M: Group link data
par RPC connection
    M ->> NR: Connect via relay link
and Messaging connection
    M ->> NR: Connect via relay link<br>(share same member key/<br>identifier to correlate)
end
O ->> NR: Send message
NR ->> M: Forward message
activate M
M ->> M: Deduplicate message
deactivate M
```

说明：

- 新中继没有群组历史。

  - 可以禁止在不添加新中继的情况下移除最后一个中继。
  - 中继之间可以同步历史。
  - 可在 MVP 之后考虑。

## 设计目标与设计要素的对应

1. 多中继冗余投递。中继客户端高可用。
2. 相同的群组 ID 写入群组链接和中继链接的不可变数据。
3. 群组链接中的 owner 公钥。
4. 改动成员名单的操作可由 owner 密钥签名，由成员验证。
5. 通过检查群组链接中的新中继来恢复群组连接的协议。
6. XMsgNew 协议扩展——"消息来自频道"标志——见[频道转发 RFC](/docs/rfcs/2025-08-11-channels-forwarding.md)。
7. 多中继冗余投递、高亮去重消息差异——见[频道转发 RFC](/docs/rfcs/2025-08-11-channels-forwarding.md)。

## 威胁模型

**单个被攻破的聊天中继 / 串通的中继**

可以：
- 在群组 ID 和已签名资料之外有效地替换群组，发送来自其他群组（或任意内容）的未签名内容，这类内容无需签名验证，例如常规消息。
  - 进一步缓解的一个途径是要求 owner 签名所有消息。
  - owner 可以定期以 merkle dag 形式对消息历史签名。
- 选择性地丢弃来自 owner 的任何内容或服务消息，包括改动成员名单的操作。
- 选择性地对部分成员丢弃消息。

不能：
- 技术上无法把新加入的成员重定向到不同的群组。
- 替换群组资料。
- 冒充 owner，发送任何需要签名的成员消息。

**被攻破的聊天中继（在并非所有中继都被攻破/串通的情况下）**

可以：
- 若被攻破中继的数量与未被攻破的数量相同，被攻破的中继可以丢弃消息或发送任意未签名消息，让成员无法辨别哪些中继被攻破。
- 无视 owner 的"消息来自频道"指令，暴露发送消息的具体 owner。
  - 成员可以通过带外方式向该 owner 告知。
- 凭空捏造新成员，可能虚增 owner 的计数/成本（取决于实现）。
  - 可以发现这些虚构成员不连接其他中继。

**成员**

可以：
- 推断以"消息来自频道"发送的消息来自哪个 owner，如果群组只有一个 owner。
  - 群组只有一个 owner 时，owner 客户端应禁止该选项。

**任意客户端**

可以：
- 无限次连接群组，虚增真实计数/成本。

## TODO 清单

- 创建带中继群组的 chat 命令。
- 协议事件处理。
- 把中继加入群组时 owner 与中继双方的恢复机制。
- 每次订阅时取回所有群组的群组链接数据，为存在的中继链接激活连接。
- Agent `prepareConnectionToJoin` api 返回将要创建的链接。
- Agent `setConnShortLink` api 的异步版本，chat 中的关联处理。
- Agent 支持向链接添加中继（现有桩 `relays :: [ConnShortLink 'CMContact]`）。
- 为"群组中继化成员的次级连接"新增连接实体——优先级/消息连接。
- 在 chat 逻辑中按优先级区分连接用途（接收消息 vs 向中继发送请求）。
- 定型模型——状态、schema。
- 中继管理的 UI（用户层，类似服务器列表）。
- 创建带中继群组的 UI。
- 在群组中管理中继的 UI。
- 添加中继时向 UI 集成提供中继状态更新事件。
- 中继移除。
- 中继定期检查以监控中继链接是否存在。
