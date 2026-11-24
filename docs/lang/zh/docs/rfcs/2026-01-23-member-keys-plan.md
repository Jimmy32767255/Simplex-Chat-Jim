| 中文 | [EN](/docs/rfcs/2026-01-23-member-keys-plan.md) |

# 实施计划：Simplex Chat 的成员密钥与签名

## 概述

为 Simplex Chat 消息加入密码学签名，以防止在使用聊天中继的公开群组中发生中继冒充与名单篡改。

## 设计方法

遵循 **RFC 方案 2：多阶段编码**（见 docs/rfcs/2025-04-14-signing-messages.md 中的推荐）：
- 编码后的 JSON 主体（键顺序不确定亦可）
- 会话绑定（群组根密钥 + 群组中发送者的成员 ID）
- (key reference, signature) 元组数组

## 需要修改的关键文件

### 核心类型
- `src/Simplex/Chat/Types.hs` —— 添加 `MemberKey` 类型，向 `MemberInfo` 添加 `memberKey`
- `src/Simplex/Chat/Protocol.hs` —— 向 `XMember`、`XGrpLinkMem` 添加成员密钥；签名消息封装及编解码

### 协议处理
- `src/Simplex/Chat/Library/Commands.hs` —— 发送时对消息签名
- `src/Simplex/Chat/Library/Subscriber.hs` —— 接收时验签
- `src/Simplex/Chat/Library/Internal.hs` —— chat 层签名工具（处理 Member 资料、消息）

### Agent API（simplexmq 仓库）—— 新增函数
- `../simplexmq/src/Simplex/Messaging/Agent.hs`：
  - `prepareConnectionLink` —— 新增：向服务器提交，在本地生成链接地址 + 根密钥（无网络）
  - `createConnectionWithPreparedLink` —— 新增：接受服务器 + 根密钥，创建队列（单次网络调用）
- `../simplexmq/src/Simplex/Messaging/Agent/Client.hs` —— 实现新函数

### 数据库
- 新迁移：`src/Simplex/Chat/Store/SQLite/Migrations/M20260124_member_keys.hs`
- 新迁移：`src/Simplex/Chat/Store/Postgres/Migrations/M20260124_member_keys.hs`
- `src/Simplex/Chat/Store/Profiles.hs` —— 存储/读取成员密钥

## 新类型

### 1. 成员密钥类型（Types.hs）

```haskell
newtype MemberKey = MemberKey C.PublicKeyEd25519
  deriving (Eq, Show)

-- IMPORTANT: memberKey is NOT in Profile - profiles can be updated independently
-- Member keys are fixed at join time and sent via member announcement messages

-- Add memberKey to MemberInfo (used in XGrpMemNew, XGrpMemIntro, XGrpMemFwd)
data MemberInfo = MemberInfo
  { memberId :: MemberId,
    memberRole :: GroupMemberRole,
    v :: Maybe ChatVersionRange,
    profile :: Profile,
    memberKey :: Maybe MemberKey          -- NEW: member's signing key
  }
  deriving (Eq, Show)
```

### 2. 带成员密钥的协议消息（Protocol.hs）

成员密钥通过成员身份标识/公告消息传递，而非资料更新：

```haskell
-- Member self-identification when joining group
-- newMemberKey is required (not Maybe) - every new member must have a key
XMember :: {profile :: Profile, newMemberId :: MemberId, newMemberKey :: MemberKey} -> ChatMsgEvent 'Json

-- Member joining via group link
XGrpLinkMem :: Profile -> Maybe MemberKey -> ChatMsgEvent 'Json

-- Member announcements use MemberInfo which now includes memberKey
-- XGrpMemNew, XGrpMemIntro, XGrpMemFwd all use MemberInfo

-- Profile updates do NOT include memberKey - key is fixed at join time
XGrpMemInfo :: MemberId -> Profile -> ChatMsgEvent 'Json  -- unchanged
```

**要点：**
- `XMember.newMemberKey` 为必需（非 Maybe）——加入的成员必须提供密钥
- `XGrpLinkMem` 的 `Maybe MemberKey` 用于向后兼容
- `MemberInfo.memberKey` 为 `Maybe`，用于与既有成员向后兼容
- 资料更新（`XGrpMemInfo`）不包含密钥——密钥在加入时固定

