| 中文 | [EN](/docs/rfcs/2026-03-28-group-identity-binding.md) |

# 群组身份与签名绑定

## 问题

群组消息签名通过前缀绑定到群组身份：

```
signedBytes = smpEncode (CBGroup, groupIdentity, memberId) <> messageBody
```

使用 `groupRootKey` 作为身份并不稳定：根密钥是从链接的密钥对派生的，因此链接轮换（中继替换、密钥泄露恢复）会改变它，破坏已有绑定。

使用任意的实体 ID 是稳定的，但不能自我认证：任何 owner 都可以复制另一个群组的 ID。

## 设计

使用**创世根密钥的哈希**作为群组身份：

```
groupEntityId = sha256(genesisRootPubKey)
```

- 在创建时设定，永不改变。
- 可自我认证：从只有创建者持有的密钥对派生。
- 以 `linkEntityId` 形式存储在短链接中，以及分发给所有成员的群组资料中。
- 在签名绑定前缀中代替根密钥使用。

### 为什么现在不做校验

当前客户端在加入时不校验 `linkEntityId == sha256(rootKey)`。这并不常规——通常未经校验的绑定毫无意义。但此处是刻意的向前兼容设计，而非被推迟的工作：

- **对加入者的向前兼容**：未来的链接轮换会导致 `rootKey` 与 `linkEntityId` 不再一致。当前客户端不知道如何校验轮换链，因此必须接受不一致的值。如果现在就校验，当前客户端将无法加入未来轮换过的群组。移动端客户端升级周期缓慢，我们也没有强制升级的机制，因此新功能的目标是至少 2-3 个月的向后兼容（既有功能为 1 年）。现在就校验会在轮换上强制引入破坏性变更。

- **对群组的向前兼容**：现在创建的所有群组都具备正确的绑定（`entityId = sha256(rootKey)`）。当未来协议版本引入轮换并强制校验时，这些群组已经合规。若把实体 ID 推迟到那时才引入，就会出现有的群组有 ID 有的没有——这是一个向后兼容问题。

克隆风险（恶意群组复制实体 ID）目前可以接受：群组规模小，邀请链接来自可信来源，而重新加入时的历史合并本身也是未来功能。等频道大到克隆成为实际问题时，校验将会被强制执行。

### 密钥层级背景

根密钥是一个**引导密钥（bootstrap key）**：它签署 `OwnerAuth` 条目以认证 owner（参见 [simplexmq owner chain](https://github.com/simplex-chat/simplexmq/blob/master/rfcs/2025-04-04-short-links-for-groups.md#multiple-owners-managing-queue-data)），之后无需再次使用。Owner 密钥签署 admin 消息、群组更新和未来的轮换声明。这隐藏了创建者身份——所有 owner 不可区分。

使用创世根密钥的*哈希*作为身份与此一致：轮换后根密钥改变但身份保持不变，由 owner 签署的轮换声明来衔接。

### 现在已校验的内容

- **链接与资料的一致性**：加入者校验来自链接的 `linkEntityId` 与群组资料中的 `sharedGroupId` 匹配。这防止目录或列表为某个群组替换不同的链接——链接被绑定到资料上。轮换后该检查依然有效（两者都保留原始实体 ID）。

- **资料更新不可变性**：群组资料中的 `sharedGroupId` 不得改变。客户端拒绝修改它的 `XGrpInfo` 更新。

### 现在未校验的内容

- **`linkEntityId == sha256(rootKey)`**：加入时不检查。见上文"为什么现在不做校验"。

## 变更

### 已完成

1. **Agent API**（`simplexmq`）：`prepareConnectionLink` 接受调用者提供的根密钥对和实体 ID，而不是在内部生成密钥。两者都由调用者控制。

2. **链接创建**（`Commands.hs`）：owner 生成根密钥对，计算 `sharedGroupId = sha256(rootPubKey)`，并把两者传给 `prepareConnectionLink`。实体 ID 被写入已签署的 `FixedLinkData`。

### 待完成

3. **群组资料**：为 `GroupProfile` 添加 `sharedGroupId` 字段，在创世时从 `linkEntityId` 设定，不可变。拒绝改变它的 `XGrpInfo` 更新。

4. **加入者校验**：确认来自链接的 `linkEntityId` 与来自群组资料的 `sharedGroupId` 匹配。

5. **签名绑定**：把前缀从 `smpEncode (CBGroup, groupRootPubKey, memberId)` 改为 `smpEncode (CBGroup, sharedGroupId, memberId)`，同时修改 `groupMsgSigning`（签名）和 `withVerifiedMsg`（验签）。
