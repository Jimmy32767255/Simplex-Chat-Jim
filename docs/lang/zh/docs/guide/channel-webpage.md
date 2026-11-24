---
title: 频道网页
---
| 中文 | [EN](/docs/guide/channel-webpage.md) |

# 频道网页

频道网页会在网络上展示你的频道的预览：频道名称、描述、最近的消息和订阅者数量。访客可以在订阅之前了解频道的内容，页面还提供“加入”按钮以及下载应用的链接。

你频道的聊天中继会将频道内容发布为一个小文件，一个现成的脚本会将它渲染在你的网页上。要进行设置，请复制应用生成的代码，并将其粘贴到你托管的网页中。

## 你需要什么

频道网页可以由频道的**所有者**设置，前提是频道的聊天中继支持网页功能。如果不支持，应用会显示“所使用的聊天中继不支持网页。”,并且不会生成代码。

你还需要一个可以发布 HTML 页面的地方：自己的网站或任何静态托管服务。

## 第 1 步：打开频道网页设置

打开频道，在聊天工具栏中点击其名称以打开频道信息。聊天工具栏在 iOS 上位于顶部，在 Android 和桌面上默认位于底部。向下滚动到**高级选项**，点击**频道网页**。此按钮仅对频道所有者显示。

## 第 2 步：在构建页面时允许嵌入

打开**允许任何人嵌入**，然后点击**保存并通知订阅者**（iOS）或**保存**（Android 和桌面）。在 Android 和桌面上，应用会在点击**保存**后关闭屏幕：请再次点击**频道网页**进入下一步。

开启此选项后，中继会将你的频道预览提供给任何页面，因此你可以在页面所在的任何地方进行构建和测试，而不必先绑定到某个域名。暂时将网页 URL 留空；在你设置之前，订阅者不会看到任何内容。

## 第 3 步：复制代码

在**网页代码**下方你会看到类似下面的代码片段。点击**复制代码**。

```html
<div data-simplex-channel-preview
  data-channel-link="https://smp15.simplex.im/c#Q-uRqD9tDixMf4Cd6UByeNN5nyIKkrgs4WaLlTnbjXs"
  data-channel-id="kFXapqMZpdFGZFKXDibQPpDHV4aeA4x9dUk-PNKl1LA="
  data-relay-domains="relay1.example.com"
  data-app-download-buttons="on"
  data-color-scheme="light"
></div>
<script src="https://simplex.chat/js/channel-preview.js"></script>
```

所有与你的频道相关的信息都已包含在代码中：频道链接、频道 ID，以及提供预览的中继域名。无需编辑这些值。

## 第 4 步：将代码添加到页面并进行测试

将代码片段粘贴到你要发布的页面中。下面是一个完整的极简页面：

```html
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>My Channel</title>
  <style>
    * { margin: 0; padding: 0; box-sizing: border-box; }
    html, body { height: 100%; }
    [data-simplex-channel-preview] { height: 100%; }
  </style>
</head>
<body>
  <div data-simplex-channel-preview
    data-channel-link="https://smp15.simplex.im/c#Q-uRqD9tDixMf4Cd6UByeNN5nyIKkrgs4WaLlTnbjXs"
    data-channel-id="kFXapqMZpdFGZFKXDibQPpDHV4aeA4x9dUk-PNKl1LA="
    data-relay-domains="relay1.example.com"
    data-app-download-buttons="on"
  ></div>
  <script src="https://simplex.chat/js/channel-preview.js"></script>
</body>
</html>
```

发布该页面并在浏览器中打开它。频道预览会显示在 `<div>` 所在的位置。由于嵌入仍然开放，无论你从哪个地址测试它都能加载，因此你可以调整页面直到满意为止。

## 第 5 步：设置网页 URL 并锁定

页面正常工作后，回到应用中的**频道网页**：

- 在**输入网页 URL**下，输入页面发布的地址，例如 `https://example.com/my-channel`。
- 如果你不想让其他网站显示你的频道预览，请关闭**允许任何人嵌入**。如果你希望任何人都能嵌入，则保持开启。
- 点击**保存并通知订阅者**（iOS）或**保存**（Android 和桌面）。

该 URL 现在会作为链接显示在你的频道信息中，所有订阅者都可以看到。如果你关闭了嵌入，中继也会将预览限制在你的域名内。

## 自定义预览

你可以向 `<div>` 添加可选的 `data-*` 属性来改变其外观。只有 `data-channel-id` 和 `data-relay-domains` 是必需的，而这两项都已经包含在生成的代码中。

| 属性 | 取值 | 默认值 | 作用 |
| --- | --- | --- | --- |
| `data-channel-id` | 频道 ID（来自应用） | 无 | 必需。标识要加载的频道。 |
| `data-relay-domains` | 逗号分隔的域名 | 无 | 必需。提供预览的中继域名，按顺序尝试。 |
| `data-channel-link` | 频道链接 | 无 | 启用“加入”按钮和二维码。推荐使用。 |
| `data-app-download-buttons` | `on`、`off` | `on` | 显示或隐藏应用下载按钮。 |
| `data-color-scheme` | `light`、`dark`、`site` | `light` | 颜色主题。`site` 跟随你页面的主题（当父元素具有 `dark` CSS 类时使用深色样式）。 |
| `data-light-background` | CSS 颜色 | `#ffffff` | 浅色模式下的背景颜色。 |
| `data-dark-background` | CSS 颜色 | `#000832` | 深色模式下的背景颜色。 |
| `data-relay-scheme` | `https`、`http` | `https` | 从中继加载预览所用的协议。保持为 `https`。 |
| `data-top-offset` | 像素数 | `0` | 预览上方保留的空间，例如用于页面的固定页头。 |

例如，下面是一个自定义背景色且隐藏下载按钮的深色主题：

```html
<div data-simplex-channel-preview
  data-channel-link="https://smp15.simplex.im/c#Q-uRqD9tDixMf4Cd6UByeNN5nyIKkrgs4WaLlTnbjXs"
  data-channel-id="kFXapqMZpdFGZFKXDibQPpDHV4aeA4x9dUk-PNKl1LA="
  data-relay-domains="relay1.example.com,relay2.example.com"
  data-app-download-buttons="off"
  data-color-scheme="dark"
  data-dark-background="#001a4d"
></div>
<script src="https://simplex.chat/js/channel-preview.js"></script>
```

## 需要了解的事项

预览会自动更新。中继会定期重新发布频道内容，因此页面无需你做任何更改即可获取新消息。它是一个只读快照，访客无法在其中发帖。

只包含频道已公开显示的内容：最近的消息、成员显示名称和头像、表情回应以及订阅者数量。已删除和阅后即焚消息永远不会发布。

如果你的频道有多个支持网页功能的中继，所有中继都会列在 `data-relay-domains` 中。脚本会按顺序尝试它们，因此即使某个中继不可用，预览仍然可以加载。

## 如果出现问题

如果预览区域显示“加载频道预览失败。”,请检查页面是否托管在你第 5 步中设置的 URL 所在的同一域名上，或者在你解决问题期间重新打开**允许任何人嵌入**。中继只允许该域名加载预览。

如果应用显示“所使用的聊天中继不支持网页。”,说明你频道的中继尚不支持此功能，因此无法生成代码。

如果找不到**频道网页**按钮，请记住它只对频道所有者显示。
