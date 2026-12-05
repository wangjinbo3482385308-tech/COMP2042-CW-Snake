package com.comp2042.controller;

import com.comp2042.Main;
import com.comp2042.model.Coin;
import com.comp2042.model.Game;
import com.comp2042.model.LevelMap;
import com.comp2042.model.Obstacle;
import com.comp2042.model.Snake;
import com.comp2042.model.SpeedTier;
import com.comp2042.view.GameView;
import com.comp2042.view.ViewManager;
import javafx.fxml.FXML;
import javafx.scene.Scene;
import javafx.scene.control.RadioButton;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Handles main-menu actions and assembles new gameplay sessions.
 */
public class MainMenuController {
    private static final int X_VALUE = 20;
    private static final int Y_VALUE = 20;
    private static final boolean POWER_UP = true;

    private final ViewManager viewManager;

    // Selectable speed modes (Normal is selected by default).
    @FXML
    private RadioButton slowSpeedButton;
    @FXML
    private RadioButton normalSpeedButton;
    @FXML
    private RadioButton fastSpeedButton;

    // Selectable preset level maps (Classic is selected by default).
    @FXML
    private RadioButton classicLevelButton;
    @FXML
    private RadioButton pillarsLevelButton;
    @FXML
    private RadioButton arenaLevelButton;

    /**
     * Creates a menu controller bound to the application's shared view manager.
     */
    public MainMenuController() {
        viewManager = Main.getViewManager();
    }

    /**
     * Initializes a new game session from the selected speed tier and level map, then displays the game window.
     */
    public void handleStart() {
        viewManager.initGameStage();
        Stage gameStage = viewManager.getGameStage();
        Scene gameScene = launchSnake(gameStage);
        gameStage.setScene(gameScene);
        viewManager.getPrimaryStage().close();
        gameStage.show();
    }

    // Builds the game model, view, and controller for a new session.
    private Scene launchSnake(Stage gameStage) {
        SpeedTier selectedTier = getSelectedSpeedTier();
        LevelMap selectedLevel = getSelectedLevelMap();
        Game game = new Game(
                X_VALUE,
                Y_VALUE,
                selectedTier,
                POWER_UP,
                selectedLevel
        );
        Obstacle obstacle = new Obstacle(
                game.getWidth(),
                game.getHeight()
        );
        // Load preset level obstacles before placing the snake and initial coin.
        obstacle.applyLevelMap(game.getLevelMap());
        Snake snake = new Snake(
                game.getWidth(),
                game.getHeight(),
                game.isNoBorder(),
                obstacle
        );
        Coin coin = new Coin(
                game.getWidth(),
                game.getHeight(),
                snake,
                obstacle
        );

        GameView gameView = new GameView(game);
        GameController controller = new GameController(
                snake,
                coin,
                game,
                gameView,
                obstacle,
                gameStage,
                viewManager
        );

        StackPane gamePane = new StackPane();
        // Size the scene to fit the board, margins, and top HUD bar.
        Scene gameScene = new Scene(
                gamePane,
                game.getWidth() * game.getMultiplier() + 40,
                game.getHeight() * game.getMultiplier()
                        + 40
                        + gameView.getHudReservedHeight()
        );
        // Route key events to the controller and stop the loop when the window closes.
        gameScene.setOnKeyPressed(controller::handle);
        gameScene.setOnKeyReleased(controller::handleKeyReleased);
        gameStage.setOnHidden(e -> controller.stop());
        gameView.makeScene(snake, coin, obstacle);
        gameView.layoutGamePane(gamePane);
        return gameScene;
    }

    // Maps the selected speed button to a speed tier, defaulting to NORMAL.
    private SpeedTier getSelectedSpeedTier() {
        if (slowSpeedButton != null && slowSpeedButton.isSelected()) {
            return SpeedTier.SLOW;
        }
        if (normalSpeedButton != null && normalSpeedButton.isSelected()) {
            return SpeedTier.NORMAL;
        }
        if (fastSpeedButton != null && fastSpeedButton.isSelected()) {
            return SpeedTier.FAST;
        }
        return SpeedTier.NORMAL;
    }

    // Maps the selected map button to a preset level, defaulting to CLASSIC.
    private LevelMap getSelectedLevelMap() {
        if (pillarsLevelButton != null && pillarsLevelButton.isSelected()) {
            return LevelMap.PILLARS;
        }
        if (arenaLevelButton != null && arenaLevelButton.isSelected()) {
            return LevelMap.ARENA;
        }
        if (classicLevelButton != null && classicLevelButton.isSelected()) {
            return LevelMap.CLASSIC;
        }
        return LevelMap.CLASSIC;
    }

    /**
     * Returns the view manager used to coordinate menu and game stages.
     *
     * @return shared {@link ViewManager} instance
     */
    public ViewManager getViewManager() {
        return viewManager;
    }

    /**
     * Returns the default board width in grid cells.
     *
     * @return board width in cells
     */
    public static int getXValue() {
        return X_VALUE;
    }

    /**
     * Returns the default board height in grid cells.
     *
     * @return board height in cells
     */
    public static int getYValue() {
        return Y_VALUE;
    }
}
