| 中文 | [EN](/docs/rfcs/2026-02-10-member-support-voice.md) |

# 成员支持（member support）作用域中的语音消息

## 目录

1. 摘要
2. 问题
3. 高层设计
4. 详细实现计划

## 1. 摘要

在批准阶段（成员待定）允许 host/admin 发送语音消息，不受群组语音设置限制，由 chat 协议版本 17 门槛控制。这使得目录 bot 能在禁止语音消息的群组中发送语音验证码。不支持该豁免的旧客户端将收到文本/图片验证码作为替代。

## 2. 问题

目录 bot 通过成员支持作用域（`GCSMemberSupport`）向加入成员发送语音验证码。然而，`prohibitedGroupContent`（Internal.hs:338）会在群组禁用语音时阻止语音消息——没有作用域豁免：

```haskell
| isVoice mc && not (groupFeatureMemberAllowed SGFVoice m gInfo) = Just GFVoice
```

其他内容类型（文件、举报、simplex 链接）已经有 `isNothing scopeInfo` 守卫，在成员支持作用域中豁免它们。语音则没有。

这意味着语音验证码会在大多数禁止语音消息的真实群组中失败。该检查在发送端（Commands.hs:3856）和接收端（Subscriber.hs:1738）都会执行，因此 bot 和加入成员在这些群组中都会拒绝语音。

## 3. 高层设计

1. **协议版本 17**（`memberSupportVoiceVersion`）：为批准阶段期间 host 语音在 `prohibitedGroupContent` 中的豁免设置门槛。

2. **核心库变更**（Internal.hs）：当发送者为 admin 及以上（host）且成员处于批准阶段（pending 状态）时，在 `prohibitedGroupContent` 中豁免语音。语音在成员支持作用域中并非普遍允许——仅在批准期间、仅限来自 host。

3. **目录 bot 变更**（Service.hs）：在提供或发送语音验证码前，检查成员的协议版本和群组语音设置。对处于语音禁用群组中的旧客户端，回退到文本/图片验证码。

## 4. 详细实现计划

### 4.1. Protocol.hs —— 添加版本 17

**文件：** `src/Simplex/Chat/Protocol.hs`

加入版本历史注释（第 79 行之后）：

```
-- 17 - allow host voice messages during member approval regardless of group voice setting (2026-02-10)
```

更新 `currentChatVersion`（第 85 行）：

```haskell
currentChatVersion = VersionChat 17
```

添加版本常量（`shortLinkDataVersion` 之后，第 146 行）：

```haskell
-- support host voice messages during member approval regardless of group voice setting
memberSupportVoiceVersion :: VersionChat
memberSupportVoiceVersion = VersionChat 17
```

### 4.2. Internal.hs —— 批准阶段豁免 host 语音

**文件：** `src/Simplex/Chat/Library/Internal.hs`

修改函数头（第 337 行），绑定发送者角色和完整成员身份：

```haskell
prohibitedGroupContent gInfo@GroupInfo {membership = mem@GroupMember {memberRole = userRole}} m@GroupMember {memberRole = senderRole} scopeInfo mc ft file_ sent
```

把第 338 行从：

```haskell
  | isVoice mc && not (groupFeatureMemberAllowed SGFVoice m gInfo) = Just GFVoice
```

改为：

```haskell
  | isVoice mc && not (groupFeatureMemberAllowed SGFVoice m gInfo) && not hostApprovalVoice = Just GFVoice
```

在 `where` 子句中添加：

```haskell
    hostApprovalVoice = senderRole >= GRAdmin && inApprovalPhase
    inApprovalPhase = case scopeInfo of
      Just (GCSIMemberSupport (Just scopeMem)) -> memberPending scopeMem
      Just (GCSIMemberSupport Nothing) -> memberPending mem
      Nothing -> False
```

注意：`memberPending` 对 `GSMemPendingApproval` 和 `GSMemPendingReview` 都返回 True。该豁免适用于两个阶段——在任一状态下成员都尚未完全准入。

**为什么 `inApprovalPhase` 有两个分支：**

- **发送端**（bot 通过 Commands.hs:3856 发送）：`scopeInfo = GCSIMemberSupport (Just pendingMember)` —— 作用域包含被支持的待定成员。`memberPending pendingMember` 检查其状态。
- **接收端**（成员通过 Subscriber.hs:1738 接收）：`scopeInfo = GCSIMemberSupport Nothing` —— `Nothing` 表示成员自己的支持会话（由 Internal.hs:1535 的 `mkGroupSupportChatInfo` 构造）。`memberPending mem` 检查本地用户（接收成员）的状态。

**行为矩阵：**

| 场景 | `hostApprovalVoice` | 是否允许语音？ |
|----------|---------------------|----------------|
| Host → 待定成员，语音禁用 | True | 是（新增） |
| Host → 已批准成员（支持会话），语音禁用 | False（`memberPending` = False） | 否 |
| 待定成员 → Host，语音禁用 | False（`senderRole` < GRAdmin） | 否 |
| 作用域外的任何人，语音禁用 | False（`inApprovalPhase` = False） | 否 |
| 任何发送者，语音启用 | 不适用（`groupFeatureMemberAllowed` = True） | 是（既有行为） |