### 3. 成员密钥存储

- 私钥存于 `groups.member_priv_key`（当前用户针对该群组的签名密钥）
- 公钥存于 `group_members.member_pub_key`（所有成员）
- 不存于 profiles 表——成员密钥按群组而非按资料

### 4. 签名消息类型（Protocol.hs）

与 Protocol.hs 中实现一致的类型：

```haskell
-- Key reference tag — indicates which key to use for verification.
-- KRMember means "use the contextual member's key" (sender or forwarded author).
-- Can be extended to support profile identity keys (e.g., secp256k1 for Nostr).
data KeyRef = KRMember
  deriving (Eq, Show)

-- Conversation binding for signature scope
data ChatBinding
  = CBDirect {securityCode :: ByteString}
  | CBGroup {groupRootKey :: C.PublicKeyEd25519, senderMemberId :: MemberId}
  deriving (Eq, Show)

-- Signature with key reference
data MsgSignature = MsgSignature KeyRef C.ASignature
  deriving (Show)

-- Signatures with chat binding
data MsgSignatures = MsgSignatures
  { chatBinding :: ChatBinding,
    signatures :: NonEmpty MsgSignature
  }

-- Field order matches wire format: forward data (> prefix), then sig data (/ prefix), then message ({ prefix)
data ParsedMsg = ParsedMsg (Maybe MsgForwardData) (Maybe MsgSigData) AChatMessage

data MsgSigData = MsgSigData
  { signatures :: MsgSignatures,
    signedBody :: ByteString -- exact bytes that were signed
  }

data MsgForwardData = MsgForwardData
  { fwdMemberId :: MemberId,
    fwdMemberName :: ContactName, -- may be empty
    fwdBrokerTs :: UTCTime
  }
```

**关键洞察：** 二进制批次格式通过长度前缀分帧保留每个元素的精确字节，使得消息即使已被解析仍能进行签名验证。这对被转发的消息至关重要。

### 5. 密钥解析与校验

```haskell
-- Key resolution: lookup member's public key from GroupMember record
resolveKeyRef :: GroupInfo -> KeyRef -> Either String C.APublicVerifyKey
resolveKeyRef gInfo (KRMember mid) =
  case findMemberByMemberId mid gInfo >>= memberKey of
    Just (MemberKey k) -> Right $ C.APublicVerifyKey C.SEd25519 k
    Nothing -> Left $ "unknown member key: " <> show mid

-- findMemberByMemberId looks up GroupMember by MemberId in GroupInfo
-- memberKey is stored in GroupMember record (from group_members.member_pub_key)

-- Owner validation: verify member's key matches OwnerAuth chain
-- Called when processing roster-modifying messages from owners
validateOwnerMember :: GroupInfo -> MemberId -> MemberKey -> Either String ()
validateOwnerMember gInfo memberId memberKey = do
  case findOwnerAuth memberId (groupOwners gInfo) of
    Nothing -> Left "member is not an owner"
    Just OwnerAuth {ownerId, ownerKey} -> do
      when (ownerId /= memberId) $
        Left "owner ID mismatch"
      case memberKey of
        MemberKey k | k == ownerKey -> Right ()
        _ -> Left "owner key doesn't match member key"
```

### Owner 验证策略（未来多 owner 支持）

**问题：** 如何验证某个成员是合法 owner？

**方案 A：向服务器请求链接数据**
- 从 SMP 服务器取回当前 `UserContactData.owners`
- 代价高：每次验证都要一次网络往返

**方案 B：本地存储 OwnerAuth 链，通过签名验证** ✓
- 加入群组时：接收 OwnerAuth 链（来自链接数据或群组信息）
- 添加新 owner 时：接收已签名的 OwnerAuth（由根密钥或既有 owner 签名）
- 使用签名链在本地验证——无需网络
- 把链存入 `group_owners` 表

**当前实现（单 owner）：**
- 群组创建者是唯一 owner
- OwnerAuth 在群组创建时生成，存于链接数据
- 成员加入时收到 owner 信息
- 尚不支持多 owner（已推迟）

