| 中文 | [EN](/docs/protocol/badges-rpc.md) |

# 徽章服务 RPC 协议

Schema：`badges-rpc.schema.json`，定义 `request` 与 `response`。类型：`Simplex.Chat.Badges.Service`。模型：`plans/2026-07-30-supporter-badges-v3-ux.md` §3——下文引用为"model"。

## 传输

Service RPC（`plans/2026-07-22-service-rpc-chat.md`，分支 `rpc`）：请求经 `APISendServiceRequest.request` 传输，响应在 `CRServiceResponse.responseData`；每条请求一条响应；按调用超时。

请求是一个信封：`version`——客户端的协议版本；`purchaseKey`；`request`——命令，以 `type` 区分。响应以 `type` 区分。服务先于应用发布部署，在客户端 `version` 范围内作答，并以 `unsupported_version` 拒绝比其所支持版本更旧的客户端。

## 身份

每次购买都使用全新的 Ed25519 密钥对运行；`purchaseKey` 是其公钥部分，标识该徽章。服务无法关联同一用户的多次购买；例外是下文声明的升级，以及被 `transferBadge` 移动的商店订阅——旧购买的账本中写明新密钥。`getBadgeCatalog` 可以省略 `purchaseKey`：不签名时只返回目录；签名时其响应还会附加购买的 `badgeStatement`——持有已失效徽章的客户端在为一次新购买定价的同一请求中检查是否有结余，且只在结余显示为零时才以全新密钥购买。其他所有命令都要求该密钥并用它签名。agent 把已验证的签名者密钥随请求交付；与它不一致的 `purchaseKey` 会被服务以 `bad_request` 拒绝。

购买记录由 `redeemBadgeCode`、`getBadgeInvoice`（未构建）、由 `apple` 或 `google`（MVP 后还有 `receipt`）出资的 `purchaseBadge`，或 `transferBadge` 创建。这些命令接受服务尚无记录的密钥——首次购买时必然如此，且 `transferBadge` 要求如此。其他所有命令对这类密钥回答 `unknown_purchase_key`。

## 幂等性

超时会掩盖结果，因此客户端在下一次触发时重复完全相同的签名请求——绝不在轮询定时器上重复。

- `getBadgeInvoice` —— 再次返回未结发票；仅当没有未结发票时才创建新发票。
- `redeemBadgeCode` —— 已被该签名密钥兑换过的码返回其最新 `badgeCredential` 且不写入任何内容；一旦其他密钥用尽其全部使用次数，返回 `code_used`。因此客户端必须保留首次签名所用的密钥，否则重试无法被识别。
- `purchaseBadge` —— 已入账的支付返回同一 `badgeCredential` 且不写入任何内容；已入账到另一密钥的商店支付，返回 `receipt_used`。
- `upgradeBadgeSubscription` —— 已应用的证据返回同一结果且不写入任何内容。
- `transferBadge` —— 已移至签名密钥的支付返回同一 `badgeCredential`，不询问商店，也不受移动次数限制。
- `issueBadge` —— 在签发期内重复，返回缓存的凭据且不写入任何内容。
- 使用恢复用 `receipt` 的 `purchaseBadge` —— 由同一密钥再次呈现时返回同一结果；由另一密钥呈现时，返回 `receipt_used`。

## 命令

客户端从不声明签了什么。层级（tier）取决于为购买出资的内容；过期时间是所签发周期的 `sundayAfter`（代码中为 `endOfMondayAfter`），由该周的每份凭据共享；`badgeExtra` 为保留字段且为空。客户端自拟的过期时间——即使被已出资的覆盖期封顶——也会偏离这条共享边界，把持有者从该周的匿名集中 singled 出来——因此没有任何命令携带 `badgeRequest`。

