| 中文 | [EN](/docs/rfcs/2023-09-12-remote-profile.md) |

# 远程配置文件（Remote profile）

## 问题

用户希望桌面客户端与其主设备（大概是手机）上的配置文件保持同步。由于 SimpleX chat 的分布式特性和全面的加密，要在设备之间维护实时的多方同步展示非常困难。

## 解决方案

对此典型（也是预期的）解决方案是在主设备上运行一个服务器，处理所有通信。然后，额外的“瘦”客户端可以呈现界面，把其余一切都委托给主机。

幸运的是，我们的客户端已经有这样的协议。CLI 和 GUI 通过 text+json RPC 协议与它们的聊天核心通信。CLI 为它提供了 WebSocket 服务器，便于创建自定义客户端和机器人——不过在这里用不上。

我们可以在为此问题专门设计的安全通道上运行该协议。

然后调整客户端，让它们使用该协议而不是常规的“本地”配置文件。

## 会话生命周期

为了便于理解和贴近现实，角色定义如下：
* “Mobile”：存储数据并执行通信的主设备。
* “Desktop”：连接到主设备的 UI 客户端。

1. 发现：用户想把桌面客户端连接到手机。
2. 握手：桌面与手机建立安全的双工会话。
3. 活动：桌面发送请求、接收来自手机的事件，并更新其展示。
4. 重启：在网络短暂中断后，桌面应能在无人操作的情况下重新建立通道。
5. 处置：手机可以终止链路并永久处置已建立的会话。

