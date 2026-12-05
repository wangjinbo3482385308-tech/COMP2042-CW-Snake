## GitHub

https://github.com/wangjinbo3482385308-tech/COMP2042-CW-Snake

## Compilation Instructions

- **Prerequisites**: Java 21, JavaFX 21.0.5, Maven (or the bundled Maven Wrapper `./mvnw` / `mvnw.cmd`).
- **Run unit tests**: `mvn test`
- **Generate Javadoc**: `mvn javadoc:javadoc`
- **Run from source**: `mvn javafx:run`
- **Build and run fat JAR**: `mvn clean package` then `java -jar target/snake-javafx.jar`

### Controls

- **Arrow keys**: Move the snake (also starts a session from the `READY` state).
- **`1` / `2` / `3` (or Numpad `1`–`3`)**: Purchase in-game shop power-ups during active play — Shield (`15 pt`), Magnet (`10 pt`), Revive Stone (`100 pt`).
- **`P`**: Pause or resume the current run.
- **`Tab`**: Restart the current run in the same window.
- **`+` / `=` (or Numpad `+`) / `-` (or Numpad `-`)**: Enter or exit fullscreen mode.
- **`Esc`**: Exit fullscreen first; when windowed, stop the session and return to the main menu.

## Implemented and Working Properly

- **Maintenance & Bug Fixes**
  - Prevent 180-degree reverse-key moves that cause immediate self-collision, and debounce held directional/shortcut keys.
  - Correct rainbow coin spawning through the intended weighted branch (`roll == 2`) and exclude active portals from coin and obstacle placement.
  - Keep every obstacle within board bounds, reject duplicate cells, and cap total obstacles at 50.
  - Correct wrap-around collisions, short-snake self-collision, and death-frame body rollback.
  - Fix `READY` state startup when pressing the initial `LEFT` key, stop the game timeline when the window closes, pause/resume properly with `Timeline.pause()`, and block shop purchases while paused or finished.
  - Scale fullscreen layouts without occluding the board via a dedicated top HUD bar, and route `Esc` to the correct exit level.
  - Harden cross-feature edge cases: short-circuit ticks on revival, skip tail trimming on shielded self-collision rollback, roll back shielded wall wraps that would land on the body, prevent false portal traversal after a shielded bounce-back, relocate overlapping coins and restore portal cooldown on revival, guard magnet checks against off-board `(-1, -1)` sentinel coins, and fix invalid JavaFX CSS font syntax.
- **Gameplay Extensions**
  - **Speed Tiers & Score Multipliers (`SpeedTier`)**: Selectable `Slow` (6.0 cells/s, `1.0x`), `Normal` (8.5 cells/s, `1.5x`), and `Fast` (12.0 cells/s, `2.0x`) modes in the main menu and HUD, while preserving legacy difficulty constructors.
  - **Playable Level Maps (`LevelMap`)**: Selectable `Classic` (open board), `Pillars` (four symmetric quadrant pillars), and `Arena` (corner L-walls and inner baffles) presets with spawn-lane safety and adjusted win targets.
  - **Power-Up Shop & Inventory (`PowerUpType`, `PlayerInventory`)**: Live hotkey shop spending earned points on **Shield** (`15 pt`, up to 3/run, absorbs fatal wall/obstacle/self collisions with a cyan head halo), **Magnet** (`10 pt`, 10 s duration, auto-collects coins in a 5×5 area with a gold field overlay and countdown banner), and **Revive Stone** (`100 pt`, once per run, revives at board center, halves body length, and clears a 3×3 safe zone plus revived body cells).
  - **Score-Gated Paired Portals (`PortalPair`)**: Unlocks at 100 points, spawns concentric blue/orange portals on open interior cells separated by at least 3 Manhattan cells, tracks progressive full-body traversal before closing, awards a flat `+10` point bonus, and enforces a 10 s respawn cooldown.
