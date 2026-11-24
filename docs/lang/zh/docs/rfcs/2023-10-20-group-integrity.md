| 中文 | [EN](/docs/rfcs/2023-10-20-group-integrity.md) |

# 群组完整性

三层 DAG：

Owner（所有者）
  - 群组资料与权限、管理员邀请与移除
  - 出现空缺时，在应用事件前投票

Admin（管理员）
  - 成员邀请与移除
  - 禁止添加和移除管理员
  - 出现空缺时，破坏性最大者胜出
  - 链接到 owner dag

Messages（消息）
  - 出现空缺时，按本地图展示历史，owner 或 admin dag 变更时修正
  - 同时链接 admin 与 owner dag

```haskell
-- protocol
data MsgParent = MsgParent
  { memberId :: MemberId,
    memberName :: String,         -- recipient can use to display message if they don't have member introduced;
                                  -- optional?
    sharedMsgId :: SharedMsgId,
    msgHash :: ByteString,
    msgBody :: String?            -- recipient can use to display message in case parent wasn't yet received;
                                  -- sender can pack as many parents as fits into block
    stored :: Bool                -- whether sender has message stored, and it can be requested
  }

data MsgIds = MsgIds              -- include into chat event
  { sharedMsgId :: SharedMsgId,
    ownerDAGMsgId :: SharedMsgId, -- list of parents?
    adminDAGMsgId :: SharedMsgId,
    parents :: [MsgParent]
  }

-- model
data OwnerDAGEventParent
  = ODEPKnown {eventId :: ?}      -- DB id? sharedMsgId?
  | ODEPUnknown {eventId :: ?}

data OwnerDAGEvent = DAGEvent
  { eventId :: ?,
    parents :: [OwnerDAGEventParent]
  }

data AdminDAGEventParent
  = ADEPKnown {eventId :: ?}
  | ADEPUnknown {eventId :: ?}

data AdminDAGEvent = DAGEvent
  { eventId :: ?,
    ownerDAGEventId :: ?,         -- [OwnerDAGEventParent] - parentIds? ?
    parents :: [AdminDAGEventParent]
  }

data MessagesDAGEventParent
  = MDEPKnown {eventId :: ?}
  | MDEPUnknown {eventId :: ?}

data MessagesDAGEvent = DAGEvent
  { eventId :: ?,
    ownerDAGEventId :: ?,         -- [OwnerDAGEventParent] - parentIds? ?
    adminDAGEventId :: ?,         -- [AdminDAGEventParent] - parentIds? ?
    parents :: [MessagesDAGEventParent]
  }
```

如何从破坏性消息中恢复？
即使所有消息父节点都已知，消息的破坏性逻辑也应在其他成员引用它之后再应用。

如何应对成员恶意引用不存在的父节点？
例如，这可能导致某个所有者阻止群组更新。

