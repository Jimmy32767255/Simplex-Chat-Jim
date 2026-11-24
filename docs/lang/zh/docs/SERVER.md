---
title: 托管你自己的 SMP 服务器
revision: 12.10.2024
---

| 中文 | [EN](/docs/SERVER.md) |

# 托管你自己的 SMP 服务器

| 更新于 12.10.2024 | 语言：中文, [EN](/docs/SERVER.md), [FR](/docs/lang/fr/SERVER.md), [CZ](/docs/lang/cs/SERVER.md), [PL](/docs/lang/pl/SERVER.md) |

## 目录

- [概述](#overview)
- [快速开始](#quick-start)，使用 systemd 服务
- [安装选项](#installation-options)
   - [systemd 服务](#systemd-service)，使用[安装脚本](#installation-script)或[手动安装](#manual-deployment)
   - [docker 容器](#docker-container)
   - [Linode marketplace](#linode-marketplace)
- [验证服务器二进制文件](#verifying-server-binaries)
- [配置](#configuration)
   - [交互式](#interactively)
   - [通过命令行选项](#via-command-line-options)
- [进一步配置](#further-configuration)
- [服务器安全](#server-security)
   - [初始化](#initialization)
   - [私钥](#private-keys)
   - [在线证书轮换](#online-certificate-rotation)
- [Tor：安装与配置](#tor-installation-and-configuration)
   - [为 onion 地址安装](#installation-for-onion-address)
   - [SMP PROXY 的 SOCKS 端口](#socks-port-for-smp-proxy)
- [服务器信息页面](#server-information-page)
- [名称解析](#name-resolution)
- [文档说明](#documentation)
   - [SMP 服务器地址](#smp-server-address)
   - [Systemd 命令](#systemd-commands)
   - [控制端口](#control-port)
   - [每日统计](#daily-statistics)
- [复现构建](#reproduce-builds)
- [更新你的 SMP 服务器](#updating-your-smp-server)
- [配置应用以使用你的服务器](#configuring-the-app-to-use-the-server)

## 概述

SMP 服务器是 SimpleX 网络中用于传递消息的中继服务器。SimpleX Chat 应用预设了一些服务器（移动应用预设的是 smp11、smp12 和 smp14.simplex.im），但你可以轻松修改应用配置以使用其他服务器。

SimpleX 客户端只会决定用哪台服务器来接收消息，并且对每个联系人（或群组成员的群组连接）分别决定；这些服务器只是临时使用的，因为接收地址可能会变化。

要创建 SMP 服务器，你需要：

1. VPS 或任何其他服务器。
2. 你自己的域名，并指向该服务器（`smp.example.com`）。
3. 基本的 Linux 知识。

_请注意_：在应用配置中更改服务器时，只会影响新联系人将使用哪些服务器；现有联系人不会自动迁移到新服务器，但你可以使用联系人/成员信息页面中的["更改接收地址"/blog/20221108-simplex-chat-v4.2-security-audit-new-website.md按钮手动迁移——将来这一过程会自动化。

## 快速开始

要将 SMP 服务器创建为 systemd 服务，你需要：

- VPS 或任何其他服务器。
- 你的服务器域名，其 A 和 AAAA 记录指定服务器的 IPv4 与 IPv6 地址（`smp1.example.com`）。
- 基本的 Linux 知识。

*请注意*：虽然可以在没有域名的情况下运行 SMP 服务器，但不久之后客户端应用将在邀请链接中使用服务器域名（而不是现在使用的 `simplex.chat` 域名）。如果服务器没有域名和服务器页面（见下文），客户端将生成 `simplex:` 方案的链接，这种链接无法在浏览器中打开。

1. 使用[安装脚本](https://github.com/simplex-chat/simplexmq#using-installation-script)安装服务器。

2. 调整防火墙：

   ```sh
   ufw allow 80/tcp &&\
   ufw allow 443/tcp &&\
   ufw allow 5223/tcp
   ```

3. 初始化服务器：

   将 `smp1.example.com` 替换为你的实际服务器域名。

   ```sh
   su smp -c 'smp-server init --yes \
                           --store-log \
                           --no-password \
                           --control-port \
                           --socks-proxy \
                           --source-code \
                           --fqdn=smp1.example.com'
   ```

4. 安装 tor：

   ```sh
   CODENAME="$(lsb_release -c | awk '{print $2}')"

   echo "deb [signed-by=/usr/share/keyrings/tor-archive-keyring.gpg] https://deb.torproject.org/torproject.org ${CODENAME} main
   deb-src [signed-by=/usr/share/keyrings/tor-archive-keyring.gpg] https://deb.torproject.org/torproject.org ${CODENAME} main" > /etc/apt/sources.list.d/tor.list &&\
   curl --proto '=https' --tlsv1.2 -sSf https://deb.torproject.org/torproject.org/A3C4F0F979CAA22CDBA8F512EE8CBC9E886DDD89.asc | gpg --dearmor | tee /usr/share/keyrings/tor-archive-keyring.gpg >/dev/null &&\
   apt update && apt install -y tor deb.torproject.org-keyring
   ```

5. 配置 tor：

   ```sh
   tor-instance-create tor2 &&\
   mkdir /var/lib/tor/simplex-smp/ &&\
   chown debian-tor:debian-tor /var/lib/tor/simplex-smp/ &&\
   chmod 700 /var/lib/tor/simplex-smp/
   ```

   ```sh
   vim /etc/tor/torrc
   ```

   粘贴以下内容：

   ```sh
   # Enable log (otherwise, tor doesn't seem to deploy onion address)
   Log notice file /var/log/tor/notices.log
   # Enable single hop routing (2 options below are dependencies of the third) - It will reduce the latency at the cost of lower anonymity of the server - as SMP-server onion address is used in the clients together with public address, this is ok. If you deploy SMP-server with onion-only address, keep standard configuration.
   SOCKSPort 0
   HiddenServiceNonAnonymousMode 1
   HiddenServiceSingleHopMode 1
   # smp-server hidden service host directory and port mappings
   HiddenServiceDir /var/lib/tor/simplex-smp/
   HiddenServicePort 5223 localhost:5223
   HiddenServicePort 443 localhost:443
   ```

   ```sh
   vim /etc/tor/instances/tor2/torrc
   ```

   粘贴以下内容：

   ```sh
   # Log tor to systemd daemon
   Log notice syslog
   # Listen to local 9050 port for socks proxy
   SocksPort 9050
   ```

6. 启动 tor：

   ```sh
   systemctl enable tor &&\
   systemctl start tor &&\
   systemctl restart tor &&\
   systemctl enable --now tor@tor2
   ```

7. 安装 Caddy：

   ```sh
   sudo apt install -y debian-keyring debian-archive-keyring apt-transport-https curl &&\
   curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/gpg.key' | sudo gpg --dearmor -o /usr/share/keyrings/caddy-stable-archive-keyring.gpg &&\
   curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/debian.deb.txt' | sudo tee /etc/apt/sources.list.d/caddy-stable.list &&\
   sudo apt update && sudo apt install caddy
   ```

8. 配置 Caddy：

   ```sh
   vim /etc/caddy/Caddyfile
   ```

   将 `smp1.example.com` 替换为你的实际服务器域名。粘贴以下内容：

   ```
   http://smp1.example.com {
      redir https://smp1.example.com{uri} permanent
   }

   smp1.example.com:8443 {
      tls {
         key_type rsa4096
      }
   }
   ```

   ```sh
   vim /usr/local/bin/simplex-servers-certs
   ```

   将 `smp1.example.com` 替换为你的实际服务器域名。粘贴以下内容：

   ```sh
   #!/usr/bin/env sh
   set -eu

   user='smp'
   group="$user"

   domain='smp1.example.com'
   folder_in="/var/lib/caddy/.local/share/caddy/certificates/acme-v02.api.letsencrypt.org-directory/${domain}"
   folder_out='/etc/opt/simplex'
   key_name='web.key'
   cert_name='web.crt'

   # Copy certificate from Caddy directory to smp-server directory
   cp "${folder_in}/${domain}.crt" "${folder_out}/${cert_name}"
   # Assign correct permissions
   chown "$user":"$group" "${folder_out}/${cert_name}"

   # Copy certificate key from Caddy directory to smp-server directory
   cp "${folder_in}/${domain}.key" "${folder_out}/${key_name}"
   # Assign correct permissions
   chown "$user":"$group" "${folder_out}/${key_name}"
   ```

   ```sh
   chmod +x /usr/local/bin/simplex-servers-certs
   ```

   ```sh
   sudo crontab -e
   ```

   粘贴以下内容：

   ```sh
   # Every week on 00:20 sunday
   20 0 * * 0 /usr/local/bin/simplex-servers-certs
   ```

9. 启用并启动 Caddy 服务：

   等待输出 "good to go"。

   ```sh
   systemctl enable --now caddy &&\
   sleep 10 &&\
   /usr/local/bin/simplex-servers-certs &&\
   echo 'good to go'
   ```

10. 启用并启动 smp-server：

    ```sh
    systemctl enable --now smp-server.service
    ```

11. 打印你的地址：

    ```sh
    smp="$(journalctl --output cat -q _SYSTEMD_INVOCATION_ID="$(systemctl show -p InvocationID --value smp-server)" | grep -m1 'Server address:' | awk '{print $NF}' | sed 's/:443.*//')"
    tor="$(cat /var/lib/tor/simplex-smp/hostname)"

    echo "$smp,$tor"
    ```

## 安装选项

你可以通过以下方式之一安装 SMP 服务器：

- [systemd 服务](#systemd-service)
   - 使用[安装脚本](#installation-script)——**推荐**
   - 或[手动安装](#manual-deployment)
- 来自 DockerHub 的 [Docker 容器](#docker-container)
- [Linode marketplace](#linode-marketplace)

### systemd 服务

#### 安装脚本

该安装脚本会自动安装二进制文件、systemd 服务以及用于管理备份、更新和卸载的附加脚本。由于它灵活、易于更新，并已在我们自己的服务器上经过实战检验，因此这是推荐的选项。

**请注意**目前仅支持 Ubuntu 发行版。

在服务器上运行以下脚本：

```sh
curl --proto '=https' --tlsv1.2 -sSf https://raw.githubusercontent.com/simplex-chat/simplexmq/stable/install.sh -o simplex-server-install.sh &&\
if echo '53fcdb4ceab324316e2c4cda7e84dbbb344f32550a65975a7895425e5a1be757 simplex-server-install.sh' | sha256sum -c; then
  chmod +x ./simplex-server-install.sh
  ./simplex-server-install.sh
  rm ./simplex-server-install.sh
else
  echo "SHA-256 checksum is incorrect!"
  rm ./simplex-server-install.sh
fi
```

输入 `1` 并回车以安装 `smp-server`。

#### 手动部署

手动安装是最高级的部署方式，可提供最大的灵活性。一般只推荐给高级用户。

1. 安装二进制文件：

   - 使用预编译的二进制文件：

     ```sh
     curl -L https://github.com/simplex-chat/simplexmq/releases/latest/download/smp-server-ubuntu-20_04-x86-64 -o /usr/local/bin/smp-server && chmod +x /usr/local/bin/smp-server
     ```

   - 从源码编译：

     请参考[从源码构建：使用你的发行版](https://github.com/simplex-chat/simplexmq#using-your-distribution)

2. 为 `smp-server` 创建用户和组：

   ```sh
   sudo useradd -m smp
   ```

3. 创建必要的目录并分配权限：

   ```sh
   sudo mkdir -p /var/opt/simplex /etc/opt/simplex
   sudo chown smp:smp /var/opt/simplex /etc/opt/simplex
   ```

4. 在防火墙中允许 `smp-server` 端口：

   ```sh
   # For Ubuntu
   sudo ufw allow 5223/tcp
   sudo ufw allow 443/tcp
   sudo ufw allow 80/tcp
   # For Fedora
   sudo firewall-cmd --permanent --add-port=5223/tcp --add-port=443/tcp --add-port=80/tcp && \
   sudo firewall-cmd --reload
   ```

5. **可选**——如果你使用的发行版带有 `systemd`，请创建 `/etc/systemd/system/smp-server.service` 文件，内容如下：

   ```sh
   [Unit]
   Description=SMP server systemd service

   [Service]
   User=smp
   Group=smp
   Type=simple
   ExecStart=/usr/local/bin/smp-server start +RTS -N -RTS
   ExecStopPost=/usr/bin/env sh -c '[ -e "/var/opt/simplex/smp-server-store.log" ] && cp "/var/opt/simplex/smp-server-store.log" "/var/opt/simplex/smp-server-store.log.bak"'
   LimitNOFILE=65535
   KillSignal=SIGINT
   TimeoutStopSec=infinity
   AmbientCapabilities=CAP_NET_BIND_SERVICE

   [Install]
   WantedBy=multi-user.target
   ```

   然后执行 `sudo systemctl daemon-reload`。

### Docker 容器

你可以使用 Docker Compose 部署 smp-server。由于其流行度高且部署相对简单，这是第二推荐的选项。

该部署提供两个 Docker Compose 文件：**自动**版和**手动**版。如果你不确定，请选择**自动**版。

这将从 [Docker Hub](https://hub.docker.com/r/simplexchat) 下载镜像。

#### Docker：自动配置

此配置提供了快速简便的方式来搭建 SMP 服务器：Caddy 将自动管理 Let's Encrypt 证书并将 HTTP 重定向到 HTTPS，同时 smp-server 会通过 443 端口同时提供[服务器信息页面](#server-information-page)和 SMP 协议。5223 端口作为后备使用。

**请注意**，你 _必须_ 确保端口 `80` 和 `443` 未被其他服务器占用。

1. 创建 `smp-server` 目录并进入：

  ```sh
  mkdir smp-server && cd smp-server
  ```

2. 创建 `docker-compose.yml` 文件，内容如下：

   你也可以从这里获取 - [docker-compose-smp-complete.yml](https://raw.githubusercontent.com/simplex-chat/simplexmq/refs/heads/stable/scripts/docker/docker-compose-smp-complete.yml)。别忘了把它重命名为 `docker-compose.yml`。

   ```yaml
   name: SimpleX Chat - smp-server

   services:
     oneshot:
       image: ubuntu:latest
       environment:
         CADDYCONF: |
           ${CADDY_OPTS:-}

           http://{$$ADDR} {
               redir https://{$$ADDR}{uri} permanent
           }

           {$$ADDR}:8443 {
               tls {
                   key_type rsa4096
               }
           }
       command: sh -c 'if [ ! -f /etc/caddy/Caddyfile ]; then printf "$${CADDYCONF}" > /etc/caddy/Caddyfile; fi'
       volumes:
         - ./caddy_conf:/etc/caddy

     caddy:
       image: caddy:latest
       depends_on:
         oneshot:
           condition: service_completed_successfully
       cap_add:
         - NET_ADMIN
       environment:
         ADDR: ${ADDR?"Please specify the domain."}
       volumes:
         - ./caddy_conf:/etc/caddy
         - caddy_data:/data
         - caddy_config:/config
       ports:
         - 80:80
       restart: unless-stopped
       healthcheck:
         test: "test -d /data/caddy/certificates/${CERT_PATH:-acme-v02.api.letsencrypt.org-directory}/${ADDR} || exit 1"
         interval: 1s
         retries: 60

     smp-server:
       image: ${SIMPLEX_IMAGE:-simplexchat/smp-server:latest}
       depends_on:
         caddy:
           condition: service_healthy
       environment:
         ADDR: ${ADDR?"Please specify the domain."}
         PASS: ${PASS:-}
       volumes:
         - ./smp_configs:/etc/opt/simplex
         - ./smp_state:/var/opt/simplex
         - type: volume
           source: caddy_data
           target: /certificates
           volume:
             subpath: "caddy/certificates/${CERT_PATH:-acme-v02.api.letsencrypt.org-directory}/${ADDR}"
       ports:
         - 443:443
         - 5223:5223
       restart: unless-stopped

   volumes:
     caddy_data:
     caddy_config:
   ```

3. 在同一目录中创建 `.env` 文件，内容如下：

   你也可以从这里获取 - [docker-compose-smp-complete.env](https://raw.githubusercontent.com/simplex-chat/simplexmq/refs/heads/stable/scripts/docker/docker-compose-smp-complete.env)。别忘了把它重命名为 `.env`。

   根据你的偏好修改变量。

   ```env
   # Mandatory
   ADDR=your_ip_or_addr

   # Optional
   #PASS='123123'
   ```

4. 启动容器：

   ```sh
   docker compose up
   ```

#### Docker：手动配置

如果你清楚自己在做什么，此配置提供了不带 Caddy 自动管理 Let's Encrypt 证书的裸 SMP 服务器搭建方式，以 5223 端口为主端口提供[服务器信息页面](#server-information-page)。

此配置允许你保留自行管理 80 和 443 端口的能力。缺点是 SMP 服务器**无法*在 443 端口上提供服务。

1. 创建 `smp-server` 目录并进入：

  ```sh
  mkdir smp-server && cd smp-server
  ```

2. 创建 `docker-compose.yml` 文件，内容如下：

   你也可以从这里获取 - [docker-compose-smp-manual.yml](https://raw.githubusercontent.com/simplex-chat/simplexmq/refs/heads/stable/scripts/docker/docker-compose-smp-manual.yml)。别忘了把它重命名为 `docker-compose.yml`。

   ```yaml
   name: SimpleX Chat - smp-server

   services:
     smp-server:
       image: ${SIMPLEX_IMAGE:-simplexchat/smp-server:latest}
       environment:
         WEB_MANUAL: ${WEB_MANUAL:-1}
         ADDR: ${ADDR?"Please specify the domain."}
         PASS: ${PASS:-}
       volumes:
         - ./smp_configs:/etc/opt/simplex
         - ./smp_state:/var/opt/simplex
       ports:
         - 5223:5223
       restart: unless-stopped
   ```

3. 在同一目录中创建 `.env` 文件，内容如下：

   你也可以从这里获取 - [docker-compose-smp-manual.env](https://raw.githubusercontent.com/simplex-chat/simplexmq/refs/heads/stable/scripts/docker/docker-compose-smp-manual.env)。别忘了把它重命名为 `.env`。

   根据你的偏好修改变量。

   ```env
   # Mandatory
   ADDR=your_ip_or_addr

   # Optional
   #PASS='123123'
   WEB_MANUAL=1
   ```

4. 启动容器：

   ```sh
   docker compose up
   ```

### Linode marketplace

你可以在创建新 Linode 虚拟机时部署 smp-server。请参考：[Linode Marketplace](https://www.linode.com/marketplace/apps/Jimmy32767255/Simplex-Chat-Jim/)

## 验证服务器二进制文件

从 v6.3 开始，服务器构建是[可复现的](#reproduce-builds)。

这也使我们能够为服务器发布版本签名，确认 GitHub 构建的完整性。

下载服务器二进制文件后，验证方法如下：

1. 下载 `_sha256sums`（所有服务器二进制文件的哈希）和 `_sha256sums.asc`（签名）。

2. 从 [openpgp.org](https://keys.openpgp.org/search?q=chat%40simplex.chat) 下载我们的密钥 FB44AF81A45BDE327319797C85107E357D4A17FC。

3. 使用 `gpg --import FB44AF81A45BDE327319797C85107E357D4A17FC` 导入密钥。密钥文件名应与其指纹相同，但如有必要请修改。

4. 运行 `gpg --verify _sha256sums.asc _sha256sums`。它应该输出：

> Good signature from "SimpleX Chat <chat@simplex.chat>"

5. 使用 `sha256sum <file>` 或 `openssl sha256 <file>` 计算你计划使用的二进制文件的哈希，并与 `_sha256sums` 文件中的哈希进行比较——它们必须一致。

就这样——你现在已验证了我们 GitHub 服务器二进制文件的真实性。

## 配置

要查看有哪些可用选项，请不带参数执行 `smp-server`：

```sh
sudo su smp -c smp-server

...
Available commands:
  init                     Initialize server - creates /etc/opt/simplex and
                           /var/opt/simplex directories and configuration files
  start                    Start server (configuration:
                           /etc/opt/simplex/smp-server.ini)
  delete                   Delete configuration and log files
```

你可以执行 `sudo su smp -c "smp-server <command> -h"` 获取更多帮助。

之后，我们需要配置 `smp-server`：

### 交互式

执行以下命令：

```sh
sudo su smp -c "smp-server init"
```

有几个选项需要考虑：

- `Enable store log to restore queues and messages on server restart (Yn):`

  输入 `y` 以启用在服务器重启时保存并恢复连接和消息。

  _请注意_：重启服务器时务必使用 SIGINT，否则未送达的消息将无法恢复。无论服务器如何重启，连接都会被恢复，因为与消息不同，连接在每次变更时都会被写入仅追加日志。

- `Enable logging daily statistics (yN):`

  输入 `y` 以启用以 CSV 格式记录统计信息，例如可以用于在 `Grafana` 中展示聚合使用图表。

这些统计信息包括每日创建、加固和删除的队列数量、发送和接收的消息数量，以及每日、每周和每月的活跃队列数量（即有任何消息经过的队列）。我们认为这些信息不包含任何可以将不同队列关联为属于同一用户的内容，但如果你认为这些信息可能被以任何方式利用，请[以保密方式告诉我们](/docs/SECURITY.md)。

- `Require a password to create new messaging queues?`

  按 `Enter` 或输入你的任意密码来为 `smp-server` 设置密码保护，或输入 `n` 禁用密码保护。

- `Enter server FQDN or IP address for certificate (127.0.0.1):`

  输入你的 smp-server 运行所在的域名或 IP 地址——它将包含在服务器证书中，并作为服务器地址的一部分打印出来。

### 通过命令行选项

执行以下命令：

```sh
sudo su smp -c "smp-server init -h"

...
Available options:
  -l,--store-log           Enable store log for persistence
  -s,--daily-stats         Enable logging daily server statistics
  -a,--sign-algorithm ALG  Signature algorithm used for TLS certificates:
                           ED25519, ED448 (default: ED448)
  --ip IP                  Server IP address, used as Common Name for TLS online
                           certificate if FQDN is not supplied
                           (default: "127.0.0.1")
  -n,--fqdn FQDN           Server FQDN used as Common Name for TLS online
                           certificate
  --no-password            Allow creating new queues without password
  --password PASSWORD      Set password to create new messaging queues
  -y,--yes                 Non-interactive initialization using command-line
                           options
  -h,--help                Show this help text
```

你应该根据使用场景确定所需的标志，然后使用 `-y` 标志执行 `smp-server init` 进行非交互式初始化：

```sh
sudo su smp -c "smp-server init -y -<your flag> <your option>"
```

例如，运行：

```sh
sudo su smp -c "smp-server init -y -l --ip 192.168.1.5 --password test"
```

以如下方式初始化你的 `smp-server` 配置：

- 服务器重启时恢复连接和消息（`-l` 标志），
- IP 地址 `192.168.1.5`，
- 使用密码 `test` 保护 `smp-server`。

---

之后，安装即告完成，你应该会在终端输出中看到类似下面的内容：

```sh
Certificate request self-signature ok
subject=CN = 127.0.0.1
Server initialized, you can modify configuration in /etc/opt/simplex/smp-server.ini.
Run `smp-server start` to start server.
----------
You should store CA private key securely and delete it from the server.
If server TLS credential is compromised this key can be used to sign a new one, keeping the same server identity and established connections.
CA private key location: /etc/opt/simplex/ca.key
----------
SMP server v3.4.0
Fingerprint: d5fcsc7hhtPpexYUbI2XPxDbyU2d3WsVmROimcL90ss=
Server address: smp://d5fcsc7hhtPpexYUbI2XPxDbyU2d3WsVmROimcL90ss=:V8ONoJ6ICwnrZnTC_QuSHfCEYq53uLaJKQ_oIC6-ve8=@<hostnames>
```

上面的服务器地址应用于你的客户端配置；如果你设置了服务器密码，则只应与你希望允许使用你的服务器接收消息的人共享（你的所有联系人都能够发送消息——这不需要密码）。如果你在初始化时传入了 IP 地址或主机名，它们将作为服务器地址的一部分打印出来；否则请将 `<hostnames>` 替换为实际的服务器主机名。

## 进一步配置

所有生成的配置以及每个参数的说明都在 `/etc/opt/simplex/smp-server.ini` 配置文件中，可供进一步定制。根据 smp-server 的版本，配置文件大致如下所示：

```ini
[INFORMATION]
# AGPLv3 license requires that you make any source code modifications
# available to the end users of the server.
# LICENSE: https://github.com/simplex-chat/simplexmq/blob/stable/LICENSE
# Include correct source code URI in case the server source code is modified in any way.
# If any other information fields are present, source code property also MUST be present.

source_code: https://github.com/simplex-chat/simplexmq

# Declaring all below information is optional, any of these fields can be omitted.

# Server usage conditions and amendments.
# It is recommended to use standard conditions with any amendments in a separate document.
# usage_conditions: https://github.com/Jimmy32767255/Simplex-Chat-Jim/blob/stable/PRIVACY.md
# condition_amendments: link

# Server location and operator.
# server_country: ISO-3166 2-letter code
# operator: entity (organization or person name)
# operator_country: ISO-3166 2-letter code
# website:

# Administrative contacts.
# admin_simplex: SimpleX address
# admin_email:
# admin_pgp:
# admin_pgp_fingerprint:

# Contacts for complaints and feedback.
# complaints_simplex: SimpleX address
# complaints_email:
# complaints_pgp:
# complaints_pgp_fingerprint:

# Hosting provider.
# hosting: entity (organization or person name)
# hosting_country: ISO-3166 2-letter code

[STORE_LOG]
# The server uses STM memory for persistence,
# that will be lost on restart (e.g., as with redis).
# This option enables saving memory to append only log,
# and restoring it when the server is started.
# Log is compacted on start (deleted objects are removed).
enable: on

# Undelivered messages are optionally saved and restored when the server restarts,
# they are preserved in the .bak file until the next restart.
restore_messages: on
expire_messages_days: 21
expire_ntfs_hours: 24

# Log daily server statistics to CSV file
log_stats: on

[AUTH]
# Set new_queues option to off to completely prohibit creating new messaging queues.
# This can be useful when you want to decommission the server, but not all connections are switched yet.
new_queues: on

# Use create_password option to enable basic auth to create new messaging queues.
# The password should be used as part of server address in client configuration:
# smp://fingerprint:password@host1,host2
# The password will not be shared with the connecting contacts, you must share it only
# with the users who you want to allow creating messaging queues on your server.
# create_password: password to create new queues (any printable ASCII characters without whitespace, '@', ':' and '/')

# control_port_admin_password:
# control_port_user_password:

[TRANSPORT]
# Host is only used to print server address on start.
# You can specify multiple server ports.
host: <domain/ip>
port: 5223,443
log_tls_errors: off

# Use `websockets: 443` to run websockets server in addition to plain TLS.
websockets: off
# control_port: 5224

[PROXY]
# Network configuration for SMP proxy client.
# `host_mode` can be 'public' (default) or 'onion'.
# It defines preferred hostname for destination servers with multiple hostnames.
# host_mode: public
# required_host_mode: off

# The domain suffixes of the relays you operate (space-separated) to count as separate proxy statistics.
# own_server_domains: 

# SOCKS proxy port for forwarding messages to destination servers.
# You may need a separate instance of SOCKS proxy for incoming single-hop requests.
# socks_proxy: localhost:9050

# `socks_mode` can be 'onion' for SOCKS proxy to be used for .onion destination hosts only (default)
# or 'always' to be used for all destination hosts (can be used if it is an .onion server).
# socks_mode: onion

# Limit number of threads a client can spawn to process proxy commands in parallel.
# client_concurrency: 32

[INACTIVE_CLIENTS]
# TTL and interval to check inactive clients
disconnect: off
# ttl: 21600
# check_interval: 3600

[WEB]
# Set path to generate static mini-site for server information and qr codes/links
static_path: /var/opt/simplex/www

# Run an embedded server on this port
# Onion sites can use any port and register it in the hidden service config.
# Running on a port 80 may require setting process capabilities.
#http: 8000

# You can run an embedded TLS web server too if you provide port and cert and key files.
# Not required for running relay on onion address.
https: 443
cert: /etc/opt/simplex/web.crt
key: /etc/opt/simplex/web.key
```

## 服务器安全

### 初始化

虽然直接在服务器上初始化 smp-server 配置很方便，但**建议**运营者完全离线初始化 smp-server，以保护你的 SMP 服务器 CA 私钥。

按照以下步骤快速离线初始化服务器：

1. 在你的系统上安装 Docker。

2. 在本地部署 [smp-server](https://github.com/simplex-chat/simplexmq#using-docker)。

3. 销毁容器。所有相关的配置文件和密钥都会在 `$HOME/simplex/smp/config` 中。

4. 将你的 `CA` 私钥（`ca.key`）移至安全的地方。更多说明请参见下一节：[服务器安全：私钥](#private-keys)。

5. 将**除** CA 密钥**之外**的所有其他配置文件复制到服务器：

   ```sh
   rsync -hzasP $HOME/simplex/smp/config/ <server_user>@<server_address>:/etc/opt/simplex/
   ```

### 私钥

与 smp 服务器的连接通过 TLS 连接进行。在 TLS 握手期间，客户端通过将其指纹与服务器地址中包含的指纹进行比较，来验证 smp-server CA 和服务器证书。如果服务器的 TLS 凭据泄露，可以使用该密钥签署新的凭据，同时保持相同的服务器身份和已建立的连接。为保护你的 smp-server 免受恶意行为者侵害，**建议**运营者将 CA 私钥移至安全的地方。可以是：

- 带有[持久化加密存储](https://tails.net/doc/persistent_storage/create/index.en.html)的 [Tails](https://tails.net/) Live USB。
- 离线的 Linux 笔记本电脑。
- Bitwarden。
- 任何其他满足你安全要求的安全存储。

按照以下步骤保护你的 CA 密钥：

1. 通过 SSH 登录你的服务器。

2. 将以下文件中的 CA 密钥复制到安全的地方：

   ```sh
   /etc/opt/simplex/ca.key
   ```

3. 从服务器上删除 CA 密钥。**请确保你已将 CA 密钥保存在安全的地方。否则，你将失去[轮换在线证书](#online-certificate-rotation)的能力**：

   ```sh
   rm /etc/opt/simplex/ca.key
   ```

### 在线证书轮换

**建议** smp 服务器的运营者定期轮换在线证书（例如每 3 个月一次）。为此，请按照以下步骤操作：

1. 创建相关文件夹：

   ```sh
   mkdir -p $HOME/simplex/smp/config
   ```

1. 将配置文件从服务器复制到本地机器（如果尚未复制）：

   ```sh
   rsync -hzasP <server_user>@<server_address>:/etc/opt/simplex/ $HOME/simplex/smp/config/
   ```

2. **复制**你的 CA 私钥，从安全的地方复制到本地机器，并命名为 `ca.key`。

3. [从 Github releases](https://github.com/simplex-chat/simplexmq/releases) 下载最新的 `smp-server` 二进制文件：

   ```sh
   curl -L 'https://github.com/simplex-chat/simplexmq/releases/latest/download/smp-server-ubuntu-20_04-x86-64' -o smp-server
   ```

4. 将 `smp-server` 二进制文件放入你的 `$PATH` 并赋予可执行权限：

   ```sh
   sudo mv smp-server /usr/local/bin/ && chmod +x /usr/local/bin/smp-server
   ```

5. 导出一个变量以配置 smp-server 配置的路径：

   ```sh
   export SMP_SERVER_CFG_PATH=$HOME/simplex/smp/config
   ```

6. 执行以下命令：

   ```sh
   smp-server cert
   ```

   该命令应输出：

   ```sh
   Certificate request self-signature ok
   subject=CN = <your domain or IP>
   Generated new server credentials
   ----------
   You should store CA private key securely and delete it from the server.
   If server TLS credential is compromised this key can be used to sign a new one, keeping the same server identity and established connections.
   CA private key location:
   $HOME/simplex/smp/config/ca.key
   ----------
   ```

7. 从配置文件夹中删除 CA 密钥（确保你有备份！）：

   ```sh
   rm $HOME/simplex/smp/config/ca.key
   ```

8. 将新证书上传到服务器：

   ```sh
   rsync -hzasP $HOME/simplex/smp/config/ <server_user>@<server_address>:/etc/opt/simplex/
   ```

9. 通过 SSH 连接到服务器并重启服务：

   ```sh
   ssh <server_user>@<server_address> "systemctl restart smp-server"
   ```

10. 完成！

## Tor：安装与配置

### 为 onion 地址安装

SMP-server 也可以部署为通过 [Tor](https://www.torproject.org) 网络访问。以 `root` 用户运行以下命令。

1. 安装 tor：

   这里假设你使用基于 Ubuntu/Debian 的发行版。如果不是，请参考 [tor 官方文档](https://community.torproject.org/onion-services/setup/install/)或你的发行版指南。

   - 配置官方 Tor PPA 仓库：

     ```sh
     CODENAME="$(lsb_release -c | awk '{print $2}')"
     echo "deb [signed-by=/usr/share/keyrings/tor-archive-keyring.gpg] https://deb.torproject.org/torproject.org ${CODENAME} main
     deb-src [signed-by=/usr/share/keyrings/tor-archive-keyring.gpg] https://deb.torproject.org/torproject.org ${CODENAME} main" > /etc/apt/sources.list.d/tor.list
     ```

   - 导入仓库密钥：

     ```sh
     curl --proto '=https' --tlsv1.2 -sSf https://deb.torproject.org/torproject.org/A3C4F0F979CAA22CDBA8F512EE8CBC9E886DDD89.asc | gpg --dearmor | tee /usr/share/keyrings/tor-archive-keyring.gpg >/dev/null
     ```

   - 更新仓库索引：

     ```sh
     apt update
     ```

   - 安装 `tor` 软件包：

     ```sh
     apt install -y tor deb.torproject.org-keyring
     ```

2. 配置 tor：

   - 文件配置：

     用你喜欢的编辑器（`nano`、`vim`、`emacs` 等）打开 tor 配置：

     ```sh
     vim /etc/tor/torrc
     ```

     并将以下行插入到配置文件的末尾。请注意以 `#` 开头的行：它们是关于每个选项的注释。

     ```sh
     # Enable log (otherwise, tor doesn't seem to deploy onion address)
     Log notice file /var/log/tor/notices.log
     # Enable single hop routing (2 options below are dependencies of the third) - It will reduce the latency at the cost of lower anonymity of the server - as SMP-server onion address is used in the clients together with public address, this is ok. If you deploy SMP-server with onion-only address, you may want to keep standard configuration instead.
     SOCKSPort 0
     HiddenServiceNonAnonymousMode 1
     HiddenServiceSingleHopMode 1
     # smp-server hidden service host directory and port mappings
     HiddenServiceDir /var/lib/tor/simplex-smp/
     HiddenServicePort 5223 localhost:5223
     HiddenServicePort 443 localhost:443
     ```

   - 创建目录：

     ```sh
     mkdir /var/lib/tor/simplex-smp/ && chown debian-tor:debian-tor /var/lib/tor/simplex-smp/ && chmod 700 /var/lib/tor/simplex-smp/
     ```

3. 启动 tor：

   启用 `systemd` 服务并启动 tor。官方 `tor` 在首次启动时不太稳定，可能不会创建 onion 主机地址，因此我们以防万一重启它。

   ```sh
   systemctl enable --now tor && systemctl restart tor
   ```

4. 显示 onion 主机：

   执行以下命令以显示你的 onion 主机地址：

   ```sh
   cat /var/lib/tor/simplex-smp/hostname
   ```

### SMP PROXY 的 SOCKS 端口

从 `v5.8.0-beta.0` 起的 SMP-server 版本可以配置为 PROXY 仅通过 [Tor](https://www.torproject.org) 网络可访问的 smp 服务器，使其对不使用 Tor 的客户端也可用。以 `root` 用户运行以下命令。

1. 按[上一节](#installation-for-onion-address)所述安装 tor。

2. 执行以下命令以创建新的 Tor 守护进程实例：

   ```sh
   tor-instance-create tor2
   ```

3. 打开 `tor2` 的配置并将其内容替换为以下行：

   ```sh
   vim /etc/tor/instances/tor2/torrc
   ```

   ```sh
   # Log tor to systemd daemon
   Log notice syslog
   # Listen to local 9050 port for socks proxy
   SocksPort 9050
   ```

3. 启用开机自启并启动守护进程：

   ```sh
   systemctl enable --now tor@tor2
   ```

   你可以使用以下命令查看 `tor2` 的日志：

   ```sh
   journalctl -u tor@tor2
   ```

4. 在[服务器初始化](#configuration)之后，按如下方式配置 `PROXY` 部分：

   ```ini
   ...
   [PROXY]
   socks_proxy: 127.0.0.1:9050
   own_server_domains: <your domain suffixes if using `log_stats: on`>
   ...
   ```

## 服务器信息页面

SMP 服务器**应当**被配置为提供包含管理员信息、服务器信息、提供商信息等的服务器信息网页。它还会提供由移动/桌面应用生成的连接链接。以 `root` 用户运行以下命令。

_请注意_：自 `v6.1.0-beta.2` 起支持此配置。

1. 在 smp-server 配置中添加以下内容（请修改 [INFORMATION] 部分中的字段以包含相关信息）：

   ```sh
   vim /etc/opt/simplex/smp-server.ini
   ```

   ```ini
   [TRANSPORT]
   # host is only used to print server address on start
   host: <domain/ip>
   port: 443,5223
   websockets: off
   log_tls_errors: off
   control_port: 5224

   [WEB]
   https: 443
   static_path: /var/opt/simplex/www
   cert: /etc/opt/simplex/web.crt
   key: /etc/opt/simplex/web.key

   [INFORMATION]
   # AGPLv3 license requires that you make any source code modifications
   # available to the end users of the server.
   # LICENSE: https://github.com/simplex-chat/simplexmq/blob/stable/LICENSE
   # Include correct source code URI in case the server source code is modified in any way.
   # If any other information fields are present, source code property also MUST be present.

   source_code: https://github.com/simplex-chat/simplexmq

   # Declaring all below information is optional, any of these fields can be omitted.

   # Server usage conditions and amendments.
   # It is recommended to use standard conditions with any amendments in a separate document.
   # usage_conditions: https://github.com/Jimmy32767255/Simplex-Chat-Jim/blob/stable/PRIVACY.md
   # condition_amendments: link

   # Server location and operator.
   server_country: <YOUR_SERVER_LOCATION>
   operator: <YOUR_NAME>
   operator_country: <YOUR_LOCATION>
   website: <WEBSITE_IF_AVAILABLE>
  
   # Administrative contacts.
   #admin_simplex: SimpleX address
   admin_email: <EMAIL>
   # admin_pgp:
   # admin_pgp_fingerprint:

   # Contacts for complaints and feedback.
   # complaints_simplex: SimpleX address
   complaints_email: <COMPLAINTS_EMAIL>
   # complaints_pgp:
   # complaints_pgp_fingerprint:

   # Hosting provider.
   hosting: <HOSTING_PROVIDER_NAME>
   hosting_country: <HOSTING_PROVIDER_LOCATION> 
   ```

2. 安装 web 服务器。为了便于部署，我们将介绍在 Ubuntu 服务器上安装 [Caddy](https://caddyserver.com) web 服务器的过程：

   1. 安装软件包：

      ```sh
      sudo apt install -y debian-keyring debian-archive-keyring apt-transport-https curl
      ```

   2. 为仓库安装 caddy gpg 密钥：

      ```sh
      curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/gpg.key' | sudo gpg --dearmor -o /usr/share/keyrings/caddy-stable-archive-keyring.gpg
      ```

   3. 安装 Caddy 仓库：

      ```sh
      curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/debian.deb.txt' | sudo tee /etc/apt/sources.list.d/caddy-stable.list
      ```

   4. 安装 Caddy：

      ```sh
      sudo apt update && sudo apt install caddy
      ```

   [Caddy 完整安装说明](https://caddyserver.com/docs/install)

3. 将 Caddy 配置替换为以下内容：

   请将 `YOUR_DOMAIN` 替换为你的实际域名（smp.example.com）。

   ```sh
   vim /etc/caddy/Caddyfile
   ```

   ```
   http://YOUR_DOMAIN {
      redir https://YOUR_DOMAIN{uri} permanent
   }

   YOUR_DOMAIN:8443 {
      tls {
         key_type rsa4096
      }
   }
   ```

4. 启用并启动 Caddy 服务：

   ```sh
   systemctl enable --now caddy
   ```

5. 创建脚本以将证书复制到你的 smp 目录：

   请将 `YOUR_DOMAIN` 替换为你的实际域名（smp.example.com）。

   ```sh
   vim /usr/local/bin/simplex-servers-certs
   ```

   ```sh
   #!/usr/bin/env sh
   set -eu

   user='smp'
   group="$user"

   domain='HOST'
   folder_in="/var/lib/caddy/.local/share/caddy/certificates/acme-v02.api.letsencrypt.org-directory/${domain}"
   folder_out='/etc/opt/simplex'
   key_name='web.key'
   cert_name='web.crt'

   # Copy certificate from Caddy directory to smp-server directory
   cp "${folder_in}/${domain}.crt" "${folder_out}/${cert_name}"
   # Assign correct permissions
   chown "$user":"$group" "${folder_out}/${cert_name}"

   # Copy certificate key from Caddy directory to smp-server directory
   cp "${folder_in}/${domain}.key" "${folder_out}/${key_name}"
   # Assign correct permissions
   chown "$user":"$group" "${folder_out}/${key_name}"
   ```

6. 赋予脚本可执行权限并执行它：

   ```sh
   chmod +x /usr/local/bin/simplex-servers-certs && /usr/local/bin/simplex-servers-certs
   ```

7. 检查证书是否已被复制：

   ```sh
   ls -haltr /etc/opt/simplex/web*
   ```

8. 创建 cron 任务，定期将证书复制到 smp 目录：

   ```sh
   sudo crontab -e
   ```

   ```sh
   # Every week on 00:20 sunday
   20 0 * * 0 /usr/local/bin/simplex-servers-certs
   ```

9. 然后：

   - 如果你运行的是 `v6.1.0-beta.2` 及以上版本，[重启服务器](#systemd-commands)。
   - 如果你运行的是低于 `v6.1.0-beta.2` 的版本，[升级服务器](#updating-your-smp-server)。

10. 从浏览器访问你部署的网页（`https://smp.example.org`）。你应该能看到你在 ini 文件中提供的 smp-server 信息。

## 名称解析

SimpleX 公共名称（如 `alice.simplex`）会解析为联系人和频道的地址。这些记录存储在 Ethereum 上的 SimpleX Namespace 注册合约中，因此解析名称意味着从 Ethereum 节点读取。更多内容请阅读 [SimpleX 公共名称](/docs/protocol/names-overview.md)。

启用 `[NAMES]` 部分后，你的 smp-server 会为连接到它的客户端解析名称：它将查询转发给本地 REST 解析器并返回地址。解析默认关闭，需要运行一套解析器栈（一个 Ethereum 节点加上解析器服务），它需要：

- 300 GB 或以上的 NVMe SSD（TLC，而非同步期间会卡顿的 QLC）
- 32 GB 内存和多核高速 CPU
- 初始 Ethereum 同步约需一天

### 1. 部署解析器栈

解析器栈（reth + nimbus Ethereum 节点以及解析器服务）随 [`scripts/resolver`](https://github.com/simplex-chat/simplexmq/tree/master/scripts/resolver) 提供，一条命令即可启动。详情见其 [README](https://github.com/simplex-chat/simplexmq/blob/master/scripts/resolver/README.md)。

```sh
git clone https://github.com/simplex-chat/simplexmq
cd simplexmq/scripts/resolver
docker compose up -d
```

自带的 `.env` 面向 Ethereum 主网，无需修改。开放点对点端口以便节点同步：

```sh
ufw allow 30303 &&\
ufw allow 9000
```

在节点完成同步之前（大约一天），解析器会返回错误。

### 2. 检查解析器

同步完成后，确认解析器健康并能解析名称：

```sh
curl -s http://127.0.0.1:8000/health
curl -s http://127.0.0.1:8000/resolve/foobar.testing
```

第一个应报告 `"ok": true`。第二个应返回测试名称 `foobar.testing` 的记录。

### 3. 将 smp-server 指向解析器

在 `/etc/opt/simplex/smp-server.ini` 中，设置 `[NAMES]` 部分：

```ini
[NAMES]
enable: on
resolver_endpoint: http://127.0.0.1:8000
```

当 smp-server 与解析器通过回环共享同一主机时，无需身份验证。如果位于另一台主机的 TLS 反向代理之后，请使用其 HTTPS 地址并添加凭据（普通 `http` 上的 `resolver_auth` 仅允许用于回环）：

```ini
[NAMES]
enable: on
resolver_endpoint: https://names.example.com:443
resolver_auth: basic <username>:<password>
```

### 4. 重启 smp-server

```sh
systemctl restart smp-server
```

服务器会在启动时记录解析器状态：

```
[NAMES] resolver enabled, endpoint=http://127.0.0.1:8000
[NAMES] endpoint probe ok
```

如果节点仍在同步，服务器仍会启动，但在解析器就绪之前名称查询会失败。

## 文档说明

`smp-server` 的所有必要文件都位于 `/etc/opt/simplex/` 文件夹中。

存储的消息、连接、统计信息和服务器日志位于 `/var/opt/simplex/` 文件夹中。

### SMP 服务器地址

SMP 服务器地址的格式如下：

```
smp://<fingerprint>[:<password>]@<public_hostname>[,<onion_hostname>]
```

- `<fingerprint>`

  你的 `smp-server` 证书指纹。你可以在 `/etc/opt/simplex/fingerprint` 中查看证书指纹。

- **可选** `<password>`

  你为 `smp-server` 配置的密码。你可以在 `/etc/opt/simplex/smp-server.ini` 的 `[AUTH]` 部分的 `create_password:` 字段中查看配置的密码。

- `<public_hostname>`，**可选** `<onion_hostname>`

  你为 `smp-server` 配置的主机名。你可以在 `/etc/opt/simplex/smp-server.ini` 的 `[TRANSPORT]` 部分的 `host:` 字段中查看配置的主机。

### Systemd 命令

要在主机启动时启动 `smp-server`，运行：

```sh
sudo systemctl enable smp-server.service

Created symlink /etc/systemd/system/multi-user.target.wants/smp-server.service → /etc/systemd/system/smp-server.service.
```

要启动 `smp-server`，运行：

```sh
sudo systemctl start smp-server.service
```

要检查 `smp-server` 的状态，运行：

```sh
sudo systemctl status smp-server.service

● smp-server.service - SMP server
     Loaded: loaded (/etc/systemd/system/smp-server.service; enabled; vendor preset: enabled)
     Active: active (running) since Sat 2022-11-23 19:23:21 UTC; 1min 48s ago
   Main PID: 30878 (smp-server)
     CGroup: /docker/5588ab759e80546b4296a7c50ffebbb1fb7b55b8401300e9201313b720989aa8/system.slice/smp-server.service
             └─30878 smp-server start

Nov 23 19:23:21 5588ab759e80 systemd[1]: Started SMP server.
Nov 23 19:23:21 5588ab759e80 smp-server[30878]: SMP server v3.4.0
Nov 23 19:23:21 5588ab759e80 smp-server[30878]: Fingerprint: d5fcsc7hhtPpexYUbI2XPxDbyU2d3WsVmROimcL90ss=
Nov 23 19:23:21 5588ab759e80 smp-server[30878]: Server address: smp://d5fcsc7hhtPpexYUbI2XPxDbyU2d3WsVmROimcL90ss=:V8ONoJ6ICwnrZnTC_QuSHfCEYq53uLaJKQ_oIC6-ve8=@<hostnames>
Nov 23 19:23:21 5588ab759e80 smp-server[30878]: Store log: /var/opt/simplex/smp-server-store.log
Nov 23 19:23:21 5588ab759e80 smp-server[30878]: Listening on port 5223 (TLS)...
Nov 23 19:23:21 5588ab759e80 smp-server[30878]: not expiring inactive clients
Nov 23 19:23:21 5588ab759e80 smp-server[30878]: creating new queues requires password
```

要停止 `smp-server`，运行：

```sh
sudo systemctl stop smp-server.service
```

要查看 `smp-server` 日志的尾部，运行：

```sh
sudo journalctl -fu smp-server.service

Nov 23 19:23:21 5588ab759e80 systemd[1]: Started SMP server.
Nov 23 19:23:21 5588ab759e80 smp-server[30878]: SMP server v3.4.0
Nov 23 19:23:21 5588ab759e80 smp-server[30878]: Fingerprint: d5fcsc7hhtPpexYUbI2XPxDbyU2d3WsVmROimcL90ss=
Nov 23 19:23:21 5588ab759e80 smp-server[30878]: Server address: smp://d5fcsc7hhtPpexYUbI2XPxDbyU2d3WsVmROimcL90ss=:V8ONoJ6ICwnrZnTC_QuSHfCEYq53uLaJKQ_oIC6-ve8=@<hostnames>
Nov 23 19:23:21 5588ab759e80 smp-server[30878]: Store log: /var/opt/simplex/smp-server-store.log
Nov 23 19:23:21 5588ab759e80 smp-server[30878]: Listening on port 5223 (TLS)...
Nov 23 19:23:21 5588ab759e80 smp-server[30878]: not expiring inactive clients
Nov 23 19:23:21 5588ab759e80 smp-server[30878]: creating new queues requires password
```

### 控制端口

在配置中启用控制端口后，管理员可以实时查看 smp-server 的信息。此外，它还允许删除队列以进行内容审核，并查看客户端、套接字等的调试信息。启用控制端口需要设置 `admin` 和 `user` 密码。

1. 为每个用户生成两个密码：

   ```sh
   tr -dc A-Za-z0-9 </dev/urandom | head -c 20; echo
   ```

2. 打开配置文件：

   ```sh
   vim /etc/opt/simplex/smp-server.ini
   ```

2. 配置控制端口并替换密码：

   ```ini
   [AUTH]
   control_port_admin_password: <your_randomly_generated_admin_password>
   control_port_user_password: <your_randomly_generated_user_password>

   [TRANSPORT]
   control_port: 5224
   ```

3. 重启服务器：

   ```sh
   systemctl restart smp-server
   ```

要访问控制端口，使用：

```sh
nc 127.0.0.1 5224
```

或：

```sh
telnet 127.0.0.1 5224
```

连接后，控制端口应输出：

```sh
SMP server control port
'help' for supported commands
```

要进行身份验证，输入以下内容并回车。将 `my_generated_password` 替换为配置中的 `user` 或 `admin` 密码：

```sh
auth my_generated_password
```

以下是命令的完整列表、其说明以及谁可以访问它们。

| 命令             | 说明                                                                           | 是否需要 `admin` 角色        |
| ---------------- | ------------------------------------------------------------------------------- | -------------------------- |
| `stats`          | 实时统计。字段说明见[每日统计](#daily-statistics)                              | -                          |
| `stats-rts`      | GHC/Haskell 统计。可通过 `+RTS -T -RTS` 选项启用                               | -                          |
| `clients`        | 客户端信息。用于调试。                                                          | yes                        |
| `sockets`        | 套接字的一般信息。                                                              | -                          |
| `socket-threads` | 每个套接字的线程信息。用于调试。                                                 | yes                        |
| `threads`        | 线程信息。用于调试。                                                            | yes                        |
| `server-info`    | 聚合的服务器信息。                                                               | -                          |
| `delete`         | 删除已知队列。用于内容审核。                                                     | -                          |
| `save`           | 将内存中的队列/消息保存。                                                       | yes                        |
| `help`           | 帮助菜单。                                                                      | -                          |
| `quit`           | 退出控制端口。                                                                  | -                          |

### 每日统计

你可以通过在 `/etc/opt/simplex/smp-server.ini` 的 `[STORE_LOG]` 部分将 `log_stats:` 字段设置为 `on`，来为 `Grafana` 仪表板启用 `smp-server` 统计。

日志将以 `csv` 文件形式存储在 `/var/opt/simplex/smp-server-stats.daily.log` 中。`csv` 文件的字段为：

```sh
fromTime,qCreated,qSecured,qDeleted,msgSent,msgRecv,dayMsgQueues,weekMsgQueues,monthMsgQueues,msgSentNtf,msgRecvNtf,dayCountNtf,weekCountNtf,monthCountNtf,qCount,msgCount,msgExpired,qDeletedNew,qDeletedSecured,pRelays_pRequests,pRelays_pSuccesses,pRelays_pErrorsConnect,pRelays_pErrorsCompat,pRelays_pErrorsOther,pRelaysOwn_pRequests,pRelaysOwn_pSuccesses,pRelaysOwn_pErrorsConnect,pRelaysOwn_pErrorsCompat,pRelaysOwn_pErrorsOther,pMsgFwds_pRequests,pMsgFwds_pSuccesses,pMsgFwds_pErrorsConnect,pMsgFwds_pErrorsCompat,pMsgFwds_pErrorsOther,pMsgFwdsOwn_pRequests,pMsgFwdsOwn_pSuccesses,pMsgFwdsOwn_pErrorsConnect,pMsgFwdsOwn_pErrorsCompat,pMsgFwdsOwn_pErrorsOther,pMsgFwdsRecv,qSub,qSubAuth,qSubDuplicate,qSubProhibited,msgSentAuth,msgSentQuota,msgSentLarge,msgNtfs,msgNtfNoSub,msgNtfLost,qSubNoMsg,msgRecvGet,msgGet,msgGetNoMsg,msgGetAuth,msgGetDuplicate,msgGetProhibited,psSubDaily,psSubWeekly,psSubMonthly,qCount2,ntfCreated,ntfDeleted,ntfSub,ntfSubAuth,ntfSubDuplicate,ntfCount,qDeletedAllB,qSubAllB,qSubEnd,qSubEndB,ntfDeletedB,ntfSubB,msgNtfsB,msgNtfExpired
```

**字段说明**

| 字段编号       | 字段名称                     | 字段说明          |
| ------------- | ---------------------------- | -------------------------- |
| 1             | `fromTime`                   | 统计日期         |
| 消息队列：                                                          |
| 2             | `qCreated`                   | 创建                    |
| 3             | `qSecured`                   | 建立                |
| 4             | `qDeleted`                   | 删除                    |
| 消息：                                                                 |
| 5             | `msgSent`                    | 发送                       |
| 6             | `msgRecv`                    | 接收                   |
| 7             | `dayMsgQueues`               | 一天内的活跃队列     |
| 8             | `weekMsgQueues`              | 一周内的活跃队列    |
| 9             | `monthMsgQueues`             | 一个月内的活跃队列   |
| 带"通知"标志的消息                                         |
| 10            | `msgSentNtf`                 | 发送                       |
| 11            | `msgRecvNtf`                 | 接收                   |
| 12            | `dayCountNtf`                | 一天内的活跃队列     |
| 13            | `weekCountNtf`               | 一周内的活跃队列    |
| 14            | `monthCountNtf`              | 一个月内的活跃队列   |
| 附加统计：                                                    |
| 15            | `qCount`                     | 存储的队列              |
| 16            | `msgCount`                   | 存储的消息            |
| 17            | `msgExpired`                 | 过期的消息           |
| 18            | `qDeletedNew`                | 新建后被删除的队列         |
| 19            | `qDeletedSecured`            | 加固后被删除的队列     |
| 与全部中继的请求会话：                                       |
| 20            | `pRelays_pRequests`          | - 请求                 |
| 21            | `pRelays_pSuccesses`         | - 成功                |
| 22            | `pRelays_pErrorsConnect`     | - 连接错误        |
| 23            | `pRelays_pErrorsCompat`      | - 兼容性错误     |
| 24            | `pRelays_pErrorsOther`       | - 其他错误             |
| 与自有中继的请求会话：                                       |
| 25            | `pRelaysOwn_pRequests`       | - 请求                 |
| 26            | `pRelaysOwn_pSuccesses`      | - 成功                |
| 27            | `pRelaysOwn_pErrorsConnect`  | - 连接错误        |
| 28            | `pRelaysOwn_pErrorsCompat`   | - 兼容性错误   |
| 29            | `pRelaysOwn_pErrorsOther`    | - 其他错误    |
| 向全部中继转发消息：                                           |
| 30            | `pMsgFwds_pRequests`         | - 请求                 |
| 31            | `pMsgFwds_pSuccesses`        | - 成功                |
| 32            | `pMsgFwds_pErrorsConnect`    | - 连接错误    |
| 33            | `pMsgFwds_pErrorsCompat`     | - 兼容性错误     |
| 34            | `pMsgFwds_pErrorsOther`      | - 其他错误             |
| 向自有中继转发消息：                                            |
| 35            | `pMsgFwdsOwn_pRequests`      | - 请求                 |
| 36            | `pMsgFwdsOwn_pSuccesses`     | - 成功     |
| 37            | `pMsgFwdsOwn_pErrorsConnect` | - 连接错误        |
| 38            | `pMsgFwdsOwn_pErrorsCompat`  | - 兼容性错误  |
| 39            | `pMsgFwdsOwn_pErrorsOther`   | - 其他错误   |
| 接收到的消息转发：                                                |
| 40            | `pMsgFwdsRecv`               |                            |
| 消息队列订阅错误：                                        |
| 41            | `qSub`                       | 全部                        |
| 42            | `qSubAuth`                   | 身份验证错误      |
| 43            | `qSubDuplicate`              | 重复 SUB 错误       |
| 44            | `qSubProhibited`             | 禁止的 SUB 错误      |
| 消息错误：                                                           |
| 45            | `msgSentAuth`                | 身份验证错误      |
| 46            | `msgSentQuota`               | 配额错误               |
| 47            | `msgSentLarge`               | 大消息错误       |
| 48            | `msgNtfs`                    | XXXXXXXXXXXXXXXXXXXX       |
| 49            | `msgNtfNoSub`                | XXXXXXXXXXXXXXXXXXXX       |
| 50            | `msgNtfLost`                 | XXXXXXXXXXXXXXXXXXXX       |
| 51            | `qSubNoMsg`                  | 已移除，始终为 0          |
| 52            | `msgRecvGet`                 | XXXXXXXXXXXXXXXXX          |
| 53            | `msgGet`                     | XXXXXXXXXXXXXXXXX          |
| 54            | `msgGetNoMsg`                | XXXXXXXXXXXXXXXXX          |
| 55            | `msgGetAuth`                 | XXXXXXXXXXXXXXXXX          |
| 56            | `msgGetDuplicate`            | XXXXXXXXXXXXXXXXX          |
| 57            | `msgGetProhibited`           | XXXXXXXXXXXXXXXXX          |
| 58            | `psSub_dayCount`             | 已移除，始终为 0          |
| 59            | `psSub_weekCount`            | 已移除，始终为 0          |
| 60            | `psSub_monthCount`           | 已移除，始终为 0          |
| 61            | `qCount`                     | XXXXXXXXXXXXXXXXX          |
| 62            | `ntfCreated`                 | XXXXXXXXXXXXXXXXX          |
| 63            | `ntfDeleted`                 | XXXXXXXXXXXXXXXXX          |
| 64            | `ntfSub`                     | XXXXXXXXXXXXXXXXX          |
| 65            | `ntfSubAuth`                 | XXXXXXXXXXXXXXXXX          |
| 66            | `ntfSubDuplicate`            | XXXXXXXXXXXXXXXXX          |
| 67            | `ntfCount`                   | XXXXXXXXXXXXXXXXX          |
| 68            | `qDeletedAllB`               | XXXXXXXXXXXXXXXXX          |
| 69            | `qSubAllB`                   | XXXXXXXXXXXXXXXXX          |
| 70            | `qSubEnd`                    | XXXXXXXXXXXXXXXXX          |
| 71            | `qSubEndB`                   | XXXXXXXXXXXXXXXXX          |
| 72            | `ntfDeletedB`                | XXXXXXXXXXXXXXXXX          |
| 73            | `ntfSubB`                    | XXXXXXXXXXXXXXXXX          |
| 74            | `msgNtfsB`                   | XXXXXXXXXXXXXXXXX          |
| 75            | `msgNtfExpired`              | XXXXXXXXXXXXXXXXX          |

要将 `csv` 导入 `Grafana`，应：

1. 安装 Grafana 插件：[Grafana - CSV datasource](https://grafana.com/grafana/plugins/marcusolsson-csv-datasource/)

2. 追加以下内容以允许本地模式：

   ```sh
   [plugin.marcusolsson-csv-datasource]
   allow_local_mode = true
   ```

   ... 到 `/etc/grafana/grafana.ini`

3. 添加 CSV 数据源：

   - 在侧边菜单中，点击 Configuration 选项卡（齿轮图标）
   - 在 Data Sources 选项卡的右上角点击 Add data source
   - 在搜索框中输入 "CSV" 以找到 CSV 数据源
   - 点击显示 "CSV" 的搜索结果
   - 在 URL 中输入指向 CSV 内容的文件

4. 完成！你现在应该可以创建自己的统计仪表板了。

更多文档请参见：[CSV Data Source for Grafana - Documentation](https://grafana.github.io/grafana-csv-datasource/)

## 更新你的 SMP 服务器

要将你的 smp-server 更新到最新版本，请选择你的安装方式并按照步骤操作：

   - 手动部署

     1. 停止服务器：

        ```sh
        sudo systemctl stop smp-server
        ```

     2. 更新二进制文件：

        ```sh
         curl -L https://github.com/simplex-chat/simplexmq/releases/latest/download/smp-server-ubuntu-20_04-x86-64 -o /usr/local/bin/smp-server && chmod +x /usr/local/bin/smp-server
        ```

     3. 启动服务器：

        ```sh
        sudo systemctl start smp-server
        ```

   - [官方安装脚本](https://github.com/simplex-chat/simplexmq#using-installation-script)

     1. 执行以下命令：

        ```sh
        sudo simplex-servers-update
        ```

        要安装特定版本，运行：

        ```sh
        export VER=<version_from_github_releases> &&\
        sudo -E simplex-servers-update
        ```

     2. 完成！

   - [Docker 容器](https://github.com/simplex-chat/simplexmq#using-docker)

     1. 停止并移除容器：

        ```sh
        docker rm $(docker stop $(docker ps -a -q --filter ancestor=simplexchat/smp-server --format="\{\{.ID\}\}"))
        ```

     2. 拉取最新镜像：

        ```sh
        docker pull simplexchat/smp-server:latest
        ```

     3. 启动新容器：

        ```sh
        docker run -d \
          -p 5223:5223 \
          -p 443:443 \
          -v $HOME/simplex/smp/config:/etc/opt/simplex:z \
          -v $HOME/simplex/smp/logs:/var/opt/simplex:z \
          simplexchat/smp-server:latest
        ```

   - [Linode Marketplace](https://www.linode.com/marketplace/apps/Jimmy32767255/Simplex-Chat-Jim/)

     1. 拉取最新镜像：

        ```sh
        docker-compose --project-directory /etc/docker/compose/simplex pull
        ```

     2. 重启容器：

        ```sh
        docker-compose --project-directory /etc/docker/compose/simplex up -d --remove-orphans
        ```

     3. 移除过时的镜像：

        ```sh
        docker image prune
        ```

## 复现构建

你可以按照以下说明在本地复现服务器二进制文件。

如果你是安全专家或研究人员，你可以通过为发布的校验和签名来帮助 SimpleX 网络和用户社区——我们将[发布你的签名](https://github.com/simplex-chat/simplexmq/releases/tag/v6.3.1)。欢迎联系我们！

要复现构建，你必须具备：

- Linux 机器
- `x86-64` 架构
- 已安装 `docker`、`curl` 和 `git`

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

4. 编译完成后，你会看到一个以标签命名的文件夹（例如 `v6.3.1`），其中包含两个子文件夹：

   ```sh
   ls v6.3.1
   ```

   ```sh
   from-source  prebuilt  _sha256sums
   ```

   文件 _sha256sums 包含所有构建的哈希值——你可以将其与 GitHub release 中的同名文件进行比对。

## 配置应用以使用你的服务器

要将应用配置为使用你的消息服务器，请复制其完整地址（包括密码），并将其添加到应用中。你可以选择将你的服务器与预设服务器一起使用，也可以不使用预设服务器——你可以移除或禁用它们。

你还可以让朋友扫描服务器设置中的二维码来分享你的服务器地址——二维码中会包含服务器密码，因此他们也能够通过你的服务器接收消息。

_请注意_：需要 SMP 服务器 4.0 版本才支持密码。如果你已经部署了服务器，可以通过在服务器 INI 文件中添加密码来启用密码支持。

<img src="./server_config_1.png" width="288"> &nbsp;&nbsp; <img src="./server_config_2.png" width="288"> &nbsp;&nbsp; <img src="./server_config_3.png" width="288">