- **Refactoring, Documentation & Testing**
  - Separate model, view, and controller responsibilities into MVC packages and remove all JavaFX dependencies from model classes.
  - Apply polymorphism for coin effects (`Coin` hierarchy) and centralize creation in `CoinFactory` to satisfy the Open-Closed Principle.
  - Split `GameView` into `SnakeSpriteRenderer`, `EffectOverlayRenderer`, and `GameHudManager` to enforce the Single Responsibility Principle, with angle-cached rotated snapshots and wrap/portal-aware sprite orientation.
  - Remove unused media assets (`coinSound.wav`, `SnakeLogo.png`, `green_button04.png`, `kenvector_future.ttf`) and the unused `javafx-media` dependency, and disable dependency-reduced POM generation during shading.
  - Document all 26 main classes with clean Javadoc and verify behavior with a JUnit 5 suite of 76 unit tests across 9 test classes.

## Implemented but Not Working Properly

- None. All implemented maintenance fixes, gameplay extensions, and all 76 JUnit 5 unit tests pass.

## Features Not Implemented

- Persistent high-score leaderboard across restarts.
- Audio/sound effects (unused `coinSound.wav` and the `javafx-media` dependency were removed to keep the packaged JAR lightweight and portable).
- Streak/combo scoring multipliers beyond the selectable `SpeedTier` score multipliers.

## New Java Classes

- `com.comp2042.Launcher` - Packaged fat-JAR entry point that forwards startup to `Main` so JavaFX runtime components initialize properly.
- `com.comp2042.model.CoinFactory` - Creates weighted coin variants with portal-safe placement without modifying the controller.
- `com.comp2042.model.CoinType` - Identifies logical coin variants (`RED`, `GOLD`, `SILVER`, `BLUE`, `RAINBOW`) independently of JavaFX assets.
- `com.comp2042.model.GameState` - Defines the lifecycle states (`READY`, `RUNNING`, `PAUSED`, `GAME_OVER`, `WON`) of a game session.
- `com.comp2042.model.SpeedTier` - Defines selectable speed tiers (`SLOW`, `NORMAL`, `FAST`) with base speeds, score multipliers, and legacy difficulty mapping.
- `com.comp2042.model.LevelMap` - Defines preset level layouts (`CLASSIC`, `PILLARS`, `ARENA`) and builds bounded, spawn-safe static obstacle sets.
- `com.comp2042.model.PowerUpType` - Defines purchasable shop power-ups (`SHIELD`, `MAGNET`, `REVIVE_STONE`) with HUD labels and point costs.
- `com.comp2042.model.PlayerInventory` - Tracks spendable shop currency, shield charges and per-run cap, magnet duration/range, and single-use revive stone state.
- `com.comp2042.model.PortalPair` - Manages score-gated paired portal spawning, progressive full-body teleportation, completion bonuses, and spawn cooldowns.
- `com.comp2042.view.AssetManager` - Loads and caches classpath sprite images and board colors.
- `com.comp2042.view.SnakeSpriteRenderer` - Extracted from `GameView` for SRP; renders snake head, body, turn, and tail sprites using angle-cached snapshots with wrap-around and portal-split orientation logic.
- `com.comp2042.view.EffectOverlayRenderer` - Extracted from `GameView` for SRP; renders vector overlays for the 5×5 magnet zone, magnet countdown banner, shield halo, and concentric portal rings.
- `com.comp2042.view.GameHudManager` - Extracted from `GameView` for SRP; manages the non-overlapping two-line top HUD bar, centered state overlays, stylesheet binding, and fullscreen font scaling.
- `com.comp2042.model.SnakeTest` - Verifies movement, wrapping, growth, collision handling, and death-frame rollback (10 tests).
- `com.comp2042.model.ObstacleTest` - Verifies bounded, duplicate-free, portal-safe obstacle generation and clearing (4 tests).
- `com.comp2042.model.CoinAndFactoryTest` - Verifies safe/portal-excluding coin placement, polymorphic effects, types, and weighted creation (11 tests).
- `com.comp2042.model.GameTest` - Verifies difficulty settings, scoring, win targets, and reset behavior (8 tests).
- `com.comp2042.model.SpeedTierTest` - Verifies speed tier rates, score multipliers, and legacy API compatibility (9 tests).
- `com.comp2042.model.LevelMapTest` - Verifies `Classic`, `Pillars`, and `Arena` obstacle layouts, spawn-lane protection, and win-target calculation (6 tests).
- `com.comp2042.model.PlayerInventoryTest` - Verifies shop purchases, shield collision defense, magnet range/timer, and center revival (13 tests).
- `com.comp2042.model.PortalPairTest` - Verifies portal score threshold, open-cell selection, progressive traversal, shield bounce-back, cooldown, and bonus points (9 tests).
- `com.comp2042.view.SnakeSpriteRendererTest` - Headlessly verifies straight, corner, and tail sprite rotations across normal, wrapped, and portal-split geometries (6 tests).