```
-- should dag be maintained in memory? older events to be removed
-- read on event?
-- how long into past to get dag?

ClassifiedEvent = OwnerEvent | AdminEvent | MsgEvent

def processEvent(e: Event) =
  classifiedEvent <- classifyEvent(e)
  case classifiedEvent of
    OwnerEvent oe -> processOwnerEvent(oe)
    AdminEvent ae -> processAdminEvent(ae)
    MsgEvent me -> processMsgEvent(me)

def classifyEvent(e: Event) -> ClassifiedEvent? =
  case e of
    XMsgNew         -> MsgEvent
    XMsgFileDescr   -> Nothing       -- different per member
    XMsgFileCancel  -> MsgEvent
    XMsgUpdate      -> MsgEvent
    XMsgDel         -> MsgEvent
    XMsgReact       -> MsgEvent
    XFile           -> MsgEvent
    XFileCancel     -> MsgEvent
    XFileAcptInv    -> Nothing       -- different per member
    XGrpMemNew      -> OwnerEvent    -- sent by owner, new member is admin or owner
                       or AdminEvent -- sent by admin (or by owner and new member role is less than admin?)
                       -- problem: if member role changes, members can add event to different dags
                       -- what should define member role?
    XGrpMemIntro    -> Nothing       -- received only by invitee
    XGrpMemInv      -> Nothing       -- received only by host
    XGrpMemFwd      -> Nothing       -- different per member; not received by invitee
    XGrpMemRole     -> OwnerEvent    -- sent by owner about owner or admin
                       or AdminEvent -- sent by admin (or by owner about member with role less than admin?)
    XGrpMemDel      -> OwnerEvent    -- sent by owner about owner or admin
                       or AdminEvent -- sent by admin (or by owner about member with role less than admin?)
    XGrpLeave       -> MsgEvent
    XGrpDel         -> OwnerEvent
    XGrpInfo        -> OwnerEvent
    XGrpDirectInv   -> Nothing       -- received by single member
    XInfoProbe      -> Nothing       -- per member
    XInfoProbeCheck -> Nothing       -- per member
    XInfoProbeOk    -> Nothing       -- per member
    BFileChunk      -> Nothing       -- could be MsgEvent?
    _               -> Nothing       -- not supported in groups

-- # owner events

def processOwnerEvent(oe: OwnerEvent) =
  process every owner event after owners reach consensus

// def processOwnerEvent(oe: OwnerEvent) =
//   addOwnerDagEvent(oe)
//   applyOwnerDagEvent(oe)
// 
// def addOwnerDagEvent(oe: OwnerEvent) =
//   if (any parent of oe not in dag):
//     buffer until all parents are in ownerDag
//   else
//     add oe to ownerDag
// 
// def applyOwnerDagEvent(oe: OwnerEvent) =
//   case oe of
//     -- process XGrpMemNew, XGrpMemRole, XGrpMemDel same as for admin dag (see below), or should vote for all events?
//     XGrpMemNew -> ...
//     XGrpMemRole -> ...
//     XGrpMemDel -> ...
//     -- how to vote - to depend on action (group - manual, update - automatic?);
//     -- wait for voting always, or if event has unknown parents? (gaps in dag)
//     -- how to treat delayed integrity violation - owner sending message to select members
//     XGrpDel ->
//       -- create "pending group deletion", wait for confirmation from majority of owners?
//       -- new protocol requiring user action from other owners?
//     XGrpInfo ->
//       -- create "unconfirmed group profile update", remember prev group profile
//       -- remove from "unconfirmed group profile update" when this event is in dag and not a leaf?
//       -- if another group profile update event is received, revert "unconfirmed" event, don't apply new
//       -- so if more than one update is received while dag is not merged to single vertice, all updates are not applied
//       --   - this would likely lock out owners from any future updates
//       --   - merge to new starting point after some time passes?
//       --   - mark parents that are never received and so always block graph merging as special type?

-- # admin events

def processAdminEvent(ae: AdminEvent) =
  lookup in owner dag - does member still have permission?
  addAdminDagEvent(ae)
  applyAdminDagEvent(ae)

def addAdminDagEvent(ae: AdminEvent) =
  if (any parent of ae not in dag):
    buffer until all parents are in adminDag
  else
    add ae to adminDag

def applyAdminDagEvent(ae: AdminEvent) =
  case ae of
    XGrpMemNew ->
      -- handles case where messages from 2 admins about member addition and deletion arrive out of order
      if member is not in "unconfirmed member deletions":
        add member
    XGrpMemRole ->
      add role change to "unconfirmed role change"
      -- remove from "unconfirmed role change" when this event is in dag and not a leaf?
      if another role change already in "unconfirmed role change":
        if new role is less than role in "unconfirmed role change":
          change role -- role change applies in direction of lower role
    XGrpMemDel ->
      add member to "unconfirmed member deletions"
      -- remove from "unconfirmed member deletions" when this event is in dag and not a leaf?
      if member found by memberId:
        delete member

-- ^ problem: if later admin event turns out to fail integrity check, how to revert it?
-- member deletion: don't apply until in graph and not a leaf
-- role change: remember previous role and revert
-- member addition: delete member

-- # message events

def processMsgEvent(me: MsgEvent) =
  lookup points in owner and admin dag?
  - does member have permission to send event? (role changed/removed)
  addMsgDagEvent(me)
  applyMsgEvent(me)

def addMsgDagEvent(me: MsgEvent) =
  for me.parents not in msgDag:
    add MDEPUnknown parent to msgDag
  add me to msgDag

def applyMsgEvent(me: MsgEvent) =
  case me of
    XMsgNew         -> message to view
                       -- start process waiting for missing parents; if parents are not received:
                       --   can be shown as integrity violation if parents are not received
                       -- can be shown as integrity violation if other members don't refer it?
    XMsgFileCancel  -> cancel file immediately
                       -- wait for missing parents / referrals similarly to XMsgNew
                       -- restart file reception on integrity violation?
    XMsgUpdate      -> update to view -- same as XMsgNew
    XMsgDel         -> mark deleted, don't apply full delete until parents/referrals are received?
    XMsgReact       -> to view -- same as XMsgNew
    XFile           -> -- deprecate?
    XFileCancel     -> cancel -- same as XMsgFileCancel
    XGrpLeave       -> mark member as left, don't delete member connection immediately
                       -- member may try to maliciously remove connections selectively
                       -- wait for integrity check
```

# 管理员区块链

假设把 admin DAG 替换为区块链，并配合冲突解决协议以保证成员变更的一致性。采用 Simplex（不要与 SimpleX chat 混淆）协议（https://simplex.blog/）。要达成 BFT 共识并取得进展，需要对区块提案获得 2n/3 票，并假设 `f < n/3`，其中 f 是恶意行为者的数量。在由移动设备运营的去中心化群组这种高度异步的环境中，取得进展看起来不太可能或非常缓慢。“管理员参与”应当被托管吗？