[![](https://mermaid.ink/img/pako:eNq1Vs2O2jAQfpVRTq3EvgCqVtomrZZDKhWKtAcuxh7AxbFT27BCq5X2QdqX2yfpODHGQOitJ4jn88w3P98kLwU3Aotx4fDXDjXHSrK1Zc1CAzDujYVqDsxBhW7rTRuOW2a95LJl2kM1yYwwn1zZy9xeGouXiLpD1GYpFQ4DJhmgj9ATq-cnw0KHc208gtljID0i-xgq6Xg4OARzNb-7v68mY5iGXJ0HxzwqJelSa82qc0OoSUCVY5gI1F76A9gefhGBEJ-tYYIz8iQjNrKTe_JMkM5fGaMmf4J5dorUs2wVOyQv8H0KoS0BVAfSNV2fcabPDOF2XYZs1tJ5onRKZ5BOXQ7X6JFp4TZsi4ltnWe_PCbZBS0vi8M3TCnU6xu3LbrWaNdZTevhq7RULi8bhE0eN7qus-5wo1fSNsxLoyOkS5kov7_9LnsrkAcr9RqIBfgNgvO71Qqepd-AwL3kCE9PT4vi_e1P74Mp3__JSkvuHjjH1idUVt6a2e2pM5EUioQ7VmSGWgxwRuVwKOAUfyIfDFihQuqRjW1FcdbOgZiMZKtUHlN39OKPwIuJvB6BhwAI6X0wWh26OjZMalDGtB_PrwT68wksleFbFJ-W9t4bkg_uiWJ4cj4ECnVQknt3PoGdeoPTnifJ_JhSUl25YT5XXGc8jtUsTfgFIuNHsJ1-tqwNo-mBtXLUjZrCEdAPBNN1ITPHp4FNsYN8I7HcyrT4hyfiJFeSZ3259HaNuNm5vnTXnZtSEWhZ3to7_0nJSUTJS6-f_jAflhH0C9ftSPEsjlmXYtJF8tFL4paPsCSNI4Gjc7FeXZluLn5CMxXZntpyJ7X0kp7E2SuBFFmhZ3xz2qJRm2kyf6BtpA4FziikOlV4FOyZXEOa8GicP4-bb4IbcbN9MOg5le02r-6to_dMSZGZoZNoNmZZ9SajvhENPSZ8_746bvBv5mhwNBNhTdD6vWpaUEJ45atAXGPUeT7QZWJQjIqGcmBS0HfISzheFLSCGlwUY_oraAEvioV-JRzbeTM7aF6MV4wqOyp2bUgtfrRcnH4Rkr4T4uHrX2MK93E?type=png)](https://mermaid-js.github.io/mermaid-live-editor/edit#pako:eNq1Vs2O2jAQfpVRTq3EvgCqVtomrZZDKhWKtAcuxh7AxbFT27BCq5X2QdqX2yfpODHGQOitJ4jn88w3P98kLwU3Aotx4fDXDjXHSrK1Zc1CAzDujYVqDsxBhW7rTRuOW2a95LJl2kM1yYwwn1zZy9xeGouXiLpD1GYpFQ4DJhmgj9ATq-cnw0KHc208gtljID0i-xgq6Xg4OARzNb-7v68mY5iGXJ0HxzwqJelSa82qc0OoSUCVY5gI1F76A9gefhGBEJ-tYYIz8iQjNrKTe_JMkM5fGaMmf4J5dorUs2wVOyQv8H0KoS0BVAfSNV2fcabPDOF2XYZs1tJ5onRKZ5BOXQ7X6JFp4TZsi4ltnWe_PCbZBS0vi8M3TCnU6xu3LbrWaNdZTevhq7RULi8bhE0eN7qus-5wo1fSNsxLoyOkS5kov7_9LnsrkAcr9RqIBfgNgvO71Qqepd-AwL3kCE9PT4vi_e1P74Mp3__JSkvuHjjH1idUVt6a2e2pM5EUioQ7VmSGWgxwRuVwKOAUfyIfDFihQuqRjW1FcdbOgZiMZKtUHlN39OKPwIuJvB6BhwAI6X0wWh26OjZMalDGtB_PrwT68wksleFbFJ-W9t4bkg_uiWJ4cj4ECnVQknt3PoGdeoPTnifJ_JhSUl25YT5XXGc8jtUsTfgFIuNHsJ1-tqwNo-mBtXLUjZrCEdAPBNN1ITPHp4FNsYN8I7HcyrT4hyfiJFeSZ3259HaNuNm5vnTXnZtSEWhZ3to7_0nJSUTJS6-f_jAflhH0C9ftSPEsjlmXYtJF8tFL4paPsCSNI4Gjc7FeXZlu)

### 发现

预期流程是桌面发起发现：生成 OOB 密钥数据并显示二维码供手机扫描。手机扫描该二维码，解码“附加请求”，并启动一个网络服务器。

这里有个问题：桌面并不知道它的手机实际在哪里。

可以通过几种不同方式解决：

1. 桌面启动服务器，把自己的本地 IP 编码进二维码。手机随后连接它。
2. 桌面编码自己的本地 IP，但手机只做最少的客户端准备工作，仅用于通知自己的实际位置。然后双方角色对调。
   * 准备工作可以包括向桌面 IP 发送携带自己 IP 的 UDP 数据报。
   * 另一个选项是使用 TCP“微型协议”，发送一行 `host:port`。
3. 手机可以在该阶段期间（蓝牙风格）根据二维码中的信息用 UDP 广播宣告自己。
4. 桌面可以创建一个临时 SMP 队列并显示其地址。手机随后把自己的服务器数据提交到该队列。

另一个选项是在桌面上运行服务器，让手机借助二维码获得服务器身份与密钥，然后通过网络通过某种协议发现它。使用固定地址并不理想，因为大多数网络的 IP 是动态的。

### 握手

这一阶段的目标是建立 TLS+cryptobox 会话。

TLS 可能比较复杂，因为我们需要在桌面（充当服务器时）生成自签名证书。初期用 cryptobox 加密的明文 ws 连接也许就够了？

待定

### 活动

桌面启动其聊天核心时带一个特殊参数，表示应使用该会话而不是常规的“本地”数据库。这可以按用户配置文件决定。

除此之外，客户端的行为与使用本地聊天状态时相同。聊天核心被传入一个 socket，用它转发聊天协议数据。

手机在自己维护的状态上重放已收到的命令，保持单一事实来源（single point of truth）。手机收到事件或回复时，把它们镜像到已连接的会话。

只应开放聊天 API 的一个子集。类似 `/_stop` 或 `/_db delete` 的请求应被过滤并忽略。

某些转发的命令（例如 `/_read chat` 或 `/_reaction`），手机也应应用到自己的状态上。

更简单的方案可以是：桌面客户端连接期间锁定手机 UI。会话终止时，手机 UI 解锁并刷新。

> 对协议做一个调整——用类似“已接受的 X 的读取至 Y”的事件作为回复——也许可以免去这种匹配和解释。

### 重启

如果走到另一个房间、丢失 WiFi 连接几秒钟就要求重新扫码，对用户来说会很烦。

因此，握手材料中非临时性的部分应可复用于重连。

待定

### 处置

会话可以有一个生命周期，由桌面或手机在准备会话时约定。另外，手机（或桌面，为什么不行呢）也可以发出信号表示到此为止，之后的会话参数不再用于任何活动。

## 提议的 UX 流程

> 目前，桌面与手机角色互斥。
> 手机只能承载远程会话，桌面只能远程控制。

### 在移动设备上

1. 用户打开侧边栏，在“You”区点击“从桌面使用”，开始远程控制器发现。
   * 第一次操作时，用户必须设置移动设备名称，尽可能从系统设备名预填。
   * UI 进入“等待桌面”窗口，汇集目前收到的所有广播。
     -
   * 发现进程在应用端口（5226）上启动 UDP 广播监听。
   * 包含远程控制器指纹的数据报会与预注册的控制器设备列表核对。
     - 若数据报不含有效指纹，则忽略。
     - 对未知/新广播，显示其指纹。
     - 若设备已知，主机建立连接，UI 转入“连接状态”窗口。
2. 点击列表中未知设备的指纹启动 OOB 握手。
   * UI 进入“新设备”窗口，显示指纹并要求扫描二维码（或粘贴链接，与联系人界面类似）。
   * 二维码/链接中的 OOB 数据包含远程控制器指纹和远程显示名，存入设备数据库。
     - OOB 指纹必须与宣告一致。
   * 接受 OOB 会自动触发远程控制器连接，UI 转入“连接状态”窗口。
3. 与已知设备的远程会话由 OOB 交换发起。
   * “连接状态”窗口显示注册的显示名和当前会话状态。
   * 聊天控制器尝试建立远程会话。
     - 使用数据报的源地址发起 TCP 连接。
     - 向发现的地址建立 TCP 连接。
     - 实例化 TLS 连接，检查远程 CA 指纹与先前建立的一致。
     - 在 TLS 连接的移动端一侧启动 HTTP2 服务器。
     - 远程控制器连接并订阅其输出队列，标记会话已建立。
   * 远程会话期间，UI 保持状态窗口，阻止用户交互。
     - 此限制以后可以放开。

用户随时可以点击“取消”按钮并返回主 UI。这应完整重新初始化 UI 状态。

这个屏幕应有入口打开所有已知远程控制器（桌面设备）的列表，以便移除它们。

*移除*远程控制器意味着其条目将从数据库删除。之后对已移除桌面的连接尝试将被视为对未知设备的处理。

### 在桌面设备上

1. 用户打开侧边栏，在“You”区点击“连接到手机”。
   * UI 进入“选择远程主机”窗口，要求用户选择已有连接配置或生成新配置。
   * 当用户请求新的连接配置时，生成私钥，产生新的 X509 根 CA 证书并存入设备数据库。然后桌面进入连接界面。
2. 点击已有连接配置后，UI 转入“正在连接远程主机”窗口。
   * 首次连接会展示二维码/链接，包含为所选配置保存的 CA 指纹。
     - 之后二维码会隐藏，直到点击低调的“显示二维码”按钮。这是为了避免用户误以为每次都要扫码。
   * 从 CA 派生新的会话证书。
   * 使用临时会话证书启动 TLS 服务器。
     - TLS 握手用于向连接的手机认证桌面，证明宣告者确实持有手机通过 OOB 收到指纹对应的密钥。双向认证的情形见下文。
   * 启动周期性 UDP 广播（端口 5226），发送指纹。
3. 当有连接进入时，UI 转入“已连接远程主机”窗口。
   * 宣告器终止，TCP 服务器停止接受新连接。
   * 桌面聊天控制器通过 TLS 会话建立远程会话。
   * UI 转入“远程主机”模式，把本地配置文件放到后台，同时保持通知继续到来。
4. 用户可以打开侧边栏点击“从手机断开”关闭会话并返回本地模式。
   * 这应完整重新初始化 UI 状态。

与手机 UI 不同，移除已知手机应通过显示已连接移动设备的同一个屏幕进行。

*移除*远程主机意味着其条目将从数据库删除，并删除任何相关文件（照片、语音消息、传输的文件等）。

## 注意事项

公共 WiFi 热点（或特殊配置的家庭 AP）可能禁止客户端互相连接，拒绝其链路本地连接。出现这种情况时，可以考虑替代传输方式：
- 蓝牙链路。
- 呈现为以太网设备的 USB 网络共享。
- 常规的 NAT 穿透技术。
- 运行提供本地网络的 VPN。
- 通过 SMP 队列路由聊天流量。

应用的聊天流量可能对链路来说过于“话痨”。这可能导致双方耗电严重或延迟不佳。可以用压缩协议缓解。既然聊天 API 是 text+JSON，使用带预共享字典的 Zstd 压缩可以用极小的 CPU 代价带来巨大的流量节省。

存在一种威胁：广播范围内的设备可能截获发现数据报，并主动连接其来源。在这种“蜜罐”情形下，桌面可能被诱骗从远程主机接收任意联系人、消息和文件。可以采取一些认证远程主机的缓解措施（例如把 OOB 令牌当 cookie 使用，或交换为 TLS 客户端证书）。目前有意将其排除在范围之外，待“远程配置文件”系统经过审计后，在更宽泛的语境中解决。

请求 IP 地址列表是个麻烦。需要向 OS 申请可疑的应用权限（Android 上是 ACCESS_NETWORK_STATE）。然后应用需要遍历所有找到的接口并猜测哪个可以访问。

## “应该可行”的事项

文件传输似乎已在聊天协议内运行。

UI 假设文件存放在本地存储中，文件访问不是聊天 RPC 的一部分。这让事情复杂了很多。

附加多个会话看起来不需要大量修改就能实现。

一个具有全局地址（例如 VPN 或 TOR）的无头客户端可以像 IRC bouncer 那样使用。

这也可能支持“瘦”移动客户端（参见流量方面的顾虑）和浏览器应用。

可以把无头应用作为会话之一附加到 bouncer，实现备份系统。

未认证的远程主机可以被视为一种特性。用例例如一个“死信投递箱”主机，对任何发现广播都会苏醒响应。

## 其他问题

- WebRTC/通话怎么办？

通话使用桌面本地实现，它们将用主机做信令。

- 我们想只附加一部分配置文件吗？

不想。

- 我们想让客户端混用远程与本地配置文件吗？

不想。

- 我们想要 M-to-N 会话吗？（自然承接前两个问题）

不想。
