# Real-game test harness (Linux, Xvfb)

Used to verify the ClickGUI in the **real** vanilla clients (not the stub simulation in
`tools/simulation`). Results and screenshots: `reports/clickgui-report.md`, `docs/screenshots/`.

What was run (Debian 13, ARM64, Mesa llvmpipe OpenGL 4.5 on Xvfb 1280x800):

1. `Xvfb :99 -screen 0 1280x800x24 &` and `apt install xdotool imagemagick x11-xserver-utils mesa-utils`
2. `prep-libs.py <version> <dir with VERSION.json + VERSION-client.jar> <out>` downloads the
   libraries from the official version json; assets come from the official asset index (sounds skipped).
3. 1.21.11: `java` 21, `-XX:+EnableDynamicAgentLoading`, `net.minecraft.client.main.Main --quickPlaySingleplayer "New World"`.
4. 1.8.9: `java` 8 with LWJGL 2 natives for linux-arm64 (`org.glavo.hmcl:lwjgl2-natives:2.9.3-linux-arm64`
   from Maven Central; Mojang ships x86 only). LWJGL 2 needs `xrandr` to enumerate display modes.
5. Inject with `java -jar build/injector/MinecraftInjector.jar --agent build/agent/MinecraftClientAgent.jar --inject <pid>`.
6. Drive input with `xdotool` (`key Shift_R`, `mousemove`, `click`, `click 5` for the wheel) and
   capture with `import -window root`.

Client jars, libraries and assets are Mojang's and are not part of this repository.
