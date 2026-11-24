| 中文 | [EN](/docs/rfcs/2023-09-30-pq-double-ratchet.md) |

# 抗量子的增强双棘轮算法

- [概述](#overview)
- [问题](#problem)
- [提议方案的比较](#comparison-of-the-proposed-solutions)
  - [用于后量子密钥协商的 PQXDH](#pqxdh-for-post-quantum-key-agreement) (Signal)
  - [用于后量子加密的混合 Signal 协议](#hybrid-signal-protocol-for-post-quantum-encryption) (Tutanota)
  - [ML-KEM / Kyber 的问题](#problems-with-ml-kem--kyber)
- [提议方案：增强双棘轮算法](#proposed-solution-augmented-double-ratchet-algorithm)
- [带加密头并用双重 PQ KEM 增强的双棘轮](#double-ratchet-with-encrypted-headers-augmented-with-double-pq-kem)
  - [初始化](#initialization)
  - [加密消息](#encrypting-messages)
  - [解密消息](#decrypting-messages)
- [替代方案：CTIDH](#alternative-approach-ctidh)
- [SimpleX Chat 的实现考虑](#implementation-considerations-for-simplex-chat)
- [总结](#summary)
- [注释](#notes)

## 1. 概述

目前 SimpleX Chat 使用[带头部加密的双棘轮](https://signal.org/docs/specifications/doubleratchet/#double-ratchet-with-header-encryption)为消息和文件提供端到端加密。本文提出一种用后量子密钥封装机制（KEM）增强该算法的方法，使其能抵御量子计算机。

本文有意采用非正式的风格，以便有一定技术背景但没有数学背景的普通读者也能理解，但在技术准确性上并不妥协。

## 2. 问题

“先记录后解密”的攻击正在发生是一个合理的假设，因此用户希望在端到端加密的密码学方案中加入某种被认为能抵御量子计算机的后量子算法。

双棘轮算法是最先进的端到端加密方案，提供了一组其他算法无法匹敌的特性：

- 完美前向保密，即会话密钥或长期密钥被攻破不会导致能解密任何历史消息。
- 可抵赖性（deniability，又称 repudiation），即消息接收者无法向第三方证明发送者确实发送了这条消息 [1]。
- 入侵恢复 [2]（也称后攻破安全或前向未来保密），即端到端加密安全在长期密钥被攻破后恢复的能力。这是通过在每次收到新 DH 密钥时生成新的随机密钥对（DH 棘轮步骤）实现的。

在用后量子算法增强该算法时，最好保留所有这些特性，并使这些特性对常规计算机和量子计算机都保持抵抗（或“被认为”抵抗 [3]）。

## 提议方案的比较

### 用于后量子密钥协商的 PQXDH

[这个方案](https://signal.org/docs/specifications/pqxdh/)由 Signal 最近[推出](https://signal.org/blog/pqxdh/)，它增强了在双棘轮算法之前进行的初始密钥协商（[X3DH](https://signal.org/docs/specifications/x3dh/)）。这被认为可以防“先记录后解密”攻击，但如果攻击者在任何时候从任一设备获得长期密钥，入侵恢复将不具备抗量子性，攻击者就能解密之后的所有消息。

除此之外，该方案中参与方的认证也不抗量子，尽管这不是双棘轮算法的一部分。

### 用于后量子加密的混合 Signal 协议

[这个方案](https://eprint.iacr.org/2021/875.pdf)由 [Tutanota 提出](https://tutanota.com/blog/posts/pqmail-update/)，旨在保留双棘轮的入侵恢复特性，但它：
- 用后量子 KEM 机制替换而不是增强 DH 密钥协商，使其可能被常规计算机攻破。
- 在 DH 棘轮步骤中加入签名，以补偿不再保留 DH 密钥协商，但代价是部分消息失去了可抵赖性。

### ML-KEM / Kyber 的问题

Signal 和 Tutanota 方案使用的 ML-KEM / Kyber 是 NIST 选定的算法，但其标准化过程在专家中引发了一些担忧：

- 原始提交中存在的对随机数的哈希处理在标准化版本中被移除。见已发布规范（https://nvlpubs.nist.gov/nistpubs/FIPS/NIST.FIPS.203.ipd.pdf）第 304-314 行，以及相关的讨论：https://groups.google.com/a/list.nist.gov/g/pqc-forum/c/WFRDl8DqYQ4 。这一决定使专家意见分化，有人认为这实际上制造了后门。
- Kyber 安全级别的计算似乎有误，总体而言，被选中的 Kyber 似乎不如被否决的 NTRU，参见 [Daniel Bernstein 的分析](https://blog.cr.yp.to/20231003-countcorrectly.html)。

## 提议方案：增强双棘轮算法

我们将用后量子 KEM 机制增强双棘轮算法，同时保留双棘轮算法的所有特性。

这是可能的，因为双棘轮虽然使用 DH（一种非交互式密钥交换 [4]），但它以“交互式”方式使用：新 DH 密钥由双方轮流生成。双棘轮加密通信的双方可以在每个 DH 棘轮步骤中，与 DH 密钥协商并行地运行一个或两个后量子密钥封装机制，使双棘轮算法的入侵恢复具备抗量子性（不同于 Signal 的 PQXDH 方案），同时不失去可抵赖性或对常规计算机的抵抗力（不同于 Tutanota 方案）。

具体来说，提议用某个后量子密钥封装机制（KEM）增强[带加密头的双棘轮](https://signal.org/docs/specifications/doubleratchet/#double-ratchet-with-header-encryption)，如下所述。一个可选的 PQ KEM 算法是 [NTRU-prime](https://ntruprime.cr.yp.to)，目前已被 SSH 采用且有可用实现。不过重要的是，提议的方案可以使用任何 PQ KEM 算法。

提议方案的缺点是显著的大小开销，因为封装密钥和/或封装的共享秘密会被加入每条消息的头部。对下述方案，当封装密钥与封装秘密都加入每条消息头部时，NTRU-prime 会给每条消息增加约 2-4kb（取决于密钥大小和所选变体）。密钥与密文大小及各密钥大小的安全级别评估见[此表](https://ntruprime.cr.yp.to/security.html)。

## 带加密头并用双重 PQ KEM 增强的双棘轮

下面的算法假设：除了初始密钥协商的共享秘密之外，还可以从发布了密钥的一方（Bob）获得封装密钥。

### 初始化

双棘轮初始化的伪代码定义如下：

```
// Alice obtained Bob's keys and initializes ratchet first
def RatchetInitAlicePQ2HE(state, SK, bob_dh_public_key, shared_hka, shared_nhkb, bob_pq_kem_encapsulation_key):
    state.DHRs = GENERATE_DH()
    state.DHRr = bob_dh_public_key
    // below added for post-quantum KEM
    state.PQRs = GENERATE_PQKEM()
    state.PQRr = bob_pq_kem_encapsulation_key
    state.PQRss = random // shared secret for KEM
    state.PQRct = PQKEM-ENC(state.PQRr, state.PQRss) // encapsulated additional shared secret
    // above added for KEM
    // below augments DH key agreement with PQ shared secret
    state.RK, state.CKs, state.NHKs = KDF_RK_HE(SK, DH(state.DHRs, state.DHRr) || state.PQRss) 
    state.CKr = None
    state.Ns = 0
    state.Nr = 0
    state.PN = 0
    state.MKSKIPPED = {}
    state.HKs = shared_hka
    state.HKr = None
    state.NHKr = shared_nhkb

// Bob initializes ratchet second, having received Alice's connection request
def RatchetInitBobPQ2HE(state, SK, bob_dh_key_pair, shared_hka, shared_nhkb, bob_pq_kem_key_pair):
    state.DHRs = bob_dh_key_pair
    state.DHRr = None
    // below added for KEM
    state.PQRs = bob_pq_kem_key_pair
    state.PQRr = None
    state.PQRss = None
    state.PQRct = None
    // above added for KEM
    state.RK = SK 
    state.CKs = None
    state.CKr = None
    state.Ns = 0
    state.Nr = 0
    state.PN = 0
    state.MKSKIPPED = {}
    state.HKs = None
    state.NHKs = shared_nhkb
    state.HKr = None
    state.NHKr = shared_hka
```

`GENERATE_PQKEM` 生成解封装/封装密钥对。

`PQKEM-ENC` 是密钥封装算法。

除了注释行之外，上述内容为棘轮初始化添加了 `bob_pq_kem_encapsulation_key` 和 `bob_pq_kem_key_pair` 参数。其余与原双棘轮初始化完全一致。

### 加密消息

```
def RatchetEncryptPQ2HE(state, plaintext, AD):
    state.CKs, mk = KDF_CK(state.CKs)
    // encapsulation key from PQRs and encapsulated shared secret is added to header
    header = HEADER_PQ2(
      dh = state.DHRs.public,
      kem = state.PQRs.public, // added for KEM #2
      ct = state.PQRct // added for KEM #1
      pn = state.PN,
      n = state.Ns,
    )
    enc_header = HENCRYPT(state.HKs, header)
    state.Ns += 1
    return enc_header, ENCRYPT(mk, plaintext, CONCAT(AD, enc_header))
```

除了把封装密钥和封装的共享秘密加入头部之外，上述内容与原双棘轮的消息加密步骤完全一致。

作为一种节省空间的优化，可以只在封装密钥和封装秘密变化时才加入它们。该优化的缺点是：当包含它们的消息被跳过或丢失时，将无法解密消息，损害双棘轮管理被跳过消息的能力。

### 解密消息

```
def RatchetDecryptPQ2HE(state, enc_header, ciphertext, AD):
    plaintext = TrySkippedMessageKeysHE(state, enc_header, ciphertext, AD)
    if plaintext != None:
        return plaintext
    header, dh_ratchet = DecryptHeader(state, enc_header) // DecryptHeader is the same as in double ratchet specification
    if dh_ratchet:
        SkipMessageKeysHE(state, header.pn) // SkipMessageKeysHE is the same as in double ratchet specification
        DHRatchetPQ2HE(state, header)
    SkipMessageKeysHE(state, header.n)
    state.CKr, mk = KDF_CK(state.CKr)
    state.Nr += 1
    return DECRYPT(mk, ciphertext, CONCAT(AD, enc_header))

// DecryptHeader is the same as in double ratchet specification
def DecryptHeader(state, enc_header):
    header = HDECRYPT(state.HKr, enc_header)
    if header != None:
        return header, False
    header = HDECRYPT(state.NHKr, enc_header)
    if header != None:
        return header, True
    raise Error()

def DHRatchetPQ2HE(state, header):
    state.PN = state.Ns
    state.Ns = 0
    state.Nr = 0
    state.HKs = state.NHKs
    state.HKr = state.NHKr
    state.DHRr = header.dh
    // save new encapsulation key from header
    state.PQRr = header.kem
    // decapsulate shared secret from header - KEM #2
    ss = PQKEM-DEC(state.PQRs.private, header.ct)
    // use decapsulated shared secret with receiving ratchet
    state.RK, state.CKr, state.NHKr = KDF_RK_HE(state.RK, DH(state.DHRs, state.DHRr) || ss)
    state.DHRs = GENERATE_DH()
    // below is added for KEM
    state.PQRs = GENERATE_PQKEM() // generate new PQ key pair
    state.PQRss = random // shared secret for KEM
    state.PQRct = PQKEM-ENC(state.PQRr, state.PQRss) // encapsulated additional shared secret KEM #1
    // above is added for KEM
    // use new shared secret with sending ratchet
    state.RK, state.CKs, state.NHKs = KDF_RK_HE(state.RK, DH(state.DHRs, state.DHRr) || state.PQRss)
```

`PQKEM-DEC` 是密钥解封装算法。

`DHRatchetPQ2HE` 分别用从收到的头部解封装出的共享秘密和新的共享秘密，增强两次 DH 协商。新的共享秘密连同新的封装密钥保存在状态中，将在下一条发送的消息中加入头部。

除了用 KEM 的共享秘密增强 DH 协商之外，上述内容与原双棘轮的 DH 棘轮步骤完全一致。

值得注意的是：DH 协商像乒乓一样工作（新收到的 DH 密钥用于两次 DH 协商，且只为第二次 DH 协商更新发送方 DH 密钥），而本方案中的 PQ KEM 协商则像“并行乒乓”，始终有两个球在场（两个 KEM 协商并行运行）。

## 替代方案：CTIDH

不使用 KEM，我们可以考虑使用 [CTIDH](https://ctidh.isogeny.org)。优点是密钥更小，而且由于 CTIDH 是非交互式的 [4]，无需并行运行两次密钥协商，PQ 密钥只需增强 DH 密钥，并以相同方式使用。

主要缺点是缺少针对 aarch64 架构的高性能实现。

## SimpleX Chat 的实现考虑

由于 SimpleX Chat 把消息填充到固定大小（16kb 传输块），本方案引入的大小增长在大多数情况下不会带来额外流量。对大段文本，可能需要发送额外消息。同样，对媒体预览，可能需要减小预览尺寸（和质量）、发送额外消息，或压缩现有 JSON 编码（例如用 zstd 算法）。

这可能是 Signal 未采用该方案的主要原因，因为它会造成可观的流量增长——据我们所知，Signal 消息不填充到固定大小。

在 SimpleX Chat 中，共享初始密钥等同于共享邀请链接。封装密钥很大，在某些场景下把它放进链接会很不方便。

可以把共享封装密钥推迟到 Alice 发送第一条消息（SMP 协议中的确认消息）时——即发送连接请求的一方。这样做的好处是邀请链接大小不会增加。缺点是这条确认中共享的用户资料将不用抗 PQ 算法加密。为缓解这一点，可以修改握手协议，把用户资料的发送推迟到 Alice 的第二条消息（SMP 协议中的 HELLO 消息）。

另一个考虑是群组中的成对棘轮。sntrup761 的密钥生成相当慢——在慢设备上大概慢到每秒 10 个密钥，因此在超过 10 名成员的群组中使用该原语会导致性能低下。一个选项是完全不在群组中使用棘轮，但那样小型群组（只是 1-3 人的多设备组合）就失去了保护。所以更好的选项是支持在群组中为成对棘轮动态添加和移除 sntrup761 密钥，这意味着发送每条消息时都需要传入一个布尔标志，指示是否使用 PQ KEM。

## 总结

如果所选 PQ KEM 被证明能抵御量子计算机攻击，那么提议的增强双棘轮也将能抵御量子计算机攻击，包括入侵恢复特性，同时保持可抵赖性与前向保密——因为只要 KEM 安全，[双棘轮算法的同一证明](https://eprint.iacr.org/2016/1013.pdf)在这里同样成立。

## 注释

[1] 这常被误解为接收者完全无法证明发送者发送过消息，这是不正确的：接收者持有“要么是自己、要么是发送者加密了这条消息”的证明，而他们知道自己没有加密它，因此是发送者加密的。所以对通信双方而言，通信是安全且经过认证的，只是不向第三方提供证明。

[2] 本文使用“入侵恢复（break-in recovery）”一词，与双棘轮算法规范的术语一致，也因为它同时可以指“能够从攻破中恢复”这一性质，以及用于恢复的实际过程。

[3] 重要的是要记住：没有任何现有的后量子算法被证明能抵御量子计算机甚至常规计算机，因此正确的做法是增强而非替换现有算法。

[4] 非交互式密钥交换是一类密钥协商：双方可以独立生成密钥对，无需对方输入，然后使用对方的公钥计算出相同的共享秘密。