- `getBadgeCatalog` → `badgeCatalog` —— 价格与优惠；签名时还包括购买的 `badgeStatement`。商店构建版本从不发送它：价格来自商店，SKU 来自应用配置。
- `getBadgeInvoice` → `badgeInvoice` —— 为 `badgeInfo` 与 `paymentVia`（`card`——Stripe；`crypto`——btc、xmr）的购买定价。响应包含通用的 `invoice` —— `invoiceId`、`price`、`discount`、升级 `credit`、`amount` = price − discount − credit、`currency`、`expiresAt`，以及 `paymentTo`（银行卡为 `url`；加密货币为 `address` 与 `cryptoAmount`）——连同徽章部分 `badgeType` 与 `months`。`priceId` 锁定客户端展示的价格；`offerId` 选择一个折扣时长，缺省时按该价格购买一个月。价格与优惠状态只在此检查：`deprecated` 仍被接受，`disabled` 被拒绝；没有活跃价格的徽章类型返回 `product_unavailable`。
- `redeemBadgeCode` → `badgeCredential` —— 兑换码、记录结余并签发首份凭据，一次往返完成。它携带 `masterKey` 与 `code`，不带 `badgeRequest`：码既不声明层级也不声明过期时间，因此由凭据来报告它们。错误：未知或格式错误的码返回 `code_invalid`；其他密钥已用尽其全部使用次数（码除非以更多次数签发，否则只有一次使用）返回 `code_used`；超过兑换期限返回 `code_expired`。
- `purchaseBadge` → `badgeCredential` —— 验证出资（`apple` 的 JWS 离线验证；`google` 经 Publisher API 验证产品 id 与令牌；`invoice` 对照 webhook 确认的结算，在其到账前为 `payment_pending`；`receipt`），记录结余并签发首份凭据，一次往返完成。它携带 `masterKey`，不带 `badgeRequest`。响应的 `receipt` 是恢复用持有人密钥（model § recovery）；服务只存其哈希；终身徽章没有 receipt。
  - 商店交易由其自身的 id 认领，id 在验证前从证据中读取，且只有当已验证的交易携带同一 id 时才入账。App Store 自动续订订阅由其 `originalTransactionId` 认领——每次续订都保留它——因此其全部扣款为一次购买提供资金；Play 订阅的令牌本就跨续订保持。已入账到签名密钥的 receipt 直接由记录作答，不询问商店。
  - **订阅。** Play 订阅通过读取订阅本身验证，而非一次性购买读取；App Store 订阅先像任何交易一样离线验证 JWS，再读取订阅的状态。商店报告的最新扣款作为 `charge` 结余入账，覆盖其所属计划的月数，日期记为商店的计费周期起点，响应携带 `subscription`。扣款只在以下条件下入账：其周期仍在进行、未被撤销、非以优惠购买（App Store 上任何优惠类型；Play 上为免费试用或 introductory-price 阶段）、属于本服务出售的计划、订阅尚未结束，且其计划从周期起点授予的月数仍在进行（Play 通过在月末截断来推导该起点，因此一个周期的最后几天无法为任何东西出资）。否则不写入任何内容。尚无记录限制询问商店的频率，因此在这条路径上，一条订阅至多每小时询问一次——App Store 按原始交易 id、Play 按令牌——且该小时不与 `transferBadge` 的小时共享：在该小时内由任意密钥（App Store 的任一交易）再次呈现给 `purchaseBadge` 时，以 `payment_pending` 与剩余时间作答，`retryAfter` 若会更短则携带该小时。跨所有请求，此路径每分钟至多向 Play 询问 300 条订阅（被入账的一条会再读一次以确认）：无剩余额度时呈现的 Play 订阅以 `rate_limited` 与该分钟剩余秒数作答，且不推迟。答案：周期尚未开始、或商店报告支付待处理时，`payment_pending` 带一小时；已结束的 Play 订阅返回 `receipt_invalid`，因为 Play 在再次购买时签发新令牌；同一 receipt 上后续扣款仍可能改变的一切——被撤销的扣款、处于优惠中的扣款、尚无扣款、商店仍在重试中周期已过、从周期起点起的月数已用尽的扣款、本服务不出售的计划、以及已结束的 App Store 订阅（同一原始 id 下的重新订阅会延续它）——`payment_pending` 带一天。开始后周期不结束的扣款回答 `internal`，无法读取商店订阅的部署回答 `provider_not_configured`。
  - 错误：`receipt_invalid`、`test_purchase`、`payment_pending`、`provider_unavailable` —— 见下文的类别；本分钟该路径的 Play 检查额度用尽时的 Play 订阅返回 `rate_limited`；已被另一密钥入账时返回 `receipt_used`；本服务不定价的产品返回 `product_unavailable`；该部署没有该商店的验证器时返回 `provider_not_configured`。`receipt_invalid`、`test_purchase` 与 `receipt_used` 是仅有的、客户端在其上丢弃签名密钥并结束商店交易的答案。其他所有答案不记录任何内容，购买连同其密钥保留，等待在下一次触发时再次呈现。
  - **答案属于哪一类。** 两种错误的代价不同，因此在不确定时按不可达（unreachable）作答。`receipt_invalid` 告诉客户端购买已死：它丢弃签名密钥并结束商店交易——在 Play 上为 consumed，在 StoreKit 上为 finished——之后没有任何东西能再次呈现它，因此被误答此码的买家已经付款却永远收不到徽章。误答不可达的代价是应用每次再次呈现该购买时多做一次验证请求，且 Play 上未确认超过三天的购买会退款给买家。它还会把买家挡在门外：购买未结期间应用不提供 Buy，因此在 receipt 结算之前持有它的资料无法购买任何徽章，一个永不改变的答案会让它永远如此——App Store 订阅扣款除外，其周期结束后一天即不再锁住资料。
    - **终结，`receipt_invalid`** —— 只有后续任何尝试都无法改变的判定：商店已就该购买作答且不会改变主意，或证据永远无法验证。任何之后可能给出不同答案的情形——商店的滞后、故障、本服务自身的配置错误或 bug、本服务尚不认识的证据形态——都属于其他类别。
    - **终结且具名，`test_purchase`** —— 商店为一笔零成本购买作担保：Apple 的 `Sandbox`，或 Play 的 `purchaseType` test。把它与 `receipt_invalid` 分开只有一个原因：作出购买的设备本来就知道那是测试购买，具名不会暴露伪造者可迭代的信息，并且让应用能说明原因而非报告泛化的失败。其他所有拒绝都正因这个原因合并在一起。
    - **待定，`payment_pending`** —— 商店尚未结算的真实购买。
    - **不可达，`provider_unavailable`** —— 未询问商店，或商店未作答。
    - **内部，`internal`** —— 本服务自身的失败，绝非商店的答案。
    - **App Store。** Apple 的收据离线验证，因此没有"尚未"；订阅的状态随后从 App Store Server API 读取，它可能无法作答。
      - `receipt_invalid`：不是三个 base64url 部分的 JWS，或不指名 `transactionId`；对自动续订订阅，没有 `originalTransactionId`；不是 base64 的 `x5c` 证书；不是 64 字节的 JWS 签名；对中间证书验证不通过的叶证书；对叶证书验证不通过的 JWS 签名；带 `revocationDate`、已退款或已撤销的交易；以及交易为家庭共享的订阅状态。
      - `test_purchase`：验证器作担保后被服务拒绝的、`Sandbox` 交易，以及来自 `Sandbox` 环境的订阅状态。
      - `provider_unavailable`，仅针对订阅状态：网络故障或超时，以及除 401 与 403 之外的每个错误响应——包括 404，Apple 对其环境中不持有的原始交易 id 会回答它——包括 429 与 5xx；以及不指名该订阅的答案，如同清除 Sandbox 购买历史之后那样，与那个 404 同样不确定。
      - `internal`：本服务自身配置所判定的一切——签名不对任何已配置根验证的中间证书、另一应用的 `bundleId`，因为根缺失与 bundle id 错误和收据被伪造同样可能；来自 Xcode StoreKit 测试的交易，它由 Xcode 而非 App Store 签名，因此没有已配置根能验证它；本服务不认识的证据形态——不指名 `ES256` 或不带恰好三张证书的 `x5c` 的头、无法解码的证书、中间证书密钥无法校验的叶签名、库不支持的算法或密钥类型、缺 Apple 收据签名标记扩展的链、不是 P-256 的叶密钥、缺字段或字段类型错误或含未知 `environment` 的载荷；验证器自身的失败或超限；以及被服务拒绝的、与所认领不一致的已验证交易，或不是 1 的数量。对订阅状态：Apple 拒绝本服务的 API 令牌或密钥（401、403）；不全为数字的原始交易 id；超过一 mebibyte 的答案，或其订阅列表或该订阅条目无法读取的答案（另一订阅的不可读条目被忽略）；未通过上述任何检查的签名交易或续订信息（Apple 作答了它且没有客户端呈现它，因此永远不会是 `receipt_invalid`）、不是订阅交易或续订信息、指名另一应用的 bundle id 或另一订阅，或未知环境；以及本服务不认识的状态。
      - `product_unavailable`：本服务不定价的产品——无论哪种情况验证器都为该交易作了担保。
      - `provider_not_configured`：部署没有 `[apple]` 段；对订阅而言，是没有 App Store Server API 密钥的 `[apple]` 段。
    - **Google Play。** 只有购买记录是判定。
      - `receipt_invalid`：`purchaseState` canceled——购买令牌永远离开不了它——以及 Play 文档字符集之外的产品 id，因为本应用的任何产品都不可能有；以及首次购买时 `purchases.subscriptionsv2.get` 的 410——过期太久无法读取的订阅（续订检查把它作为已结束作答）。
      - `test_purchase`：验证器作担保后被服务拒绝的、`purchaseType` test、许可证测试员的购买，以及带 `testPurchase` 的订阅。
      - `payment_pending`：`purchaseState` pending，与 `SUBSCRIPTION_STATE_PENDING`。
      - `provider_unavailable`：网络故障或超时，以及 `purchases.products.get` 或 `purchases.subscriptionsv2.get` 除 401、403 与订阅检查的 410 之外的每个错误响应——包括 404，Play 对刚签发尚未记录的令牌与从来不是购买的令牌都可能回答它；以及 400，或来自 `purchases.products.get` 的 410，称令牌无效；来自令牌端点的 5xx 或 429；以及本服务不会发送的令牌——字符超出其接受的文法（Play 未记录文法，这是我们的推测），或只由点组成（URL 路径会把它解析掉）。
      - `internal`：Google 拒绝本服务的凭据或权限——`purchases.products.get` 或 `purchases.subscriptionsv2.get` 的 401 或 403，以及令牌端点的任何其他拒绝；无法读取、过大或指名另一产品的响应；本服务不认识的 `purchaseState` 或 `subscriptionState`；非 pending 却有多个行项、或无行项（除非已结束，`SUBSCRIPTION_STATE_EXPIRED` 或 `SUBSCRIPTION_STATE_PENDING_PURCHASE_CANCELED`）的订阅；缺 `expiryTime`、产品或基础计划的扣款，以及本服务以另一产品出售其基础计划的扣款；以及非 test 或 promo 的 `purchaseType`——促销码只由本应用的开发者签发，按购买一样入账。
      - `product_unavailable` 与 `provider_not_configured` 与 App Store 相同，后者为没有 `[google]` 段。
      - 在入账一笔其定价产品的购买前，服务确认（acknowledge）它，除非 Play 已报告它被确认或消费；订阅在其首笔扣款入账前以 `purchases.subscriptions.acknowledge` 确认。它只确认、从不消费，因此应用的购买查询仍列出该购买。应用可能不诚实，只有确认能阻止 Play 在三天后退款该购买，因此任何东西都不会在未确认时入账。确认失败不入账，按读取失败作答——Play 不作答时为 `provider_unavailable`，拒绝本服务时为 `internal`，原因中均记有 "acknowledging"——应用随后再次呈现该购买。因此服务账号缺确认权限的部署对应用尚未自行确认的每笔 Play 购买都回答 `internal`。
  - 以 `receipt` 出资是一次转移（MVP 后）：该 receipt 所属购买的未签发月数移至签名密钥，在源购买记录为 `debit(transferOut)`、在新购买记录为 `credit(transferIn)`，所呈现的 receipt 退役以换取新的。被转移周期的签发照常扣除一个月。终身徽章没有 receipt，由支持渠道处理。
