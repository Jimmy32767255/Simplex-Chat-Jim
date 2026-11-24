| 中文 | [EN](/docs/XFTP-SERVER.md) |
---
title: 部署你自己的 XFTP 服务器
revision: 31.07.2023
---
# 部署你自己的 XFTP 服务器

## 目录

- [概述](#overview)
- [安装方式](#installation-options)
   - [systemd 服务](#systemd-service)，可使用[安装脚本](#installation-script)或[手动部署](#manual-deployment)
   - [Docker 容器](#docker-container)
   - [Linode marketplace](#linode-marketplace)
- [安装 Tor](#tor-installation)
- [配置](#configuration)
- [文档说明](#documentation)
   - [XFTP 服务器地址](#xftp-server-address)
   - [Systemd 命令](#systemd-commands)
   - [控制端口](#control-port)
   - [每日统计](#daily-statistics)
- [更新你的 XFTP 服务器](#updating-your-xftp-server)
- [配置应用以使用该服务器](#configuring-the-app-to-use-the-server)

## 概述

XFTP 是一种专注于元数据保护的新型文件传输协议——它基于与 SimpleX Chat 聊天软件中使用的 SimpleX Messaging Protocol 相同的原则：

   - 异步文件传输——发送者无需在线，文件即可被接收；文件在 XFTP 中继上保存一段有限的时间（目前为 48 小时），或直到被发送者删除。
   - 文件内容的填充式端到端加密。
   - 内容填充为固定大小的块，经不同的 XFTP 中继发送，由接收客户端重新组装为原始文件。
   - 高效地发送给多个接收者（文件只需上传一次）。
   - 中继的发送流量与接收流量之间不存在共同的标识符或密文，与 SMP 中继传送消息的方式相同。
   - 保护发送者的 IP 地址不被接收者获知。

## 安装方式

你可以通过以下方式之一安装 XFTP 服务器：

- [systemd 服务](#systemd-service)
   - 使用[安装脚本](#installation-script)——**推荐**
   - 或[手动部署](#manual-deployment)
- 来自 DockerHub 的 [Docker 容器](#docker-container)
- [Linode marketplace](#linode-marketplace)

### systemd 服务

#### 安装脚本

该安装脚本会自动安装二进制文件、systemd 服务，以及用于管理备份、更新和卸载的附加脚本。这是推荐的选项，因为它灵活、易于更新，并且已在我们的服务器上久经考验。

**请注意**，目前仅支持 Ubuntu 发行版。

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

输入 `2` 并回车，安装 `xftp-server`。

#### 手动部署

手动安装是最高级的部署方式，提供最大的灵活性。一般只推荐高级用户使用。

1. 安装二进制文件：

   - 使用官方二进制文件：

     ```sh
     curl -L https://github.com/simplex-chat/simplexmq/releases/latest/download/xftp-server-ubuntu-20_04-x86-64 -o /usr/local/bin/xftp-server && chmod +x /usr/local/bin/xftp-server
     ```

   - 从源码编译：

     请参阅 [从源码构建：使用你的发行版](https://github.com/simplex-chat/simplexmq#using-your-distribution)


2. 为 `xftp-server` 创建用户和组：

   ```sh
   sudo useradd -m xftp
   ```

3. 创建必要的目录并分配权限：

   ```sh
   sudo mkdir -p /var/opt/simplex-xftp /etc/opt/simplex-xftp /srv/xftp
   sudo chown xftp:xftp /var/opt/simplex-xftp /etc/opt/simplex-xftp /srv/xftp
   ```

4. 在防火墙中放行 xftp-server 端口：

   ```sh
   # For Ubuntu
   sudo ufw allow 443/tcp
   # For Fedora
   sudo firewall-cmd --permanent --add-port=443/tcp && \
   sudo firewall-cmd --reload
   ```

5. **可选**——如果你使用的发行版带有 `systemd`，请创建内容如下的 `/etc/systemd/system/xftp-server.service` 文件：

   ```sh
   [Unit]
   Description=XFTP server systemd service
  
   [Service]
   User=xftp
   Group=xftp
   Type=simple
   ExecStart=/usr/local/bin/xftp-server start +RTS -N -RTS
   ExecStopPost=/usr/bin/env sh -c '[ -e "/var/opt/simplex-xftp/file-server-store.log" ] && cp "/var/opt/simplex-xftp/file-server-store.log" "/var/opt/simplex-xftp/file-server-store.log.$(date +'%%FT%%T')"'
   LimitNOFILE=65535
   KillSignal=SIGINT
   TimeoutStopSec=infinity
   AmbientCapabilities=CAP_NET_BIND_SERVICE
      
   [Install]
   WantedBy=multi-user.target
   ```

   然后执行 `sudo systemctl daemon-reload`。

### Docker 容器

你可以使用 Docker Compose 部署 xftp-server。这是第二推荐的选项，因为它流行且部署相对容易。

此部署提供两个 Docker Compose 文件：**自动**版本和**手动**版本。如果不确定，请选择**自动**版本。

这将从 [Docker Hub](https://hub.docker.com/r/simplexchat) 下载镜像。

1. 创建 `xftp-server` 目录并进入：

  ```sh
  mkdir xftp-server && cd xftp-server
  ```

2. 创建内容如下的 `docker-compose.yml` 文件：

  你也可以从这里获取——[docker-compose-xftp.yml](https://raw.githubusercontent.com/simplex-chat/simplexmq/refs/heads/stable/scripts/docker/docker-compose-xftp.yml)。别忘了把它重命名为 `docker-compose.yml`。

  ```yaml
  name: SimpleX Chat - xftp-server

  services:
    xftp-server:
      image: ${SIMPLEX_XFTP_IMAGE:-simplexchat/xftp-server:latest}
      environment:
        ADDR: ${ADDR?"Please specify the domain."}
        QUOTA: ${QUOTA?"Please specify disk quota."}
        PASS: ${PASS:-}
      volumes:
        - ./xftp_configs:/etc/opt/simplex-xftp
        - ./xftp_state:/var/opt/simplex-xftp
        - ./xftp_files:/srv/xftp
      ports:
        - 443:443
      restart: unless-stopped
  ```

3. 在同一目录中创建内容如下的 `.env` 文件：

  你也可以从这里获取——[docker-compose-xftp.env](https://raw.githubusercontent.com/simplex-chat/simplexmq/refs/heads/stable/scripts/docker/docker-compose-xftp.yml)。别忘了把它重命名为 `.env`。

  根据你的偏好修改变量。

  ```env
  # Mandatory
  ADDR=your_ip_or_addr
  QUOTA=120gb

  # Optional
  #PASS='123123'
  ```

4. 启动你的容器：

  ```sh
  docker compose up
  ```

### Linode marketplace

你可以在创建新的 Linode 虚拟机时部署 xftp-server。请参阅：[Linode Marketplace](https://www.linode.com/marketplace/apps/Jimmy32767255/Simplex-Chat-Jim/)

## 安装 Tor

xftp-server 也可以部署为通过 [tor](https://www.torproject.org) 网络提供服务。以 `root` 用户运行以下命令。

1. 安装 tor：

   我们假设你使用基于 Ubuntu/Debian 的发行版。如果不是，请参阅 [tor 官方文档](https://community.torproject.org/onion-services/setup/install/)或你的发行版指南。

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

     并将以下几行插入到配置文件的底部。请注意以 `#` 开头的行：它们是关于各个选项的注释。

     ```sh
     # Enable log (otherwise, tor doesn't seem to deploy onion address)
     Log notice file /var/log/tor/notices.log
     # Enable single hop routing (2 options below are dependencies of third). Will reduce latency in exchange of anonimity (since tor runs alongside xftp-server and onion address will be displayed in clients, this is totally fine)
     SOCKSPort 0
     HiddenServiceNonAnonymousMode 1
     HiddenServiceSingleHopMode 1
     # xftp-server hidden service host directory and port mappings
     HiddenServiceDir /var/lib/tor/simplex-xftp/
     HiddenServicePort 443 localhost:443
     ```

   - 创建目录：

     ```sh
     mkdir /var/lib/tor/simplex-xftp/ && chown debian-tor:debian-tor /var/lib/tor/simplex-xftp/ && chmod 700 /var/lib/tor/simplex-xftp/
     ```

3. 启动 tor：

   启用 `systemd` 服务并启动 tor。官方的 `tor` 在首次启动时有点不稳定，可能不会创建 onion 主机地址，所以我们以防万一重启一次。

   ```sh
   systemctl enable tor && systemctl start tor && systemctl restart tor
   ```

4. 显示 onion 主机：

   执行以下命令显示你的 onion 主机地址：

   ```sh
   cat /var/lib/tor/simplex-xftp/hostname
   ```

## 配置

要查看有哪些可用选项，请不带参数执行 `xftp-server`：

```sh
sudo su xftp -c xftp-server

...
Available commands:
  init                     Initialize server - creates /etc/opt/simplex-xftp and
                           /var/opt/simplex-xftp directories and configuration
                           files
  start                    Start server (configuration:
                           /etc/opt/simplex-xftp/file-server.ini)
  delete                   Delete configuration and log files

```

你可以执行 `su xftp -c "xftp-server <command> -h"` 获取更多帮助。

接下来，我们需要配置 `xftp-server`：

```sh
sudo su xftp -c "xftp-server init -h"

...
Available options:
  -l,--store-log           Enable store log for persistence
  -a,--sign-algorithm ALG  Signature algorithm used for TLS certificates:
                           ED25519, ED448 (default: ED448)
  --ip IP                  Server IP address, used as Common Name for TLS online
                           certificate if FQDN is not supplied
                           (default: "127.0.0.1")
  -n,--fqdn FQDN           Server FQDN used as Common Name for TLS online
                           certificate
  -p,--path PATH           Path to the directory to store files
  -q,--quota QUOTA         File storage quota (e.g. 100gb)
  -h,--help                Show this help text
```

你应该根据自己的使用场景确定需要哪些参数，然后执行 `xftp-server init`：

```sh
sudo su xftp -c "xftp-server init -<your flag> <your option>"
```

例如，运行：

```sh
sudo su xftp -c "xftp-server init -l --ip 192.168.1.5 -q '20gb' -p /srv/xftp/"
```

以如下方式初始化你的 `xftp-server` 配置：

- 服务器重启后恢复连接（`-l` 参数），
- IP 地址 `192.168.1.5`（`--ip` 参数），
- 将总存储配额设为 10Gb（`-q` 参数），
- 将文件存储在 `/srv/xftp` 目录（`-p` 参数）。

要为你的 `xftp-server` 设置密码保护，请在配置中修改：

   1. 用以下命令打开配置：

      ```sh
      sudo su xftp -c "vim /etc/opt/simplex-xftp/file-server.ini"
      ```
   2. 在 `[AUTH]` 部分取消 `create_password` 的注释并修改它：

      ```sh
      ...
      [AUTH]
      # Set new_files option to off to completely prohibit uploading new files.
      # This can be useful when you want to decommission the server, but still allow downloading the existing files.
      new_files: on
      
      # Use create_password option to enable basic auth to upload new files.
      # The password should be used as part of server address in client configuration:
      # xftp://fingerprint:password@host1,host2
      # The password will not be shared with file recipients, you must share it only
      # with the users who you want to allow uploading files to your server.
      create_password: your_very_secure_password
      ...
      ```
---

之后，你的安装就完成了，终端输出中应该会看到类似这样的内容：

```sh
Certificate request self-signature ok
subject=CN = 192.168.1.5
Server initialized, you can modify configuration in /etc/opt/simplex-xftp/file-server.ini.
Run `file-server start` to start server.
----------
You should store CA private key securely and delete it from the server.
If server TLS credential is compromised this key can be used to sign a new one, keeping the same server identity and established connections.
CA private key location:
/etc/opt/simplex-xftp/ca.key
----------
SimpleX XFTP server v0.1.0
Fingerprint: ioyYeRyy4SqJkNvb_7nM04MuLasOM4c-acVyVnqw248=
Server address: xftp://ioyYeRyy4SqJkNvb_7nM04MuLasOM4c-acVyVnqw248=@<hostnames>
```

上面的服务器地址应填入你的客户端配置；如果你设置了服务器密码，则只应与你希望允许向你的服务器上传文件的人分享。如果你在初始化时传入了 IP 地址或主机名，它们会作为服务器地址的一部分被打印出来，否则请把 `<hostnames>` 替换为实际的服务器地址。

## 文档说明

`xftp-server` 的所有必要文件位于 `/etc/opt/simplex-xftp/` 目录。

存储的消息、连接、统计信息和服务器日志位于 `/var/opt/simplex-xftp/` 目录。

上传文件的位置由用户配置。在本指南中我们使用 `/srv/xftp/`

### XFTP 服务器地址

XFTP 服务器地址的格式如下：

```
xftp://<fingerprint>[:<password>]@<public_hostname>[,<onion_hostname>]
```

- `<fingerprint>`

  你的 `xftp-server` 证书指纹。你可以在 `/etc/opt/simplex-xftp/fingerprint` 中查看证书指纹。

- **可选** `<password>`

  你配置的 `xftp-server` 密码。你可以在 `/etc/opt/simplex-xftp/file-server.ini` 中 `[AUTH]` 部分的 `create_password:` 字段查看配置的密码。

- `<public_hostname>`，**可选** `<onion_hostname>`

  你配置的 `xftp-server` 主机名。你可以在 `/etc/opt/simplex-xftp/file-server.ini` 中 `[TRANSPORT]` 部分的 `host:` 字段查看配置的主机。

### Systemd 命令

要让 `xftp-server` 随主机启动，运行：

```sh
sudo systemctl enable xftp-server.service

Created symlink /etc/systemd/system/multi-user.target.wants/xftp-server.service → /etc/systemd/system/xftp-server.service.
```

要启动 `xftp-server`，运行：

```sh
sudo systemctl start xftp-server.service
```

要检查 `xftp-server` 的状态，运行：

```sh
sudo systemctl status xftp-server.service

● xftp-server.service - XFTP server systemd service
     Loaded: loaded (/etc/systemd/system/xftp-server.service; enabled; vendor preset: enabled)
     Active: active (running) since Sat 2023-03-11 13:11:55 UTC; 1 months 10 days ago
   Main PID: 110770 (xftp-server)
      Tasks: 14 (limit: 4611)
     Memory: 2.4G
     CGroup: /system.slice/xftp-server.service
             └─110770 /usr/local/bin/xftp-server start +RTS -N -RTS

Feb 27 19:21:11 localhost systemd[1]: Started XFTP server systemd service.
Feb 27 19:21:11 localhost xftp-server[2350]: SimpleX XFTP server v0.1.0
Feb 27 19:21:11 localhost xftp-server[2350]: Fingerprint: ioyYeRyy4SqJkNvb_7nM04MuLasOM4c-acVyVnqw248=
Feb 27 19:21:11 localhost xftp-server[2350]: Server address: xftp://ioyYeRyy4SqJkNvb_7nM04MuLasOM4c-acVyVnqw248=@<hostnames>
Feb 27 19:21:11 localhost xftp-server[2350]: Store log: /var/opt/simplex-xftp/file-server-store.log
Feb 27 19:21:11 localhost xftp-server[2350]: Uploading new files allowed.
Feb 27 19:21:11 localhost xftp-server[2350]: Listening on port 443...
Feb 27 19:21:11 localhost xftp-server[2350]: [INFO 2023-02-27 19:21:11 +0000 src/Simplex/FileTransfer/Server/Env.hs:85] Total / available storage: 64424509440 / 64424509440
```

要停止 `xftp-server`，运行：

```sh
sudo systemctl stop xftp-server.service
```

要查看 `xftp-server` 日志的尾部，运行：

```sh
sudo journalctl -fu xftp-server.service

Feb 27 19:21:11 localhost systemd[1]: Started XFTP server systemd service.
Feb 27 19:21:11 localhost xftp-server[2350]: SimpleX XFTP server v0.1.0
Feb 27 19:21:11 localhost xftp-server[2350]: Fingerprint: ioyYeRyy4SqJkNvb_7nM04MuLasOM4c-acVyVnqw248=
Feb 27 19:21:11 localhost xftp-server[2350]: Server address: xftp://ioyYeRyy4SqJkNvb_7nM04MuLasOM4c-acVyVnqw248=@<hostnames>
Feb 27 19:21:11 localhost xftp-server[2350]: Store log: /var/opt/simplex-xftp/file-server-store.log
Feb 27 19:21:11 localhost xftp-server[2350]: Uploading new files allowed.
Feb 27 19:21:11 localhost xftp-server[2350]: Listening on port 443...
Feb 27 19:21:11 localhost xftp-server[2350]: [INFO 2023-02-27 19:21:11 +0000 src/Simplex/FileTransfer/Server/Env.hs:85] Total / available storage: 64424509440 / 64424509440
```

### 控制端口

在配置中启用控制端口后，管理员可以实时查看 xftp-server 的信息。此外，它还允许删除文件块以进行内容审核，并查看有关客户端、套接字等的调试信息。启用控制端口需要设置 `admin` 和 `user` 两个密码。

1. 为每个用户生成两个密码：

   ```sh
   tr -dc A-Za-z0-9 </dev/urandom | head -c 20; echo
   ```

2. 打开配置文件：

   ```sh
   vim /etc/opt/simplex-xftp/file-server.ini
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
   systemctl restart xftp-server
   ```

要访问控制端口，使用：

```sh
nc 127.0.0.1 5224
```

或者：

```sh
telnet 127.0.0.1 5224
```

连接后，控制端口会打印：

```sh
XFTP server control port
'help' for supported commands
```

要进行身份验证，输入以下内容并回车。将 `my_generated_password` 替换为配置中的 `user` 或 `admin` 密码：

```sh
auth my_generated_password
```

以下是命令的完整列表、它们的描述以及可以访问它们的角色。

| 命令          | 描述                                                                     | 需要 `admin` 角色      |
| ---------------- | ------------------------------------------------------------------------------- | -------------------------- |
| `stats-rts`      | GHC/Haskell 统计信息。可通过 `+RTS -T -RTS` 选项启用               | -                          |
| `delete`         | 删除已知的文件块。可用于内容审核。                         | -                          |
| `help`           | 帮助菜单。                                                                      | -                          |
| `quit`           | 退出控制端口。                                                          | -                          |

### 每日统计

你可以为 `Grafana` 仪表板启用 `xftp-server` 统计，方法是在 `/etc/opt/simplex-xftp/file-server.ini` 中 `[STORE_LOG]` 部分的 `log_stats:` 字段设置为 `on`。

日志将以 `csv` 文件形式存储在 `/var/opt/simplex-xftp/file-server-stats.daily.log`。该 `csv` 文件的字段为：

```sh
fromTime,filesCreated,fileRecipients,filesUploaded,filesDeleted,dayCount,weekCount,monthCount,fileDownloads,fileDownloadAcks,filesCount,filesSize
```

- `fromTime` - 时间戳；事件的日期和时间

- `filesCreated` - 整数；创建的文件块数

- `fileRecipients` - 整数；文件块接收者数量

- `filesUploaded` - 整数；上传的文件块数

- `filesDeleted` - 整数；删除的文件块数

- `dayCount` - 整数；一天内上传的文件块数

- `weekCount` - 整数；一周内上传的文件块数

- `monthCount` - 整数；一个月内上传的文件块数

- `fileDownloads` - 整数；下载的文件块数

- `filesCount` - 整数；已存储文件块的数量

- `filesSize` - 整数；上传文件块的总大小


要将 `csv` 导入 `Grafana`，需要：

1. 安装 Grafana 插件：[Grafana - CSV datasource](https://grafana.com/grafana/plugins/marcusolsson-csv-datasource/)

2. 通过追加以下内容允许本地模式：

   ```sh
   [plugin.marcusolsson-csv-datasource]
   allow_local_mode = true
   ```

   ……到 `/etc/grafana/grafana.ini` 中

3. 添加一个 CSV 数据源：

   - 在侧边菜单中，点击 Configuration 标签页（齿轮图标）
   - 在 Data Sources 标签页的右上角点击 Add data source
   - 在搜索框中输入 "CSV" 以找到 CSV 数据源
   - 点击搜索结果中的 "CSV"
   - 在 URL 中，输入一个指向 CSV 内容的文件

4. 完成！你现在应该可以创建自己的统计仪表板了。

更多文档请参阅：[CSV Data Source for Grafana - Documentation](https://grafana.github.io/grafana-csv-datasource/)


## 更新你的 XFTP 服务器

要将你的 XFTP 服务器更新到最新版本，请选择你的安装方式并按以下步骤操作：

   - 手动部署
     1. 停止服务器：
        ```sh
        sudo systemctl stop xftp-server
        ```
     2. 更新二进制文件：
        ```sh
         curl -L https://github.com/simplex-chat/simplexmq/releases/latest/download/xftp-server-ubuntu-20_04-x86-64 -o /usr/local/bin/xftp-server && chmod +x /usr/local/bin/xftp-server
        ```
     3. 启动服务器：
        ```sh
        sudo systemctl start xftp-server
        ```

   - [官方安装脚本](https://github.com/simplex-chat/simplexmq#using-installation-script)
     1. 执行以下命令：
        ```sh
        sudo simplex-servers-update
        ```
     2. 完成！

   - [Docker 容器](https://github.com/simplex-chat/simplexmq#using-docker)
     1. 停止并移除容器：
        ```sh
        docker rm $(docker stop $(docker ps -a -q --filter ancestor=simplexchat/xftp-server --format="\{\{.ID\}\}"))
        ```
     2. 拉取最新镜像：
        ```sh
        docker pull simplexchat/xftp-server:latest
        ```
     3. 启动新容器：
        ```sh
        docker run -d \
          -p 443:443 \
          -v $HOME/simplex/xftp/config:/etc/opt/simplex-xftp:z \
          -v $HOME/simplex/xftp/logs:/var/opt/simplex-xftp:z \
          -v $HOME/simplex/xftp/files:/srv/xftp:z \
          simplexchat/xftp-server:latest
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
     3. 清理过时的镜像：
        ```sh
        docker image prune
        ```

## 配置应用以使用该服务器

请参阅：[SMP 服务器：配置应用以使用该服务器](/docs/SERVER.md#configuring-the-app-to-use-the-server)。
