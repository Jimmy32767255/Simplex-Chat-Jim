| 中文 | [EN](/docs/TRANSLATIONS.md) |
---
title: 参与 SimpleX 应用翻译
revision: 19.03.2023
---

| 19.03.2023 | [EN](/docs/TRANSLATIONS.md), [CZ](/docs/lang/cs/TRANSLATIONS.md), [FR](/docs/lang/fr/TRANSLATIONS.md), [PL](/docs/lang/pl/TRANSLATIONS.md) |

# 参与 SimpleX Chat 翻译

非常感谢你有兴趣翻译 SimpleX Chat——这有助于让更多用户使用它，我们非常感谢你的帮助。

翻译需要投入大量时间——大多数人起初都会低估这一点——而且随着应用的开发，还需要持续维护。

创建本文档是为了加快这一过程，并分享我们在使用 Weblate（我们用于界面翻译的平台）时发现的一些重要"坑"。

## 开始翻译之前

1. 在 Weblate 注册账户时，请使用你在 GitHub 上使用的同一个邮箱——这样你的贡献会与你的 GitHub 账户关联，在某些情况下可能对你有帮助。翻译发布给用户后，我们会把你的账户名加入[译者列表](https://github.com/Jimmy32767255/Simplex-Chat-Jim#translate-the-apps)，除非你要求我们不要这样做。

2. 在开始翻译之前，需要通过 Weblate 签署一份简单的贡献者许可协议——这是为了避免围绕知识产权产生任何冲突。该协议副本也[在此处](https://github.com/simplex-chat/cla/blob/master/CLA.md)提供。

3. 我们还可以把你加入译者群组，方便提问和获取更新——请通过聊天联系开发者（你刚安装应用时即可联系，或稍后通过应用设置中的"发送问题和想法"联系）。

## 翻译流程

先翻译 Android 应用、再翻译 iOS 应用会更容易，因为 Android 应用的字符串被设置为 iOS 应用的词汇表。

步骤如下：

1. [你在 Weblate 中翻译 Android 应用](#translating-android-app)。
2. [我们审核并发布 Android 应用翻译](#releasing-android-app-translations)。
3. 你在应用中检查翻译并修正错误。
4. [你在 Weblate 中翻译 iOS 应用](#translating-ios-app)。
5. 我们审核并发布 iOS 应用翻译。

### 翻译 Android 应用

1. 无论是进行最耗时的初始翻译，还是之后添加新字符串，请都从 [Android 应用](https://hosted.weblate.org/projects/simplex-chat/android/)开始。首先，iOS 的字符串出现在 Weblate 中可能会有延迟，因为它们在可见之前需要我们手动操作一步。其次，Android 应用被设置为 iOS 应用的词汇表，所有字符串中有 2/3 只需两次点击即可从 Android 复制到 iOS（仍然需要一些时间，遗憾的是 Weblate 没有把这一步自动化）。

2. 有些字符串不需要翻译，但仍需复制过去——Weblate 界面中有一个按钮可以完成这一操作：

<img src="./images/weblate_1.png" alt="weblate: 将源文复制为翻译" width="100%">

3. Weblate 还提供自动建议，可以加快翻译速度。有时可以直接使用，有时需要稍加修改——点击即可在翻译中使用它们。

4. 另外请注意字符串的 Key（位于屏幕右侧）——当含义不清楚时，它可能提示这个字符串的含义。例如，"Additional accent"（含义不清）对应的 key 是 "color_primary_variant"（稍微更清楚一点，表示应用中使用的一种颜色）。

5. Android 应用的所有字符串翻译完成后，请通读检查，确保风格和语言一致，使相同词语在类似的用户操作中始终使用一致的译法，就像英文原文那样。有时英文只用一个词，而你不得不使用不同的词语，请在类似语境中尽量一致地使用这些选择，以便最终用户更容易使用。

另外，请在 Weblate 的 _Browse_ 模式下使用 Chrome 浏览器和 *Translate to English*（翻译成英文）功能检查反向翻译——我们在翻译发布之前也会这样做。请修正所有错误，并在反向翻译差异较大确实合理的情况下添加注释——这会让审核快很多。

### 发布 Android 应用翻译

Android 应用翻译完成后，请告知我们。

我们随后会：
  - 审核所有翻译并提出修改建议——这也需要一些时间 :)
  - 将它们合并到源代码中——合并期间 Weblate 会锁定，无法修改。
  - 为 iOS 和 Android 应用创建 beta 版本——我们还可以把你加入内部测试者群组，让你比其他人更早安装这些应用。
  - 发布给我们的 beta 用户——有一千多人在使用我们的 beta 版本。
  - 正式发布应用，并在公告中加入新语言。

### 翻译 iOS 应用

1. 翻译 [iOS 应用](https://hosted.weblate.org/projects/simplex-chat/ios/)时，很大一部分字符串是完全相同的——可以在词汇表区域一键复制。可以这么做的直观提示是整个源字符串以黄色高亮显示。许多其他字符串非常相似，只是插值语法或粗体的使用方式不同——只需极少修改。还有一些字符串是 iOS 平台独有的——需要单独翻译。

2. 请按照与 Android 相同的方式检查 iOS 翻译，并在可以提交审核时告知我们——我们会为 iOS 应用重复同样的流程。

非常感谢！这是一项巨大的工作量，也是对 SimpleX 网络发展的巨大帮助。

<img src="./images/weblate_2.png" alt="weblate: 自动建议" width="100%">

## 常见翻译错误

1. "chat" 一词根据语境有几种不同含义。它可以指"SimpleX Chat 应用"（例如在 Start/stop chat 中），也可以指"一个单独的会话"。含义不清楚时请提问，我们会不断增加翻译说明。

2. 请按原始字符串使用复数和单数，否则可能改变含义。例如，有些设置应用于所有联系人，有些只应用于单个联系人，如果两种情况都使用复数，会让人困惑。

3. 应用使用 "Passcode" 进行访问，而不是 "password"——在许多语言中它被译为"访问码"。数据库使用 "Passphrase"——在许多语言中它被译为"密码"。请一致地使用这些词。

4. 成员"角色（role）"。这个词指的是用户拥有的权限集合，可以是 "owner"（所有者）、"admin"（管理员）、"member"（成员）或 "observer"（观察者，最低权限，只允许阅读消息和添加消息回应）。把它译为"身份"或"职能"可能不正确。

5. "Moderate" / "moderated"。这两个词分别表示"删除其他成员的消息"和"已被管理员删除"。当成员向群组发送不合适的消息时会用到这一功能。许多语言中都有类似的词。

## 我们如何审核翻译

为了验证翻译的正确性，我们会通过在 Google Chrome 浏览器中以 "Translate to English" 模式浏览 Weblate 页面来审核反向翻译。例如，为了审核 Android 界面的德语翻译，我们团队中的某位成员浏览了[这 68 个页面](https://hosted.weblate.org/browse/simplex-chat/android/de/)。

我们并不要求反向翻译与原文完全相同——这很少发生——只要求它大体正确。

如果你能提前用同样的方式自查，并对反向翻译完全不同的情况（可能存在合理的情形）添加注释，审核会容易得多。

## 接下来做什么

1. 应用更新时，我们会在译者群组发布更新。你完全没有义务翻译这些新增的字符串。但如果你能翻译，我们非常感激——当用户依赖你的翻译时，应用的新增部分未翻译会明显降低用户体验。

2. 你还可以通过翻译[我们的网站](https://simplex.chat)（也可[通过 Weblate](https://hosted.weblate.org/projects/simplex-chat/website/)）和/或 [GitHub 文档](https://github.com/Jimmy32767255/Simplex-Chat-Jim/tree/master/docs/lang)（这只能通过 git 完成），进一步帮助 SimpleX 在你的国家/语言群体中的推广。

3. 此外，如果你想成为你所在语言用户群组的版主/管理员，应用翻译完成后我们可以托管这样的群组——我们正在准备社区准则，并在应用中添加一些管理工具，计划于 3 月发布的 v4.6 中上线。


再次非常感谢你帮助我们发展 SimpleX Chat！

Evgeny，SimpleX Chat 创始人。