- `upgradeBadgeSubscription` → `badgeCredential` —— 同一密钥上的 App Store 订阅升到更高层级。当设备看到该购买自身订阅的、层级更高、在购买账本最后一笔扣款结余之后购买且未过期的交易时（见 Upgrades），客户端发送它；它携带 `payment`（该交易）与 `balance`，使服务立即询问商店而非等到下一次续订检查。在询问商店之前即被拒绝的情形：交易未通过验证（`receipt_invalid`）、不是订阅产品、属于另一订阅、不属于任何 App Store 订阅出资的购买、或来自 Play（`bad_request`），以及未知密钥（`unknown_purchase_key`）。每条订阅至多每小时询问一次商店，该小时与续订检查共享。账本已持有该层级交易时由记录作答。否则询问商店，其最新扣款按续订检查的方式授予——无论层级——一旦授予该层级，答案即为新层级的凭据；在此之前答案为带 `retryAfter` 至下一次允许检查的 `payment_pending`，绝不是旧层级的凭据。客户端对每次交易上交以有限次数重试，然后搁置它直到设备再次上交。授予的层级以商店为准；交易只指名订阅与要等待的层级，因此在这里发送的更低层级只在商店对其扣款时（在其续订时）授予。
- `transferBadge` → `badgeCredential` —— Restore 到另一设备或资料：它携带 `masterKey` 与 `payment`（已入账到另一密钥的订阅的商店收据），把订阅移至签名密钥，该密钥必须尚无购买（`bad_request`）。先询问商店，每条订阅至多每小时一次，与 `purchaseBadge` 相同但使用自己的一小时，因此紧随购买之后的 Restore 不会被该购买的检查推迟。App Store 中非订阅最新一笔的交易回答 `payment_pending`，因此旧收据在商店再次扣款后即停止移动它。商店的当前扣款必须是首笔购买可以入账的那类，否则按首笔购买的方式作答。旧购买被置为 lapse 并按剩余月数记 `debit transferOut {toPurchaseKey}`——即使为零——此后回答 `subscription = ended` 且无 `credential`；新购买从其周期起点起把该扣款入账，如同首笔购买，并签发到期的那个月。一笔支付只有在上次移出密钥所签发凭据过期后才能再次移动（`transfer_limited`）：商店收据不是一次性密钥，因此这保证每个付费月至多由两把密钥持有。未入账到任何密钥的支付按 `purchaseBadge` 的方式入账。一次性购买不被移动（`receipt_used`）：其月数在购买时已签发。
- `issueBadge` → `badgeCredential` —— 从余额签发下一周期，是签发的唯一来源。它只携带 `balance`：凭据用购买的存储主密钥签名，为余额出资的类型，在所签发周期的 `sundayAfter` 过期。先推进账本；凭据在 `debit(badge)` 与签发行写入之前签名，在一个事务内完成。余额耗尽时不返回 `credential`；`statement` 说明原因。在暂停的徽章上签发会恢复它（model 2.13）。
  - **订阅。** 每当一个月到期，服务都会询问商店，每条订阅至多每小时一次、无论商店是否作答，期间的请求按其最后一次读取作答；没有月份到期时按上文作答，不询问。在付费覆盖期内——如同年度计划——报告订阅已结束、或为其授予的扣款已被撤销的商店会终止它：尚未签发的月数记 `debit refund`，在请求时刻、那些已用尽月份的失效之后，答案为 `subscription = ended` 且无 `credential`——当服务已在该小时内读到其结束时也一样。其他任何答案都照上文签发到期的月份，商店失败或未作答也包括在内，而其报告的新扣款只在覆盖结束后才被记录并授予。覆盖结束后，一笔它可以授予的扣款——按 `purchaseBadge` 对首笔扣款、且从不二次适用的规则——在商店的周期起点授予，若账本最后一行更晚则在该行——行日期绝不早于其前一行——在之前用尽部分的失效之后，并签发到期的月份。另一徽章类型的扣款按该类型授予：旧运行剩余部分记 `debit upgrade`（指名购买自身的密钥），新运行从该日期开始，购买的徽章类型随之改变。否则不写任何账本行：扣款（若有）与状态被记录，答案不带新 `credential`，携带商店报告的 `subscription`。不作答的商店回答 `provider_unavailable`，`retryAfter` 为该小时。订阅购买的每个 `badgeCredential` 答案都携带 `subscription`。开发部署可以在每次请求时询问商店，覆盖期内也一样，并把可授予扣款的月数存起来、待覆盖达到时签发，并如上文终止它；真实商店只在同时也为测试购买入账的开发部署中才被每次请求询问。
