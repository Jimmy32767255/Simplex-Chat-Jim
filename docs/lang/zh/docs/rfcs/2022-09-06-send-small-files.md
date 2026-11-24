| 中文 | [EN](/docs/rfcs/2022-09-06-send-small-files.md) |

# 发送小文件

## 问题

发送文件有相当大的固定开销，需要双方多次在线，还要额外的连接握手。对大文件来说这种开销是合理的，否则文件会占用队列配额；但对小文件而言，它使发送文件变慢。

## 方案

在同一个连接中发送小文件。发送文件可以有两种模式——一种需要明确接受，但接受后文件将内联送达，无需创建新连接。另一种是文件在消息之后直接发送——这需要按联系人逐个获得事先同意——这种模式对小的语音消息和 gif 有用。

## 设计

1. 给 `FileInvitation` 添加可选属性 `fileInline :: Maybe FileInlineMode`：

```haskell
data FileInlineMode
  = FIInvitation -- recepient must accept
  | FIChunks -- file is sent after the message without acceptance
```

2. 添加 `XFileAcptInline SharedMsgId String` 消息用于接受内联文件，只有在提供了内联模式时才能发送它，因此发送方会支持它：

```
{
  "properties": {
    "type": {"enum": ["x.file.acpt.inline"]},
    "msgId": {"ref": "base64url"},
    "params": {
      "properties": {
        "msgId": {"ref": "base64url"},
        "fileName": {"type": "string"}
      }
    }
  }
}
```

3. 添加 `XFileChunks` 消息，必须发送在分片序列之前（仅在 `FIInvitation` 模式下发送）：

```
{
  "properties": {
    "type": {"enum": ["x.file.chunks"]},
    "msgId": {"ref": "base64url"},
    "params": {
      "properties": {
        "msgId": {"ref": "base64url"},
        "fileName": {"type": "string"}
      }
    }
  }
}
```

4. 若前一条消息是 `XFileChunks`，或是 `FIChunks` 模式的 `FileInvitation`，则在主连接中支持文件分片。
