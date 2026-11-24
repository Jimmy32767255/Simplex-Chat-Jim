| 中文 | [EN](/docs/rfcs/2024-04-01-super-peers-2.md) |

# 大型公开群组 / 频道

本文描述[基于超级节点的群组](/docs/rfcs/2024-03-14-super-peers.md) MVP 的具体设计元素。

## 超级节点成员

超级节点成员有两种可能的设计方法：

1. 单独的非参与成员：只能被添加为超级节点，在群组中没有自己的角色，不能发送自己的消息或管理群组。

2. 超级节点作为任何成员的功能，与其角色无关。

虽然方法 1 更简单，但它有缺点：
- 现有群组的迁移更复杂——例如，目录服务不能在保持群组管理员（或审核员，如果我们新增该角色）身份的同时成为超级节点。
- 客户端可用性降低——用户可能有网络连接好、算力充足的桌面客户端，足以有效托管多个中等规模的群组，即便使用 SQLite 数据库。
- 这使超级节点更像服务器：既不能用作客户端，又要求更高的并发，从而加剧中心化。

因此方法 2 看起来更有吸引力：超级节点必须在群组中有某个角色，而无法发送消息的超级节点将拥有观察者角色。

顺带一提，这也意味着最好把审核消息的权限看作一项单独的特权，而不是介于成员和管理员之间的某个角色：管理员和所有者默认对其角色以下的成员消息拥有该特权，而总体上它是成员配置中的一个独立设置，允许审核到某个角色的消息。这种方法也有助于自动审核：审核员可以获准审核管理员的消息，但不能移除成员。

提议的协议修改：

```haskell
-- this type is used in XGrpMemNew, XGrpMemIntro and XGrpMemFwd for member introductions
data MemberInfo = MemberInfo
  { memberId :: MemberId,
    memberRole :: GroupMemberRole,
    rank :: Maybe Word8, -- new field, 0 for usual members, 1 for super-peers, allows to build additional distribution hierarhies if needed.
    perms :: Maybe MemberPermissions, -- new field
    v :: Maybe ChatVersionRange,
    profile :: Profile
  }

-- this type is used in XGrpInv (in GroupInvitation) and XGrpLinkInv (in GroupLinkInvitation)
-- to invite members to the group
data MemberIdRole = MemberIdRole
  { memberId :: MemberId,
    memberRole :: GroupMemberRole,
    rank :: Maybe Word8, -- new field
    perms :: Maybe MemberPermissions -- new field
  }

-- new type
data MemberPermissions = MemberPermissions
  { moderate :: MemberPermissionTarget -- could be extended to array in the future
  }

-- new type
data MemberPermissionTarget = MemberPermissionTarget
  { maxRole :: Maybe GroupMemberRole -- if absent, can moderate all messages
  }
```

为了向后兼容，`admin` 角色隐含 `{moderate: {maxRole: admin}}` 权限，`owner` 隐含 `{moderate: {maxRole: owner}}`，后者大概可以用 `{moderate: {maxRole: observer}}` 覆盖。

同时提议在解析器中把 `memberId` 和 `memberRole` 迁移为 `id` 和 `role`（以前向/后向兼容的方式），序列化器不变。

## 群组路由模式

无论群组中是否有超级节点，群组本身都要在某个时间点通过群组资料更新切换到超级节点路由。

```haskell
data GroupProfile = GroupProfile
  { displayName :: GroupName,
    fullName :: Text,
    description :: Maybe Text,
    image :: Maybe ImageData,
    groupPreferences :: Maybe GroupPreferences,
    rank :: Maybe Int, -- new field, 0 for flat groups, 1 for groups with super peers
    redundancy :: Maybe GroupRedundancy, -- new field, only used when rank > 0
    consensus :: Maybe GroupConsensus -- new field, see below in 
  }

-- each field defines an average number of super-peers that will deliver messages (events) related to a specific scope,
-- by default all super peers will deliver the events in that scope.
data GroupRedundancy = GroupRedundancy
  { messages :: Maybe Double, -- messages and message changes, including reactions and comments
    members :: Maybe Double, -- member additions and permission changes
    group :: Maybe Double -- group profile and other changes
  }
```

## 关于消息或其他事件投递的决策

在 rank 0 的群组（当前群组）中，所有成员都力求与其他所有成员建立连接，因此难以扩展。添加成员的管理员临时承担转发消息的角色，但只在成员连接完成之前。

在 rank 1 的群组中，超级节点连接所有成员，但每条消息或事件可以由部分而非全部超级节点投递，以避免流量大幅增加。例如，在 2 个超级节点的群组中，理想情况下每条消息平均投递 1.33 (4/3) 次；对 3 个超级节点的群组则可以是 2 次或 1.667 (5/3) 次。