- `pauseBadge`（MVP 后）→ `badgeCredential` —— 暂停签发与失效（model 2.13）。

## 升级

始终是新密钥下的新购买，App Store 订阅除外——那里变更归商店所有，购买保留其密钥。

- 非商店（未构建）：`getBadgeInvoice.upgrade` —— `fromPurchaseKey`、旧购买的 `receipt`、把旧密钥绑定到新密钥的 `receiptSignature`，以及声称的旧 `balance`。发票返回转换 `credit`；结算在旧购买记录 `debit(upgrade)`，在新购买记录该结余。
- 商店一次性（未构建：带 `upgrade` 的 `purchaseBadge` 回答 `bad_request`）：固定折扣价的升级 SKU；`purchaseBadge.upgrade` —— `fromPurchaseKey`、`receipt`、`receiptSignature` —— 证明资格（一枚未过期的更便宜徽章），因为商店无法限制谁能购买该 SKU。
- App Store 订阅：客户端从不发起变更；用户在 Apple 的管理订阅面板中操作，且所有徽章订阅共享一个订阅组，变更保留原始交易 id。更高层级——Apple 以按比例退款立即扣款——当设备看到其交易在该购买最后一笔扣款结余之后购买且尚未过期时（无论设备多晚看到），作为 `upgradeBadgeSubscription` 发送，并在商店报告该扣款后立即授予；每次上交以有限次数重试，下一次上交再次提交。其他所有变更——每个更低层级（Apple 从下一次续订扣款）、计划时长的变更、以及交易已过期或不新于最后一笔扣款结余的更高层级——客户端什么都不发送：服务从商店读取变更，并在覆盖结束后的下一次检查授予商店所扣款层级的徽章类型。
- Play 订阅：客户端从不发起计划变更。每枚徽章是它自己的 Play 产品，带月度与年度基础计划，且测试时（2026-10-22）Play 自己的页面既不提供另一枚徽章也不提供另一计费周期，因此另一枚徽章在当前结束后作为新购买买入。在 Play 自己的页面中所做的计划变更——如果将来变得可能——会得到新的购买令牌，因此它是新密钥下的新购买，按首笔购买入账，旧令牌不再获得任何东西。没有客户端会主动上交该令牌：应用的清查能在 Play 的列表中找到它，但核心只在已持有该令牌记录时才记录列表中的令牌，因此只有 Restore 会交出它，而资料尚显示徽章时 Restore 会被拒绝。在那之前它保持未确认，Play 会在三天后退款（见上文 Google Play）。

