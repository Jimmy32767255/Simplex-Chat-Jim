| 中文 | [EN](/docs/rfcs/2024-03-22-communicating-reject.md) |

# 传达拒绝

## 问题

许多交互只支持批准，或静默拒绝。从隐私角度看，拒绝保持静默是正确的默认行为。不过，为了更好的可用性，我们可以添加可选的拒绝传达，因为很多用户并不介意向自己的联系人发送这类信号。

目前不支持传达拒绝的功能：
- 拒绝联系人请求
- 拒绝加入群组请求
- 拒绝通话
- 拒绝群组邀请
- 待定：还有其他吗？

## 解决方案

## 联系人 / 加入群组请求的拒绝

- 联系人请求和加入群组请求彼此非常相似，也与其他功能不同，因为它们都使用“联系人连接”机制。

- 拒绝可以发送到请求者在 AgentInvitation 消息中提出的地址，而目前在接受时会发送 AgentConfirmation。

  ``` haskell
  data AgentMsgEnvelope
    = ...
    | AgentRejection
        { e2eEncryption :: RcvE2ERatchetParams 'C.X448,
          encRejectionInfo :: ByteString
        }
  ```

- 与其他 AgentMsgEnvelope 构造器不同，AgentRejection 不需要 agentVersion，因为发送此消息后连接会被删除。

  - 我们也许可以复用最近添加的 deleted_at_wait_delivery 字段把连接标记为待删除的机制，不需要太多额外工作。

- e2eEncryption 将用于加密第一条消息，与 AgentConfirmation 相同。（?）

- agent 函数需要同步和异步两个版本，因为联系人拒绝是用户动作，而加入群组的拒绝将是自动化的（例如，当链接的所有者不再是管理员时）。

  - 群组请求的非自动审批是另一回事，需要考虑 UI，但如果加入，会使用同步函数。

  - 同步函数既可以新增 API，也可以对 rejectContact 增加参数。

- 聊天协议需要添加新消息以放入 encRejectionInfo，由请求侧根据连接的语义进行处理。

  ```haskell
  -- / contact request rejection
  XReject :: ChatMsgEvent 'Json
  -- or
  -- (contact can send reason for rejection; we don't even have welcome messages in XContact though)
  XReject :: Maybe Text -> ChatMsgEvent 'Json

  -- / group join request rejection
  XGrpReject :: Maybe GrpRejectReason -> ChatMsgEvent 'Json

  data GrpRejectReason
    = GRRNone                -- manual reject with no reason? use Nothing in GRRText instead?
    | GRRCantInvite          -- e.g., no longer admin
    | GRRText {text :: Text} -- manual reject once supported? Maybe Text?

  -- add similar type for contact request rejection?
  -- minimal is to always send XReject without reasons
  ```

  - 顺带一提，把“connInfo”消息和普通聊天消息混在协议消息的同一个类型里，也许本来就是设计失误，因此最好把这些保留为单独的构造器。

- 版本方面的考虑：
  - 提升聊天版本。
  - 我们已经在初始 REQ 消息时把对端的聊天版本保存在 contact_requests 上。它可用于区分 UI——联系人是否支持拒绝消息，从而不提供“带通知拒绝”的选项。
  - 提升 agent 版本？agent 可以基于 AgentInvitation 中的版本禁止发送 AgentRejection，不过这本来也不应可达，因为聊天层也应当禁止它。

## 拒绝通话

- 新的聊天协议消息就足够了
  - 基于用户对 XCallInv 而不是 XCallOffer 的回复动作。
  - 在 APIRejectCall 中发送。

  ```haskell
  XCallReject :: CallId -> ChatMsgEvent 'Json
  ```

- 与上文相同的聊天版本考虑。

## 拒绝群组邀请

- 同样，新的协议消息。
  - 基于用户对 XGrpInv 而不是 XGrpAcpt 的回复动作。
  - 不能作为简单的聊天消息发送，因为邀请中没有群组 ID？（只有可选的 groupLinkId）
    - 所以必须像 XGrpAcpt 一样，作为“conn info”通过 join 发送。
  - APIDeleteChat 已用于删除群组邀请，可以复用。此时 APIDeleteChat 的 `notify` 参数可用于发送拒绝。

  ```haskell
  XGrpReject :: CallId -> ChatMsgEvent 'Json
  ```

- 与上文相同的聊天版本考虑。