### 6. 消息批量分析

对当前批量行为的分析（决定新格式的要求）：

**问题 1：一条 wire 消息中可以有多个压缩块吗？**

**不能**——始终只创建一个压缩块。
- `compressedBatchMsgBody_`（Protocol.hs:712）创建单元素列表：`(L.:| []) . compress1`
- 仅在 Internal.hs:1901（连接信息）和 Internal.hs:1941（消息体）中调用
- 解码器支持 `NonEmpty Compressed` 以向前兼容，但编码始终产生 1 个块

**问题 2：来自多个成员的消息可以批量在一起吗？**

**可以**——中继群组和非中继群组皆然：
- 中继群组：Delivery.hs:168-184 —— `getNextDeliveryTasks` 不按发送者过滤
- 非中继群组：`sendHistory`（Internal.hs:1171-1184）会批量来自多个发送者的历史条目

**问题 3：被转发和未被转发的消息可以批量在一起吗？**

**可以**——在 `sendHistory`（Internal.hs:1176-1184）中：
- `XMsgNew`（欢迎语/描述）被附加到 `XGrpMsgForward` 事件
- 两者通过 `sendGroupMemberMessages` 一起发送

### 7. Wire 格式（Protocol.hs）

#### 当前格式（基于 JSON 的批量）

```abnf
; Current wire format
wireMessage = compressedMsg / jsonMsg
compressedMsg = %s"X" compressedBlock     ; single compressed block
jsonMsg = singleJson / jsonArray
singleJson = %s"{" *OCTET                 ; single JSON object
jsonArray = %s"[" *OCTET                  ; JSON array of messages
```

JSON 数组批量使用 `[msg1,msg2,...]` 格式——简单，但无法为签名保留精确字节。

#### 新格式（为签名而设的二进制批量）

对需要签名的基于中继的群组，使用保留精确消息字节的二进制批量：

```abnf
; Extended wire format (parser accepts all formats)
wireMessage = compressedMsg / binaryBatch / jsonMsg

; New binary batch format - preserves exact bytes for signature verification
binaryBatch = %s"=" elementCount *batchElement
elementCount = 1*1 OCTET                  ; 1-255 elements
batchElement = elementLen elementBody
elementLen = 2*2 OCTET                    ; 16-bit big-endian length
elementBody = signedElement / forwardElement / plainElement

; Signed element - signatures followed by JSON body
signedElement = %s"/" msgSignatures jsonBody
jsonBody = *OCTET                         ; JSON bytes (length from elementLen)

; Forward element - relay forwarding with preserved bytes (relay groups only)
; originalBytes is a nested element (signed or plain, but NOT another forward)
forwardElement = %s">" forwardMeta originalElement
forwardMeta = senderMemberId senderMemberName brokerTs
brokerTs = 8*8 OCTET                      ; UTC timestamp, big-endian microseconds
originalElement = signedElement / plainElement

; Plain message element - starts with '{' (JSON object)
plainElement = jsonBody

; Signature data (no '/' prefix — the element prefix serves that role)
msgSignatures = chatBinding sigCount *msgSignature
chatBinding = directBinding / groupBinding
directBinding = %s"D" securityCode
securityCode = shortString
groupBinding = %s"G" groupRootKey senderMemberId
groupRootKey = 32*32 OCTET                ; Ed25519 public key
senderMemberId = shortString

sigCount = 1*1 OCTET                      ; 1-255 signatures
msgSignature = keyRef sigBytes
keyRef = memberKeyRef
memberKeyRef = %s"M"                      ; use contextual member's key (sender or forwarded author)
sigBytes = 64*64 OCTET                    ; Ed25519 signature

shortString = length *OCTET
length = 1*1 OCTET

; Compressed format unchanged - compression wraps the batch
compressedMsg = %s"X" compressedBlock
; After decompression: binaryBatch / jsonMsg
```

**开销比较：**
- JSON 数组：`[` + `]` + 元素之间的 `,` = n 个元素时 n+1 字节
- 二进制批量：`=` + 计数 + 每元素 2 字节长度 = 1 + 1 + 2n = 2 + 2n 字节
- 差异：每元素约多 1 字节——为支持签名可以接受

