| 中文 | [EN](/docs/rfcs/2023-09-25-groups-integrity.md) |

# 群组完整性

## 问题

- 群组状态不一致：
  - 群组资料，包括群组级偏好，
  - 成员列表及其角色。
- 群组消息缺乏完整性——群组成员可以向不同成员发送不同的消息。

群组一致性的缺失导致群组“联邦化”：成员列表和不同成员可见的内容出现分叉，从而引起用户沮丧和信任缺失。

群组设计的改进应提供：

- 一致的群组状态。
- 群组消息完整性：
  - 应识别完整性违规（向不同成员发送不同消息）并向用户展示，
  - 应请求缺失的消息以填补空缺。

## 设计思路与问题

### 群组消息完整性

消息容器包含成员的消息 ID（有序？），以及父消息的 ID 与哈希列表。

```haskell
data MsgParentId = MsgParentId
  { memberId :: MemberId,
    msgId :: Int64, -- sequential message ID for parent message (among memberId member messages)
    msgHash :: ByteString
  }

data MsgIds = MsgIds
  { msgId :: Int64, -- sequential message ID for member's message
    parentIds :: [MsgParentId]
  }
```

问题：
  - MsgIds 应在哪个协议层级，哪些消息应纳入完整性图（integrity graph）？
    - 放在 AppMessage 层可以覆盖所有协议消息。但某些协议消息对每个成员发送的内容不同（XGrpMemIntro、XGrpMemFwd、probe 消息），哈希会不同。而且它们包含邀请链接等敏感数据，本来就不应被转发。
    - 如果 MsgIds 在 MsgContainer 层，只有 XMsgNew 会有。这就排除了其他内容消息，如更新、删除等。
    - 把它包含进特定的“内容”聊天事件——XMsgNew、XMsgFileCancel（未使用）、XMsgUpdate、XMsgDel、XMsgReact、XFile（已不再使用但从未正式废弃）、XFileCancel。
    - 某个新的协议层容器，统一以上事件？
  - msgId 应是顺序整数吗？（它会泄露成员在群组中此前活动的元数据）能否用 SharedMsgId 代替？
  - 视父消息数量而定，parentIds 可能任意长，塞不进 16KB 块，对包含头像的消息尤其如此。

收到带未知父标识的消息时，客户端应通过发送 XGrpRequestSkipped 向发送者请求缺失的消息，其中包括每个缺失父消息的最后可见消息引用。收到 XGrpRequestSkipped 时，成员应使用 XGrpRequested 转发被请求的消息，直到最后可见的父消息。

```haskell
-- include received parentId?
XGrpRequestSkipped :: [MsgParentId] -> ChatMsgEvent 'Json

data MsgRequestedParent = MsgRequested
  { parentId :: MsgParentId,
    msg :: MsgContainer -- content TBD based on scope of messages included into integrity graph. Full event?
  }

XGrpRequested :: MsgRequestedParent -> ChatMsgEvent 'Json
```

问题：
  - 视缺失父消息的数量而定，XGrpRequestSkipped 可能塞不进 16KB 块。
  - 对给定成员可能有多条被跳过的消息，是否应从最旧（紧接请求成员已知的那条）到最新依次发送？
  - 即使原始 MsgContainer / 聊天事件能塞进 16KB 块，XGrpRequested 也可能塞不下。另一方面，多条 XGrpRequested 可以批量发送。
  - 恶意群组成员可以随意请求（随时或作为对新消息的响应）任意数量的被跳过消息——通过发送过去的 parentIds——触发接收成员发送大量流量。协议中已有一些自动响应事件，但更难滥用：XGrpMemFwd——需要与其他成员合作，或建立连接；回执——可以关闭；probe——要求成员拥有匹配的联系人且在群组中非隐身。接收 XGrpRequestSkipped 的成员是否应通过限制被请求消息的数量来防范此类滥用？在时间上限制来自特定成员的请求数量？
  - 成员请求被跳过的消息时，发送者可能已离线。请求者是否应把 XGrpRequestSkipped 发给其他成员？
    - 与发给发送者的请求一起，还是过一段时间后？
    - 发给哪些成员？——一部分管理员？所有管理员？
  - 收到 XGrpRequestSkipped 的成员可能没有被请求的消息，例如：
    - 请求的是更旧的父 id，而成员自己从未收到它（当时不在群组中，或在该消息处有空缺），或者成员在自己发送消息的父与被请求的父之间有空缺。
    - 成员删除了父消息，例如通过周期性清理，或删除特定消息。
    - 在群组中时不完全删除群组消息记录？而是只覆写内容？

