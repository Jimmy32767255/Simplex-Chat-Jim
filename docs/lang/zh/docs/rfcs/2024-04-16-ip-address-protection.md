| 中文 | [EN](/docs/rfcs/2024-04-16-ip-address-protection.md) |

# IP 地址保护，支持 SMP 发送代理

## 问题

发送者的 IP 地址对接收者所选的服务器可见，在自托管的情况下，这意味着对接收者本人可见。而 XFTP 文件的问题正好相反：接收者的 IP 地址对发送者所选的服务器可见。

## 解决方案

### SMP

- agent 支持发送代理
- 新的网络设置配置项“使用 SMP 代理”
  - 可设为“总是”、“从不”、“对未知服务器”
  - 当前已配置的服务器视为“已知”，包括对新连接禁用的服务器
  - 初始默认值为“从不”，以便选择加入进行测试，之后再改为“对未知服务器”
  - 在 UI 中提供支持
- UI 中不需要关于未知服务器的警告
- Tor 设置不影响 agent 对每个给定服务器是否使用 SMP 代理的决策

``` haskell
data UseSMPProxies
  = SMPPAlways
  | SMPPNever
  | SMPPUnknown
  deriving (Eq, Show)

data NetworkConfig = NetworkConfig
  { ...
    useSMPProxies :: UseSMPProxies,
    ...
  }
```

### XFTP

一些考虑：

- XFTP 代理最初不计划实现
  - 将来可以通过开放 socket 且不持久化的方式实现，且只需要支持 FGET 命令
- 目前在某些情况下 XFTP 文件会被自动设置为接收：
  - 图片和语音消息
  - 在后台（通过“设置为接收”）
- 应用重启后，agent 会恢复文件接收（下载），以防文件尚未完全下载
- 用户可能在应用会话之间或会话期间更改 tor 设置，因此文件可能在应用通过 tor 连接时被“接受”，而在不再连接 tor 时恢复下载

解决方案：

- 由客户端决定是自动接受文件，还是就未知服务器向用户发出警告
- 为 agent 的 rcv_files 添加 only_via_tor 标志，并贯通各层 API：
  - 为 `ReceiveFile` 添加 Bool（False 表示用户没有就未知服务器表达任何意图）
    - 可以自动接受，也可以要求向用户警告并请求确认（见下文）
  - 为 `xftpReceiveFile` 添加 `onlyViaTor`
- 可能的场景：
  1. XFTP 文件分块完全位于已知服务器上
     - 不显示警告，自动接受（图片、语音消息）或无需批准（其他文件）
     - `onlyViaTor` 为 False
  2. 部分文件分块位于未知服务器上，且 tor 未启用
     - 用户手动接受，向用户显示警告
     - 用户确认，表明即使 IP 对未知服务器可见也可以继续
     - `onlyViaTor` 为 False
     - \* 额外的用户偏好“永不询问”？-> 行为与现在相同
  3. 部分文件分块位于未知服务器上，且 tor 已启用
     - 不显示警告，自动接受（图片、语音消息）或无需批准（其他文件）
     - `onlyViaTor` 为 True
- 下载文件时：
  - `onlyViaTor` 为 False 会被忽略
  - 如果 `onlyViaTor` 为 True 而 tor 未启用，抛出新的“永久性”错误
    - 为简单起见设为永久性，因为这是边缘情况
    - 文件记录将从 agent 中移除
    - 可以分析其剩余（尚未下载）的分块是否位于未知服务器上，只有在这种情况下才中止（如果剩余分块都在已知服务器上则继续）
      - 这需要把下载改为加载所有分块的数据，而不是只加载当前分块
      - 这是边缘情况中的边缘情况，因为发送者更可能只使用自托管服务器，或只使用预置服务器
      - 所以这看起来是不必要的复杂化，仅基于 only_via_tor 标志 + tor 设置中止应该就可以
    - 错误为 RFERR XFTP UNKNOWN_NO_PROXY（新构造器）
- 聊天层区分 RFERR，在出现 UNKNOWN_NO_PROXY 错误时使文件可重新下载，类似于文件被取消时的处理
  - 新的 CIFileStatus——CIFSRcvCancelledNoProxy，以便在 UI 中区分
  - 重试按钮使用不同图标，警告说明文件为何中止

### 受信任的服务器

我们还考虑过受信任服务器（trusted servers）的想法，但它的 UX 不必要地复杂，并且在 XFTP 场景下，重启后继续下载文件会有问题（例如服务器的“受信任”标志发生变化、在 tor 启用时自动接受）。这需要进一步考虑，也许更适合纳入“服务器提供商（server providers）”的概念。