**格式选择：**
- 基于中继的群组：使用二进制批量（`=` 前缀）——为签名保留字节
- 非中继群组：使用 JSON 数组（`[...]`）——向后兼容，无需签名
- 含旧成员的旧群组：使用 JSON 数组——完全向后兼容

**解析器行为（`parseChatMessages`）：**
- `'='` 前缀 → 二进制批量（新格式）
- `'{'` 前缀 → 单个 JSON 对象
- `'['` 前缀 → JSON 数组
- `'X'` 前缀 → 压缩（解压后重新解析）
- 无论版本如何都接受所有格式，以保持向前/向后兼容

**批处理器行为（`Messages/Batch.hs`）：**
- 接受 `BatchMode` 参数：`BMJson` 或 `BMBinary`
- `BMJson`：当前 JSON 数组编码
- `BMBinary`：带长度前缀的二进制格式，保留精确字节

```haskell
data BatchMode = BMJson | BMBinary

batchMessages :: BatchMode -> Int -> [Either ChatError SndMessage] -> [Either ChatError MsgBatch]
-- batchDeliveryTasks1 hardcodes BMBinary (relay groups only)
batchDeliveryTasks1 :: VersionRangeChat -> Int -> NonEmpty MessageDeliveryTask -> (ByteString, [Int64], [Int64])
```

**关键洞察：** 二进制批量格式允许：
1. 保留每个元素的精确字节（长度前缀，不重新编码）
2. 同一批次中混合已签名/未签名元素
3. 被转发的消息保留原发送者的签名
4. 中继不添加签名——只包一层转发封装

**二进制批量中的转发（中继群组）：**

对基于中继的群组，转发不是通过 `XGrpMsgForward` ChatMsgEvent（那会重新编码内部消息），而是使用**二进制批量元素格式**（上文的 `forwardElement`）来保留精确字节：

```abnf
; Forward element details (defined in batchElement above)
forwardElement = %s">" forwardMeta originalBytes
forwardMeta = senderMemberId senderMemberName brokerTs
senderMemberId = shortString
senderMemberName = shortString            ; may be empty
brokerTs = 8*8 OCTET                      ; UTC timestamp, big-endian microseconds
originalBytes = *OCTET                    ; original signed message bytes (verbatim)
```

转发元素只出现在二进制批次内部——wire 层面没有独立的转发封装。

**流程：**

1. **发送者**创建签名消息：
   ```
   /<binding><sigs><{"event":"x.msg.new",...}>
   ```

2. **中继**接收、解析以校验，把原始字节存入 `msg_body`

3. **中继**以二进制批量元素转发：
   ```
   =<count>(<len> ">" <memberId><memberName><brokerTs><original-bytes>)*
   ```

4. **接收者**解析二进制批次，从转发元素提取 `originalBytes`，验证发送者签名

**与当前做法的关键区别：**
- 当前：`XGrpMsgForward` 嵌套**已解析**的 `ChatMessage 'Json` → 发送时重新编码 → 字节改变
- 新做法：转发元素包含**原始元素字节**（`/` 或 `{`）→ 从不重新编码 → 签名仍有效
- 转发嵌套有防护：`elementP` 拒绝嵌套的转发元素（`>` 内的 `>`）

**向后兼容：**
- 旧群组（非中继）：继续使用 `XGrpMsgForward` ChatMsgEvent（JSON 数组批量）
- 新的中继群组：使用带转发元素的二进制批量（`=` 批次内的 `>` 前缀）
- `XGrpMsgForward` JSON 调用处为 `msgSig_` 传 `Nothing`（JSON 路径中没有签名数据）
- 解析器接受两种格式

**密钥解析：**
- `'M'`（成员密钥引用）：使用来自 `group_members.member_pub_key` 的上下文成员公钥——发送者（直接消息）或转发作者（转发元素）

## 需要签名的消息

### Owner/Admin 签名（名单变更）
- `XGrpRelayInv` —— Owner 邀请中继（中继验证）
- `XGrpMemNew` —— 添加新成员
- `XGrpMemRole` —— 更改成员角色
- `XGrpMemDel` —— 移除成员
- `XGrpInfo` —— 更新群组资料
- `XGrpPrefs` —— 更新群组偏好
- `XGrpDel` —— 删除群组

