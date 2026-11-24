| 中文 | [EN](/docs/GLOSSARY.md) |

# 术语表

选择一款私密即时通讯软件，需要理解许多技术术语，而即使是相当懂技术的用户，也经常对这些术语产生误解。这份列表旨在填补这一知识空白。欢迎提出任何修改或补充建议。

虽然本术语表力求客观、基于事实，但它并非完全中立。我们把 SimpleX 设计为最私密、最安全、最具韧性的通信网络，部分定义也反映了这一观点。

## 双因子密钥交换（2-factor key exchange）

通信服务确保[密钥协商协议](#key-agreement-protocol)能够抵御[中间人攻击](#man-in-the-middle-attack)的能力。

## 地址可携性（Address portability）

类似于[电话号码携号转网](https://en.wikipedia.org/wiki/Local_number_portability)（用户在不更换号码的情况下把服务转移到另一家运营商），地址可携性是指通信服务用户在不更换服务地址的情况下更换服务提供商的能力。许多[联邦化网络](#federated-network)支持 SRV 记录以提供地址可携性，但允许服务用户为地址设置自己的域名这一功能，现有服务器和客户端软件的支持程度不如电子邮件领域普遍。

## 匿名凭证（Anonymous credentials）

一种可以在不识别用户身份的情况下证明某项权利（例如访问某资源的权利）的凭证。这种凭证既可以由受信任的一方生成，也可以由用户自己生成并随创建资源的请求一起提交。第一种方式在大多数情况下会带来某种中心化依赖；第二种方式不需要任何信任——SimpleX 网络就是用这种方式授权访问消息队列的。

[维基百科：Digital credential](https://en.wikipedia.org/wiki/Digital_credential)

## 区块链（Blockchain）

广义上，区块链是指一连串数据块，其中每个块都包含前一个块的密码学哈希，从而为整条链提供完整性。许多通信与信息存储系统使用区块链来保证数据的完整性和不可篡改性。例如，蓝光光盘就使用了区块链。SimpleX 的消息队列也使用区块链——每条消息都包含前一条消息的哈希以保证完整性——如果任何消息被篡改，接收方在收到下一条消息时就会发现。区块链是 [Merkle 有向无环图](#merkle-directed-acyclic-graph)的子集。

狭义上，尤其在媒体中，blockchain 特指分布式账本：每条记录同样包含前一条记录的哈希，但各个块必须由参与的节点通过某种[共识协议](https://en.wikipedia.org/wiki/Consensus_(computer_science))达成一致。

[维基百科](https://en.wikipedia.org/wiki/Blockchain)

## 入侵恢复（Break-in recovery）

即[事后妥协安全](#post-compromise-security)。

## 中心化网络（Centralized network）

中心化网络由单一实体提供或控制。例子有 Threema、Signal、WhatsApp 和 Telegram。这种设计的优点是提供商可以更快地创新，并在安全上采取集中统一的策略。缺点是提供商可以变更或停止服务，并且可能泄露、出售或以其他方式披露所有用户的数据，包括用户与谁建立了连接。

## 内容填充（Content padding）

即[消息填充](#message-padding)。

## 去中心化网络（Decentralized network）

去中心化网络常被用来指"基于去中心化区块链的网络"。在其本义上，去中心化网络是指网络中除网络协议规范之外，不存在中央权威或任何其他中心化节点。去中心化网络的优点是对审查和提供商倒闭具有韧性；缺点是创新往往更慢，安全性也可能不如中心化网络。

去中心化网络的例子有电子邮件、万维网、DNS、XMPP、Matrix、BitTorrent 等。这些例子都拥有共享的全局应用层地址空间。加密货币区块链不仅有共享的地址空间，还有共享的状态，因此它们比电子邮件更中心化。Tor 网络同样有共享的全局地址空间，但也有中央权威。SimpleX 网络没有共享的应用层地址空间（它依赖共享的传输层地址——SMP 中继的主机名或 IP 地址），也没有任何中央权威或任何共享状态。

## 纵深防御（Defense in depth）

它原本是一种军事战略：通过让出空间来延缓而非阻止进攻方的推进，以争取时间并造成额外的伤亡。

在信息安全领域，纵深防御是指使用多种计算机安全技术，以降低防御体系某个组成部分被攻破或绕过的风险。例如，在同一环境中，即便防火墙和服务器上已有病毒防护，仍在每台工作站上安装杀毒软件。

SimpleX 网络通过为通信安全和隐私设置多个层次来实践纵深防御：
- 采用 [end-to-end encryption 端到端加密](#end-to-end-encryption)的 double ratchet 算法，同时具备[完美前向保密](#forward-secrecy)与[事后妥协安全](#post-compromise-security)，
- 为每条消息队列再增加一层端到端加密，并在 TLS 内部为从服务器到接收方的传输增加又一层加密，以防止密文关联分析，
- 仅允许高强度密码套件的 TLS，
- 通过服务器离线证书验证缓解客户端—服务器连接上的[中间人攻击](#man-in-the-middle-attack)，
- 通过对传输通道绑定的签名缓解重放攻击，
- 多层[消息填充](#message-padding)以降低流量分析的效率，
- 在发送邀请时，通过带外通道缓解客户端—客户端之间的[中间人攻击](#man-in-the-middle-attack)，
- 轮换投递队列以降低流量分析的效率，
- 等等。

[维基百科](https://en.wikipedia.org/wiki/Defence_in_depth)

## Double ratchet 算法

通信双方用它来交换[端到端加密](#end-to-end-encryption)的消息。双方会先用某种[密钥协商协议](#key-agreement-protocol)商定初始共享密钥。

Double Ratchet 算法提供[完美前向保密](#forward-secrecy)和[事后妥协安全](#post-compromise-security)。它由 [Signal 设计](https://signal.org/docs/specifications/doubleratchet)，被 SimpleX Chat 和许多其他安全通讯软件采用。大多数专家认为它是消息加密领域最先进的加密协议。

## 端到端加密（End-to-end encryption）

只有通信双方才能阅读消息的通信系统。它的设计目的是保护消息内容不被任何潜在的窃听者——电信和互联网服务提供商、恶意行为者，以及通信服务的提供方——获取。

端到端加密要求以窃听者无法获取的方式，在发送方与接收方之间商定密钥。参见[密钥协商协议](#key-agreement-protocol)。这种密钥交换可能被[中间人攻击](#man-in-the-middle-attack)破坏，尤其当密钥交换通过同一家通信服务提供商进行、且没有使用带外通道来验证密钥交换时。

[维基百科](https://en.wikipedia.org/wiki/End-to-end_encryption)

## 联邦化网络（Federated network）

联邦化网络由多个实体共同提供，它们就标准达成一致并共同运营网络。这允许用户选择自己的提供商，由该提供商保管账户、消息历史和联系人，并代表用户与其他提供商的服务器通信。例子有电子邮件、XMPP、Matrix 和 Mastodon。

这种设计的优点是没有一个所有用户都依赖的单一组织，标准也更难被修改（除非修改对所有用户都有利）。缺点有几个：1) 创新更慢；2) 每个用户账户仍然依赖于单一组织，且在大多数情况下不更换网络地址就无法迁移到另一家提供商——即没有[地址可携性](#address-portability)；3) 安全与隐私不可避免地不如中心化网络。

[维基百科：Federation](https://en.wikipedia.org/wiki/Federation_(information_technology))

## 前向保密（Forward secrecy）

又称完美前向保密（perfect forward secrecy），是[密钥协商协议](#key-agreement-protocol)的一项特性：即使会话密钥交换所使用的长期密钥被攻破，会话密钥也不会泄露。前向保密保护过去的会话免受会话密钥或长期密钥未来被攻破的影响。

[维基百科](https://en.wikipedia.org/wiki/Forward_secrecy)

## 密钥协商协议（Key agreement protocol）

又称密钥交换，是在消息的发送方与接收方之间商定密钥的过程。[端到端加密](#end-to-end-encryption)依赖它才能工作。除非能通过[某种第二因子](#2-factor-key-exchange)保证密钥交换的安全（例如安全码校验），否则它可能容易受到[中间人攻击](#man-in-the-middle-attack)。

[维基百科](https://en.wikipedia.org/wiki/Key-agreement_protocol)

## 密钥交换（Key exchange）

即[密钥协商协议](#key-agreement-protocol)。

## 中间人攻击（Man-in-the-middle attack）

攻击者秘密中转、并可能篡改双方通信的攻击，而通信双方误以为他们在直接对话。

这种攻击可以用来破坏[端到端加密](#end-to-end-encryption)：在[密钥交换](#key-agreement-protocol)过程中拦截公钥，替换成攻击者自己的密钥，然后拦截所有消息并重新加密，而不改变消息内容。在这种攻击中，攻击者虽然不修改消息内容，却能阅读消息，而通信双方还以为消息是端到端加密的。

任何使用与发送消息相同的通道进行密钥交换的系统都可能遭受这种攻击——除了 SimpleX 之外，几乎所有的通信系统都是如此；在 SimpleX 中，初始公钥始终通过带外通道传递。即便是 SimpleX，攻击者也可能拦截并替换通过其他通道传递的密钥，从而获得对通信的访问。不过这种风险要低得多，因为攻击者无法预先知道会用哪个通道传递密钥。

要缓解这种攻击，通信双方必须验证密钥交换的完整性——SimpleX 和许多其他通讯软件（如 Signal 和 WhatsApp）都提供了相应功能。

[维基百科](https://en.wikipedia.org/wiki/Man-in-the-middle_attack)。

## Merkle 有向无环图（Merkle directed acyclic graph）

又称 Merkle DAG，是一种基于一般图结构的数据结构，其中每个节点包含指向它的前序节点的密码学哈希。Merkle 树是 Merkle DAG 的子集——此时每个叶子节点都包含其父节点的密码学哈希。

这种结构在设计上允许通过计算哈希并与节点中包含的哈希比较来验证整个结构的完整性，方式与[区块链](#blockchain)相同。

在分布式环境中使用 DAG 而不是更简单的线性区块链，动机是允许并发添加——当不要求添加项具有单一顺序时。例如，[IPFS](https://en.wikipedia.org/wiki/InterPlanetary_File_System) 就使用了 Merkle DAG，去中心化的 SimpleX 群组也将使用它。

[维基百科](https://en.wikipedia.org/wiki/Merkle_tree)。

## 消息填充（Message padding）

又称内容填充（content padding），指在加密之前在消息的开头或结尾添加数据的过程。填充可以向所有窃听者隐藏消息的真实大小。SimpleX 有多个加密层，每次加密之前都会把内容填充到固定大小。

[维基百科](https://en.wikipedia.org/wiki/Padding_(cryptography))。

## 洋葱路由（Onion routing）

一种在计算机网络上进行匿名通信的技术，它使用多层消息加密，类似于洋葱的层层结构。加密数据经过一系列称为"洋葱路由器"的网络节点传输，每个节点"剥掉"一层加密，露出数据的下一个目的地。发送方保持匿名，因为每个中间节点只知道紧邻的前一个和后一个节点的位置。

使用最广泛的洋葱网络是 [Tor](https://en.wikipedia.org/wiki/Tor_(network))。

SimpleX 网络的部分设计采用了类似的思想——同一资源对不同参与方呈现不同地址，以及额外的加密层。但目前 SimpleX 消息协议并不保护发送方的网络地址，因为中继服务器是由接收方选择的。将来计划实现的由发送方选择的投递中继，将使 SimpleX 的设计更接近洋葱路由。

[维基百科](https://en.wikipedia.org/wiki/Onion_routing)

## 覆盖网络（Overlay network）

覆盖网络中的节点可以看作通过虚拟或逻辑链路相互连接，每条链路对应底层网络中的一条路径——可能穿越许多物理链路。例如，Tor 是 IP 网络之上的覆盖网络，而 IP 网络本身又是某个底层物理网络之上的覆盖网络。

SimpleX 客户端同样借助 SMP 中继和 IP 或其他覆盖网络（如 Tor）形成一个彼此通信的网络。而 SMP 中继本身并不构成网络。

[维基百科](https://en.wikipedia.org/wiki/Overlay_network)

## 不可否认性（Non-repudiation）

密码学或通信系统的一种属性：允许消息接收方向任何第三方证明，由某个密钥标识的发送方确实发送了该消息。它与[可否认性](#repudiation)相反。虽然在某些场景下不可否认性是期望的特性（例如具有合同约束力的消息），但在私密通信的语境下它可能是人们不想要的。

[维基百科](https://en.wikipedia.org/wiki/Non-repudiation)

## 成对假名标识符（Pairwise pseudonymous identifier）

将 [NIST 数字身份指南中的定义](https://csrc.nist.gov/glossary/term/pairwise_pseudonymous_identifier)加以推广：它是由服务生成的、不透明且不可猜测的标识符，仅供一方用来访问某个资源。

在 SimpleX 网络中，这些是 SMP 中继生成的、用于访问匿名消息队列的标识符，每个访问方（接收方、发送方，以及可选的通知订阅方）都有单独的标识符（和访问凭证）。XFTP 中继访问文件分块时也采用同样的方式，发送方和每个接收方都有单独的标识符（和访问凭证）。

## 点对点（Peer-to-peer）

点对点（P2P）是一种网络架构：参与者权利平等，通过通用传输网络或覆盖网络直接通信。与客户端—服务器架构不同，P2P 网络中的所有节点既是资源的提供者也是消费者。在消息通信的语境下，P2P 架构通常意味着消息在对等节点之间直接发送，用户账户和消息不存储在任何服务器上。例子有 Tox、Briar、Cwtch 等。

其优点是参与者不依赖任何服务器。但这种架构存在[许多缺点](/docs/SIMPLEX.md#comparison-with-p2p-messaging-protocols)：无法异步投递消息、需要全网统一的对等节点地址、可能遭受全网范围的攻击，而这类攻击通常只能靠中心化权威来缓解。[代理式点对点](#proxied-peer-to-peer)架构避免了这些缺点。

[维基百科](https://en.wikipedia.org/wiki/Peer-to-peer)。

## 完美前向保密（Perfect forward secrecy）

即[前向保密](#forward-secrecy)。

## 事后妥协安全（Post-compromise security）

端到端加密方案的一种品质：当一方（或双方）被攻破后，该方案仍能对之后观察加密消息的被动攻击者恢复安全性。也称为"从妥协中恢复"（recovery from compromise）或"入侵恢复"（break-in recovery）。[Double-ratchet 算法](#double-ratchet-algorithm)具备这种品质。

## 后量子密码学（Post-quantum cryptography）

指任何被认为能够抵御量子计算机攻击的密码系统或算法提案。截至 2025 年，似乎还没有任何系统或算法被*证明*能够抵御此类攻击，甚至没有被证明能抵御大规模并行传统计算机的攻击，因此一般建议是使用后量子混合密码学——将后量子算法与传统算法结合。

[维基百科](https://en.wikipedia.org/wiki/Post-quantum_cryptography)

## 隐私（Privacy）

指某人保守（或处于保守状态）其个人事务与人际关系不被公开的权利。[剑桥词典](https://dictionary.cambridge.org/dictionary/english/privacy)对 privacy 的定义即属此类。通信系统的隐私不仅应包括消息内容的隐私，还应包括连接和元数据的隐私。[端到端加密](#end-to-end-encryption)本身并不提供隐私，因为它只保护消息内容，而不保护连接或元数据。

[维基百科](https://en.wikipedia.org/wiki/Privacy)

## 代理式点对点（Proxied peer-to-peer）

通信系统的一种网络拓扑：对等节点通过代理通信，而代理本身不构成网络。Pond 采用了这种设计（每个用户有一个固定的 home server）；SimpleX 也采用这种设计，使用多个中继提供临时连接。

## 从妥协中恢复（Recovery from compromise）

即[事后妥协安全](#post-compromise-security)。

## 可否认性（Repudiation）

密码学或通信系统的一种属性：允许消息发送方合理地否认自己发送过该消息——接收方虽然能验证消息确实由发送方发出，却无法向任何第三方证明这一点，因为接收方在技术上具备伪造同样加密消息的能力。这是私密通信的一项重要品质，它让对话事后可以否认，就像私下的面对面交谈一样。

另请参阅[不可否认性](#non-repudiation)。

## 用户身份（User identity）

在通信系统中，指任何能向网络唯一标识用户的东西。根据通信网络的不同，它可以是电话号码、电子邮件地址、用户名、公钥或随机的不透明标识符。大多数消息网络都依赖某种形式的用户身份。SimpleX 似乎是唯一不依赖任何形式用户身份的消息网络——参见[这份对比](https://en.wikipedia.org/wiki/Comparison_of_instant_messaging_protocols)。
