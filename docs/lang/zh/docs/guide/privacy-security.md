---
title: 隐私与安全
---
| 中文 | [EN](/docs/guide/privacy-security.md) |

# 隐私与安全

SimpleX Chat 的默认配置旨在平衡隐私、安全和便利性。你可能需要更改默认选项。

本页列出了影响隐私和安全的主要功能和选项。

## 隐私与安全设置

这些设置位于[你的隐私](/docs/guide/app-settings.md#privacy-and-security)设置中。

## 端到端加密

私聊和群组受端到端加密保护。会话开始时，应用会显示：“消息、文件和通话受具有完美前向保密性、不可否认性和防入侵恢复的**端到端加密**保护。”在采用抗量子加密的私聊中，它显示**抗量子端到端加密**。

频道中的消息不是端到端加密的：“聊天中继可以看到这些消息。”参见[频道的工作原理](/docs/guide/channels.md#how-channels-work)。

## 安全码验证

<img src="/images/privacy-security-verify-code.png" alt="iOS 上的安全码" width="288">

SimpleX Chat 总是通过经由独立渠道传递的链接建立连接，因此服务器无法替换加密密钥。在某些场景中，邀请链接可能在传输途中被替换（MITM 攻击）。为防范此类攻击，你应与联系人验证安全码：

- 打开与该联系人的会话
- 在聊天工具栏中点击联系人名称
- 点击“验证安全码”
- 请你的联系人进行同样的操作
- 如果你和你的联系人的安全码相同，则连接是安全的

可以通过以下方式之一进行验证：

- 其中一方可以扫描对方设备上的安全码（iOS 和 Android），如果码匹配，扫描方的设备会将该联系人标记为已验证。
- 如果你信任联系人关于码已验证的确认，也可以直接点击标记为已验证。
- 你还可以在语音通话中朗读安全码。

你可以用同样的方式验证群组成员的安全码，在成员的信息中操作。

更多信息请阅读[这篇文章/blog/20230103-simplex-chat-v4.4-disappearing-messages.md。

## 数据库口令

安装后，应用会为聊天数据库生成一个随机口令，并将其安全地存储在钥匙串（iOS）或 Keystore（Android，可用时使用安全硬件）中。桌面应用在创建第一个资料时会提议设置你自己的口令，如果跳过，则会将随机口令以明文存储在应用设置中。你可以在[数据库口令与导出](/docs/guide/managing-data.md#database-passphrase)设置中设置自己的口令，也可以将其从设备上移除——此时你每次启动应用都需要输入口令，且通知可能受到限制。

## 隐身模式

此功能在你为连接选择它时，为新联系人或群组生成一个随机资料名称。更多信息请阅读[隐身模式](/docs/guide/app-settings.md#incognito)。

## 隐藏资料

此功能允许使用密码隐藏你的部分聊天资料。更多信息请阅读[隐藏和静音聊天资料](/docs/guide/chat-profiles.md#hiding-and-muting-chat-profiles)。

## 网络设置

[传输隔离（BETA）](/docs/guide/app-settings.md#transport-isolation-beta)允许将每个聊天资料的流量（默认）或你与每个联系人的流量隔离在不同的 TCP 连接中（在 Android 和桌面上还包括 Tor 电路）。

默认使用[私有消息路由](/docs/guide/app-settings.md#advanced-network-settings)：“为保护你的 IP 地址，私有路由使用你的 SMP 服务器来传递消息。”

**保护 IP 地址**（位于**你的隐私** > **更多隐私**）会让应用要求你确认从未知文件服务器下载文件，除非你使用 SOCKS 代理或服务器的 .onion 地址。默认开启。

## 使用 Tor

要通过 Tor 连接 SMP 中继（消息服务器），你需要安装 Orbot 应用或其他提供通往 Tor 网络的 SOCKS 代理的应用。

Android：使用 Orbot 应用作为 SOCKS 代理（端口 9050，默认），并启用[使用 SOCKS 代理](/docs/guide/app-settings.md#use-socks-proxy)。

桌面：以相同方式使用通往 Tor 网络的 SOCKS 代理。

iOS：使用 Orbot 应用作为 VPN 提供商并启用 VPN，或在[高级网络设置](/docs/guide/app-settings.md#advanced-network-settings)中设置通往 Tor 的 SOCKS 代理。

你还可以通过[使用 .onion 主机选项](/docs/guide/app-settings.md#use-onion-hosts)更改使用的服务器地址。

通话不通过 SOCKS 代理连接。
