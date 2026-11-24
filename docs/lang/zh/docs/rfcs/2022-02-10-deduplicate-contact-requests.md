| 中文 | [EN](/docs/rfcs/2022-02-10-deduplicate-contact-requests.md) |

# 联系人请求去重

1. 在 `connections` 中添加可空字段 `via_contact_uri_hash` 和 `xcontact_id`
2. 加入时（Connect -> SCMContact）
    - 生成并保存随机 `xcontact_id`
    - 通过联系人 URI 加入时保存 `AConnectionRequestUri` 的哈希
      （AConnectionRequestUri -> ConnectionRequestUri -> CRContactUri）
    - 在 `XContact` 中以 `Maybe XContactId` 发送随机标识符
    - 检查重复加入——如果存在具有相同 `via_contact_uri_hash` 的连接且已建立联系人，通知用户
    - 检查重复加入——在 connections 中检查该联系人 URI 是否已存在，若存在则使用相同标识符；请求的其余部分可以（应该）重新生成，例如可能需要新的服务器、资料
3. 在 `contact_requests` 和 `contacts` 中添加可空字段 `xcontact_id`（* 用于自动接受）
4. 收到联系人请求时（processUserContactRequest）
    - 保存标识符
    - \* 检查 `xcontact_id` 是否已在 `contacts` 中——若是则通知该联系人已存在
    - 保存时检查是否存在具有相同标识符的联系人请求，若存在则更新 `contact_request`
      （`invId`、新资料）
    - ? 删除旧邀请——未必必要，应在连接过期范围内处理
    - 从 Store 返回请求是新的还是更新的（Bool?），更新时返回新的聊天响应或相同响应