## Modified Java Classes

- `com.comp2042.model.Snake` - Moved into MVC's model layer and decoupled from rendering; added shield-assisted wall/obstacle/self-collision resolution, portal head teleportation, magnet-assisted coin collection, and center revival.
- `com.comp2042.model.Obstacle` - Moved into the model layer with bounded, duplicate-free, portal-safe generation, static `LevelMap` preset loading, dynamic obstacle tracking, and cell/area clearing.
- `com.comp2042.model.Coin` - Moved into the model layer with deterministic free-cell placement (avoiding active portals), full-board sentinel handling, and polymorphic scoring effects.
- `com.comp2042.model.BlueCoin` - Moved into the model layer with portal-aware spawning and polymorphic temporary border-wrapping behavior.
- `com.comp2042.model.GoldCoin` - Moved into the model layer with portal-aware spawning and centralized high-value scoring (`15` base points).
- `com.comp2042.model.RainbowCoin` - Moved into the model layer with portal-aware spawning and non-stacking temporary speed-boost behavior.
- `com.comp2042.model.SilverCoin` - Moved into the model layer with portal-aware spawning and portal-safe obstacle generation that adjusts the win target by actual placed obstacles.
- `com.comp2042.model.Game` - Moved into the model layer and decoupled from JavaFX; manages session state, `SpeedTier` multipliers, `LevelMap` win-target calculation, `PlayerInventory`, and `PortalPair`.
- `com.comp2042.controller.GameController` - Moved into MVC's controller layer; fixed input debouncing, pause/restart/exit lifecycle, and wired shop hotkeys, magnet updates, shield rollbacks, revival flow, and portal traversal.
- `com.comp2042.controller.MainMenuController` - Moved into the controller layer; wired `SpeedTier` and `LevelMap` selectors, HUD-aware window sizing, and timeline cleanup on stage close.
- `com.comp2042.view.GameView` - Moved into MVC's view layer and refactored into a thin coordinator delegating sprite rendering, vector overlays, and HUD management to SRP collaborators while managing fullscreen scaling.
- `com.comp2042.view.ViewManager` - Moved into the view layer and centralized primary/game stage setup, FXML menu loading, window icons, and fullscreen `Esc` handling.
- `com.comp2042.Main` - Updated startup wiring to reuse the JavaFX primary stage through `ViewManager` and support the packaged `Launcher` entry point.

## Unexpected Problems

- Maven Wrapper 404 link was replaced with a valid distribution URL.
- Fat JAR packaging required a separate `Launcher` entry point (not extending `Application`) to avoid missing JavaFX runtime component errors.
- Fullscreen `Esc` conflict with JavaFX's default exit key was resolved using `KeyCombination.NO_MATCH`.
- Long-snake frame lag caused by repeated per-frame snapshots was fixed by caching rotated sprites by angle.
- Displaying the expanded two-line HUD inside the board pane overlapped playable top-row cells; moving the HUD into a dedicated `VBox` header above the canvas and factoring `HUD_RESERVED_HEIGHT` into fullscreen scaling prevented clipping and occlusion.
- Subtle cross-feature interaction bugs emerged as power-ups and portals combined (reviving mid-tick or mid-portal, shielded self-collision still trimming the tail, shielded wall-wraps colliding with the body, shielded portal bounce-backs falsely activating traversal, and magnet attracting off-board `(-1, -1)` sentinel coins); each was resolved with explicit rollback/short-circuit guards and regression tests.
- Non-adjacent body segments split across active portals broke standard neighbor-based sprite rotation; adding forward-neighbor and nearest-portal fallback geometry in `SnakeSpriteRenderer` fixed visual glitches and enabled headless JUnit verification without initializing JavaFX.
