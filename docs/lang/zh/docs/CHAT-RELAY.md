| 中文 | [EN](/docs/CHAT-RELAY.md) |

---
title: Hosting your own Chat Relay
revision: 28.07.2026
templateEngineOverride: md
---

# 自建 Chat Relay

Chat relay（聊天中继）用于在 SimpleX 网络中投递频道消息。关于频道的更多内容可阅读这篇[白皮书](https://github.com/Jimmy32767255/Simplex-Chat-Jim/blob/master/docs/protocol/channels-overview.md)和这篇[博客文章](https://simplex.chat/blog/20260430-simplex-channels-v6-5-consortium-crowdfunding-freedom-of-speech.html)。

chat relay 是以中继模式（`--relay`）运行的 SimpleX Chat CLI（`simplex-chat`）。它拥有自己的个人资料（显示名称和图片）和自己的地址，除了投递消息之外，还可以为其投递的频道生成用于 Web 预览的数据。

本指南介绍如何在 Linux 服务器上部署 chat relay、如何运行它，以及（可选）如何配置 [Caddy](https://caddyserver.com) 来提供频道 Web 预览所需的数据。

> **请注意**：本指南仅适用于 SimpleX Chat v7.0.0-beta.4 及更高版本。

## 目录

- [安装 CLI](#install-the-cli)
- [运行中继](#run-the-relay)
   - [中继选项](#relay-options)
   - [获取中继地址](#get-the-relay-address)
   - [执行中继命令](#run-relay-commands)
- [使用 Docker 运行](#run-with-docker)
- [频道 Web 预览](#channel-web-previews)
   - [中继 Web 选项](#relay-web-options)
   - [使用 Caddy 提供预览服务](#serve-the-previews-with-caddy)
   - [自动重载 CORS](#reload-cors-automatically)
   - [验证](#verify)

## 安装 CLI

中继就是标准的 `simplex-chat` CLI 二进制程序。使用安装脚本安装或更新它：

```sh
curl -o- https://raw.githubusercontent.com/Jimmy32767255/Simplex-Chat-Jim/stable/install.sh | bash
```

其他方式（手动下载二进制、从源码构建）见 [CLI 指南](/docs/CLI.md#download-chat-client)。

将安装好的 `simplex-chat` 二进制复制到 `/usr/local/bin/simplex-chat-relay`。本指南使用该名称，以便中继与你同样在该服务器上运行的任何交互式 `simplex-chat` 相互独立。

为中继创建一个专用用户（下文称为 `relay`），使其不以 root 运行，并将其数据库保存在一个固定位置：

```sh
sudo useradd -m relay
```

`useradd -m` 会创建其主目录 `/home/relay`，本指南将数据库和图片放在其中。请以该用户身份运行中继命令（下文的 `-e` 命令），例如使用 `sudo -u relay ...`；`systemd` 和 Caddy 相关步骤则以 root 执行。

## 运行中继

将中继作为 `systemd` 服务运行。使用 `--headless` 时它会在没有任何交互提示的情况下启动。首次启动时会创建其个人资料和地址，其输出会写入 journal。

创建运行脚本 `/usr/local/bin/relay-run`：

```sh
#!/bin/sh
exec /usr/local/bin/simplex-chat-relay \
  --relay \
  --headless \
  --user-display-name "My Relay" \
  --user-image-file /home/relay/avatar.png \
  -d /home/relay/relay
```

```sh
chmod +x /usr/local/bin/relay-run
```

创建 `/etc/systemd/system/simplex-relay.service`：

```ini
[Unit]
Description=SimpleX Chat relay
After=network.target

[Service]
User=relay
ExecStart=/usr/local/bin/relay-run
Restart=always
StandardInput=null

[Install]
WantedBy=multi-user.target
```

启用并启动它：

```sh
systemctl daemon-reload
systemctl enable --now simplex-relay
```

首次启动会创建中继的个人资料（使用给定的名称和图片）及其地址；之后的启动会复用它们。两者都会写入 journal：

```
Current user: My Relay
Chat relay address is created:
https://smp4.simplex.im/r#73iEnnvCqPTVGArCAWUcRaj5hxRb7TbPCSZ2JY2VjCQ
```

### 中继选项

| 选项 | 用途 |
| --- | --- |
| `--relay` | 以 chat relay 模式运行。必填。 |
| `--headless` | 不进行交互式提问；自动创建个人资料和地址。首次启动时还需要 `--user-display-name`。 |
| `--user-display-name NAME` | 中继的显示名称。首次启动时创建个人资料；之后的启动必须与已有个人资料匹配。 |
| `--user-image-file FILE` | 中继的图片，来自 `.png`、`.jpg` 或 `.jpeg` 文件，会裁剪为正方形并缩放至个人资料图片限制。**仅在创建个人资料时**生效；之后会被忽略。 |
| `--relay-address-server SERVER` | 在指定的 SMP 服务器上创建中继地址，例如 `smp://<fingerprint>@smp.example.com`。默认使用预置服务器。需要 `--relay`。 |

### 获取中继地址

地址在首次启动时创建并记录。可随时从 journal 中读取：

```sh
journalctl -u simplex-relay | grep -A1 "address is created"
```

### 执行中继命令

服务以 headless 方式运行，没有可输入的终端。要执行一次性命令，请先停止服务，使用 `-e` 对中继的数据库执行命令，然后重新启动。例如更换图片（`--user-image-file` 仅在首次创建个人资料时生效）：

```sh
systemctl stop simplex-relay
simplex-chat-relay -d /home/relay/relay -e "/set profile image file /home/relay/new-avatar.png"
systemctl start simplex-relay
```

## 使用 Docker 运行

中继也可以使用 Docker Compose 构建和运行，存储采用 PostgreSQL。相关文件位于 [`scripts/relay`](https://github.com/Jimmy32767255/Simplex-Chat-Jim/tree/master/scripts/relay)。

1. 克隆仓库并切换到 relay 目录：

   ```sh
   git clone https://github.com/Jimmy32767255/Simplex-Chat-Jim
   cd simplex-chat/scripts/relay
   ```

2. 复制示例环境文件，然后在其中设置 `RELAY_NAME`、`RELAY_WEB_DOMAIN` 和 `POSTGRES_PASSWORD`：

   ```sh
   cp .env.example .env
   ```

3. 创建用于存放预览和 CORS 文件的目录，并归容器用户（UID `1000`）所有：

   ```sh
   mkdir -p /var/www/relay-web-channels/channel
   chown -R 1000:1000 /var/www/relay-web-channels
   chmod 0755 /var/www/relay-web-channels
   ```

4. 创建中继地址的输出目录，然后构建并启动：

   ```sh
   mkdir -p out && chown 1000:1000 out
   docker compose build
   docker compose up -d
   ```

   首次构建需要从源码编译，耗时较长。

5. 读取首次启动时写入的中继地址：

   ```sh
   cat out/relay-address.txt
   ```

要给中继设置图片，请在 compose 文件旁放置一个小的 `.png`/`.jpg`/`.jpeg` 文件（过大的图片会被拒绝），并添加一个 `docker-compose.override.yml`：

```yaml
services:
  relay:
    environment:
      RELAY_IMAGE_FILE: /avatar.png
    volumes:
      - ./avatar.png:/avatar.png:ro
```

要对中继的数据库执行一次性命令，可以覆盖 entrypoint：

```sh
docker compose run --rm --entrypoint sh relay -c \
  'simplex-chat-relay -d "$DB_CONN" -e "/set profile image file /avatar.png"'
```

来自数据库的中继指标由 [sql_exporter](https://github.com/burningalchemist/sql_exporter) 发布在 `127.0.0.1:9399/metrics`，查询语句位于 `sql_exporter.yml`。

中继数据库保存在 PostgreSQL 的 Docker volume 中。要在主机上打印 PostgreSQL 数据库的完整路径，执行：

```sh
docker volume inspect simplex-chat-relay_pgdata --format '{{.Mountpoint}}'
```

## 频道 Web 预览

Chat relay 可以将其公开频道的最近消息渲染为 JSON 文件，通过 Web 服务器以 HTTPS 提供服务，从而生成频道 Web 预览。此功能是可选的。

### 中继 Web 选项

将以下内容加入运行脚本（`--relay-web-domain` 和 `--relay-web-dir` 必须同时给出）：

```sh
  --relay-web-domain relay.example.com \
  --relay-web-dir /var/www/relay-web-channels/channel \
  --relay-web-cors-file /var/www/relay-web-channels/cors.conf \
  --relay-web-interval 30 \
```

| 选项 | 用途 |
| --- | --- |
| `--relay-web-domain DOMAIN` | 预览服务的域名。 |
| `--relay-web-dir DIR` | 中继写入频道 JSON 文件的目录。 |
| `--relay-web-cors-file FILE` | 中继写入自动生成的 Caddy CORS 配置的文件。 |
| `--relay-web-interval SECONDS` | 预览重新生成的间隔（默认 `300`）。 |
| `--relay-web-item-count COUNT` | 每个频道预览包含的最近消息数（默认 `50`）。 |

创建 Web 目录，并归中继用户所有：

```sh
mkdir -p /var/www/relay-web-channels/channel
chmod 0755 /var/www/relay-web-channels
chown -R relay:relay /var/www/relay-web-channels
```

重启中继使新参数生效：

```sh
systemctl restart simplex-relay
```

### 使用 Caddy 提供预览服务

本节使用 [Caddy](https://caddyserver.com) 作为 Web 服务器。安装它（Debian/Ubuntu）：

```sh
sudo apt install -y debian-keyring debian-archive-keyring apt-transport-https curl &&\
curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/gpg.key' | sudo gpg --dearmor -o /usr/share/keyrings/caddy-stable-archive-keyring.gpg &&\
curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/debian.deb.txt' | sudo tee /etc/apt/sources.list.d/caddy-stable.list &&\
sudo apt update && sudo apt install caddy
```

中继将文件写入 `/var/www/relay-web-channels/channel/<id>.json`。在 `Caddyfile` 中提供这些文件，并导入中继生成的 CORS 规则：

```
relay.example.com {
  encode zstd gzip

  handle /channel/* {
    root * /var/www/relay-web-channels    # files resolve to .../channel/<id>.json
    file_server
    import /etc/caddy/simplex-cors.conf
  }
}
```

保持 `root` 指向父目录并使用不裁剪路径的 `handle`。这样才能让 `/channel/<id>.json` 解析到 `.../channel/<id>.json`。不要把 `root` 指向 `channel` 子目录：中继生成的 CORS 匹配器是 `/channel/*.json`，只有保留前缀时才能匹配。

```sh
touch /etc/caddy/simplex-cors.conf      # so the import doesn't fail before the first write
usermod -aG relay caddy                 # let caddy read the relay user's files
systemctl restart caddy                 # restart (not reload) to pick up the group
```

### 自动重载 CORS

中继会随频道变化更新其 CORS 文件。需要在文件变化时将其复制到 Caddy 的配置中并重载 Caddy。

创建 `/usr/local/bin/simplex-cors-sync.sh`：

```sh
#!/bin/sh
set -eu
SRC=/var/www/relay-web-channels/cors.conf
DST=/etc/caddy/simplex-cors.conf
[ -f "$SRC" ] || exit 0
cmp -s "$SRC" "$DST" 2>/dev/null && exit 0
install -m 0644 "$SRC" "$DST"
systemctl reload caddy
logger -t simplex-cors "reloaded caddy"
```

创建 `/etc/systemd/system/simplex-cors-sync.service`：

```ini
[Unit]
Description=Sync SimpleX relay CORS config to Caddy
StartLimitIntervalSec=0
[Service]
Type=oneshot
ExecStart=/usr/local/bin/simplex-cors-sync.sh
```

创建 `/etc/systemd/system/simplex-cors-sync.path`，在中继的 CORS 文件变化时运行该服务：

```ini
[Unit]
Description=Watch SimpleX relay CORS config
After=caddy.service
[Path]
PathChanged=/var/www/relay-web-channels/cors.conf
Unit=simplex-cors-sync.service
TriggerLimitIntervalSec=0
[Install]
WantedBy=multi-user.target
```

启用它：

```sh
chmod +x /usr/local/bin/simplex-cors-sync.sh
systemctl daemon-reload
systemctl enable --now simplex-cors-sync.path
```

### 验证

```sh
systemctl status simplex-cors-sync.path              # active (waiting)
ls /var/www/relay-web-channels/channel               # a JSON file appears once a public channel renders
curl -sI https://relay.example.com/channel/<id>.json | grep -i access-control
```

`curl` 应返回 `access-control-*` 头，且频道链接应在浏览器中打开 Web 预览。