某个超级节点是否应投递某条消息，取决于这些因素：
- 确定性（见下文）消息哈希 `h`。
- 接收成员 ID `r`。
- 超级节点成员 ID `s`。
- 目标消息冗余度 `d`（期望投递该消息的超级节点数量）。
- 连接到成员 `r` 的超级节点数量（且决策超级节点已知其已连接），`n`。
- 当前超级节点在已排序的已知超级节点 ID 数组中的 0 起始索引 `i`。这不需要对所有节点 ID 排序，只需统计有多少节点的 ID 更小或更大。

这里的假设是成员 ID 在群组内唯一，且消息哈希也唯一。而且使用消息哈希而非发送成员 ID，是为了确保对同一发送/接收对做出不同的决策，让接收者能够识别完整性违规（例如某些超级节点决定修改消息或不投递）。

为简单起见，所有参数都从各自的二进制范围归一化到 0..1。

决定某条消息是否应由给定超级节点投递的算法：

```
if (d >= n || n == 1) deliver;
else
  prob = d/n ; delivery probability based on target delivery redundancy
  point = (h + r)/2 ; as member ID and message hash are uniformly random in 0..1 range, `point` will also be uniformly random in 0..1 range
  start = (1 - prob) * i / (n - 1) ; `start` for the peer with `i == 0` will be `0` and with `i == n - 1` will be `1 - prob`
  end = start + prob ; `end` for peer 0 will be `prob` and for peer `n - 1` will be 1
  ; for all peers the range `start..end` will have width `prob`
  if (point >= start && point < end) deliver
  else skip;
```

可以证明该算法能产生目标平均投递冗余度。

它还要求所有超级节点相互告知：
- 与其他成员建立或失去连接（例如收到 AUTH 时）。
- 提前告知它们决定停止充当超级节点。
- 很可能在超级节点之间的通信中使用投递回执，在 RCVD 信息中包含消息哈希。

## 行政变更的授权

由于成员不再直接向其他成员发送消息，除了管理员初始 MITM 的风险（现在由多个超级节点缓解）之外，还存在超级节点在后期被攻破的风险。对行政变更（成员级或群组级变更），我们有这些选项：

1. 让所有成员推迟这些变更，直到它们由足够数量的超级节点传达（这需要在群组级别配置共识）。
2. 让管理员和所有者在成员介绍期间，用其资料中包含的公钥对行政变更签名。

方法 1 的缺点是行政操作会被延迟，且必须在消息被其他超级节点确认时执行，而不是消息送达时执行。这与某些变更所需的成员共识是分开且额外的（见下文）。这也意味着只有一个超级节点的群组没有对抗超级节点被攻破的防御机制；只有两个超级节点的群组要么同样没有（所需共识级别为 1 时），要么要求两个超级节点都可用，否则不执行任何行政操作。

方法 2 的缺点是无法抵赖（lack of repudiation）——事实上，诸如角色变更、成员增删和群组变更之类的行政变更具有不可抵赖性。

总体而言，虽然已发送消息的可抵赖性看起来很重要，但对行政变更来说它显得次要得多；在依赖 Merkle DAG 保证消息历史完整性的同时，对成员和群组变更签名，看起来是最佳折衷。

为支持该功能，`admin` 和 `owner` 成员必须把公钥加入其资料，并把资料更新传达给所有成员（在群组切换到超级节点之前或之后，但之前大概更好）。

折衷之处在于审核，其权衡更微妙。实际上，消息是完全移除还是标记为移除，是群组策略的决定：可以基于“保留内容更重要”还是“无痕移除不良内容更重要”来定。另外，超级节点反正很可能被赋予自动审核能力，为审核事件保留可否认性、并依赖 Merkle DAG 识别完整性违规，似乎比给审核消息签名更好。虽然是否要求对审核事件签名也可以成为群组策略的一部分。

成员资料的变更将是：

```haskell
data Profile = Profile
  { displayName :: ContactName,
    fullName :: Text,
    image :: Maybe ImageData,
    contactLink :: Maybe ConnReqContact,
    preferences :: Maybe Preferences,
    authKey :: Maybe AuthKey -- new field
  }

-- this is rather ad hoc and tries to allow two things:
-- - verify that the member has the private key.
-- - allow key rotations on profile changes, without signing the whole profile change.
-- A better option could be to use certificates, although they are much large in size,
-- and also to simply sign profile changes that include key change (then prevKeySignature won't be needed)
data AuthKey = AuthKey
  { key :: PublicKeyEd25519,
    signature :: SignatureEd25519, -- signature of the key itself
    prevKeySignature :: Maybe SignatureEd25519
  }
```

## 成员的角色、级别与审核权限变更，以及群组资料变更

当前权限变更方式（由单个成员做决定）有两个问题：
- 角色被变更的成员可能不同意。例如，成员可能不愿在某些群组担任所有者或管理员角色。更进一步，成员可能无法执行超级节点功能（级别为 1）。
- 其他所有者或管理员可能不同意该变更，或者它是误操作造成的。

迁移到超级节点后，问题更复杂：超级节点将转发这些消息，它们可能被攻破，从而扰乱群组运行——这个风险现在就存在于充当管理员的群组目录上，一旦它被攻破，就可以把所有成员移出群组。