消息完整性针对收到的消息计算，收到被请求的父消息时可以更新。

```haskell
data GroupMsgIntegrity
  = GMIOk
  | GMISkippedParents {skippedParents :: [MsgParentId]}
  | GMIBadParentHash {knownParent :: MsgParentId, badParent :: MsgParentId} -- list?
```

```sql
CREATE TABLE message_integrity_records( -- message_hashes? group_messages?
  message_integrity_record_id INTEGER PRIMARY KEY,
  message_id INTEGER NOT NULL REFERENCES messages ON DELETE CASCADE, -- SET NULL?
  group_id INTEGER NOT NULL REFERENCES groups ON DELETE CASCADE,
  group_member_id INTEGER NOT NULL REFERENCES group_members ON DELETE CASCADE,
  member_id BLOB NOT NULL,
  member_msg_id INTEGER NOT NULL, -- shared_msg_id?
  msg_hash BLOB NOT NULL,
  msg_integrity TEXT NOT NULL, -- computed for received messages, for sent always Ok?
  created_at TEXT NOT NULL DEFAULT(datetime('now')),
  updated_at TEXT NOT NULL DEFAULT(datetime('now'))
);

-- many to many table for message_integrity_records table
-- (parent can have multiple children, child can have multiple parents)
-- parent can be null if it wasn't received
CREATE TABLE message_parents(
  message_parent_id INTEGER PRIMARY KEY,
  message_integrity_record_id INTEGER NOT NULL REFERENCES message_integrity_record_id ON DELETE CASCADE,
  message_parent_integrity_record_id INTEGER REFERENCES message_integrity_record_id ON DELETE CASCADE,
  msg_parent_member_id BLOB NOT NULL,
  msg_parent_member_msg_id INTEGER NOT NULL,
  msg_hash BLOB NOT NULL,
  created_at TEXT NOT NULL DEFAULT(datetime('now')),
  updated_at TEXT NOT NULL DEFAULT(datetime('now'))
);
```

消息完整性错误应如何在 UI 中显示？
  - 显示“父消息被跳过”的错误会因投递延迟而让 UI 混乱。也许它们不应显示。
  - 完整性违规（哈希不匹配）应在相应的聊天条目上显示。
    - 如果完整性在所有聊天事件的 AppMessage 层——并非所有消息都有对应聊天条目，是否创建内部聊天条目？
    - 如果在内容消息层，更新等可能在消息历史中很靠上，删除可能完全不可见（完全删除）。
    - 加载聊天条目时如何通过聊天条目取得消息引用？完整性违规可能出现在与聊天条目的 created_by_msg_id 不同的消息上。是否为每个聊天条目通过 chat_item_messages 加载所有消息的完整性？
  - 如果完整性错误只在违规时显示，恶意成员为了绕过它并向不同群组成员发送不同消息，能否指定未知（远在未来或过去）的消息 id，而不是不正确的？此时发送者不会以被跳过的父消息回应（其他成员也不能）——如何区分这种情况和要在 UI 中忽略的“父消息被跳过”错误？
  - 是否应禁止在成员协议版本支持时不发送 MsgIds（以规避消息完整性检查）？是否应完全禁止，并把启用完整性的群组分开？在 UI 中如何区分未带完整性字段的消息与带被跳过父消息的消息？
  - 不在 UI 中显示“父消息被跳过”的完整性错误，会让用户以为完整性得到保障，而完整性违规可能稍后才暴露。如果对话是时间敏感的，成员可能在没有破坏对话完整性的假设下对消息作出反应，而违规稍后才被发现。“最终一致”的完整性未必比没有完整性更好，甚至可能更糟，因为它会让人对对话完整性产生错误假设。目标可以缩小为只恢复缺失的消息（空缺），而不计算完整性。

### 一致的群组状态

TODO
