| 中文 | [EN](/docs/CLI.md) |

---
title: Terminal CLI
revision: 31.01.2023
---

| 更新于 31.01.2023 | 语言: 中文, [EN](/docs/CLI.md), [FR](/docs/lang/fr/CLI.md), [CZ](/docs/lang/cs/CLI.md), [PL](/docs/lang/pl/CLI.md) |

# SimpleX Chat Linux/MacOS/Windows 终端（控制台）应用

## 目录

- [终端聊天功能](#terminal-chat-features)
- [安装](#🚀-installation)
  - [下载聊天客户端](#download-chat-client)
    - [Linux 和 MacOS](#linux-and-macos)
    - [Windows](#windows)
  - [从源码构建](#build-from-source)
    - [使用 Docker](#using-docker)
    - [在任意操作系统上使用 Haskell](#in-any-os)
- [使用](#usage)
  - [运行聊天客户端](#running-the-chat-client)
  - [通过 Tor 访问消息服务器](#access-messaging-servers-via-tor-beta)
  - [如何使用 SimpleX chat](#how-to-use-simplex-chat)
  - [群组](#groups)
  - [发送文件](#sending-files)
  - [用户联系地址](#user-contact-addresses)
  - [访问聊天历史](#access-chat-history)

## 终端聊天功能

- 在同一个终端窗口中与多人进行一对一聊天。
- 群组消息。
- 向联系人和群组发送文件。
- 用户联系地址——通过多次使用的联系人链接建立连接。
- 消息持久保存在本地 SQLite 数据库中。
- 自动填充接收者名称——一旦连接建立，只需输入消息即可回复发送者。
- 应用内置并预配置了演示 SMP 服务器——你也可以[部署自己的服务器](https://github.com/simplex-chat/simplexmq#using-smp-server-and-smp-agent)。
- 没有全局身份，服务器也看不到任何名称，确保你的联系人和对话完全私密。
- 两层端到端加密（双工连接使用 double-ratchet，配合基于临时 Curve448 密钥的 X3DH 密钥协商；SMP 队列使用 NaCl crypto_box，配合 Curve25519 密钥），以及接收者密钥的带外传递（见[如何使用 SimpleX chat](#how-to-use-simplex-chat)）。
- 消息完整性校验（通过包含先前消息的摘要）。
- SMP 服务器使用自动生成的 Ed448 密钥对每条命令/消息进行身份验证。
- TLS 1.3 传输加密。
- 从 SMP 服务器到接收者的消息附加加密，以降低流量关联性。

参与密钥交换的公钥不作为身份使用，它们是为每个联系人随机生成的。

技术细节参见[所使用的加密原语](https://github.com/simplex-chat/simplexmq/blob/master/protocol/overview-tjr.md#encryption-primitives-used)。

<a name="🚀-installation"></a>

## 🚀 安装

### 下载聊天客户端

#### Linux 和 MacOS

要**安装**或**更新** `simplex-chat`，请运行安装脚本。使用以下 cURL 或 Wget 命令：

```sh
curl -o- https://raw.githubusercontent.com/Jimmy32767255/Simplex-Chat-Jim/stable/install.sh | bash
```

```sh
wget -qO- https://raw.githubusercontent.com/Jimmy32767255/Simplex-Chat-Jim/stable/install.sh | bash
```

聊天客户端下载完成后，即可在终端中使用 `simplex-chat` 命令运行它。

也可以从[最新稳定版发布](https://github.com/Jimmy32767255/Simplex-Chat-Jim/releases)手动下载适合你系统的聊天程序二进制文件，并按下文使其可执行。

```sh
chmod +x <binary>
mv <binary> ~/.local/bin/simplex-chat
```

（或 `PATH` 中任何其他你偏好的位置。）

在 MacOS 上还需要[允许 Gatekeeper 运行它](https://support.apple.com/en-us/HT202491)。

#### Windows

```sh
move <binary> %APPDATA%/local/bin/simplex-chat.exe
```

### 从源码构建

> **请注意：** 构建应用请使用 [stable 分支](https://github.com/Jimmy32767255/Simplex-Chat-Jim/tree/stable)的源码。

#### 使用 Docker

在 Linux 上，可以使用 [docker build 自定义输出](https://docs.docker.com/engine/reference/commandline/build/#custom-build-outputs)构建聊天程序：

```shell
git clone git@github.com:Jimmy32767255/Simplex-Chat-Jim.git
cd simplex-chat
git checkout stable
DOCKER_BUILDKIT=1 docker build --output ~/.local/bin .
```

> **请注意：** 如果遇到 `` version `GLIBC_2.28' not found `` 错误，请使用 `haskell:8.10.7-stretch` 基础镜像重新构建（在你本地的 [Dockerfile](/Dockerfile) 中修改它）。

#### 在任意操作系统上

1. 安装 [Haskell GHCup](https://www.haskell.org/ghcup/)、GHC 9.6.3 和 cabal 3.10.1.0：

```shell
curl --proto '=https' --tlsv1.2 -sSf https://get-ghcup.haskell.org | sh
```

可以使用 `ghcup tui` 检查或添加 GHC 和 cabal 版本。

2. 克隆源码：

```shell
git clone git@github.com:Jimmy32767255/Simplex-Chat-Jim.git
cd simplex-chat
git checkout stable
# 或构建特定版本：
# git checkout v5.3.0-beta.8
```

`master` 是开发分支，可能包含不稳定的代码。

3. 准备系统：

在 Linux 上：

```shell
apt-get update && apt-get install -y build-essential libgmp3-dev zlib1g-dev
cp scripts/cabal.project.local.linux cabal.project.local
```

在 Mac 上：

```
brew install openssl@3.0
cp scripts/cabal.project.local.mac cabal.project.local
```

可能需要修改 cabal.project.local，使其指向实际的 openssl 位置。

4. 构建应用：

```shell
cabal update
cabal install simplex-chat
```

## 使用

### 运行聊天客户端

启动聊天客户端，请在终端运行 `simplex-chat`。

默认情况下，应用数据目录创建在主目录中（`~/.simplex`，Windows 上为 `%APPDATA%/simplex`），并在其中初始化两个 SQLite 数据库文件 `simplex_v1_chat.db` 和 `simplex_v1_agent.db`。

要为数据库文件指定不同的文件路径前缀，使用 `-d` 命令行选项：

```shell
$ simplex-chat -d alice
```

例如运行上述命令，会在当前目录创建 `alice_v1_chat.db` 和 `alice_v1_agent.db` 数据库文件。

三个默认 SMP 服务器托管在 Linode 上——它们已[在应用中预配置](https://github.com/Jimmy32767255/Simplex-Chat-Jim/blob/stable/src/Simplex/Chat/Options.hs#L42)。

如果你部署了自己的 SMP 服务器，可以通过 `-s` 选项配置客户端：

```shell
$ simplex-chat -s smp://LcJUMfVhwD8yxjAiSaDzzGF3-kLG4Uh0Fl_ZIjrRwjI=@smp.example.com
```

服务器地址前的 Base64url 编码字符串是服务器的离线证书指纹，客户端会在 TLS 握手期间对其进行校验。

你仍然可以使用默认或其他任何服务器与他人交流——该选项只影响你发起连接时消息队列所在的位置（回复队列可以位于另一台服务器上，由对方的客户端设置）。

运行 `simplex-chat -h` 查看所有可用选项。

### 通过 Tor 访问消息服务器

安装 Tor 并将其作为 SOCKS5 代理运行在 9050 端口，例如在 Mac 上：

```
brew install tor
brew services start tor
```

使用 `-x` 选项通过 Tor 访问服务器：

```
simplex-chat -x
```

也可以使用 `--socks-proxy=ipv4:port` 或 `--socks-proxy=:port` 选项配置 SOCKS5 代理的主机和端口，例如代理运行在其他主机或端口上时。

### 如何使用 SimpleX chat

启动聊天后，系统会提示你输入 "display name"（显示名称）和可选的 "full name"（全名）来创建本地聊天个人资料。显示名称是联系人用来称呼你的别名——它不唯一，也不充当全局身份。如果某些联系人选择了相同的显示名称，聊天客户端会在其本地显示名称后添加数字后缀。

下图展示了如何连接联系人并发送消息：

<div align="center">
  <img align="center" src="/docs/images/how-to-use-simplex.svg">
</div>

设置好本地个人资料后，输入 `/c`（即 `/connect`）创建新连接并生成邀请。通过任何其他渠道将此邀请发送给你的联系人。

你可以多次输入 `/connect` 创建多个邀请，并将这些邀请发送给你想连接的对应联系人。

邀请只能使用一次，即使它被截获，一旦你的联系人确认连接已建立，攻击者也无法利用它通过该队列向你发送消息。邀请格式的说明参见 agent protocol 的[连接请求](https://github.com/simplex-chat/simplexmq/blob/master/protocol/agent-protocol.md#connection-request)。

收到邀请的联系人应输入 `/c <invitation>` 接受连接。这将建立连接，双方都会收到通知。

之后使用 `@<name> <message>` 命令发送消息。你也可以直接开始输入消息，发送给最近联系的那位联系人。

在聊天中使用 `/help` 查看可用命令列表。

### 群组

使用 `/g <group>` 创建群组，然后用 `/a <group> <name>` 添加联系人。之后输入 `#<group> <message>` 向群组发送消息。使用 `/help groups` 查看其他命令。

![simplex-chat](/images/groups.gif)

> **请注意**：群组不存储在任何服务器上，它们在应用数据库中维护为一个成员列表，消息将发送给这些成员。

### 发送文件

使用 `/f @<contact> <file_path>` 向联系人发送文件——接收者需要先接受，文件才会发送。使用 `/help files` 查看其他命令。

![simplex-chat](/images/files.gif)

使用 `/f #<group> <file_path>` 向群组发送文件。

### 用户联系地址

作为一次性邀请链接的替代方案，你可以使用 `/ad`（即 `/address`）创建长期地址。创建的地址可以通过任何渠道分享，其他用户可以将其作为链接、使用 `/c <user_contact_address>` 发起联系人请求。

使用 `/ac <name>` 和 `/rc <name>` 命令接受或拒绝收到的请求。

用户地址是"长期"的，即它是一个可多次使用的连接链接——在用户删除它之前一直可用；删除后所有已建立的连接仍保持活跃（与电子邮件不同，更换地址不会导致别人无法给你发消息）。

使用 `/help address` 查看其他命令。

![simplex-chat](/images/user-addresses.gif)
