| 中文 | [EN](/docs/rfcs/2023-09-12-group-member-contacts.md) |

# 群组成员联系人

## 问题

在不创建额外直接连接的情况下，向群组成员发送私信的能力，同时保留现有的独立会话 UX。

## 解决方案

### 协议

与私信相同的聊天协议层变更：

```haskell
data MessageScope = MSGroup | MSDirect

-- ExtMsgContent extended with scope
data ExtMsgContent = ExtMsgContent
  { ...
    scope :: Maybe MessageScope
  }
```

不需要修改 MsgRef —— 不可能把群组消息直接引用到成员联系人。

### 模型

如果成员没有已有联系人（例如旧版的、已合并的，或之前创建的“成员联系人”），UI 中的“发送私信” / “打开直接聊天”按钮会在 contacts 表中创建新的“成员联系人”记录，它使用与群组成员相同的连接。

新 API：

```haskell
APICreateMemberContact GroupId GroupMemberId
```

- 会创建新的联系人记录，并把 contact_id 分配给 group_member 记录
- 应不可合并，以避免同一连接在不同群组中被用作成员
  - 用标志
  - 或在 contacts 表中用 group_member_id
- 成员移除（成员离开或被移除）和删除（群组被删除）应检查相同连接是否存在“成员联系人”，如存在则应保留连接
- 删除联系人也应检查成员是否存在
- 由于 ON DELETE CASCADE 约束，实体的 id 应先置为 null，再删除联系人/成员记录

收到带 MSDirect scope 的群组消息时，如果“成员联系人”不存在则应创建（同上）。

如果成员记录已经分配了普通联系人怎么办？（一个有独立连接、没有 group_member_id 的联系人）如果这些成员之前的合并已完成、而其中一方删除了联系人，或者合并只对其中一方完成，就可能发生这种情况。

- 把作为“成员联系人”收到的聊天条目分配给普通联系人，会把来自不同连接的消息混入同一会话。这在 UI 中几乎无法区分，但会进一步增加理解连接级错误的难度。
- 替换 group_members 记录的 contact_id，会让用户在通过“打开直接聊天”按钮进入聊天时觉得之前的消息丢了，除非这个新聊天中有指示说明存在一个单独的旧联系人（需要联系表上再加一个字段——main_contact_id？）。

收到后续消息时，基于消息 scope 读取连接实体？（给 getConnectionEntity、toConnection 加消息 scope 参数）。把消息 scope 提升到 ExtMsgContent 之上？如果放在 AChatMsgEvent 层——这将只允许 MSG agent 消息，而无法使其成为完整的连接实体。“成员联系人”是否应能接收 XMsgNew 和按共享消息 id 引用之外的其他消息？如果不能，也许不应把它当作连接实体，而应在处理这些消息时临时读取“成员联系人”记录（例如见群组私信的 processGroupScopeMsg）。例如，“成员联系人”是否应可用于邀请加入其他群组？大概不应该——否则在一个群组中建立的连接会在另一个群组中被复用。

我们还可以在聊天列表中区分普通联系人和“成员联系人”——例如同时显示群组和成员头像/图标，或在会话名称中包含群组名。这也帮助用户更清楚地了解哪些联系人是出于什么原因创建的，以及删除它的后果。

TODO：

我们还应仔细检查被移除成员的消息是否在收到时被丢弃——现在他们的连接被删除，实际上他们被移除后不可能再发送；但如果其连接因“成员联系人”目的被保留，他们仍能发送群组消息。
