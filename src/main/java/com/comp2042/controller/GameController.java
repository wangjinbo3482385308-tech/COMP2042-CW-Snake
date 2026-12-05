package com.comp2042.controller;

import com.comp2042.model.Coin;
import com.comp2042.model.CoinFactory;
import com.comp2042.model.Game;
import com.comp2042.model.GameState;
import com.comp2042.model.Obstacle;
import com.comp2042.model.Snake;
import com.comp2042.view.GameView;
import com.comp2042.view.ViewManager;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.awt.Point;
import java.util.HashSet;
import java.util.Set;

/**
 * Coordinates keyboard input, gameplay ticks, and view updates for an active session.
 * Delegates coin power-up behavior to model polymorphism.
 */
public class GameController {
    // Distinguishes alive, revived, and game-over death checks.
    private enum DeathOutcome {
        ALIVE,
        REVIVED,
        GAME_OVER
    }

    private final Game game;
    private final GameView gameView;
    private final Obstacle obstacle;
    private final Stage stage;
    private final ViewManager viewManager;
    private final CoinFactory coinFactory;
    private final Timeline animation;
    // Tracks held shortcut keys to ignore OS key repeats.
    private final Set<KeyCode> pressedKeys;

    private Snake snek;
    private Coin coin;
    private KeyCode key;
    // Previous heading used for corner drawing and shield rollbacks.
    private KeyCode lastKey;
    // Allows only one turn per tick to prevent 180-degree self-collision.
    private boolean keyPressed;

    /**
     * Creates a controller wired to the session's model, view, and stage collaborators.
     *
     * @param snek active snake instance
     * @param coin initial coin on the board
     * @param game session state and scoring model
     * @param gameView canvas and HUD view for the session
     * @param obstacle obstacle manager for the board
     * @param stage window hosting the active game scene
     * @param viewManager shared manager for switching between menu and game windows
     */
    public GameController(
            Snake snek,
            Coin coin,
            Game game,
            GameView gameView,
            Obstacle obstacle,
            Stage stage,
            ViewManager viewManager
    ) {
        this.snek = snek;
        this.coin = coin;
        this.game = game;
        this.gameView = gameView;
        this.obstacle = obstacle;
        this.stage = stage;
        this.viewManager = viewManager;
        coinFactory = new CoinFactory();
        key = KeyCode.LEFT;
        lastKey = KeyCode.LEFT;
        pressedKeys = new HashSet<>();
        // Set up the fixed-rate game loop driven by the current speed.
        animation = buildAnimation();
        animation.setCycleCount(Animation.INDEFINITE);
        animation.setRate(game.getCurrentSpeed());
    }

    // Creates the fixed-rate gameplay loop (rate scales ticks per second).
    private Timeline buildAnimation() {
        return new Timeline(new KeyFrame(
                Duration.seconds(1),
                event -> runTick()
        ));
    }

    // Advances one gameplay frame.
    private void runTick() {
        if (isFinished()) {
            animation.stop();
            return;
        }

        // Advance active power timers using real gameplay time (paused when timeline stops).
        double deltaSeconds = 1.0 / Math.max(
                0.1,
                animation.getRate()
        );
        game.getInventory().tickMagnet(deltaSeconds);

        Point previousHead = snek.getHead();
        boolean turnedThisTick = keyPressed;
        boolean moved = moveSnake();

        // Stop the tick early if the snake died or revived (revival keeps the loop running).
        DeathOutcome moveDeath = handleSnakeDeath();
        if (moveDeath != DeathOutcome.ALIVE) {
            return;
        }

        // Handle shield-blocked collision rollback without polluting turn markers.
        if (!moved && !snek.getDead()) {
            if (turnedThisTick) {
                key = lastKey;
            }
            keyPressed = false;
            gameView.updateScoreLabel();
            renderFrame();
            return;
        }

        // Record the corner turn only after movement succeeds.
        if (moved && turnedThisTick) {
            gameView.turnDir(previousHead, lastKey, key);
        }

        // Check coin pickup (direct contact or magnet range) and update score/win state.
        boolean snakeGrew = snek.collectCoin(coin, game.getInventory());
        if (snakeGrew) {
            powerCoin();
            game.incScore();

            if (game.gameWon()) {
                game.setState(GameState.WON);
                renderFrame();
                animation.stop();
                return;
            }
            coin = coinFactory.createCoin(game, snek, obstacle);
        }

        // Process portal entry and tail exit; check for fatal collisions at the exit.
        if (!snek.getDead() && !game.gameWon()) {
            boolean portalCompleted = game.getPortalPair().onSnakeMoved(
                    game,
                    snek,
                    obstacle,
                    snakeGrew
            );
            DeathOutcome portalDeath = handleSnakeDeath();
            if (portalDeath != DeathOutcome.ALIVE) {
                return;
            }
            if (portalCompleted) {
                gameView.updateScoreLabel();
            }
        }

        // Advance the portal spawn cooldown during active play.
        if (!snek.getDead() && !game.gameWon()) {
            game.getPortalPair().updateSpawnTimer(
                    game.getScorePoints(),
                    deltaSeconds,
                    game.getWidth(),
                    game.getHeight(),
                    snek,
                    coin,
                    obstacle
            );
        }

        keyPressed = false;
        renderFrame();
    }