### 内容消息——不签名
- `XMsgNew` 等内容消息不签名，以保持可否认性。中继对内容的操纵可通过跨中继一致性事后检测。

## 数据库迁移

```sql
-- SQLite migration M20260124_member_keys.hs

-- Group-level keys (current user's keys for this group)
ALTER TABLE groups ADD COLUMN shared_group_id BLOB;            -- saved in link fixed data as entity ID
ALTER TABLE groups ADD COLUMN root_priv_key BLOB;              -- root private key (only if user is the owner and group creator)
ALTER TABLE groups ADD COLUMN root_pub_key BLOB;               -- needed for all members of public groups to verify ownership chains
ALTER TABLE groups ADD COLUMN member_priv_key BLOB;            -- current user's member private key for this group

-- Member public keys (for all members, including current user)
-- Public key is sent via MemberInfo/XMember and stored for signature verification
ALTER TABLE group_members ADD COLUMN member_pub_key BLOB;      -- public key (all members)

-- Note: root_priv_key is the root key from group link (immutable group identity), only for owner/creator
-- Note: root_pub_key is needed for all members of public groups to verify ownership chains
-- Note: member_priv_key is the current user's signing key for this group (unique per group)
-- Note: member_pub_key is received via MemberInfo (XGrpMemNew, etc.) or XMember message
```

## 根密钥管理（需要分析）

目前根密钥在 Agent 中生成（`ShortLinkCreds.linkPrivSigKey`）并存储在 agent schema 中（`rcv_queues.link_priv_sig_key`）。

要让 Chat 对 owner 消息签名，我们需要访问：
- 根密钥（对初始 owner）
- owner 密钥（对链中后续 owner）

**当前问题：两步群组创建（2 次往返）**

Commands.hs 中的当前流程：
1. Chat 创建连接 → 服务器往返 → 获得链接
2. Chat 更新群组资料以包含链接
3. Chat 更新链接数据 → 又一次服务器往返

问题：
- 双重请求增加延迟
- 中途失败的风险（需要恢复管理）
- 无法在初始链接数据中包含已签名的 owner 密钥

**解决方案：采用 Prepare + Create 模式的新 Agent API**

两个新的 Agent 函数：

```haskell
-- Prepared link data returned by prepare step (NO network, NO database)
-- Contains everything needed to: (a) construct the short link, (b) create the connection later
data PreparedConnLink c = PreparedConnLink
  { pclServer :: SMPServerWithAuth,            -- Committed server from config
    pclNonce :: C.CbNonce,                     -- Nonce (corrId) - determines sender ID
    pclRootKeyPair :: C.KeyPairEd25519,        -- Root signing key for link
    pclE2eKeyPair :: C.KeyPairX25519,          -- E2E DH key for queue address
    pclFixedLinkData :: FixedLinkData c,       -- Contains connReq (with ratchet params for invitations)
    pclLinkKey :: LinkKey,                     -- Derived from FixedLinkData: sha3_256(encoded fixedData)
    pclPrivSigKey :: C.PrivateKeyEd25519       -- For signing link data (same as snd of pclRootKeyPair)
  }

-- 1. prepareConnectionLink: Generates all link parameters locally (NO network, NO database)
-- Returns PreparedConnLink + the actual short link that can be used in addresses
prepareConnectionLink :: ConnectionModeI c
  => AgentClient -> UserId -> SConnectionMode c -> Maybe CRClientData -> CR.InitialKeys
  -> AM (PreparedConnLink c, ConnShortLink c)
-- Does:
--   - Selects server from config (getSMPServer)
--   - Generates nonce, derives sender ID: sha3_384(corrId)[:24]
--   - Generates root key pair (Ed25519) for signing
--   - Generates e2e DH key pair (X25519) for queue address
--   - For invitations: generates E2E ratchet params
--   - Builds ConnectionRequestUri (contains queue address + ratchet params)
--   - Builds FixedLinkData (contains connReq + rootKey + agentVRange)
--   - Derives linkKey = sha3_256(encoded fixedData)
--   - Constructs ConnShortLink (CSLContact or CSLInvitation) with linkKey
-- Returns (PreparedConnLink, ConnShortLink) - both can be roundtripped, nothing saved

-- 2. createConnectionWithPreparedLink: Creates connection using prepared link
-- Single network call to create queue with pre-determined sender ID
createConnectionWithPreparedLink :: ConnectionModeI c =>
  AgentClient -> NetworkRequestMode -> UserId -> Bool -> Bool ->
  PreparedConnLink c -> UserConnLinkData c -> SubscriptionMode ->
  AM (ConnId, (CreatedConnLink c, Maybe ClientServiceId))
-- Accepts:
--   - PreparedConnLink from prepare step (contains all crypto material)
--   - UserConnLinkData with signed OwnerAuth array (mutable part)
-- Does:
--   - Uses pclNonce to get deterministic sender ID
--   - Creates connection record (newConnNoQueues)
--   - Creates queue on server with prepared nonce → same sender ID
--   - Encrypts & uploads link data (fixed + user data)
-- Returns same as createConnection
```

