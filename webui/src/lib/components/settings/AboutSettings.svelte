<script lang="ts">
  let { currentVersion, currentVersionCode, currentUpdateJson, onopen } = $props<{
    currentVersion: string; currentVersionCode: string; currentUpdateJson: string;
    onopen: (url: string) => void | Promise<void>;
  }>();
</script>
<section class="rounded-xl border border-slate-300 dark:border-zinc-700 p-4 bg-white dark:bg-zinc-900 text-sm">
  <h2 class="font-bold text-base">Mono Box Safe（非官方安全修订）</h2>
  <p>当前版本：{currentVersion || "v6.5.2-safe"} ({currentVersionCode || "-"})</p>
  <p>固定官方 Mihomo v1.19.36，安装和启动校验 SHA-256；已禁用模块和内核在线更新。</p>
  <p>仅保留 KernelSU 管理器内置 WebUI；网络切换由独立网络助手负责。</p>
  <button type="button" class="underline mt-2" onclick={() => onopen("https://github.com/LufsX/mono-box/releases")}>Mono Box 上游发布页</button>
  <button type="button" class="underline mt-2" onclick={() => onopen("https://github.com/MetaCubeX/mihomo/releases")}>Mihomo 上游发布页</button>
</section>
