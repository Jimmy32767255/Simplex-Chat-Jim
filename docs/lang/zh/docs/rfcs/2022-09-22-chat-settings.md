| 中文 | [EN](/docs/rfcs/2022-09-22-chat-settings.md) |

# 聊天设置

范围：本文档涵盖针对单个联系人或群组特定的权限与配置，它们在发送消息时应或不应被考虑在内。

## 问题

某些聊天功能对部分联系人/群组并不适用，另一些则需要针对联系人的配置。

这些设置可以是对称或非对称的。对称设置需要双方同意。非对称设置可由一方独立于另一方设置。本 RFC 的重点是非对称设置，因为它们更简单——其变更只需单向通知。

这些设置可以是本地或远程的。本地设置只影响给定联系人或群组的聊天功能，但对远端各方不可见。对于每类本地设置，用户每个会话只需一个值。远程设置应在发送消息时考虑在内，以避免消息被拒绝/忽略。对于每类远程设置，用户每个会话需要两个值——从对方接收的值（发送消息时应考虑）和发送给对方的值（处理收到的消息时应考虑）。

本地设置可以作为全局用户设置的扩展来实现，它们不是本 RFC 的重点。

本 RFC 的重点是非对称远程设置，包括：

- 发送语音消息的权限——一些用户不想接收它们。
- 删除已发送消息的权限及其允许的最长时间。
- 发送图像的权限——例如某些自动客户端/机器人可能不支持图像，这将明确禁止。
- 编辑已发送消息的权限及其允许的最长时间。

这些权限不适用于群组成员身份，取而代之的是由群组所有者设置的群组权限。

## 方案

### 协议

以与资料更新相同的方式广播用户设置与偏好，即在 `profile` 属性旁边添加 `preferences` 属性——它将作为 `x.info` 消息的一部分发送。

对于群组，这些同样会添加到群组资料中，并通过 `x.grp.info` 消息发送。

`preferences` 属性是一个字典，值为布尔或数字——客户端必须忽略未知值。

当前 `preferences` 成员的 schema：

```js
{
  "definitions": {
    "enabled": {
      "properties": {
        "enable": { "enum": ["on", "off"] }
      },
      "additionalProperties": true
    }
  },
  "optionalProperties": {
    "voice": { "ref": "enabled" }
    // "image": { "ref": "enabled" },
    // "file": { "ref": "enabled" },
    // "delete": { "ref": "enabled" },
    // "acceptDelete": { "ref": "enabled" },
    // "edit": { "ref": "enabled" },
    // "receipts": { "ref": "enabled" }
  },
  "additionalProperties": true
}
```

`enable` 枚举将来可扩展为双向的 mutual

每当用户更新设置时，都应向受影响的联系人发送资料更新。

### 数据库 schema

```sql
ALTER TABLE users ADD COLUMN preferences TEXT;

ALTER TABLE group ADD COLUMN preferences TEXT;

ALTER TABLE contacts ADD COLUMN user_preferences TEXT;
ALTER TABLE contacts ADD COLUMN contact_preferences TEXT;
```

用户记录中的 preferences 将包含用户支持的所有字段；联系人层面发送的 preferences（`user_preferences`）只包含与全局不同的那些。联系人中的 `contact_preferences` 将包含所有支持的字段。

群组偏好由所有者设置，不依赖用户偏好。

### 类型

```haskell
data ChatPreferences = ChatPreferences {
  voice :: Maybe Preference -- only this field is needed right now
  -- image :: Maybe Preference,
  -- file :: Maybe Preference,
  -- delete :: Maybe Preference,
  -- acceptDelete :: Maybe Preference,
  -- edit :: Maybe Preference,
  -- receipts :: Maybe Preference
}

data Preference = Preference {enable :: PrefSwitch}

data PrefSwitch = PSOn | PSOff -- for example it can be extended to include PSMutual, that is only enabled if it's enabled by another party
```

### UI

联系人 UI 需要区分 on/off 与未设置值，未设置时将使用全局设置。

### API

```
/_set prefs <json>
/_set prefs @1 <json>
/_set prefs #1 <json>
```

可选地，有这样一个类型来向 UI 发送合并后的偏好可能有帮助：

```haskell
data MergedChatPreferences = MergedChatPreferences {
  voice :: MergedPreference
}

data MergedPreference = MergedPreference {
  value :: Preference, global :: Bool
}
```

但在 UI 中就地合并两个 ChatPreferences 值可能更容易。
