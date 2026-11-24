| 中文 | [EN](/docs/rfcs/2025-03-07-group-knocking.md) |

# 群组敲门（group knocking）

## 问题

在 v6.3 发布中，我们加入了一个选项：在把成员介绍进群组之前"手动"批准，该决策通过 `acceptMember` chat hook 做出。目前 UI 客户端尚不支持此功能，只被目录服务 bot 的验证码挑战使用。

下一步改进的目标是让：
- admin 在成员入群前进行审核，同时不把与加入成员的交流限制在单个 admin 身上（也免去 admin 必须是群组链接高可用托管者这一要求）；
- 群组 owner 能设置其他任意的自动化挑战或准入规则，同时仍然可以在目录服务中宣传群组。

## 方案

群组链接托管者（host，下同）在得知群组需要 admin 批准后，最初只把待批准的成员介绍给 admin。admin 可以与该成员建立连接以进行审核，与此同时 host 仍照常在相互连接的成员之间转发消息。审核的结果是：待批准成员要么被移除，要么被 admin 批准。

批准之后，为了使后续的成员连接不依赖 admin 的在线可用性，host 不仅应转发批准消息，还应把其余成员介绍给刚被批准的入群成员。相应地，admin 的客户端不应为已批准成员中非自己邀请的人做成员介绍。

为了让群组 owner 能设置替代性的自动化挑战，可选方案有：
- 新增一个 `Approver` 角色，host 最初只把成员介绍给 approver，而不是介绍给所有\[可能是人形的\] admin。
- 可以做成与角色正交的成员设置（需要扩展协议）。
- 把"approver"成员 ID 列表传给 host 客户端。

### 实现细节草案

Host 需要知道是自动接受，还是只介绍给 admin/approver。

```sql
ALTER TABLE group_profiles ADD COLUMN approval TEXT; -- comma separated member IDs; null - automatic introduction

-- or

ALTER TABLE group_profiles ADD COLUMN approval INTEGER; -- if based on `Approver` role
```

另一种做法是对协议做不同的扩展，让 owner 通过群组资料之外的特殊消息把群组批准规则传达给 host。

Admin/approver 需要为每个待批准成员建立单独的会话，这要求为 chat item 加入 scope 概念。

Host 需要对被转发的 `XGrpLinkAcpt` 做特殊处理——继续介绍其余成员。