**关键洞察（来自 RFC 2025-03-16-smp-queues.md）：**
- 发送者 ID = `sha3_384(nonce)[:24]` —— 从关联 ID（nonce）在本地派生
- `FixedLinkData` 包含 `ConnectionRequestUri`（含邀请所需的 ratchet 参数）
- `LinkKey` = `sha3_256(encoded fixedData)` —— 从固定数据哈希派生
- 对**联系人地址**：`(link_id, enc_key) = HKDF(link_key, 56)` —— 完全确定性
- 对**一次性邀请**：`link_id` 由服务器生成，`enc_key = HKDF(link_key, 32)`
- 公开群组使用联系人模式 → 短链接地址在准备阶段即完全可知
- 一切都可以往返序列化——准备阶段无需数据库

**新流程（单次往返）：**

```haskell
-- In Chat (Commands.hs) when creating public group:
createPublicGroupWithRelays :: ... -> CM GroupInfo
createPublicGroupWithRelays ... = do
  -- 1. Prepare link parameters (NO network, NO database)
  -- Returns PreparedConnLink + the short link for use in group address
  (preparedLink@PreparedConnLink {pclRootKeyPair = (rootPubKey, rootPrivKey)}, shortLink) <-
    prepareConnectionLink c userId SCMContact clientData pqInitKeys

  -- 2. Generate owner's member key pair
  (memberPubKey, memberPrivKey) <- liftIO $ atomically $ C.generateKeyPair g

  -- 3. Create signed OwnerAuth (Chat signs with root key)
  let ownerAuth = OwnerAuth
        { ownerId = memberId,
          ownerKey = memberPubKey,
          authOwnerSig = C.sign' rootPrivKey (memberId <> C.encodePubKey memberPubKey)
        }

  -- 4. Create UserConnLinkData with owners array
  let userLinkData = UserContactLinkData $ UserContactData { owners = [ownerAuth], direct = True }

  -- 5. Create connection with prepared link (SINGLE network call)
  (connId, (createdLink, _)) <- createConnectionWithPreparedLink c NRMNormal userId
      enableNtfs checkNotices preparedLink userLinkData SMSubscribe

  -- 6. Store keys in groups table
  updateGroupKeys groupId rootPubKey rootPrivKey memberPrivKey
  -- groups.root_pub_key = rootPubKey (for all members of public groups)
  -- groups.root_priv_key = rootPrivKey (only for owner/creator)
  -- groups.member_priv_key = memberPrivKey (current user's signing key)
  -- group_members.member_pub_key = memberPubKey (for current user's membership)

  -- Note: shortLink can be used immediately in group profile/address
  -- The link address is determined at step 1, not step 5
```

**要点：**
- `prepareConnectionLink` 在本地生成所有链接参数（无网络、无 DB）
- 返回 `(PreparedConnLink, ConnShortLink)` —— 短链接地址立即可知
- 发送者 ID 是确定性的：`sha3_384(nonce)[:24]` —— 本地派生
- `FixedLinkData` 包含 `ConnectionRequestUri`（含邀请所需的 ratchet 参数）
- `LinkKey` 由 `FixedLinkData` 派生，短链接地址由 `LinkKey` 派生
- Chat 用根密钥为 owner 的成员密钥签名 → OwnerAuth
- `createConnectionWithPreparedLink` 使用完整链接数据进行单次网络往返
- `groups` 表：`root_priv_key`（仅 owner）、`root_pub_key`（所有成员）、`member_priv_key`（当前用户）
- `group_members` 表：`member_pub_key`（所有成员）

