import java.awt.CardLayout;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

public class GameController {
    private static final int FPS = 60;
    private static final int LEVEL_CLEAR_DELAY_TICKS = 180;

    private final GameModel model;
    private final GameView view;
    private final Timer timer;
    private MenuView menuView;
    private CardLayout rootLayout;
    private JPanel rootPanel;

    private boolean movingLeft;
    private boolean movingRight;
    private int levelClearTicks;
    private boolean testMenuOpenedFromGameplay;
    private GameModel.GameState testMenuReturnState;

    public GameController(GameModel model, GameView view) {
        if (model == null || view == null) {
            throw new IllegalArgumentException("model and view must be non-null");
        }

        this.model = model;
        this.view = view;
        this.timer = new Timer(1000 / FPS, e -> onTick());

        this.movingLeft = false;
        this.movingRight = false;
        this.levelClearTicks = 0;
        this.testMenuOpenedFromGameplay = false;
        this.testMenuReturnState = GameModel.GameState.START_MENU;

        installInputHandlers();
    }

    public void start() {
        timer.start();
        view.requestFocusInWindow();
    }

    public void setMenuView(MenuView menuView) {
        this.menuView = menuView;
        this.menuView.setFocusable(true);
        this.menuView.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ALT || e.getKeyCode() == KeyEvent.VK_ALT_GRAPH) {
                    handleAltPauseToggle();
                } else if (e.getKeyCode() == KeyEvent.VK_T) {
                    handleTestMenuShortcut();
                }
            }
        });
    }

    public void setRootCardLayout(CardLayout rootLayout, JPanel rootPanel) {
        this.rootLayout = rootLayout;
        this.rootPanel = rootPanel;
    }

    public void switchToGame() {
        if (rootLayout != null && rootPanel != null) {
            rootLayout.show(rootPanel, "game");
        }
        view.requestFocusInWindow();
    }

    public void resumeGame() {
        if (pausedFromWaiting) {
            pausedFromWaiting = false;
            model.unpauseToWaiting();
        } else {
            model.startOrResume();
        }
        switchToGame();
    }

    public void switchToMenu() {
        if (rootLayout != null && rootPanel != null) {
            rootLayout.show(rootPanel, "menu");
        }
        if (menuView != null) {
            menuView.syncToModel();
            menuView.requestFocusInWindow();
        }
    }

    public void selectTestLevel(int level) {
        testMenuOpenedFromGameplay = false;
        testMenuReturnState = GameModel.GameState.START_MENU;
        model.startLevel(level);
        switchToGame();
    }

    public void grantTestPowerUp(GameModel.PowerUpType type) {
        GameModel.GameState state = model.getGameState();

        if (state != GameModel.GameState.PLAYING
                && state != GameModel.GameState.WAITING
                && state != GameModel.GameState.PAUSED) {
            model.startLevel(model.getCurrentLevel());
            state = model.getGameState();
        }

        model.grantPowerUpForTesting(type);

        if (state == GameModel.GameState.PAUSED || testMenuOpenedFromGameplay) {
            model.startOrResume();
        }

        switchToGame();
    }

    public void handleTestMenuBack() {
        GameModel.GameState returnState = testMenuReturnState;
        if (testMenuOpenedFromGameplay || returnState == GameModel.GameState.PAUSED) {
            testMenuOpenedFromGameplay = false;
            testMenuReturnState = GameModel.GameState.START_MENU;
            if (menuView != null) {
                menuView.showScreen("paused");
            }
            return;
        }

        switch (returnState) {
            case INSTRUCTIONS -> {
                model.goToInstructions();
                switchToMenu();
                if (menuView != null) {
                    menuView.showScreen("instructions");
                }
            }
            case GAME_OVER -> {
                model.goToGameOverMenu();
                switchToMenu();
                if (menuView != null) {
                    menuView.showScreen("gameover");
                }
            }
            case WIN -> {
                model.goToWinMenu();
                switchToMenu();
                if (menuView != null) {
                    menuView.showScreen("win");
                }
            }
            case START_MENU, TEST_MENU, WAITING, PLAYING, LEVEL_CLEAR -> {
                model.returnToStartMenu();
                switchToMenu();
                if (menuView != null) {
                    menuView.showScreen("start");
                }
            }
            default -> {
                model.returnToStartMenu();
                switchToMenu();
                if (menuView != null) {
                    menuView.showScreen("start");
                }
            }
        }

        testMenuOpenedFromGameplay = false;
        testMenuReturnState = GameModel.GameState.START_MENU;
    }

    public void openTestMenuFromShortcut() {
        handleTestMenuShortcut();
    }

    private void installInputHandlers() {
        view.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                switch (e.getKeyCode()) {
                    case KeyEvent.VK_LEFT, KeyEvent.VK_A -> movingLeft = true;
                    case KeyEvent.VK_RIGHT, KeyEvent.VK_D -> movingRight = true;
                    case KeyEvent.VK_SPACE -> handleSpaceAction();
                    case KeyEvent.VK_ALT, KeyEvent.VK_ALT_GRAPH -> handleAltPauseToggle();
                    case KeyEvent.VK_T -> handleTestMenuShortcut();
                    default -> {
                    }
                }
            }

            @Override
            public void keyReleased(KeyEvent e) {
                switch (e.getKeyCode()) {
                    case KeyEvent.VK_LEFT, KeyEvent.VK_A -> movingLeft = false;
                    case KeyEvent.VK_RIGHT, KeyEvent.VK_D -> movingRight = false;
                    default -> {
                    }
                }
            }
        });

        view.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                view.requestFocusInWindow();
            }
        });

        view.addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) { model.setCatchAimMousePosition(e.getX(), e.getY()); }
            @Override
            public void mouseDragged(MouseEvent e) { model.setCatchAimMousePosition(e.getX(), e.getY()); }
        });
    }

    private void onTick() {
        GameModel.GameState state = model.getGameState();

        switch (state) {
            case START_MENU:
            case INSTRUCTIONS:
            case TEST_MENU:
                levelClearTicks = 0;
                break;
            case WAITING:
                applyPaddleMovement();
                model.update();
                model.snapBallToPaddle();
                levelClearTicks = 0;
                break;
            case PLAYING:
                applyPaddleMovement();
                model.update();
                GameModel.GameState updatedState = model.getGameState();
                if (updatedState == GameModel.GameState.PAUSED
                        || updatedState == GameModel.GameState.GAME_OVER
                        || updatedState == GameModel.GameState.WIN) {
                    switchToMenu();
                    if (menuView != null) {
                        menuView.syncToModel();
                    }
                }
                levelClearTicks = 0;
                break;
            case LEVEL_CLEAR:
                levelClearTicks++;
                if (levelClearTicks >= LEVEL_CLEAR_DELAY_TICKS) {
                    levelClearTicks = 0;
                    model.nextLevel();
                }
                break;
            case PAUSED:
            case GAME_OVER:
            case WIN:
            default:
                levelClearTicks = 0;
                break;
        }

        view.repaint();
    }

    private void applyPaddleMovement() {
        if (movingLeft && !movingRight) {
            model.movePaddleLeft();
        } else if (movingRight && !movingLeft) {
            model.movePaddleRight();
        }
    }

    private void handleSpaceAction() {
        if (model.getGameState() == GameModel.GameState.PLAYING && model.isCatchAimHolding()) {
            model.releaseCatchAim();
            return;
        }

        if (model.getGameState() == GameModel.GameState.PLAYING && model.hasBomb()) {
            model.detonateBomb();
            return;
        }

        if (model.getGameState() == GameModel.GameState.WAITING) {
            model.launchBall();
        }
    }

    private boolean pausedFromWaiting = false;

    private void handleAltPauseToggle() {
        GameModel.GameState state = model.getGameState();
        switch (state) {
            case PLAYING -> {
                pausedFromWaiting = false;
                model.pause();
                switchToMenu();
                if (menuView != null) menuView.showScreen("paused");
            }
            case WAITING -> {
                pausedFromWaiting = true;
                model.pause();
                switchToMenu();
                if (menuView != null) menuView.showScreen("paused");
            }
            case PAUSED -> resumeGame();
            default -> { }
        }
    }

    private void handleTestMenuShortcut() {
        GameModel.GameState state = model.getGameState();
        if (state == GameModel.GameState.PLAYING
                || state == GameModel.GameState.PAUSED
                || state == GameModel.GameState.WAITING) {
            if (state == GameModel.GameState.PLAYING) {
                model.pause();
            }
            testMenuOpenedFromGameplay = true;
            testMenuReturnState = GameModel.GameState.PAUSED;
        } else {
            testMenuReturnState = state;
            model.goToTestMenu();
            testMenuOpenedFromGameplay = false;
        }
        switchToMenu();
        if (menuView != null) {
            menuView.showScreen("test");
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            GameModel model = new GameModel();
            GameView view = new GameView(model);
            GameController controller = new GameController(model, view);
            MenuView menuView = new MenuView(model);
            menuView.setController(controller);
            controller.setMenuView(menuView);

            CardLayout rootLayout = new CardLayout();
            JPanel rootPanel = new JPanel(rootLayout);
            rootPanel.add(view, "game");
            rootPanel.add(menuView, "menu");
            controller.setRootCardLayout(rootLayout, rootPanel);

            JFrame frame = new JFrame("Brick Breaker");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setContentPane(rootPanel);
            frame.pack();
            frame.setResizable(false);
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);

            rootLayout.show(rootPanel, "menu");

            controller.start();
        });
    }
}