## 目录

`prices` —— `priceId`、`badgeType`、`monthPrice`、`currency`、`status`、`createdAt`；`offers` —— `offerId`、`priceId`?（缺省适用于任何价格）、`months`、`discount`、`status`、`createdAt`。优惠声明一个折扣，形式为免费月数或百分比；无折扣的时长按 `months × monthPrice` 定价。重新定价会追加价格并废弃旧的，旧价格在创建发票时仍被接受；deprecated 的价格与优惠会被发送，以免刷新把客户端已锁定的项移除，disabled 的则省略。渲染由应用驱动——层级与时长来自应用资源，没有价格的显示为禁用。

## 结算单与余额

账本只由服务写入（model §3）；客户端保存逐字副本，并根据其最后一条与时间计算有效余额。月边界从 `balanceAnchorTs`（当前这一轮月数的起点）起算，而不是从 `balanceStartTs`——从移动的起点起算会把短月的月末截断复合起来，因此从 1 月 31 日开始的一轮会到达 2 月 28 日而再也回不到 31 日。服务只在某一轮重启处设置新锚点：已失效的一轮，或另一徽章类型的授予——后者开始自己的一轮；覆盖仍在进行时同类型的月数授予在其现有锚点上延长。

`statement` —— `entries`，以及当它们附着在客户端持有的某条之后时的 `previousEntryId`；其缺失表示这些条目附着不到任何东西。每条条目声明 `entryId`、已签名的 `changeMonths`、 resulting `balanceMonths`、`balanceStartTs`、`balanceAnchorTs`、`balanceBadgeType`、结束暂停条目上的 `wasPausedSince`、`createdAt`，以及 `entryType` —— `credit`：`payment {invoiceId?}`、`code`、`charge {chargeId}`、`support`、`transferIn {fromPurchaseKey}`、`opening`；`debit`：`refund`、`upgrade {toPurchaseKey}`、`transferOut {toPurchaseKey}`、`support`、`badge`、`lapse`。码的授予记为 `code` 而非不带 `invoiceId` 的 `payment`：码的发票属于购买它的人，兑换者的账本绝不能引用它。`charge` 结余的日期记为商店计费周期起点（其 `createdAt`），使覆盖跟随商店的周期；若前一条的 `createdAt` 更晚则用它，使日期从不减小；该条目即其授予在该时刻的重演。未知类型按收到原样存储，在应用升级后解码。