这个问题的一部分已在上一点中通过要求对行政变更签名解决。

另一部分是成员对授予其额外权限的变更表示同意，以及要求群组所有者与管理员之间就任何权限变更达成共识。

提议/接受/批准流程的设计有 2 个选项：
1. 为每个阶段、以及每种要补充现有消息的变更类型，引入额外的协议消息。
2. 以正交方式管理这些阶段，在协议的顶层添加这些阶段。

选项 2 可能使协议更简洁，因为它把审批从事件中分离出来，还能以标准化方式包含授权。这也很好地契合把消息包含在内的 `XGrpMsgForward` 事件，因此所有授权都会被转发。

```haskell
-- fields are the number of member approvals required for actions with that role.
-- As target member acceptance is required only for privilege increases it won't be among approvals required for consensus.
-- For example, for group with consensus = {admin: 3, owners: 2}, a new member can be made admin with the decision of 3 other admins or with the decision of single owner (as owner role is higher), or the group can be removed, a new admin is added or group consensus changed with the decision of 2 admins.
-- Owners leaving without changing the consensus can result in consensus becoming unreachable - this is not different from losing a single member, and it only prevents accidental or malicious destructive actions, but does not prevent losing access.
data GroupConsensus = GroupConsensus
  { admin :: Maybe Word16, -- possibly, this field is not needed
    owner :: Maybe Word16 -- 1 by default
  }

-- alternatively, the type could be more flexible than that, but it can be extended if needed.

data ChatMessage e = ChatMessage
  { chatVRange :: VersionRangeChat,
    msgId :: Maybe SharedMsgId,
    chatMsgEvent :: ChatMsgEvent e,
    stage :: Maybe MessageStage, -- new field, Nothing for broadcasted messages
    bcast :: Maybe MessageBroadcast, -- new field instructing super-peers how to broadcast the message
    auth :: Maybe (Either MemberApproval [MemberApproval]) -- approvals for broadcasted messages from members, Either won't be in encoding
  }

data MessageStage = MSProposed | MSApproved

-- possibly, this could include approval stage but it is implied by the context, message needs to be approved by:
-- - the sender with the sufficient permissions
-- - the target of the change when privileges are granted
-- - other admins or owners as required by `consensus` property in group profile.
data MemberApproval = MemberApproval
  { memberId :: MemberId, -- can be encoded as id?
    auth :: SignatureEd25519
  }

data MessageBroadcast = MessageBroadcast
  { from :: Maybe MessageFrom, -- MFSender by default
    auth :: Maybe Bool, -- whether to keep auth if present, True by default, False means to validate and remove auth
    schedule :: Maybe MessageSchedule
  }

data MessageFrom = MFSender | MFApprovers

data MessageSchedule = MessageSchedule
  { deliverAt :: Maybe UTCTime, -- when received by super-peer by default
    minDelay :: Maybe Int, -- seconds, added to start, 0 by default
    maxDelay :: Maybe Int -- seconds, added to start, 0 by default
  }

-- e.g., to deliver at least 2 hours after received by super-peer, the MessageSchedule would be {minDelay :: 7200}
-- or, to deliver all messages 20-40 seconds after it is received, to complicate traffic correlation it would be {minDelay: 20, maxDelay: 40}
-- or, to deliver at a scheduled time {deliverAt: "2024-04-01T00:00:00Z"}
```

签名的计算对象是确定性的消息哈希，不含 `auth` 属性。该结构还允许要求超级节点转发一条消息，使其显示为来自多个所有者或管理员，而不暴露消息的真正发起者，只要存在必要的审批。

这需要扩展 `XGrpMsgForward` 以支持 MemberId 数组，并允许 UI 显示消息的多个发送者：

```haskell
  | XGrpMsgForward :: [MemberId] -> ChatMessage 'Json -> UTCTime -> ChatMsgEvent 'Json
```

由多个所有者发送的消息可以避免对消息发起者的定向攻击——发起者只为其他参与发送的成员所知，而其他成员不知情，为某些变更和/或公告创造了共同责任。

## 选择 MVP 范围

有了这些改进想法，挑战在于选出能在最短时间内交付的有价值 MVP。

从 UX 角度看，最欠缺的部分是：

- 通过超级节点广播消息，包括：
  - 接受和批准角色变更的协议是必要的，因为不应可能单方面把某个成员任命为超级节点。
  - 计算确定性消息哈希和签名（只有资料中带有密钥的成员才能成为超级节点）。
  - 超级节点之间互通与成员的连接状态的协议，尚待确定。
  - 决定是否投递消息的算法。
- 等同于 Telegram 频道的功能——成员只能发评论和表情回应、不能发消息的群组。协议扩展尚待确定。

可选地，我们还可以包含：
- Merkle 树完整性校验。
- 所有者/管理员共识。
- 来自多个成员的消息（不必是所有者，可以是任何成员，无论是否需要共识）。
- 延迟消息。

以上可选项都不是上线所必需的。
