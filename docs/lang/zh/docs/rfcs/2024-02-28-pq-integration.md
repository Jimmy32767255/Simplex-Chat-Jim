| 中文 | [EN](/docs/rfcs/2024-02-28-pq-integration.md) |

# 聊天中的 PQ（后量子）集成

## 问题

- 加入群组时群组规模未知
- 需要传达每段会话的意图与当前状态

## 解决方案

### 加入群组时群组规模未知

- 在 XGrpInv GroupInvitation 中加入
  - 优点：简单
  - 缺点：加入前规模可能变化，但可以忽略，因为它仍是不错的估计值

或者

- 在介绍（introductions）之前发送
  - 新的协议消息
    - XGrpIntro :: GrpIntro -> ChatMsgEvent 'Json -- (GrpIntro is a box type with Int, for possible extension)
  - 或者放入 XGrpInfo
    - XGrpInfo :: GroupProfile -> GroupStats -> ChatMsgEvent 'Json -- GroupData?
    - 如果在加入前资料有更新，可以顺便更新资料
    - 之后可以增加“验证”统计的逻辑？
    - 由于这些“假想”的用例超出范围 / 未计划 / 未知，这可能过于复杂

- 如果未知，默认值应是什么？（例如管理员使用较旧版本）
  - 开启 -> 成员数达到 20 时关闭？

### 传达每段会话的意图与当前状态

- 当前状态条目
  - RCEPQEnabled（见 #3845），既用于直接会话也用于每个成员（普通事件条目，在 UI 中合并）
  - 当联系人/成员的 PQ 状态变化时创建（例如在 MsgMeta / SENT 时从 agent 收到）
  - 计划提供实验性开关：它不影响已启用 PQ 的联系人/成员
    - 联系人启用的 PQ 总是覆盖开关（不能降级）
    - 成员启用的 PQ 同样覆盖，但当群组规模超过 20 时可以降级

- 在会话中传达 e2e 加密状态的新条目
  - 应在 UI 中显著显示，不合并
  - 应始终说明会话是端到端加密的
  - 直接聊天中：
    - 反映创建时的实际 PQ 状态
    - 在连接握手期间、在 MsgMeta 或其他事件中收到 PQ 首条信息时创建（待定 agent api）
    - 状态变化时（例如升级）不更新，因为计划移除开关、PQ 不能降级、且很快所有客户端都会支持
    - contacts 表中用标志 "e2e_info_created" 保证只创建一次？
    - 是否要为旧联系人创建？
  - 群组中：
    - 反映意图（应写“PQ 将对支持的成员启用”），依据成员数量（见上文）+ 开关
    - 与特性条目同时创建？与历史可能存在竞态，但我们没有观察到？需要复查或忽略
    - 如果基于 XGrpInv GroupInvitation（上文第一个选项），甚至可以在加入之前创建条目
    - 同样不更新（随着对话推进它总会滚到很上面），即使群组规模变化导致其被禁用
    - groups 表中用标志 "e2e_info_created" 保证只创建一次？状态是否只由 RCEPQEnabled 条目反映？
    - 或者当群组规模增大且 PQ 关闭 / 减小且 PQ 开启时，创建新的这类条目？
    - “大型群组”阈值在规模增大（例如 20）和减小（例如 15）时应不同，以避免在边界上反复切换。

- “e2e 加密信息”聊天条目的示例文本：
  - 直接会话：
    - 有 PQ（以及未来几个版本，等更多客户端升级后）：
      ```
      Messages in this conversation are end-to-end encrypted.
      Post-quantum encryption is enabled.
      ```
    - 无 PQ（实验性开关关闭）：
      ```
      -//- (e2ee)
      Post-quantum encryption is not enabled. [Also possibly:] Enabling post-quantum encryption in experimental settings will enable it in this conversation if your contact supports it.
      ```
    - 无 PQ（实验性开关开启）：
      ```
      -//-
      Post-quantum encryption will be enabled when your contact upgrades.
      ```
      "upgrades" / "supports it" / "starts to support it"
    - 可以用不同颜色，但似乎没必要
    - 在会话开始时创建一次
    - 对旧联系人，是否在 PQ 启用时创建一次？
  - 群组：
    - 有 PQ（小群组；开关启用或如上所述稍后）：
      ```
      -//-
      Post-quantum encryption will be enabled for members who support it.
      ```
      等大多数客户端升级后可以去掉限定语
    - 无 PQ（大群组）：
      ```
      -//-
      Post-quantum encryption is not enabled (group is too large).
      ```
    - 群组在大小之间每次变化时创建，还是只创建一次？
    - 对旧群组，在实验性开关首次打开、并收到第一条消息时创建？


- 在聊天条目（消息）上保存 PQ 加密状态？
  - 在直接接收 + 群组接收的 meta 中
  - 群组发送是否存入 group_snd_item_statuses？
  - 在聊天条目详情（info）中显示
  - 如果计划采取激进的升级策略，这可能过于繁琐
