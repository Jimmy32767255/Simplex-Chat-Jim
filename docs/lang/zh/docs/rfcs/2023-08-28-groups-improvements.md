| 中文 | [EN](/docs/rfcs/2023-08-28-groups-improvements.md) |

# 群组改进

另见：
- [群组联系人管理](/docs/rfcs/2022-10-19-group-contacts-management.md)。
- [不建立直接连接创建群组](/docs/rfcs/2023-08-10-groups-wt-contacts.md)。

## 问题

群组中建立连接不稳定且消耗大量流量。有几个可以优化的改进方向：

- 新加入的成员过早地为每个成员创建直接连接和群组连接。

  有些成员可能永远不会上线，这些流量就完全浪费了。

  与其创建直接连接，我们可以允许在群组内发送私信，并可选地为“经由私信自动建立与成员的直接连接”提供单独的协议。

- 所有者向新成员发送 N 条介绍消息（XGrpMemIntro）。它们本可以被批量发送。

## 可能的解决方案

### 改进的群组握手协议

下面是对群组握手协议的提议变更，以减少流量并提高稳定性。

每个新加入的成员为每个群组创建一个新的临时地址，供被介绍的成员连接。新成员在接受群组邀请时把它发送给所有者。

``` haskell
XGrpAcptAddress :: MemberId -> ConnReqContact -> ChatMsgEvent 'Json
```

所有者分批发送群组介绍，先批量发送较小的消息（没有头像的成员的介绍）。

对于收到的每批 N 条介绍，新成员创建 N 个临时成员标识（MemberCode），并以批量 XGrpMemInv 消息回复所有者，其中包含这些标识。之后新成员用它们验证来自被介绍成员的联系人请求。

MemberCode 与 MemberId 有何区别？——MemberId 为所有群组成员所知，且每个成员在每个群组中是恒定的。MemberCode 只为所有者和被介绍的（现有）成员所知，因此其他成员在请求与新成员建立连接时无法互相冒充。被介绍的成员仍可以把他们的标识 + 新成员地址传给其他成员或群组之外的人，但这与传递现在共享的邀请链接并无区别。

```haskell
newtype MemberCode = MemberCode {unMemberCode :: ByteString}

XGrpMemInvCode :: MemberId -> MemberCode -> ChatMsgEvent 'Json

-- instead of / in addition to batching message could be

type MemberCodes = Map MemberId MemberCode

XGrpMemInvCodes :: MemberCodes -> ChatMsgEvent 'Json
```

所有者在 XGrpMemFwd 消息中包含新成员地址和码（对每个被介绍的成员唯一），而不是邀请链接：

```haskell
XGrpMemFwdCode :: MemberInfo -> ConnReqContact -> MemberCode -> ChatMsgEvent 'Json
```

被介绍的成员用新消息 XGroupMember / XIntroduced（类似 XInfo 或 XContact，见 `processUserContactRequest`）发送联系人请求：

```haskell
XIntroduced :: MemberInfo -> MemberCode -> ChatMsgEvent 'Json
```

新成员验证资料和码后自动接受联系人请求。双方都把产生的连接分配给各自的群组成员记录，而不创建联系人。

（在）所有被介绍的成员都连接之后，新成员删除群组临时地址。可能也可以在过期间隔之后删除。

#### 群组链接

我们可以减少通过群组链接加入群组的步骤：
- 不创建与群组链接所有者的直接连接和联系人，而是把联系人请求产生的连接用作群组连接，并分配给群组成员记录。
- 所有者不发送 XGrpInv 消息，新成员也不等待它，而是新成员在通过群组链接建立连接后以 XGrpAcptAddress 发起。

除自己的资料外，所有者在接受群组链接加入请求时，用新消息把新成员的 MemberId 包含进确认中：

```haskell
XGroupLinkInfo :: Profile -> MemberId -> ChatMsgEvent 'Json
```

新成员最初不知道群组资料，他们用新的占位资料创建占位群组（或者，我们可以至少把群组显示名包含进群组链接）。连接建立后，所有者向新成员发送包含群组资料的 XGrpInfo。这可以与由 XGrpAcptAddress 启动的群组握手并行进行。

若不是两个资料（所有者资料和群组资料）都包含图片时会受到大小限制，群组资料也可以包含进 XGroupLinkInfo。

![Adding member to the group](/docs/rfcs/diagrams/2023-08-28-groups-improvements.svg)

#### 客户端兼容性

我们有[提议的机制](https://github.com/Jimmy32767255/Simplex-Chat-Jim/pull/2886)在客户端之间传达“聊天协议版本”。

只有更新后的客户端才支持发送和处理新的协议消息。

在同一个群组内跨不同成员同时支持两种协议需要复杂的逻辑：

所有者必须发送被介绍成员的版本，新成员根据每个成员的版本提供地址或邀请链接，所有者相应转发。

我们可以改为按群组分配“聊天协议版本”，作为群组资料的一部分与成员共享，并做两阶段发布：成员先可以更新并获得新的处理逻辑，但该逻辑被禁用，直到下一个版本发布。

群组切换到新处理逻辑后，旧客户端将无法在群组中连接。

现有群组应如何切换？
- 由所有者用户操作？
- 由所有者客户端自动决定？
- 若群组有多个所有者——哪些所有者可以/应当决定？
- 在所有/部分现有成员未更新之前禁止？如何请求成员更新？
- 旧客户端将无法处理并保存来自群组资料更新的群组聊天版本。

### 在群组内发送私信

群组消息通过广播发送到所有群组成员连接。作为在群组中创建额外直接连接的替代，我们可以允许通过群组成员连接直接向成员发送消息。UX 是在编写视图中选择发送到群组还是特定成员。

可能的方法是扩展 ExtMsgContent，增加 `direct :: Maybe Bool` 字段，它只对群组消息生效。

聊天条目应存储接收成员的数据库 ID（对发送成员）以及消息是否为私信（对接收成员）的信息。也许可以是单一字段 `direct_member_id`，对接收的消息它与 `group_member_id` 相同。

TODO —— 考虑 `messages` 表中应分配 `connection_id`、`group_id` 还是两者都分配。
