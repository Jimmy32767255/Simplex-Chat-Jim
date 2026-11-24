| 中文 | [EN](/docs/rfcs/2026-10-10-invite-member-via-group.md) |

# 把群组成员邀请到其他群组

## 问题

群组 admin 目前只能把联系人邀请进群组。要把群组 A 的成员邀请到群组 B，admin 需先与该成员建立联系人关系：

1. 创建成员联系人（`APICreateMemberContact`）。
2. 在群组 A 中发送联系人邀请（`x.grp.direct.inv`）。
3. 等待联系人连接建立。
4. 把该联系人邀请到群组 B（`APIAddMember`，`x.grp.inv`）。

只有在群组 A 允许私信时，步骤 1-3 才可行，且每名被邀请成员都会创建一个直接会话。

## 设计

同时是群组 A 和群组 B 的 admin，把群组 A 的成员邀请到群组 B。邀请以 `x.grp.inv` 通过与该成员在群组 A 中的连接发送。只有被邀请成员收到邀请。被邀请成员在群组 A 中看到邀请，并以与收到联系人邀请相同的方式加入群组 B。

### 协议

`x.grp.inv` 在群组成员连接上也被接受（此前只接受于联系人连接）。

```
event           x.grp.inv
params          groupInvitation, unchanged
connection      connection with the invited member in group A
forwarding      excluded
group history   excluded
```

发送者要求：

```
group A preferences     direct messages allowed for the user's role
role in group A         author or above
role in group B         admin or owner, and not lower than the invited role
group A                 group, not channel, different from group B
group B                 group, not channel
membership in A         main profile
membership in B         main profile
invited member          current member with an active connection
invited member version  22 or later
```

接收客户端在以下情况下忽略邀请：

```
group A                 channel
group B                 channel
group A preferences     direct messages not allowed for the sender's role
sender                  blocked
fromMember role         below admin, or below the invited role
fromMember id           equal to the invited member id
```

### 发送

新增命令，置于 `APIAddMember` 旁：

```haskell
APIAddMemberViaGroup
  { groupId :: GroupId,
    viaGroupId :: GroupId,
    groupMemberId :: GroupMemberId,
    memberRole :: GroupMemberRole
  }
```

```
groupId         group B
viaGroupId      group A
groupMemberId   member of group A
memberRole      role in group B
```

语法：`/_add #<groupId> #<viaGroupId> <groupMemberId> <memberRole>`

对不在群组 A 中的成员，返回 `SEGroupMemberNotFound`。

新增响应，置于 `CRSentGroupInvitation` 旁：

```haskell
CRSentGroupInvitationViaGroup
  { user :: User,
    groupInfo :: GroupInfo,
    member :: GroupMember,
    viaGroupInfo :: GroupInfo,
    viaMember :: GroupMember
  }
```

```
groupInfo       group B
member          record of the invited member in group B
viaGroupInfo    group A
viaMember       member of group A
```

在群组 B 中，被邀请成员的记录与群组 A 的该成员关联。成员加入前，重复执行该命令会重发同一邀请。成员加入后，返回 `CEGroupDuplicateMember`。成员离开、被移除或被拒绝后，会发送新的邀请。

发出的邀请以 `CISndGroupInvitation` 保存于群组 A，仅发送者可见。该成员在群组 A 中的名字存储在 item（`CIGroupInvitation.localDisplayName`）中，如同直接会话中的联系人名。

### 接收

新增事件，置于 `CEvtReceivedGroupInvitation` 旁：

```haskell
CEvtReceivedGroupInvitationViaGroup
  { user :: User,
    groupInfo :: GroupInfo,
    viaGroupInfo :: GroupInfo,
    viaMember :: GroupMember,
    fromMemberRole :: GroupMemberRole,
    memberRole :: GroupMemberRole
  }
```

```
groupInfo        group B
viaGroupInfo     group A
viaMember        sender, member of group A
fromMemberRole   sender role in group B
memberRole       invited role in group B
```

```
group B      created with status "invited", or found by the invitation link
chat item    CIRcvGroupInvitation in group A, main scope, from the sender
```

启用群组邀请自动接受时，客户端加入群组 B，并以"accepted"状态保存该 item。

若在群组 A 中以隐身身份加入，群组 B 中也使用同一隐身资料。

在群组 B 中，为发送者和被邀请成员保存群组 A 资料的副本。绑定到群组 A 的徽章证明（badge proofs）从副本中移除。这些副本随后被连接握手（`x.grp.acpt`、`x.grp.mem.info`）中发送的资料替换。

### 加入

被邀请成员通过 `APIJoinGroup` 或点按群组 A 中的邀请加入群组 B。

邀请 item 的状态：

```
pending    received
accepted   joined
rejected   group B deleted before joining
```

群组 A 开启阅后即焚（disappearing messages）时，item 在状态变化后消失，与直接会话一致。

与 host 的连接从邀请链接创建，独立于邀请者的连接。因此即使邀请者联系人在加入前被删除，邀请也会以同样方式被接受。在此变更之前，加入会以 `SEContactNotFoundByMemberId` 失败。

### 客户端

```
group A      existing group invitation card ("Tap to join"), with a label
chat list    group B, added on CEvtReceivedGroupInvitationViaGroup
sending      API only
```

标签（仅在群组聊天的群组邀请卡片上）：

```
received card   For you only
sent card       For <name> only     name of the member in group A
```

### Bots API

```
APIAddMemberViaGroup                  new command
CRSentGroupInvitationViaGroup         new response
CEvtReceivedGroupInvitationViaGroup   new event
```

`APIAddMember`、`CRSentGroupInvitation`、`CEvtReceivedGroupInvitation`：不变。

### 版本

```
chat version    22
```

版本 22 与 owner 签署的中继邀请共用，统一在常量 `groupInvVersion` 中。版本 22 未出现在任何发布中：v7.1.0-beta.6 使用版本 21。

## 范围之外

- 经群组邀请的成员在加入前的角色变更。
- 已接受邀请上的"Open"操作。
- 对群组 A 中待批准成员的邀请。
- 发送邀请的用户界面。