**版本门槛：** 旧客户端（< v17）没有此豁免。发送端由 bot 处理（4.3）。接收端：

- 旧接收者 + 语音禁用群组：接收者拒绝语音消息（显示"Voice messages: received, prohibited"）
- 这就是 bot 必须在发送语音前检查成员版本的原因

### 4.3. Service.hs —— 感知版本的语音验证码逻辑

**文件：** `apps/simplex-directory-service/src/Directory/Service.hs`

#### 4.3.1. 添加导入

把 `memberSupportVoiceVersion` 加入 `Protocol` 导入：

```haskell
import Simplex.Chat.Protocol (MsgContent (..), memberSupportVoiceVersion)
```

#### 4.3.2. 添加辅助谓词

在 `directoryService` 的 `where` 块中添加辅助函数（与 `sendMemberCaptcha`、`sendVoiceCaptcha` 等同一作用域，`opts` 在作用域内）：

```haskell
canSendVoiceCaptcha :: GroupInfo -> GroupMember -> Bool
canSendVoiceCaptcha gInfo m =
  isJust (voiceCaptchaGenerator opts)
    && (groupFeatureUserAllowed SGFVoice gInfo || supportsVersion m memberSupportVoiceVersion)
```

逻辑：
- 必须配置了语音验证码生成器
- 且：要么群组允许 bot/host 发送语音（任何客户端版本都可以——旧客户端接受来自允许发送者的语音），要么成员客户端支持 v17（接收端适用豁免）

注意：`groupFeatureUserAllowed` 检查 bot（群组 owner）是否被允许发送语音。这正是接收端 `prohibitedGroupContent` 检查的内容——它验证的是*发送者*的权限（`m` 参数 = 发送者的 GroupMember），而非接收者的。使用 `groupFeatureMemberAllowed SGFVoice m gInfo`（加入成员）是错误的：在基于角色语音设置的群组中（如"仅限 admin"），它会错误地阻止语音验证码。

#### 4.3.3. 更新 `dePendingMember` 提示文本（第 572 行）

从：

```haskell
<> if isJust (voiceCaptchaGenerator opts) then "\nSend /audio to receive a voice captcha." else ""
```

改为：

```haskell
<> if canSendVoiceCaptcha g m then "\nSend /audio to receive a voice captcha." else ""
```

这会在无法投递语音验证码时隐藏 `/audio` 提示。

#### 4.3.4. 更新 `dePendingMemberMsg` 的 `/audio` 处理（第 644-649 行）

当成员发送 `/audio` 时，在切换模式前检查 `canSendVoiceCaptcha`。若无法发送语音验证码，回复升级提示消息：

```haskell
| isAudioCmd ->
    if canSendVoiceCaptcha g m
      then case captchaMode of
        CMText -> do
          atomically $ TM.insert gmId pc {captchaMode = CMAudio} $ pendingCaptchas env
          sendVoiceCaptcha sendRef (T.unpack captchaText)
        CMAudio ->
          sendComposedMessages_ cc sendRef [(Just ciId, MCText audioAlreadyEnabled)]
      else sendComposedMessages_ cc sendRef [(Just ciId, MCText voiceCaptchaUnavailable)]
```

#### 4.3.5. 添加消息常量

```haskell
voiceCaptchaUnavailable :: Text
voiceCaptchaUnavailable = "Voice captcha is not available - please update SimpleX Chat to v6.5+ or use text captcha."
```

#### 4.3.6. 更新 `dePendingMemberMsg` 无验证码时的 `/audio` 路径（第 640-642 行）

对尚无待处理验证码的情况执行相同检查：

```haskell
Nothing ->
  if isAudioCmd && canSendVoiceCaptcha g m
    then sendMemberCaptcha g m (Just ciId) noCaptcha 0 CMAudio
    else if isAudioCmd
      then sendComposedMessages_ cc (SRGroup groupId $ Just $ GCSMemberSupport (Just gmId)) [(Just ciId, MCText voiceCaptchaUnavailable)]
      else let mode = CMText
           in sendMemberCaptcha g m (Just ciId) noCaptcha 0 mode
```

### 4.4. 测试

**文件：** `tests/Bots/DirectoryTests.hs`

更新现有的音频验证码测试以覆盖：
1. 群组启用语音 + 任意客户端版本：`/audio` 正常（既有行为）
2. 群组禁用语音 + 成员版本 >= 17：`/audio` 正常
3. 群组禁用语音 + 成员版本 < 17：`/audio` 显示不可用消息，提示被隐藏

### 4.5. 变更汇总

| 文件 | 变更 | 受影响行数 |
|------|--------|----------------|
| `Protocol.hs` | 添加 v17 常量，提升 `currentChatVersion` | 约 4 行新增 |
| `Internal.hs` | 批准阶段豁免 host 语音 | 约 6 行修改/新增 |
| `Service.hs` | 感知版本的语音验证码逻辑 | 约 15 行修改/新增 |
| `DirectoryTests.hs` | 版本门槛的测试覆盖 | 待定 |