    // Resolves snake death, spending a revive stone if available.
    private DeathOutcome handleSnakeDeath() {
        if (!snek.getDead()) {
            return DeathOutcome.ALIVE;
        }

        // Spend a revive stone to restore the snake near the board center.
        if (game.getInventory().consumeReviveStone()) {
            snek.reviveAtCenter(
                    game.getWidth(),
                    game.getHeight(),
                    obstacle
            );
            // Reset active portals with cooldown so mid-warp revival does not lock traversal.
            game.getPortalPair().resetWithCooldown();
            if (!game.gameWon() && isCoinOverlappingSnake()) {
                coin = coinFactory.createCoin(game, snek, obstacle);
            }
            // Reset heading and clear old turn markers from the previous body.
            key = KeyCode.LEFT;
            lastKey = KeyCode.LEFT;
            keyPressed = false;
            gameView.resetTurns();
            gameView.updateScoreLabel();
            renderFrame();
            return DeathOutcome.REVIVED;
        }

        game.setState(GameState.GAME_OVER);
        renderFrame();
        animation.stop();
        return DeathOutcome.GAME_OVER;
    }

    // Checks whether the active coin overlaps the snake head or body.
    private boolean isCoinOverlappingSnake() {
        if (coin == null) {
            return false;
        }
        Point coinPos = coin.getPos();
        return coinPos.equals(snek.getHead())
                || snek.getBody().contains(coinPos);
    }

    // Maps the current key to a model movement command with shield protection.
    private boolean moveSnake() {
        if (key == KeyCode.LEFT) {
            return snek.move('L', game.getInventory());
        } else if (key == KeyCode.RIGHT) {
            return snek.move('R', game.getInventory());
        } else if (key == KeyCode.UP) {
            return snek.move('U', game.getInventory());
        } else if (key == KeyCode.DOWN) {
            return snek.move('D', game.getInventory());
        }
        return false;
    }

    // Resets temporary powers before applying the collected coin's effect.
    private void powerCoin() {
        game.resetCurrentSpeed();
        snek.ignoreBorders(false);
        coin.applyEffect(game, snek, obstacle);
        animation.setRate(game.getCurrentSpeed());
    }

    // Redraws the board, overlays, and HUD.
    private void renderFrame() {
        gameView.drawGrid(coin, snek, obstacle);
        gameView.gameWon();
        gameView.gameOver(snek);
        gameView.updatePaused();
        gameView.updateScoreLabel();
    }

    // Reports whether the current session is over.
    private boolean isFinished() {
        return game.getState() == GameState.GAME_OVER
                || game.getState() == GameState.WON
                || snek.getDead()
                || game.gameWon();
    }

    /**
     * Routes keyboard press events to movement, shop, pause, reset, fullscreen, and exit actions.
     * Ignores automatic key repeats for stateful and shop shortcuts.
     *
     * @param event key press event from the active game scene
     */
    public void handle(KeyEvent event) {
        KeyCode eventCode = event.getCode();

        // Ignore OS key repeats for stateful and shop shortcuts.
        boolean shortcutKey = eventCode == KeyCode.P
                || eventCode == KeyCode.TAB
                || eventCode == KeyCode.ESCAPE
                || isShopShortcut(eventCode);
        if (shortcutKey && !pressedKeys.add(eventCode)) {
            return;
        }

        if (eventCode.isArrowKey()) {
            handleDirection(eventCode);
        } else if (isShopShortcut(eventCode)) {
            handleShopPurchase(eventCode);
        } else if (eventCode == KeyCode.P) {
            togglePause();
        } else if (eventCode == KeyCode.TAB) {
            reset();
        // Support main and keypad plus/minus keys for fullscreen toggle.
        } else if (eventCode == KeyCode.PLUS
                || eventCode == KeyCode.EQUALS
                || eventCode == KeyCode.ADD) {
            setFullscreen(true);
        } else if (eventCode == KeyCode.MINUS
                || eventCode == KeyCode.SUBTRACT) {
            setFullscreen(false);
        } else if (eventCode == KeyCode.ESCAPE) {
            leaveGame();
        }
    }

