| 中文 | [EN](/docs/rfcs/2023-10-24-robust-discovery.md) |

# 可靠的发现（Robust discovery）

## 问题

远程会话协议有“发现”阶段，移动端和桌面端尝试互相找到对方。

鉴于伪造 UDP 数据报很容易，必须格外小心以避免未认证的数据。在远程会话的技术验证中，发现数据报只包含一个 TLS 密钥指纹。这在安全环境中够用，但数据报本身应当被认证。

使用 `255.255.255.255` 链路本地广播地址在 MacOS 上有问题。

最初的实现工作表明，发现过程最好作为独立服务运行。
此外，最好能在一个进程中并行运行多个服务宣告器。
每个被宣告的服务可以是分配给不同远程主机设备的远程控制器，或完全是其他的站点本地服务。

我们仍然希望避免系统网络接口枚举，因为过滤它们需要猜测，且移动设备上需要额外权限/授权。

## 解决方案

* OOB 数据扩展了一个公钥，用于认证数据报。
* 数据报扩展了 MAC 封套（envelope）、服务地址及其标签。
* 使用站点本地多播组进行宣告。
* 宣告器使用另一个站点本地多播组来找到自己的公网 LAN 地址。

### 数据报

- `[4]` Version range encoding
- `[1]` 'A' (Announce)
- `[8]` systemSeconds of SystemTime encoding - does not change within session.
- `[2]` Announce counter.
- `[6]` Service address (host and port).
- `[1 + 32]` SHA256 fingerprint of CA certificate used to issue per-session TLS certificates.
- `[1 + ?]` X25519 DH key encoding to agree for per-session encryption inside TLS (hello received in response to hello from controller will contain host DH key).
- `[1 + ?]` Ed25519 public key used to sign datagram (the host also will receive it in the QR code, it should match this one).
- `[1 + ?]` Ed25519 signature signing the previous bytes.

这里的“编码（Encoding）”指 Encoding 类。

总计约 250 字节（待确认），远低于约 1500 的典型 MTU。

站点本地多播组 `224.0.0.251` 用于在端口 `5227` 上宣告服务。

> mDNS（又名 bonjour/avahi/dns-sd/zeroconf）使用相同的组和端口，因此我们预期它在大多数家用/SOHO 接入点上无需额外配置即可工作，不过使用不同端口可能使其失效。

### OOB 数据

宣告器必须（MUST）包含：
- 用于对宣告数据报签名的 ED25519 公钥，放入其 OOB 链接/二维码（也包含在数据报中，因此可以在扫描二维码之前完成验证）。
- CA 证书指纹（也包含在数据报中）。
- 设备名称，以改善初始接触的 UX。

### 发现宣告器

> 宣告器在控制器服务之前运行。
>
> 多个宣告器可以同时向同一个组/端口发送。

典型的宣告间隔为 1 秒，以平衡 UI 响应性与网络流量。

宣告器必须先发现自己的地址，并用本地网络接口列表进行验证。

为发现自己的地址，它将发送如下格式的数据报：

- `[4]` Version range encoding
- `[1]` 'I' (Identify)
- `[1 + 32]` Random number.

宣告器绝不能（MUST NOT）为不同的主机宣告服务。

### 实现

```
ChatController {
    ...
    multicastSubscribers :: TMVar Int
    ...
}
```

控制器/主机连接步骤：

1. 取 multicastSubscribers，若为 0 则订阅多播组
2. 增加计数并放回。
3. 发送 SXC0 数据报以发现自己的地址。
4. 收到后，把地址与网络接口匹配，若几个数据报后仍无匹配则失败。
5. 为 TCP 会话获取空闲端口。
6. 为会话生成 DH 密钥。
7. 准备并开始发送已签名的 SXC1 数据报。
8. 当主机连接到宣告中的地址时，停止发送数据报。
9. 取 multicastSubscribers，若为 1 则退订多播组
10. 放回 min(0, cnt - 1)。
11. 向主机发送 Hello。
12. 从主机收到带 DH 密钥的 Hello，计算共享密钥，用于其余的命令和响应。

### 服务（TCP 服务器）

服务把自己的端口/标签/载荷提交给宣告器，并在客户端连接建立或服务关闭时取消宣告。

服务应（SHOULD）使用系统提供的动态端口（即绑定端口 `0`），以避免因多个服务实例同时运行、或其他/系统服务占用指定端口而出现“address in use”错误。

### 发现监听器

> 待定：监听器几乎肯定是单例服务。但它的生命周期是什么？
> 我们可以持续运行它，让发现更快捷、客户端 API 更省心。
> 也可以按需运行，在那里注册发现请求。

活跃的监听器服务接收数据报，并维护一张发现表，把服务标签和密钥映射到源地址。
服务密钥从载荷派生，载荷可以直接（MAY）使用。
源地址包含主机和端口。

监听器必须使用数据报中携带的密钥验证数据报签名。

监听器必须验证宣告中的地址与数据报的源地址一致。

首次连接新控制器时：

OOB 必须包含相同的：
- 用于对数据报签名的 Ed25519 密钥。
- CA 证书指纹。

在后续连接中，数据报中的这些密钥与 CA 证书指纹必须与记录一致。

### 服务（TCP 客户端）

> 待定：这假设监听器始终运行。

TCP 客户端将用 STM 等待期望的服务标签和密钥出现在发现表中，以获得其地址。

例如，移动设备上的远程主机将等待带 OOB 中密钥指纹的远程配置文件服务。

### 用多播发现自己的地址

拥有多播授权的主机可以用它找到自己的地址。
接收自己的数据报就能揭示源地址，正如在（未认证的）发现测试中的用法。

同一个多播组 `224.0.0.251` 用于在端口 `5227` 上发送“镜像”数据报。
