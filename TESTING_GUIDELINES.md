# Testing Guidelines

## Unit tests

- Unit tests run through the `fabric` module (`sh gradlew :fabric:test`). The NeoForge test task is disabled.
- They run headless: the root `build.gradle` gives every `Test` task `java.awt.headless=true` and `apple.awt.UIElement=true`.
  Without headless mode, macOS puts the test JVM in the Dock as soon as a test loads AWT (fonts, images).
  Never remove these properties, and never start SDL, Swing or anything else that opens a window from a unit test.
  `testing/TestEnvironmentTest` checks both properties.
- OpenAL needs a running game, so unit tests can't create real audio clips. Test the logic around them instead,
  like `ALAudioClipTest` does with a subclass that skips the native calls.
- To check a new kind of test, watch `lsappinfo list` while it runs. No process of the test may show up there with `type="Foreground"`,
  which is what gets a Dock icon, and `lsappinfo front` must never switch to it.

## Off-screen test clients

Melody has a dev-only off-screen mode for test clients. In this mode, the client never shows its window, never takes the focus
and never touches the mouse cursor. Always launch test clients through `offscreen_client.sh`:

```bash
JAVA_HOME=$(/usr/libexec/java_home -v 25) sh offscreen_client.sh fabric
JAVA_HOME=$(/usr/libexec/java_home -v 25) sh offscreen_client.sh neoforge
```

- The script runs the loader's client task (`runClient`, or `Client` for Forge) with the `MELODY_TEST_OFFSCREEN=true` environment variable.
  Extra arguments get passed on to Gradle.
- By default the client uses the game directory of the normal dev client: `fabric/run_client` for Fabric and `run_client` for NeoForge.
  To test with a separate, clean game instance, set `MELODY_TEST_RUN_DIR` to another folder name, for example `MELODY_TEST_RUN_DIR=run_client_test`.
  Like the default one, it ends up in the `fabric` folder for Fabric and in the project root for NeoForge. The script passes it to the
  loader build scripts as the `melody_client_run_dir` Gradle property. Git ignores `run_client_*` folders in both places.
- Melody is a library, so a dev client alone only shows that it loads and that its mixins apply. To test it together with a mod that
  uses it, put the release jar of that mod into the `mods` folder of a separate game directory (`MELODY_TEST_RUN_DIR`),
  so the build scripts stay untouched. Mods with their own off-screen mode only use it when their own environment variable is set too,
  for example `KONKRETE_TEST_OFFSCREEN=true` for Konkrete or `FANCYMENU_TEST_OFFSCREEN=true` for FancyMenu.
- Off-screen clients of the same game directory run one at a time, guarded by a lock in the game directory, because they would
  overwrite each other's config backups and game files. The script compiles the loader before waiting for the lock.
- For (Neo)Forge, it sets `earlyWindowControl = false` in `<game directory>/config/fml.toml` for the run.
  The early loading window opens before any mod code runs, so the FML config is the only way to keep it closed.
- It sets `soundCategory_master:0.0` in `<game directory>/options.txt` for the run, so test clients stay silent.
  Melody's audio clips follow the master volume, so they play silently too. OpenAL still processes them, so playback states
  (`isPlaying()`, `isPaused()`, ...) work as usual.
- It also sets `onboardAccessibility:false` there, so a new game instance opens the title screen instead of the accessibility
  onboarding screen, which would wait for input.
- All of these files get restored when the script exits.
- The game log contains `[MELODY] Off-screen test client mode is active!` when the mode works.

### How it works

- `testing/OffscreenTestClient` reads the environment variable. The mode only works in a development environment.
- `MixinRenderSystem` makes SDL run the game as macOS background app, so it gets no Dock icon and can't get activated.
- Minecraft creates its window hidden and shows it in `Window#show()` once the game is set up. `MixinWindow` skips the `SDL_ShowWindow`
  call there, and keeps the window windowed, because SDL shows fullscreen windows.
- On NeoForge, `MixinEarlyWindowHandoff` (neoforge module) keeps the game window hidden too. NeoForge shows it earlier, in
  `EarlyWindowHandoff#completeWindowHandoff`, after the early loading window handed over to Minecraft (also when there is no early loading window).
  `Window#show()` still runs on NeoForge afterwards, so both hooks are needed.
- `MixinInputConstants` skips the game's mouse grab and release. SDL would move the real cursor even for the hidden window,
  for example when a test enters or leaves a world.

### Writing in-game tests

- Melody has no in-game test hooks. Add temporary test code (for example a client tick hook that waits for the title screen) and remove it afterwards.
- Create audio clips on the render thread, after the sound engine got loaded (`ALUtils.isOpenAlReady()`).
- The game still renders into its render targets, so screenshots (`Screenshot.grab()`, `Screenshot.takeScreenshot()`) work as usual.
- The hidden window gets no input from the OS. Simulate input through the game's real input handlers instead,
  for example `KeyboardHandler#keyPress` with the key of the `KeyMapping` you want to trigger, or
  `MouseHandler#onButton(handle, new MouseButtonInfo(button, 0), 1 or 0)` with SDL button numbers (1 is left, 3 is right).
- Never call window or cursor functions of SDL from test code (showing, raising or focusing the window, moving the cursor).
- There is no window to close, so test code has to call `Minecraft#stop()` when it's done. If a run hangs, stop its Gradle process.
