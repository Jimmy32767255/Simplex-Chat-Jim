| 中文 | [EN](/docs/ANDROID.md) |

---
title: Accessing files in Android app
revision: 07.02.2023
---

| 07.02.2023 | 中文, [EN](/docs/ANDROID.md), [CZ](/docs/lang/cs/ANDROID.md), [FR](/docs/lang/fr/ANDROID.md), [PL](/docs/lang/pl/ANDROID.md) |

# 在 Android 应用中访问文件

SimpleX 使用数据库，并将其偏好设置存储在 Android 的私有数据目录中。该目录包含：
- 数据库
- 已发送和已接收的文件
- 不再需要时会被删除的临时文件
- 用户偏好设置。


如果你想查看 SimpleX 数据目录中存储的内容，需要准备：
- 基于 Unix 的操作系统（Windows 上可用 [MinGW](https://www.mingw-w64.org/downloads/)）
- 在电脑上安装 ADB（Android Debug Bridge）工具（[在此下载](https://developer.android.com/studio/releases/platform-tools)并安装）
- 你的设备已通过 USB 或 Wi-Fi 连接到电脑。

## 操作流程：

- 打开 SimpleX，进入 `Database passphrase & export`，启用 `App data backup`。这是后续步骤能正常工作的前提
- _可选_：如果你想查看数据库内容，将数据库口令从随机生成的改为你自己设置的。为此，在 `Database passphrase & export` 界面停止聊天，打开 `Database passphrase`，输入新口令并确认，然后更新。切记不要忘记，否则以后再次要求输入口令时你将丢失所有数据
- 打开终端模拟器（Windows 的 CMD/Powershell 不行），并切换到你希望用于存放备份的目录：

```bash
cd /tmp  # 仅作示例
```
然后运行以下命令：
```bash
adb -d backup -f chat.ab -noapk chat.simplex.app && 
tail -n +5 chat.ab > chat.dat && 
printf "\x1f\x8b\x08\x00\x00\x00\x00\x00" | cat - chat.dat > chat.gz && 
tar -xvzf chat.gz
```

现在解锁设备并确认备份操作，不要使用密码加密，否则这些命令将无法工作。

之后备份应当完成。如果你看到 `tar: Error is not recoverable: exiting now` 的错误，但在这之前已经打印了一些文件名，不必担心，这是正常的。

此时备份出来的文件会位于 `./apps/chat.simplex.app/` 中。

请注意，如果你使用较新版本的 SimpleX，数据库将是加密的，不使用 `sqlcipher` 应用、不知道解密口令的话你将无法查看其内容（你需要先在应用中把随机生成的口令改为你自己的）。

## 解密数据库

要查看数据库数据，需要先解密。使用你喜欢的包管理器安装 `sqlcipher`，然后在数据库所在目录运行以下命令：
```bash
sqlcipher files_chat.db
pragma key="yourDecryptionPassphrase";
# 确认能正常工作
select * from users;
```

如果看到 `Parse error: no such table: users`，请确认输入的口令正确，并且你已在 Android 应用中把随机生成的口令改掉了（当然，前提是这个数据库来自 Android 设备）。
