---
title: 验证与复现构建
permalink: /reproduce/index.html
revision: 19.12.2025
---

| 中文 | [EN](/docs/REPRODUCE.md) |

# 验证与复现发布构建

- [获取发布签名密钥](#obtain-release-signing-key)
- [验证发布签名](#verify-release-signature)
- [如何复现构建](#how-to-reproduce-builds)
   - [服务器二进制文件](#server-binaries)
   - [Linux 桌面应用与 CLI](#linux-desktop-apps-and-cli)
   - [Android 应用](#android-apps)

## 获取发布签名密钥

要验证 `_sha256sums` 或 apk 的签名，你需要获取签名密钥。可以从密钥服务器获取：

```sh
gpg --keyserver hkps://keys.openpgp.org --search build@simplex.chat
gpg --keyserver hkps://keyserver.ubuntu.com --search build@simplex.chat
```

```sh
gpg --list-keys build@simplex.chat
```

获取签名密钥后，请验证其指纹是否为：

```
BBDF 7BDA D154 8B16 836A F5B9 D53B DFD1 53C3 66BA
```

此外，请将密钥指纹与以下来源进行比对：

- [simplexchat.eth](https://app.ens.domains/simplexchat.eth)（发布密钥记录）
- [Mastodon](https://mastodon.social/@simplex)（个人资料）
- [Reddit](https://www.reddit.com/r/SimpleXChat/)（侧边栏）

你可以将导入的密钥设为"终极信任"：

```sh
echo -e "trust\n5\ny\nquit" | gpg --command-fd 0 --edit-key build@simplex.chat
```

## 验证发布签名

**Linux 桌面应用与 CLI**：

下载包含可执行文件哈希的文件及其签名。例如，要验证 `v6.5.0-beta.3` 发布版本：

```sh
curl -LO 'https://github.com/Jimmy32767255/Simplex-Chat-Jim/releases/download/v6.5.0-beta.3/_sha256sums.asc'
curl -LO 'https://github.com/Jimmy32767255/Simplex-Chat-Jim/releases/download/v6.5.0-beta.3/_sha256sums'
```

验证签名：

```sh
gpg --verify _sha256sums.asc _sha256sums
```

**Android APK**：

下载 APK 文件及其签名。例如，要验证 `v6.5.0-beta.3` 发布版本：

```sh
curl -LO 'https://github.com/Jimmy32767255/Simplex-Chat-Jim/releases/download/v6.5.0-beta.3/simplex-aarch64.apk'
curl -LO 'https://github.com/Jimmy32767255/Simplex-Chat-Jim/releases/download/v6.5.0-beta.3/_simplex-aarch64.apk.asc'
curl -LO 'https://github.com/Jimmy32767255/Simplex-Chat-Jim/releases/download/v6.5.0-beta.3/simplex-armv7a.apk'
curl -LO 'https://github.com/Jimmy32767255/Simplex-Chat-Jim/releases/download/v6.5.0-beta.3/_simplex-armv7a.apk.asc'
```

验证签名：

```sh
gpg --verify _simplex-armv7a.apk.asc simplex-armv7a.apk
gpg --verify _simplex-aarch64.apk.asc simplex-aarch64.apk
```

## 如何复现构建

要复现构建，你必须具备：

- Linux 机器
- `x86-64` 架构
- 已安装 `docker`、`curl` 和 `git`

### 服务器二进制文件

1. 下载脚本：

   ```sh
   curl -LO 'https://raw.githubusercontent.com/simplex-chat/simplexmq/refs/heads/master/scripts/simplexmq-reproduce-builds.sh'
   ```

2. 赋予可执行权限：

   ```sh
   chmod +x simplexmq-reproduce-builds.sh
   ```

3. 使用所需的标签执行脚本：

   ```sh
   ./simplexmq-reproduce-builds.sh 'v6.3.1'
   ```

   该脚本会执行以下步骤（请审阅脚本以确认）：

   1) 在 docker 容器中构建该发布版本的全部服务器二进制文件。
   2) 从同一个 GitHub release 下载二进制文件，并与本地构建的二进制文件进行比对。
   3) 如果全部匹配，则生成包含其校验和的 _sha256sums 文件。

   这需要一段时间。

4. 编译完成后，你会看到一个以标签和仓库名命名的文件夹（例如 `v6.3.1-simplexmq`），其中包含两个子文件夹：

   ```sh
   ls v6.3.1-simplexmq
   ```

   ```sh
   from-source  prebuilt  _sha256sums
   ```

   文件 _sha256sums 包含所有构建的哈希值——你可以将其与 GitHub release 中的同名文件进行比对。

### Linux 桌面应用与 CLI

1. 下载脚本：

   ```sh
   curl -LO 'https://raw.githubusercontent.com/Jimmy32767255/Simplex-Chat-Jim/refs/heads/master/scripts/simplex-chat-reproduce-builds.sh'
   ```

2. 赋予可执行权限：

   ```sh
   chmod +x simplex-chat-reproduce-builds.sh
   ```

3. 使用所需的标签执行脚本：

   ```sh
   ./simplex-chat-reproduce-builds.sh 'v6.4.8'
   ```

   该脚本会执行以下步骤（请审阅脚本以确认）：

   1) 在 docker 容器中构建该发布版本的全部 Linux CLI 与桌面二进制文件。
   2) 从同一个 GitHub release 下载二进制文件，并与本地构建的二进制文件进行比对。
   3) 如果全部匹配，则生成包含其校验和的 _sha256sums 文件。

   这需要一段时间。

4. 编译完成后，你会看到一个以标签和仓库名命名的文件夹（例如 `v6.4.8-simplex-chat`），其中包含两个子文件夹：

   ```sh
   ls v6.4.8-simplex-chat
   ```

   ```sh
   from-source  prebuilt  _sha256sums
   ```

   文件 _sha256sums 包含所有构建的哈希值——你可以将其与 GitHub release 中的同名文件进行比对。

### Android 应用

除基本要求外，Android 构建还需要：

- 约 150gb 的磁盘空间
- 约 20 小时来构建所有架构（取决于核心数量）
- 至少 16gb 的内存

1. 下载脚本：

   ```sh
   curl -LO 'https://raw.githubusercontent.com/Jimmy32767255/Simplex-Chat-Jim/refs/heads/master/scripts/simplex-chat-reproduce-builds-android.sh'
   ```

2. 赋予可执行权限：

   ```sh
   chmod +x simplex-chat-reproduce-builds-android.sh
   ```

3. 使用所需的标签执行脚本：

   ```sh
   ./simplex-chat-reproduce-builds-android.sh 'v6.5.0-beta.3'
   ```

   该脚本会执行以下步骤（请审阅脚本以确认）：

   1) 下载 GitHub 上的 APK，并检查其是否使用有效密钥签名。
   2) 在 docker 容器中构建 Android APK。
   3) 通过把下载的 APK 的签名复制到本地构建的 APK 上来比较发布版本。
   4) 如果构建结果逐位一致，则输出该标签已被复现的消息。

   这需要一段时间。