## 当前公开群组创建（待重构）

查看 `src/Simplex/Chat/Library/Commands.hs` —— 当前的两步流程：
1. `APICreateGroup` / `createPreparedGroup` —— 创建带连接的群组
2. 服务器往返以创建链接
3. 更新资料以包含链接
4. 更新链接数据（又一次往返）

需要重构为使用新 Agent API 的单次往返创建。

## 实施步骤

### 阶段 0：Agent API 变更（simplexmq）
1. 添加 `prepareConnectionLink` 函数 —— 向服务器提交，在本地生成链接 + 根密钥
2. 添加 `createConnectionWithPreparedLink` 函数 —— 接受服务器 + 根密钥，单次网络调用
3. 更新 Agent store 以处理新流程（无队列记录的连接记录）

### 阶段 1：类型与编码
1. 在 Types.hs 中添加 `MemberKey` 类型及 JSON 编码
2. 为 `MemberInfo` 类型添加 `memberKey :: Maybe MemberKey` 字段
3. 为 `XMember` 消息添加 `newMemberKey :: MemberKey`（必需，非 Maybe）
4. 为 `XGrpLinkMem` 消息添加 `Maybe MemberKey` 参数
5. Protocol.hs 中类型已添加：`KeyRef`、`ChatBinding`、`MsgSignature`、`MsgSignatures`、`ParsedMsg`、`MsgSigData`、`MsgForwardData`
6. 已添加编码实例：`KeyRef`、`ChatBinding`、`MsgSignature`、`MsgSignatures`、`MsgSigData`、`MsgForwardData`
7. 二进制批量元素解析器（`elementP`）用 attoparsec 处理 `/`/`>`/`{` 前缀
8. 更新 `parseChatMessages` 以接受 JSON 数组和二进制批量两种格式
9. 在 Messages/Batch.hs 的批量函数中添加 `BatchMode` 参数

### 阶段 2：密钥生成与存储
1. 添加数据库迁移：group_members 中的 `member_pub_key`、groups 中的 `member_priv_key`
2. 加入/创建群组时生成 Ed25519 密钥对
3. 把私钥存入 groups.member_priv_key（当前用户针对该群组的密钥）
4. 把公钥存入 group_members.member_pub_key（所有成员）
5. 发送时在 XMember/XGrpLinkMem/MemberInfo 中包含公钥

### 阶段 3：消息签名
1. 在 Internal.hs 中添加 `signChatMessage` 函数
2. 修改 `sendGroupMessage`，对修改名单的消息签名
3. 创建公开群组时把 owner 密钥加入群组链接
4. 用 owner 密钥签名 `XGrpRelayInv`

### 阶段 4：签名验证
1. 在 Subscriber.hs 中新增 `verifySig` —— 用成员已存储的公钥验证，并检查成员 ID 匹配
2. `processAChatMsg` 验证直接消息；`xGrpMsgForward` 在解析出作者后验证转发消息
3. `xGrpMsgForward` 扩展了 `Maybe GroupChatScopeInfo` 和 `Maybe MsgSigData` —— 消除了 `processForward` 的重复
4. 签名错误会为用户创建 `RGEMsgBadSignature` chat item
5. 在 Subscriber.hs 中为 `XGrpRelayInv` 添加中继校验

### 阶段 5：版本门槛
1. 添加新的 chat 版本（例如 `memberSignaturesVersion = VersionChat 17`）
2. 把签名功能置于版本检查之后
3. 接受来自旧客户端的未签名消息
4. 只向支持新版本的客户端发送已签名消息

## 签名验证逻辑

当前实现（Subscriber.hs 中的 `verifySig`）—— 最小的第一步：

