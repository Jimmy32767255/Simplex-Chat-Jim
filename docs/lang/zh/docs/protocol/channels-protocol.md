Revision 1, 2026-04-28

| 中文 | [EN](/docs/protocol/channels-protocol.md) |

# SimpleX Channels 协议

架构、设计原理、安全性质与威胁模型见 [SimpleX Channels Overview](/docs/protocol/channels-overview.md)。

## 目录

- [协议](#protocol)
  - [频道创建](#channel-creation)
  - [中继接受](#relay-acceptance)
  - [中继添加](#relay-addition)
  - [订阅者连接](#subscriber-connection)
  - [消息签名](#message-signing)
  - [消息转发](#message-forwarding)
  - [二进制批处理格式](#binary-batch-format)
  - [送达管线](#delivery-pipeline)
  - [消息去重](#message-deduplication)
  - [以频道为发送者的消息](#channel-as-sender-messages)
  - [成员支持工单](#member-support-scope)


## 协议

本文档描述当前实现的频道协议。它构建在 [SimpleX Chat 协议](/docs/protocol/simplex-chat.md)之上，使用相同的消息格式与连接模型，并针对中继介导的分发和密码学消息签名做了扩展。

### 频道创建

创建频道涉及生成密码学材料、创建频道链接，以及连接中继成员：

1. **密钥生成。** 所有者生成一对 Ed25519 根密钥。entity ID 计算为 `sha256(rootPubKey)`。另生成一对用于消息签名的成员密钥，并创建由根密钥签名的 `OwnerAuth` 条目。

2. **链接创建。** 所有者以根密钥对和 entity ID 调用 agent 的 `prepareConnectionLink` API。这会返回一个预备链接（包含 `ConnShortLink` 地址），不进行任何网络调用。链接地址是确定性的，由固定数据哈希派生，因此可以立即嵌入群组资料。

3. **链接数据上传。** 所有者调用 `createConnectionForLink`，它进行一次网络调用以创建 SMP 队列并上传加密的链接数据。链接的固定数据包含根公钥与连接请求。可变用户数据包含 `OwnerAuth` 数组、频道资料（含 entity ID 与链接本身），以及初始订阅者计数。

4. **中继邀请。** 对每个被选中的中继，所有者发送包含 `x.grp.relay.inv` 消息（携带频道短链接）的联系人请求。中继获取链接数据，校验频道资料，创建自己的中继链接（其不可变数据中含频道的 entity ID），并以包含其中继链接的 `x.grp.relay.acpt` 回应。

5. **链接更新。** 随着每个中继接受并提供其中继链接，所有者校验该中继链接包含正确的 entity ID，然后把中继链接加入频道链接的可变数据。

6. **本地记录。** 频道连同根私钥、成员私钥和频道资料一起存储在所有者设备上。这一本地记录是频道的权威状态。

### 中继接受

当中继收到服务某频道的邀请时，它会校验该频道并创建自己的中继链接。此流程目前是频道创建的一部分；向既有频道添加中继已列入计划但尚未实现。

1. 所有者向中继的联系人地址发送 `x.grp.relay.inv`。此消息包含中继的成员 ID 与角色、所有者的资料、频道的短链接、频道的公开群组 ID，以及所有者的成员密钥。消息由所有者的成员密钥对公开群组 ID 和所有者的成员 ID 进行签名。

2. 中继收到邀请并创建中继请求记录。自所有者的聊天协议版本 22 起，没有有效签名的邀请会被忽略。所有者的 badge 将基于签名邀请中的公开群组 ID、所有者成员 ID 与所有者成员密钥进行验证。中继请求工作线程异步处理它。

3. 该工作线程从 SMP 服务器获取频道的链接数据，提取并校验频道资料与所有者授权。当链接的 entity ID 与邀请中的公开群组 ID 不一致，或链接数据中的所有者密钥与邀请中的所有者成员密钥不一致时，请求失败。

4. 中继创建自己的联系人地址链接（中继链接），在不可变的固定数据中含频道的 entity ID。

5. 中继接受所有者的连接请求，在接受中附上其中继链接。

6. 所有者获取中继链接数据，校验中继链接中的 entity ID 与频道 entity ID 一致，并把中继链接加入频道链接的用户数据。

TODO：计划中的周期性监控——中继获取频道链接数据以核验其链接仍被列出——尚未实现。

### 中继添加

当所有者向既有频道添加中继时：

1. **接受。** 新中继按照[中继接受](#relay-acceptance)流程接受邀请。当频道链接更新后的中继列表得到确认时，所有者将该中继提升为活跃。

2. **宣布。** 若频道已有至少一名订阅者，所有者向该频道其余每个当前已连接的中继发送 `x.grp.relay.new`（携带新中继的短链接）。

3. **转发。** 每个中继把 `x.grp.relay.new` 转发给其订阅者。中继不为被宣布的中继创建成员记录——中继之间不互相连接同一频道的其他中继。

4. **连接。** 收到后，订阅者解析被宣布的短链接，并异步连接到新中继。

宣布是一种优化。当它没有到达某个订阅者时——因为宣布时频道尚无订阅者、因为路径上存在旧版客户端或中继、或因为瞬时网络故障——订阅者在下次打开频道时，通过其针对频道链接数据的中继同步达到相同的最终状态。

### 中继拒绝

当中继运营者把中继从频道移除时，中继把该频道标记为已拒绝，并拒绝来自同一频道链接的未来邀请：

1. **离开。** 中继运营者运行 `/leave #channel`。中继在本地把频道标记为已拒绝，以频道的短链接为键。

2. **拒绝。** 当所有者之后为同一频道链接发送 `x.grp.relay.inv`——通常来自重新邀请——中继不会以中继身份接受邀请。而是通过所有者-中继的直接联系人频道回复 `x.grp.relay.reject`，携带拒绝原因。当前原因为 `rejoin_rejected`；旧版中继或未来出现的其他原因将归入未知原因，以保持向前兼容。

3. **所有者处理。** 所有者把对应的中继标记为已拒绝，并通知运营者 UI。所有者还会把该中继成员的状态设为 `GSMemLeft`，使 UI 将被拒绝的中继与运行了 `/leave` 的中继同等对待。所有者下一次针对同一频道的用户发起的中继添加会创建新的邀请，除非拒绝状态已被清除，中继会再次拒绝。

4. **清除。** 中继运营者运行 `/group allow <groupId>` 以清除该频道的拒绝状态。在下一次用户发起的中继添加之后，中继接受邀请并以中继身份重新加入。

不识别 `x.grp.relay.reject` 的旧版所有者客户端会忽略该消息，使中继邀请无限期停留在已邀请状态——与不响应的中继最终状态相同。旧版中继二进制不强制拒绝；在混合版本部署中，运营者可在新二进制下重新运行 `/leave` 以重新确立拒绝状态。

### 订阅者连接

订阅者通过以下流程加入频道：

1. **链接获取。** 订阅者扫描或收到频道的短链接。客户端获取链接数据，其中包含频道资料、所有者授权链和中继链接列表。

2. **中继链接解析。** 对列出的每个中继链接，客户端从中继的短链接解析 `ConnectionRequestUri`。

3. **连接。** 客户端连接到各中继——第一个同步连接，其余异步连接。每个连接发送一条 `x.member` 消息，包含订阅者的资料（或隐身资料，仅创建一次并与所有中继共享）、成员 ID 和成员签名密钥。

4. **中继接受。** 每个中继接受连接，以配置的订阅者角色（默认 `observer`）为订阅者创建成员记录，并发送带频道资料与群组链接邀请数据的 `x.grp.link.inv` 消息。

5. **介绍。** 中继通过发送 `x.grp.mem.new` 消息把新订阅者介绍给频道的管理员和所有者。同时把 moderator/所有者资料发送给订阅者。

6. **历史。** 若频道启用了历史共享，中继向新订阅者发送最近的缓存历史。

只要至少一个中继连接成功，订阅者即可正常工作（可以接收消息）。额外的中继连接提供冗余与跨中继一致性校验。

### 消息签名

改变频道名单、资料或管理状态的消息由发送的所有者进行密码学签名。内容消息默认不签名；理由见[签名范围](#signing-scope-roster-only-content-optional)。

**哪些消息需要签名：**

| 消息 | 描述 | 是否签名 |
|---|---|---|
| `x.grp.del` | 删除频道 | 必需 |
| `x.grp.info` | 更新频道资料 | 必需 |
| `x.grp.prefs` | 更新频道偏好 | 必需 |
| `x.grp.mem.del` | 移除成员 | 必需 |
| `x.grp.mem.role` | 更改成员角色 | 必需 |
| `x.grp.mem.restrict` | 限制成员 | 必需 |
| `x.grp.relay.new` | 向订阅者宣布新中继 | 必需 |
| `x.grp.leave` | 离开频道 | 必需（订阅者之间允许未验证） |
| `x.info` | 更新成员资料 | 必需（订阅者之间允许未验证） |
| `x.msg.new` | 内容消息 | 不签名 |
| `x.msg.update` | 编辑消息 | 不签名 |
| `x.msg.del` | 删除消息 | 不签名 |

**签名过程：**

签名上下文把签名绑定到特定频道与发送者：

```
bindingPrefix = smpEncode(CBGroup) <> smpEncode(publicGroupId, memberId)
signedBytes   = bindingPrefix <> messageBody
signature     = Ed25519.sign(memberPrivKey, signedBytes)
```

绑定前缀包含聊天绑定标签（群组为 `"G"`）、频道的 entity ID 和发送者的成员 ID。这防止了跨频道与跨成员的重放攻击——在一个频道中有效的签名不能在另一个频道重用。

**验证过程：**

当订阅者收到签名消息时：

1. 签名存在：从频道存储的 entity ID 与发送者的成员 ID 重构绑定前缀。对照发送者存储的公钥验证所有签名。全部通过则消息被接受为已验证。

2. 签名存在但发送者密钥未知：仅当该事件不要求签名时，消息被接受为已签名但未验证。对于密钥尚未交换的订阅者之间的 `x.grp.leave` 与 `x.info`，允许未验证的签名作为临时措施。

3. 无签名：仅当该事件不要求签名时消息才被接受（即频道不使用中继，或该事件是内容消息）。

如果要求签名的消息验证失败，该消息被拒绝，并向用户显示坏签名事件。

### 消息转发

内容在所有者设备上产生，经中继流向订阅者。转发机制保留原始消息字节（包括任何签名），不做重新编码：

**所有者到中继：** 所有者通过各自的 SMP 连接直接向每个中继发送消息。消息以二进制批处理格式编码。

**中继处理：** 中继收到来自所有者的消息时：

1. 在本地解析并处理消息（更新其缓存状态，例如名单变更）。
2. 若该中继被配置为此频道转发，则为每条应转发给订阅者的消息创建一个**送达任务**。任务记录消息 ID、发送者的成员 ID、broker 时间戳，以及该消息是否以频道身份发送（不归属到特定所有者）。
3. 送达任务持久化到数据库以保证送达可靠性——确保中继崩溃后转发可以恢复。

**中继到订阅者：** 送达任务工作线程读取待处理任务，把它们批量组合进送达作业，送达作业工作线程以分页批次把每个作业发送给订阅者（使用群组成员 ID 上的游标）。

对于从订阅者到所有者的转发消息（例如支持工单消息），中继把消息包进转发信封：

```
forwardEnvelope = ">" <> smpEncode(GrpMsgForward) <> encodeBatchElement(signedMsg, msgBody)
```

这逐字保留原始消息的签名字节。

### 二进制批处理格式

Channels 使用保留精确消息字节的二进制批处理格式，以支持签名验证。这与普通群组使用的 JSON 数组批处理不同。

```abnf
binaryBatch    = %s"=" elementCount *batchElement
elementCount   = 1*1 OCTET                    ; 1-255 elements
batchElement   = elementLen elementBody
elementLen     = 2*2 OCTET                    ; 16-bit big-endian length

elementBody    = signedElement / forwardElement / plainElement / fileElement

signedElement  = %s"/" chatBinding sigCount *msgSignature jsonBody
forwardElement = %s">" grpMsgForward (signedElement / plainElement)
plainElement   = %s"{" *OCTET                 ; JSON message body
fileElement    = %s"F" *OCTET                 ; binary file chunk

chatBinding    = 1*1 OCTET                    ; "G" (group), "D" (direct), "C" (channel)
sigCount       = 1*1 OCTET                    ; number of signatures (1-255)
msgSignature   = keyRef sigBytes
keyRef         = %s"M"                        ; member key reference
sigBytes       = 64*64 OCTET                  ; Ed25519 signature

grpMsgForward  = fwdSender brokerTs
fwdSender      = memberFwd / channelFwd
memberFwd      = %s"M" memberId memberName    ; attributed to specific member
channelFwd     = %s"C"                        ; attributed to channel as sender
brokerTs       = 8*8 OCTET                    ; UTC system time
```

解析器（`parseChatMessages`）按首字节分发：

- `'='` -> 二进制批处理（新格式，channels 使用）
- `'X'` -> 压缩（先解压再重新解析）
- `'['` -> JSON 数组（旧群组格式）
- `'{'` -> 单条 JSON 消息

转发元素逐字包含原始消息字节。中继不重新编码内部消息。这正是转发后仍能进行签名验证的原因：由所有者签名的精确字节经中继得以保留。

嵌套转发（`>` 内嵌 `>`）会被解析器显式拒绝。

### 送达管线

中继的送达管线有两个阶段，均由持久化的数据库表支撑以保证送达可靠性（而非权威存储——中继的数据库是送达队列，不是内容数据库）：

**阶段 1：送达任务。** 当中继收到来自所有者、应当被转发的消息时，它创建一条 `delivery_task` 记录：

```
delivery_task:
  group_id, worker_scope, job_scope,
  sender_group_member_id, message_id,
  message_from_channel (bool),
  task_status (new -> processed)
```

**任务工作线程**（每个组每个作用域一个）读取待处理任务，把多个任务组合进单个二进制批处理体，并创建送达作业。

**阶段 2：送达作业。** 送达作业包含预编码的批处理体和用于分页送达的游标：

```
delivery_job:
  group_id, worker_scope, job_scope,
  body (pre-encoded binary batch),
  cursor_group_member_id,
  job_status (pending -> complete)
```

**作业工作线程**读取批处理体，并以分页批次送达给订阅者。对每一页，它按游标位置加载一批订阅者，把批处理体发送给它们全部，推进游标，直到所有订阅者都被服务。这避免了把所有订阅者一次性载入内存。

对于同一批次中的后续订阅者，agent 对第一位订阅者的消息体使用值引用，避免向 SMP 服务器冗余传输数据。

### 消息去重

当多个中继服务同一频道时，每个订阅者会从每个中继独立收到同一消息。去重在订阅者客户端层面进行，依据消息的共享消息 ID：

- 保存收到的消息时，客户端检查该群组是否已存在具有相同共享 ID 的消息。
- 若发现重复，消息被静默丢弃（在带中继的频道中）。
- 在非中继群组中，重复检测会触发向转发成员发送 `x.grp.mem.con` 通知。

这本质上是缓存一致性校验——把从一个缓存节点收到的内容与另一个比较。TODO：目前，去重只能检测重复的存在。协议设计中包含检测同一消息的不同中继送达副本之间差异的规定（哈希比较、差异的 UI 指示）。这在[频道转发 RFC](/docs/rfcs/2025-08-11-channels-forwarding.md) 中描述，尚未实现。

### 以频道为发送者的消息

所有者可以发送归属到频道而非自己的消息。当消息容器中设置 `asGroup = True` 时，中继转发该消息时使用以频道为发送者的标签，而不是归属到特定成员。在订阅者侧，此类消息显示为来自频道（使用频道的资料图片与名称），而非来自特定所有者。

这对拥有多个所有者的频道（应用层尚未实现）很有用：订阅者不应看到具体发送者的身份。中继必须遵守该指令；忽略它并暴露发送所有者的身份是一种威胁向量（可通过成员与所有者通信带外发现）。

以频道为发送者的消息的转发绑定前缀使用 `CBChannel` 而非 `CBGroup`，且只包含频道的 entity ID（不含发送者的成员 ID）：

```
channelBinding = smpEncode(CBChannel) <> smpEncode(publicGroupId)
```

### 成员支持工单

Channels 支持**成员支持工单**——订阅者与频道 moderator/所有者之间的私密旁路通道。在支持工单中发送的消息只送达给 moderator 与该工单范围内的订阅者，不送达给所有订阅者。

支持工单范围的消息包含目标成员的 ID。送达管线为支持消息使用单独的作业作用域，只加载范围内的成员与 moderator，而非所有订阅者。

支持工单消息只对发起支持会话的订阅者和频道 moderator 可见。其他订阅者看不到它们。这使订阅者能够报告问题、申诉审核决定或与管理员沟通，而不向其他订阅者暴露身份。
