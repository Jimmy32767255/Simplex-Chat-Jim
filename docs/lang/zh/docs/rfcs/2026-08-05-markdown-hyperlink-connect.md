| 中文 | [EN](/docs/rfcs/2026-08-05-markdown-hyperlink-connect.md) |

# 通过写成 markdown 超链接的 SimpleX 链接建立连接

## 问题

把写成 markdown 超链接的短 SimpleX 链接——`[label](https://smp6.simplex.im/a#...)`——粘贴到会话列表搜索、新会话面板搜索或"点按粘贴链接"中时，会报"Invalid connection link"而不是建立连接。

## 原因

`markdownP` 把这类链接解析为单个片段（fragment），其 `format` 是 `SimplexLink`，但其 `text` 是整个 markdown 源文本：

```
[{"format":{"type":"simplexLink","showText":"label","linkType":"contact",
  "simplexUri":"simplex:/a#...?h=smp6.simplex.im","smpHosts":["smp6.simplex.im"]},
  "text":"[label](https://smp6.simplex.im/a#...)"}]
```

`strConnectTarget` 返回该 `text` 作为用于连接的字符串。对裸链接来说 `text` 就是链接本身，所以能正常工作；对超链接来说它是 `[label](link)`，核心会以 `InvalidConnReq` 拒绝。

## 设计

当片段来自超链接解析器时，使用 `simplexUri`（解析器已解析出的链接）；否则继续使用 `text`：

```
text = if showText != null then simplexUri else text
```

`showText` 是精确的判别条件，不是启发式：`simplexUriFormat` 只在 `sowLinkP`（超链接解析器）中以 `Just t` 被调用，在 `wordMD`（裸链接）中以 `Nothing` 被调用。以此为门槛，所有裸链接路径保持不变。

这也与 chat item 渲染器解析同一格式的方式一致——`TextItemView.kt` 在 `showText` 存在时取 `simplexUri`，从不取片段的 `text`。`strConnectTarget` 一直是例外。

## 范围

仅限短链接。`sowLinkP` 拒绝超链接内嵌完整链接（`fail "full SimpleX link in hyperlink"`），因此 `[label](full-link)` 不会产生任何格式化，也不会进入这段代码——它仍然像以前一样被当作搜索文本。裸的完整链接不受影响。
