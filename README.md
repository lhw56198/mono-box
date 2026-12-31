# Mono Box Safe

在 Android 上使用 KernelSU 运行 Mihomo，通过 WebUI 和两个可选的 Android 应用管理配置与网络策略。

基于 [LufsX/mono-box v6.5](https://github.com/LufsX/mono-box/tree/v6.5) 的独立维护分支，原始项目为 [CHIZI-0618/box4magisk](https://github.com/CHIZI-0618/box4magisk)。本仓库保留上游 Git 历史和 GPLv3 许可证。此版本由分支维护者发布。

## 下载

| 下载 | 用途 |
| --- | --- |
| [Mono Box Safe 6.6.1 · 模块 ZIP](https://github.com/lhw56198/mono-box/releases/download/v6.6.1/MonoBox_Safe_v6.6.1_ARM64-v8a.zip) | 在 KernelSU 中安装，仅支持 ARM64-v8a |
| [Mono 配置编辑器 2.0.1 · APK](https://github.com/lhw56198/mono-box/releases/download/v6.6.1/MonoConfigEditor_v2.0.1.apk) | 编辑当前配置，管理节点、策略组、规则集和应用分流 |
| [Mono 网络助手 1.7.1 · APK](https://github.com/lhw56198/mono-box/releases/download/v6.6.1/MonoNetworkMonitor_v1.7.1.apk) | 查看连接和实时日志，按网络切换策略组 |
| [SHA256SUMS](https://github.com/lhw56198/mono-box/releases/download/v6.6.1/SHA256SUMS) | 核对上述三个文件的完整性 |

[全部版本与更新记录](https://github.com/lhw56198/mono-box/releases) · [English](README.en.md)

## 首次使用

1. 备份已有配置。通过 KernelSU 管理器安装模块 ZIP，重启设备。两个 APK 直接在 Android 中安装，最低要求为 Android 8.0。
2. 打开模块 WebUI，导入可信的 Mihomo 配置并选为当前配置。全新安装时只提供直连示例，TUN 和 DNS 默认关闭。模块不会自动提供代理节点、订阅或分流列表。
3. 需要编辑当前文件时，打开配置编辑器并单独授予 Root 权限。选择应用、节点、策略组或规则集进行修改。保存时先校验和备份，再重启核心。若启动检查失败，编辑器会尝试恢复原文件。重启会短暂中断现有连接。
4. 需要按网络切换时，将 WebUI 的本机 API 端口及密码填入网络助手。填写配置中实际存在的选择组和目标，按需添加 Wi-Fi 名称映射。点击“保存并启动 / 重新同步”。

## 应用分流与网络切换

- **配置编辑器**可以按应用名或包名搜索，指定节点、策略组、直连或跟随原规则。规则按列表顺序匹配。应用识别依赖核心能否取得进程信息，系统代下载或共享进程可能需要单独处理。
- **网络助手**可以分别设置切入蜂窝和 Wi-Fi 的延时，范围为 0 至 60 秒。开机恢复时沿用上次选择。停用监听不会停止核心。
- **核心面板**显示当前连接、规则、选择组及打开页面后收到的日志。离开页面会停止刷新。WebUI 的手动更新入口会检查官方稳定版，核对 ARM64 压缩包摘要，测试配置并备份旧核心。详见[核心来源](CORE_PROVENANCE.txt)。

## 权限与数据

配置编辑器读取已安装应用以提供本地选择列表，读取和写入模块文件需要 Root。网络助手通过本机回环接口访问 Mihomo，不需要 Root。识别 Wi-Fi 名称可能需要精确位置、开启系统位置服务及后台位置权限，具体取决于 Android 版本和启动方式。

请勿对外开放管理接口。配置、导出文件、备份和日志可能包含访问凭据或访问记录，请勿直接上传到公开 Issue。全文编辑采用 JSON 形式的 YAML，保存时不保留 YAML 注释。订阅更新可能覆盖手动修改。

## 从源码构建

模块需要 Python 3、Node.js 24 和 pnpm 11。以下命令在仓库根目录执行。

```sh
sh build.sh
```

构建脚本下载并校验固定版本的官方核心，编译 WebUI，随后生成模块 ZIP。也可在 `webui` 目录运行 `pnpm run check` 和 `node --test tests/*.test.mjs`。

两个应用是独立的 Android 工程。使用 JDK 17、Android SDK 35 和 Gradle 8.9 构建，使用自己的密钥签名。

```sh
gradle -p android/config assembleRelease
gradle -p android/monitor assembleRelease
```

## 致谢和许可

感谢 [LufsX](https://github.com/LufsX/mono-box)、[CHIZI-0618](https://github.com/CHIZI-0618/box4magisk)、[MetaCubeX](https://github.com/MetaCubeX/mihomo) 和各项目贡献者。项目遵循 [GNU GPL v3](LICENSE)。内置 Mihomo 未修改，发行页附带对应版本源码。