    // Checks for shop shortcut keys (1-3 on main row or numpad).
    private boolean isShopShortcut(KeyCode eventCode) {
        return eventCode == KeyCode.DIGIT1
                || eventCode == KeyCode.NUMPAD1
                || eventCode == KeyCode.DIGIT2
                || eventCode == KeyCode.NUMPAD2
                || eventCode == KeyCode.DIGIT3
                || eventCode == KeyCode.NUMPAD3;
    }

    // Buys the selected shop item while the game is actively running.
    private void handleShopPurchase(KeyCode eventCode) {
        if (game.getState() != GameState.RUNNING
                || snek.getDead()
                || game.gameWon()) {
            return;
        }

        // 1 = shield, 2 = magnet, 3 = revive stone.
        boolean purchased;
        if (eventCode == KeyCode.DIGIT1 || eventCode == KeyCode.NUMPAD1) {
            purchased = game.getInventory().buyShield();
        } else if (eventCode == KeyCode.DIGIT2
                || eventCode == KeyCode.NUMPAD2) {
            purchased = game.getInventory().buyMagnet();
        } else {
            purchased = game.getInventory().buyReviveStone();
        }

        // Refresh the board and HUD immediately after a purchase.
        if (purchased) {
            gameView.drawGrid(coin, snek, obstacle);
            gameView.updateScoreLabel();
        }
    }

    /**
     * Clears a released shortcut key so its action can be triggered again.
     *
     * @param event key release event from the active game scene
     */
    public void handleKeyReleased(KeyEvent event) {
        pressedKeys.remove(event.getCode());
    }

    /**
     * Stops the gameplay timeline and clears transient input state when the session ends or its window closes.
     */
    public void stop() {
        animation.stop();
        pressedKeys.clear();
        keyPressed = false;
    }

    // Accepts valid direction input while the game can run.
    private void handleDirection(KeyCode eventCode) {
        if (!canRun() || !valKey(eventCode) || keyPressed) {
            return;
        }

        // Start a READY session on the initial heading without recording a corner turn.
        if (eventCode.equals(key)) {
            if (game.getState() == GameState.READY) {
                game.setState(GameState.RUNNING);
                animation.play();
            }
            return;
        }

        lastKey = key;
        key = eventCode;
        keyPressed = true;
        game.setState(GameState.RUNNING);
        animation.play();
    }

    // Toggles between paused and running states.
    private void togglePause() {
        if (game.getState() == GameState.RUNNING) {
            game.setState(GameState.PAUSED);
            animation.pause();
            gameView.updatePaused();
        } else if (game.getState() == GameState.PAUSED) {
            game.setState(GameState.RUNNING);
            gameView.updatePaused();
            animation.play();
        }
    }

    // Reports whether direction input is currently allowed.
    private boolean canRun() {
        return !snek.getDead()
                && !game.gameWon()
                && (game.getState() == GameState.READY
                || game.getState() == GameState.RUNNING);
    }

    // Rejects direct 180-degree reversals on the same axis.
    private boolean valKey(KeyCode nextKey) {
        return switch (nextKey) {
            case LEFT -> key != KeyCode.RIGHT;
            case RIGHT -> key != KeyCode.LEFT;
            case UP -> key != KeyCode.DOWN;
            case DOWN -> key != KeyCode.UP;
            default -> false;
        };
    }

    // Enters or leaves fullscreen without interrupting the run.
    private void setFullscreen(boolean fullScreen) {
        gameView.scaleToFullscreen(
                fullScreen,
                stage,
                obstacle,
                snek,
                coin
        );
    }

    // Leaves fullscreen first; otherwise stops the game and returns to the menu.
    private void leaveGame() {
        if (stage.isFullScreen()) {
            setFullscreen(false);
            return;
        }

        stop();
        viewManager.getPrimaryStage().show();
        viewManager.getGameStage().close();
    }

    // Starts a clean run in the same window.
    private void reset() {
        animation.jumpTo(Duration.ZERO);
        animation.stop();
        game.resetScore();
        game.resetCurrentSpeed();
        obstacle.reset();

        snek = new Snake(
                game.getWidth(),
                game.getHeight(),
                game.isNoBorder(),
                obstacle
        );
        coin = new Coin(
                game.getWidth(),
                game.getHeight(),
                snek,
                obstacle
        );

        key = KeyCode.LEFT;
        lastKey = KeyCode.LEFT;
        keyPressed = false;
        animation.setRate(game.getCurrentSpeed());
        gameView.resetTurns();
        renderFrame();
    }
}
