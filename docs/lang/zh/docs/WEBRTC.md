| 中文 | [EN](/docs/WEBRTC.md) |
---
title: 使用自定义 WebRTC ICE 服务器
revision: 31.01.2023
---

| 更新于 31.01.2023 | 语言：[EN](/docs/WEBRTC.md), [FR](/docs/lang/fr/WEBRTC.md), [CZ](/docs/lang/cs/WEBRTC.md), [PL](/docs/lang/pl/WEBRTC.md) |

# 在 SimpleX Chat 中使用自定义 WebRTC ICE 服务器

## 部署 STUN/TURN 服务器

在本指南中，我们将使用功能最完善、久经考验的 STUN/TURN 服务器实现——[`coturn`](https://github.com/coturn/coturn)，以及 [`Ubuntu 20.04 LTS`](https://ubuntu.com/download/server) Linux 发行版。

0. 获取 `stun.$YOUR_DOMAIN` 和 `turn.$YOUR_DOMAIN` 的证书。

   我们使用 [Let's Encrypt](https://letsencrypt.org/getting-started/)。

1. 从主仓库安装 `coturn` 软件包。

```sh
apt update && apt install coturn
```

2. 取消 `/etc/default/coturn` 中 `TURNSERVER_ENABLED=1` 的注释：

```sh
sed -i '/TURN/s/^#//g' /etc/default/coturn
```

3. 在 `/etc/turnserver.conf` 中配置 `coturn`：

   另请参阅各选项的注释说明。

```sh
# Also listen to 443 port for tls
alt-tls-listening-port=443
# Use fingerprints in the TURN messages
fingerprint
# Use long-term credentials mechanism
lt-cred-mech
# Your credentials
user=$YOUR_LOGIN:$YOUR_PASSWORD
# Your server domain
server-name=$YOUR_DOMAIN
# The default realm to be used for the users when no explicit origin/realm relationship was found
realm=$YOUR_DOMAIN
# Path to your certificates. Make sure they're readable by coturn process user/group
cert=/var/lib/turn/cert.pem
pkey=/var/lib/turn/key.pem
# Use 2066 bits predefined DH TLS key
dh2066
# Log to journalctl
syslog
# User/group which will be running coturn service
proc-user=turnserver
proc-group=turnserver
# Disable weak encryption
no-tlsv1
no-tlsv1_1
no-tlsv1_2
```

4. 启动并启用 `coturn` 服务：

```sh
systemctl enable coturn && systemctl start coturn
```

5. 可选：如果使用 `ufw` 防火墙，请打开相关端口：

- **3478** – "普通" TURN/STUN；
- **5349** – 基于 TLS 的 TURN/STUN；
- **443** – 基于 TLS 的 TURN/STUN，可以绕过防火墙；
- **49152:65535** – Coturn 默认用于 TURN 中继的端口范围。

```sh
# For Ubuntu
sudo ufw allow 3478 && \
sudo ufw allow 443 && \
sudo ufw allow 5349 && \
sudo ufw allow 49152:65535/tcp && \
sudo ufw allow 49152:65535/udp

# For Fedora
sudo firewall-cmd --permanent --add-port=443/tcp && \
sudo firewall-cmd --permanent --add-port=443/udp && \
sudo firewall-cmd --permanent --add-port=5349/tcp && \
sudo firewall-cmd --permanent --add-port=5349/udp && \
sudo firewall-cmd --permanent --add-port=49152:65535/tcp && \
sudo firewall-cmd --permanent --add-port=49152:65535/udp && \
sudo firewall-cmd --reload
```

## 配置移动应用

要让你的移动应用使用你的服务器：

1. 打开 `Settings / Network & Servers / WebRTC ICE servers`，并打开 `Configure ICE servers` 开关。

2. 在输入框中输入所有服务器地址，每行一个，例如你的服务器使用端口 5349 时：

```
stun:stun.example.com:5349
turn:username:password@turn.example.com:5349
```

这样就完成了——你现在可以通过自己的服务器进行音频和视频通话，而不必与我们的服务器共享任何数据（除了在与联系人的 E2E 加密消息中交换密钥之外）。

## 故障排查

- **判断服务器是否可用**：

  在终端运行以下命令：

  ```sh
  ping <your_ip_or_domain>
  ```

  如果数据包正在传输，说明服务器已上线！

- **判断端口是否开放**：

  在终端运行以下命令：

  ```sh
  nc -zvw10 <your_ip_or_domain> 443 5349
  ```

  你应该会看到：

  ```
  Connection to <your_ip_or_domain> 443 port [tcp/https] succeeded!
  Connection to <your_ip_or_domain> 5349 port [tcp/*] succeeded!
  ```

- **测试 STUN/TURN 连通性**：

  1. 访问 [IceTest](https://icetest.info/)。

  2. 在 **Build up ICE Server List** 区域中，添加：

     <img src="./stun_1.png">

     - `STUN: stun:<your_ip_or_domain>:<port>`，然后点击 `Add STUN`
     - `TURN: turn:<your_ip_or_domain>:<port>`，`Username: <your_login>`，`Credential: <your_pass>`，然后点击 `Add TURN`

     其中 `<port>` 为 443 或 5349。

  3. 你应该在 **ICE server list** 区域中看到你的服务器。如果一切配置正确，点击 `Start test`：

     <img src="./stun_2.png">

  4. 在 **Results** 区域中，你应该会看到类似这样的结果：

     <img src="./stun_3.png">

     如果结果显示 `srflx` 和 `relay` 候选项，说明一切配置正确！