`subscription` —— 恰在商店订阅为该购买出资时存在，值为服务最后读到的商店状态；或在 `transferBadge` 把它移走之前出资过、此后恒为 `ended`：`renewing`；`cancelled`，自动续订已关但付费期仍在进行；`billingRetry`，一笔扣款失败且商店正在重试；`ended`，不会再有扣款。客户端把任何其他值读作未结束。

`balance` —— `lastEntry`，客户端的最后一条条目，声明其位置与其认为持有的月数。

指名服务所持有条目的断言是一个前缀：服务继续进行并返回其后的内容。否则服务先治愈自己的账本——扣款靠提供者证据、失效靠时间——再继续，并返回完整历史或一条 `opening` 结余。`opening` 条目是绝对重述：账本重置到它所声明的数额，与前一条目无关；它也服务于新设备，以及之后把旧历史折叠进一个结转余额的操作。

## 错误

`retryAfter` 标记瞬态码：`payment_pending`、`provider_unavailable`、`rate_limited`。`offer_disabled` 需要刷新目录。`code_invalid` 同样覆盖未知、格式错误与已撤销的码，使猜测者无法从差异中学到任何东西；`code_used` —— 其全部使用次数已被其他密钥消耗；`code_expired` —— 超过兑换期限。`receipt_invalid` 同样覆盖伪造、格式错误与已退款的收据，使猜测者无法从差异中学到任何东西；`test_purchase` 单独具名，因为购买它的设备本已知道；`receipt_used` —— 已入账到另一密钥；`transfer_limited` —— 订阅从凭据仍然有效的密钥移出，不带 `retryAfter`；`provider_not_configured` —— 该商店没有部署验证器，因此收据既不入账也不被拒绝。其他所有码对所尝试的命令都是终结性的。
