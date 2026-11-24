| 中文 | [EN](/docs/rfcs/2022-08-29-database-encryption.md) |

# 数据库加密

## 方法

使用 SQLCipher——它是 SQLite 的无缝替代品，对未加密数据库无需任何更改即可工作（TODO 在 iOS/Android 上测试）。

`direct-sqlite` 和 `sqlite-simple` 库被 fork 并重命名为 `direct-sqlcipher` 和 `sqlcipher-simple`，其中 `direct-sqlcipher` 的 cbits 被替换（TODO 把 SQLCipher 作为 git 子模块引入并配一个升级 cbits 的脚本）。

虽然 SQLCipher 提供了额外的 C 函数来设置和更改数据库密钥，但它们不一定要导出，因为可以通过 PRAGMA 使用。

从明文数据库迁移到加密数据库（或反向迁移）需要使用 [sqlcipher_export() 函数](https://discuss.zetetic.net/t/how-to-encrypt-a-plaintext-sqlite-database-to-use-sqlcipher-and-avoid-file-is-encrypted-or-is-not-a-database-errors/868)的迁移过程。

该方法与通知功能的数据库迁移类似：

1. 向现有用户提供一次迁移到加密数据库的选择，并提示以后可以通过设置完成。
2. 要求新用户输入口令以创建新数据库（口令可以为空，此时数据库不加密）。
3. 迁移期间会创建数据库备份并保留旧数据库文件——如果应用在迁移后立即无法打开新数据库，应回退使用之前的数据库。

打开数据库时必须通过聊天命令 / agent 配置传递密钥，并且必须执行某个测试查询以检查密钥是否正确：https://www.zetetic.net/sqlcipher/sqlcipher-api/#PRAGMA_key

聊天设置中支持的选项：

- 加密数据库（失败时自动回滚）
- 解密数据库（同上）
- 更改密钥（使用 [PRAGMA rekey](https://www.zetetic.net/sqlcipher/sqlcipher-api/#rekey)）