```haskell
verifySig :: GroupMember -> Maybe MsgSigData -> Bool
verifySig GroupMember {memberPubKey = Just pubKey} (Just MsgSigData {signatures = MsgSignatures {signatures}, signedBody}) =
  all verifyOne (L.toList signatures)
  where
    verifyOne (MsgSignature KRMember sig) =
      C.verify (C.APublicVerifyKey C.SEd25519 pubKey) sig signedBody
verifySig _ _ = True
```

验证在两处调用：
- `processAChatMsg`：验证来自发送成员的直接消息
- `xGrpMsgForward`：解析出 `MsgForwardData.fwdMemberId` 对应的作者后验证转发消息

未来的完整验证还应：
1. 校验 `ChatBinding` 与群组匹配（根密钥、发送者成员 ID）
2. 对需要签名的消息类型拒绝未签名消息

## Owner 密钥与群组链接的集成（分离密钥模型）

创建公开群组时：
1. 生成群组根密钥（Ed25519 密钥对）—— 存于群组链接不可变的 FixedLinkData
2. 生成 owner 的成员密钥（Ed25519 密钥对）—— 存于 groups.member_priv_key 与 group_members.member_pub_key
3. 创建 OwnerAuth 条目：`OwnerAuth { ownerId = memberId, ownerKey = memberKey, authOwnerSig = sig(memberId || memberKey, rootKey) }`
4. 把 OwnerAuth 加入群组链接可变的 UserContactData.owners 列表

该模型：
- 根密钥不可变（定义群组身份）
- Owner 密钥处于 OwnerAuth 链中（支持所有权转移）
- 成员密钥按群组存储于 groups/group_members 表（不在 profiles 中）
- 新 owner 可以由既有 owner 签署授权来添加

```haskell
-- When creating public group
createPublicGroup :: ... -> CM GroupInfo
createPublicGroup ... = do
  -- 1. Generate root key for group identity
  (rootPubKey, rootPrivKey) <- generateKeyPair Ed25519

  -- 2. Generate owner's member key for this group
  (memberPubKey, memberPrivKey) <- generateKeyPair Ed25519

  -- 3. Create owner authorization signed by root
  let ownerAuth = OwnerAuth
        { ownerId = memberId membership,
          ownerKey = memberPubKey,
          authOwnerSig = sign rootPrivKey (memberId <> encodePubKey memberPubKey)
        }

  -- 4. Store keys: root_priv_key and member_priv_key in groups table
  --    member_pub_key in group_members table
  -- 5. Add ownerAuth to link data
  ...
```

## 测试考量

1. **单元测试**：签名消息的编解码往返
2. **集成测试**：消息签名与验证流程
3. **兼容性测试**：旧客户端接收已签名消息
4. **中继测试**：中继邀请流程中的签名校验
5. **密钥轮换测试**：带新成员密钥的资料更新

## 向后兼容

- **硬失败模式**：需要签名的消息（名单变更）必须签名。未签名/无效 = 拒绝。
- 版本门槛：添加 `memberSignaturesVersion = VersionChat 17`
- 新客户端：发送已签名的名单消息，拒绝来自新客户端的未签名名单消息
- 旧客户端：无法向新版本群组发送名单消息（版本协商会阻止）
- 迁移路径：无签名的既有群组继续运行；新的公开群组要求签名

## 设计决策（已确认）

1. **消息签名范围**：只有修改名单的消息（XGrpRelayInv、XGrpMemNew、XGrpMemRole、XGrpMemDel、XGrpInfo、XGrpPrefs、XGrpDel）。常规内容消息（XMsgNew）不签名——对它们签名会制造不可抵赖的作者证明，破坏可否认性。中继对内容的操纵可通过跨中继一致性事后检测，这已足够，因为内容投递并非不可逆。名单/资料变更则是破坏性的且不可逆（成员被移除、角色被变更、群组被删除），因此必须在处理时、生效之前完成认证——事后检测为时已晚。

2. **签名失败处理**：对所有已签名消息类型硬失败。拒绝任何应当签名却没有签名、或签名无效的消息。

3. **密钥模型**：分离密钥——根密钥固定在群组链接中，owner 通过 OwnerAuth 链获得授权。支持所有权转移而不破坏群组身份。与 simplexmq 模式一致。