import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class GameModel {
    public static final int PANEL_WIDTH = 800;
    public static final int PANEL_HEIGHT = 600;
    public static final double BALL_SPEED = 7.0;
    public static final double PADDLE_Y = 540.0;

    private static final double BALL_RADIUS = 8.0;
    private static final double PADDLE_WIDTH = 110.0;
    private static final double PADDLE_HEIGHT = 14.0;
    private static final double MIN_HORIZONTAL_SPEED = 2.0;
    private static final double MAX_BOUNCE_ANGLE_RADIANS = Math.toRadians(60.0);
    private static final int LAUNCHER_HOLD_TICKS = 24;
    private static final int LAUNCHER_RELEASE_GRACE_TICKS = 14;
    private static final int PORTAL_COOLDOWN_TICKS = 10;
    private static final double LAUNCHER_SPEED_BOOST = 3.0;
    private static final double SPEED_TAPER_STEP = 0.08;

    private final Ball ball;
    private final Paddle paddle;
    private final LevelManager levelManager;

    private List<Brick> bricks;
    private int score;
    private int highScore;
    private int lives;
    private int currentLevel;
    private GameState gameState;
    private long levelTick;

    // Power-up system
    private static final double POWERUP_DROP_CHANCE = 0.08;
    private static final double POWERUP_FALL_SPEED  = 4.4;
    private static final double POWERUP_WIDTH  = 28.0;
    private static final double POWERUP_HEIGHT = 18.0;
    private static final double BOMB_RADIUS    = 90.0;
    private static final int BOMB_EFFECT_DURATION_TICKS = 22;
    private static final int SHAKE_DURATION_TICKS = 14;
    private static final double SHAKE_MAX_INTENSITY = 10.0;
    private static final double CATCH_AIM_HOLD_DISTANCE = 90.0;

    private final Random rng = new Random();
    private final List<PowerUp> powerUps = new ArrayList<>();

    // Active effects
    private boolean hasBomb = false;
    private boolean catchAimActive = false;   // paddle catches ball on next hit
    private boolean catchAimHolding = false;  // ball is currently held on paddle
    private boolean waitingAimHolding = false; // ball held during WAITING for aim
    private double  catchAimMouseX = 400.0;   // updated by controller
    private double  catchAimMouseY = 300.0;   // updated by controller
    private GhostBall ghostBall = null;
    private boolean ghostBallPendingSplit = false;
    private int bombEffectTicks = 0;
    private double bombEffectX = 0.0;
    private double bombEffectY = 0.0;
    private double secondaryBombEffectX = 0.0;
    private double secondaryBombEffectY = 0.0;
    private boolean secondaryBombEffectActive = false;
    private boolean bombRespawnPending = false;
    private int shakeTicksRemaining = 0;

    public GameModel() {
        this.ball = new Ball(PANEL_WIDTH / 2.0, PADDLE_Y - 24.0, 0.0, -BALL_SPEED, BALL_RADIUS);
        this.paddle = new Paddle((PANEL_WIDTH - PADDLE_WIDTH) / 2.0, PADDLE_Y, PADDLE_WIDTH, PADDLE_HEIGHT, 8.0);
        this.levelManager = new LevelManager();
        this.score = 0;
        this.highScore = 0;
        this.lives = 3;
        this.currentLevel = 1;
        this.gameState = GameState.START_MENU;
        this.levelTick = 0;
        this.bricks = levelManager.loadLevel(currentLevel);
        resetBallAndPaddle();
    }

    public void tick() {
        updateBombEffect();

        if (gameState == GameState.WAITING) {
            levelTick++;
            updateDynamicBricks();
            return;
        }

        if (gameState != GameState.PLAYING) {
            return;
        }

        levelTick++;
        updateDynamicBricks();

        if (ball.launcherIgnoreTicks > 0) {
            ball.launcherIgnoreTicks--;
        }
        if (ball.portalIgnoreTicks > 0) {
            ball.portalIgnoreTicks--;
        }

        if (ball.captureTicksRemaining > 0) {
            updateCapturedBall();
            return;
        }

        if (catchAimHolding) {
            updateCatchAimHold();
            return;
        }

        moveBall();
        applyLevelMotionEffects();
        taperBallSpeedTowardLevelBase();
        resolveWallCollisions();
        resolvePaddleCollision();
        resolveBrickCollision();
        updateGhostBall();
        resolveLifeLossIfNeeded();
        resolveLevelCompletion();
        updatePowerUps();
    }

    public void update() {
        tick();
    }

    public void movePaddleLeft() {
        paddle.x = Math.max(0.0, paddle.x - paddle.speed);
    }

    public void movePaddleRight() {
        paddle.x = Math.min(PANEL_WIDTH - paddle.width, paddle.x + paddle.speed);
    }

    public void movePaddleToCenterX(double centerX) {
        paddle.x = clamp(centerX - (paddle.width / 2.0), 0.0, PANEL_WIDTH - paddle.width);
    }

    public void snapBallToPaddle() {
        if (bombRespawnPending) {
            return;
        }
        ball.x = paddle.x + (paddle.width / 2.0);
        ball.y = paddle.y - ball.radius - 2.0;
        ball.dx = 0.0;
        ball.dy = -getLaunchSpeedForCurrentLevel();
    }

    public void launchBall() {
        if (gameState == GameState.WAITING) {
            if (waitingAimHolding) {
                releaseCatchAimBall(computeCatchAimReleaseAngleRadians());
                waitingAimHolding = false;
            }
            gameState = GameState.PLAYING;
        }
    }

    public void startOrResume() {
        if (gameState == GameState.PAUSED) {
            gameState = GameState.PLAYING;
        }
    }

    public void unpauseToWaiting() {
        if (gameState == GameState.PAUSED) {
            gameState = GameState.WAITING;
        }
    }

    public void pause() {
        if (gameState == GameState.PLAYING || gameState == GameState.WAITING) {
            gameState = GameState.PAUSED;
        }
    }

    public boolean advanceToNextLevel() {
        if (gameState != GameState.LEVEL_CLEAR || currentLevel >= 3) {
            return false;
        }

        currentLevel++;
        levelTick = 0;
        bricks = levelManager.loadLevel(currentLevel);
        resetBallAndPaddle();
        gameState = GameState.WAITING;
        return true;
    }

    public boolean nextLevel() {
        return advanceToNextLevel();
    }

    public void restartGame() {
        score = 0;
        lives = 3;
        currentLevel = 1;
        levelTick = 0;
        hasBomb = false;
        catchAimActive = false;
        catchAimHolding = false;
        ghostBall = null;
        powerUps.clear();
        bombEffectTicks = 0;
        secondaryBombEffectActive = false;
        bombRespawnPending = false;
        shakeTicksRemaining = 0;
        bricks = levelManager.loadLevel(currentLevel);
        gameState = GameState.WAITING;
        resetBallAndPaddle();
    }

    public void returnToStartScreen() {
        returnToStartMenu();
    }

    public void goToInstructions() {
        gameState = GameState.INSTRUCTIONS;
    }

    public void returnToGame() {
        if (gameState == GameState.INSTRUCTIONS) {
            gameState = GameState.START_MENU;
        }
    }

    public void returnToStartMenu() {
        restartGame();
        gameState = GameState.START_MENU;
    }

    public void startLevel(int level) {
        if (level < 1 || level > 3) {
            throw new IllegalArgumentException("Level must be between 1 and 3: " + level);
        }

        restartGame();
        for (int i = 1; i < level; i++) {
            gameState = GameState.LEVEL_CLEAR;
            nextLevel();
        }
    }

    public void goToTestMenu() {
        gameState = GameState.TEST_MENU;
    }

    public void goToGameOverMenu() {
        gameState = GameState.GAME_OVER;
    }

    public void goToWinMenu() {
        gameState = GameState.WIN;
    }

    public Ball getBall() {
        return ball;
    }

    public Paddle getPaddle() {
        return paddle;
    }

    public List<Brick> getBricks() {
        return bricks;
    }

    public int getScore() {
        return score;
    }

    public int getHighScore() {
        return highScore;
    }

    public int getLives() {
        return lives;
    }

    public int getCurrentLevel() {
        return currentLevel;
    }

    public String getLevelHint() {
        return switch (currentLevel) {
            case 1 -> "LEVEL 1: EARTH / GRASSLAND";
            case 2 -> "LEVEL 2: OCEAN / DEEP SEA";
            case 3 -> "LEVEL 3: VOLCANO / LAVA";
            default -> "LEVEL " + currentLevel;
        };
    }

    public String getLevelMechanicHint() {
        return switch (currentLevel) {
            case 1 -> "SLOW SWEEPER AND RELAUNCH NODE";
            case 2 -> "MOVING LAUNCHER, TRIPLE BARRIERS, LAYERED FORTRESS";
            case 3 -> "CROSSWIND, TWIN LAUNCHERS, SHIFTING WALL";
            default -> "";
        };
    }

    public GameState getGameState() {
        return gameState;
    }

    private void moveBall() {
        ball.x += ball.dx;
        ball.y += ball.dy;
    }

    private void applyLevelMotionEffects() {
        if (currentLevel == 3) {
            ball.x += Math.sin(levelTick / 18.0) * 0.45;
        }
    }

    private void updateDynamicBricks() {
        for (Brick brick : bricks) {
            if (!brick.moving) {
                continue;
            }

            if (ball.captureTicksRemaining > 0 && ball.capturedLauncher == brick) {
                continue;
            }

            brick.motionTicks++;
            double phase = (brick.motionTicks * brick.motionSpeed) + brick.motionOffset;
            brick.x = brick.baseX + (Math.sin(phase) * brick.rangeX);
            brick.y = brick.baseY + (Math.sin(phase) * brick.rangeY);
        }
    }

    private void updateCapturedBall() {
        if (ball.capturedLauncher != null) {
            ball.captureAnchorX = ball.capturedLauncher.x + (ball.capturedLauncher.width / 2.0);
            ball.captureAnchorY = ball.capturedLauncher.y + (ball.capturedLauncher.height / 2.0);
        }
        ball.x = ball.captureAnchorX;
        ball.y = ball.captureAnchorY;
        ball.dx = 0.0;
        ball.dy = 0.0;
        ball.captureTicksRemaining--;
        if (ball.captureTicksRemaining <= 0) {
            relaunchCapturedBall();
        }
    }

    private void relaunchCapturedBall() {
        double baseSpeed = getLaunchSpeedForCurrentLevel();
        double boostedSpeed = baseSpeed + LAUNCHER_SPEED_BOOST;
        double paddleCenterX = paddle.x + (paddle.width / 2.0);
        double aimFactor = clamp((paddleCenterX - ball.captureAnchorX) / 220.0, -0.75, 0.75);
        double newDx = boostedSpeed * aimFactor;

        if (Math.abs(newDx) < 1.5) {
            newDx = newDx < 0.0 ? -1.5 : 1.5;
        }

        double newDy = Math.sqrt(Math.max(0.0, (boostedSpeed * boostedSpeed) - (newDx * newDx)));
        ball.x = ball.captureAnchorX;
        ball.y = ball.captureAnchorY + ball.radius + 14.0;
        ball.dx = newDx;
        ball.dy = newDy;
        ball.captureTicksRemaining = 0;
        ball.launcherIgnoreTicks = LAUNCHER_RELEASE_GRACE_TICKS;
        ball.capturedLauncher = null;
        ball.targetSpeed = baseSpeed;
    }

    private void taperBallSpeedTowardLevelBase() {
        double currentSpeed = Math.hypot(ball.dx, ball.dy);
        double targetSpeed = ball.targetSpeed > 0.0 ? ball.targetSpeed : getLaunchSpeedForCurrentLevel();
        if (currentSpeed <= targetSpeed + 0.01) {
            ball.targetSpeed = targetSpeed;
            return;
        }

        double newSpeed = Math.max(targetSpeed, currentSpeed - SPEED_TAPER_STEP);
        double scale = newSpeed / currentSpeed;
        ball.dx *= scale;
        ball.dy *= scale;
    }

    private void resolveWallCollisions() {
        boolean bounced = false;
        if (ball.x - ball.radius < 0.0) {
            ball.x = ball.radius;
            ball.dx = Math.abs(ball.dx);
            bounced = true;
        } else if (ball.x + ball.radius > PANEL_WIDTH) {
            ball.x = PANEL_WIDTH - ball.radius;
            ball.dx = -Math.abs(ball.dx);
            bounced = true;
        }

        if (ball.y - ball.radius < 0.0) {
            ball.y = ball.radius;
            ball.dy = Math.abs(ball.dy);
            bounced = true;
        }
        if (bounced) SoundPlayer.playBounce();
    }

    private void resolvePaddleCollision() {
        if (ball.dy <= 0.0) {
            return;
        }
        if (!intersectsCircleRect(ball, paddle.x, paddle.y, paddle.width, paddle.height)) {
            return;
        }

        ball.y = paddle.y - ball.radius - 0.01;

        // Catch-aim power-up: hold ball on paddle, aim with mouse
        if (catchAimActive && !catchAimHolding) {
            catchAimHolding = true;
            catchAimActive = false;
            ball.dx = 0.0;
            ball.dy = 0.0;
            return;
        }

        double paddleCenter = paddle.x + (paddle.width / 2.0);
        double relativeHit = (ball.x - paddleCenter) / (paddle.width / 2.0);
        relativeHit = clamp(relativeHit, -1.0, 1.0);

        double bounceAngle = relativeHit * MAX_BOUNCE_ANGLE_RADIANS;
        double launchSpeed = getLaunchSpeedForCurrentLevel();
        double newDx = launchSpeed * Math.sin(bounceAngle);

        if (Math.abs(newDx) < MIN_HORIZONTAL_SPEED) {
            double sign = newDx == 0.0 ? (relativeHit < 0.0 ? -1.0 : 1.0) : Math.signum(newDx);
            newDx = sign * MIN_HORIZONTAL_SPEED;
        }

        double maxVertical = Math.sqrt(Math.max(0.0, (launchSpeed * launchSpeed) - (newDx * newDx)));
        ball.dx = newDx;
        ball.dy = -maxVertical;

        if (ghostBallPendingSplit && ghostBall == null) {
            splitBallOnPaddleBounce(launchSpeed);
        }
        SoundPlayer.playBounce();
    }

    private void resolveBrickCollision() {
        for (Brick brick : bricks) {
            if (!brick.active) {
                continue;
            }

            if (!intersectsCircleRect(ball, brick.x, brick.y, brick.width, brick.height)) {
                continue;
            }

            double ballLeft = ball.x - ball.radius;
            double ballRight = ball.x + ball.radius;
            double ballTop = ball.y - ball.radius;
            double ballBottom = ball.y + ball.radius;

            double brickLeft = brick.x;
            double brickRight = brick.x + brick.width;
            double brickTop = brick.y;
            double brickBottom = brick.y + brick.height;

            double penetrationX = Math.min(ballRight, brickRight) - Math.max(ballLeft, brickLeft);
            double penetrationY = Math.min(ballBottom, brickBottom) - Math.max(ballTop, brickTop);

            // Bottom-face hit: collision is primarily vertical AND ball center is
            // in the lower half of the brick (ruling out top-face hits).
            boolean isBottomFaceHit = penetrationY <= penetrationX
                    && ball.y > brick.y + (brick.height / 2.0);

            if (brick.portal && ball.portalIgnoreTicks == 0) {
                if (teleportThroughPortal(brick)) {
                    break;
                }
            }

            if (brick.launcher && ball.launcherIgnoreTicks == 0
                    && isBottomFaceHit && ball.dy < 0.0) {
                ball.captureAnchorX = brick.x + (brick.width / 2.0);
                ball.captureAnchorY = brick.y + (brick.height / 2.0);
                ball.captureTicksRemaining = LAUNCHER_HOLD_TICKS;
                ball.capturedLauncher = brick;
                ball.targetSpeed = getLaunchSpeedForCurrentLevel();
                break;
            }

            if (penetrationX < penetrationY) {
                if (ball.x < brick.x + (brick.width / 2.0)) {
                    ball.x = brickLeft - ball.radius;
                } else {
                    ball.x = brickRight + ball.radius;
                }
                ball.dx = -ball.dx;
            } else {
                if (ball.y < brick.y + (brick.height / 2.0)) {
                    ball.y = brickTop - ball.radius;
                } else {
                    ball.y = brickBottom + ball.radius;
                }
                ball.dy = -ball.dy;
            }

            if (!brick.indestructible) {
                brick.hitsRemaining = Math.max(0, brick.hitsRemaining - 1);
                if (brick.hitsRemaining == 0) {
                    brick.active = false;
                    score += brick.pointValue;
                    if (score > highScore) {
                        highScore = score;
                    }
                    trySpawnPowerUp(brick);
                    SoundPlayer.playBreak();
                } else {
                    SoundPlayer.playBounce();
                }
            } else {
                SoundPlayer.playBounce();
            }
            break;
        }
    }

    // isLauncherBottomCatch replaced by inline penetration analysis in resolveBrickCollision.

    /**
     * Returns the outward normal of the glowing (local bottom) face of a portal
     * brick in world space, accounting for its rotation.
     * The local bottom face has direction (0,1); after AffineTransform.rotate(rad)
     * it becomes (-sin(rad), cos(rad)).
     */
    private double[] portalFaceNormal(Brick brick) {
        double rad = Math.toRadians(brick.rotationDegrees);
        return new double[]{ -Math.sin(rad), Math.cos(rad) };
    }

    private boolean teleportThroughPortal(Brick sourcePortal) {
        // Only allow entry if the ball is approaching through the glowing face.
        double[] srcNormal = portalFaceNormal(sourcePortal);
        double dotEntry = ball.dx * srcNormal[0] + ball.dy * srcNormal[1];
        if (dotEntry >= 0) {
            // Ball is not moving into the face — treat as a normal bounce instead.
            return false;
        }

        Brick destination = null;
        for (Brick brick : bricks) {
            if (brick == sourcePortal || !brick.active) {
                continue;
            }
            if (brick.portal && brick.portalGroup == sourcePortal.portalGroup) {
                destination = brick;
                break;
            }
        }

        if (destination == null) {
            return false;
        }

        // Exit through the glowing (local bottom) face of the destination brick.
        double[] dstNormal = portalFaceNormal(destination);
        double cx = destination.x + (destination.width / 2.0);
        double cy = destination.y + (destination.height / 2.0);
        // Place ball just outside the destination's glowing face.
        double faceOffsetX = dstNormal[0] * (destination.height / 2.0);
        double faceOffsetY = dstNormal[1] * (destination.height / 2.0);
        ball.x = cx + faceOffsetX + dstNormal[0] * (ball.radius + 1.0);
        ball.y = cy + faceOffsetY + dstNormal[1] * (ball.radius + 1.0);

        double speed = Math.max(getLaunchSpeedForCurrentLevel(), Math.hypot(ball.dx, ball.dy));
        ball.dx = dstNormal[0] * speed;
        ball.dy = dstNormal[1] * speed;
        ball.portalIgnoreTicks = PORTAL_COOLDOWN_TICKS;
        ball.targetSpeed = speed;
        return true;
    }

    private void resolveLifeLossIfNeeded() {
        boolean mainBallLost = ball.y - ball.radius > PANEL_HEIGHT;
        boolean ghostBallLost = ghostBall != null && ghostBall.y - ghostBall.radius > PANEL_HEIGHT;

        if (!mainBallLost && !ghostBallLost) {
            return;
        }

        if (ghostBallLost) {
            ghostBall = null;
        }

        // Keep the life alive while one ball remains by promoting ghost to the main ball.
        if (mainBallLost && ghostBall != null) {
            promoteGhostBallToMainBall();
            return;
        }

        if (!mainBallLost) {
            return;
        }

        lives--;
        if (lives <= 0) {
            gameState = GameState.GAME_OVER;
            return;
        }

        levelTick = 0;
        resetBallAndPaddle();
        gameState = GameState.WAITING;
    }

    private void resolveLevelCompletion() {
        if (gameState != GameState.PLAYING) {
            return;
        }

        for (Brick brick : bricks) {
            if (brick.active && !brick.indestructible) {
                return;
            }
        }

        if (currentLevel >= 3) {
            gameState = GameState.WIN;
        } else {
            gameState = GameState.LEVEL_CLEAR;
        }
    }

    private void resetBallAndPaddle() {
        paddle.x = (PANEL_WIDTH - paddle.width) / 2.0;
        paddle.y = PADDLE_Y;

        ball.x = paddle.x + (paddle.width / 2.0);
        ball.y = paddle.y - ball.radius - 2.0;
        ball.dx = 0.0;
        ball.dy = -getLaunchSpeedForCurrentLevel();
        ball.captureTicksRemaining = 0;
        ball.captureAnchorX = ball.x;
        ball.captureAnchorY = ball.y;
        ball.capturedLauncher = null;
        ball.launcherIgnoreTicks = 0;
        ball.portalIgnoreTicks = 0;
        ball.targetSpeed = getLaunchSpeedForCurrentLevel();
        catchAimActive = false;
        catchAimHolding = false;
        waitingAimHolding = true;
        ghostBall = null;
        ghostBallPendingSplit = false;
        bombEffectTicks = 0;
        secondaryBombEffectActive = false;
        bombRespawnPending = false;
    }

    private void promoteGhostBallToMainBall() {
        if (ghostBall == null) {
            return;
        }
        ball.x = ghostBall.x;
        ball.y = ghostBall.y;
        ball.dx = ghostBall.dx;
        ball.dy = ghostBall.dy;
        ball.targetSpeed = Math.max(getLaunchSpeedForCurrentLevel(), Math.hypot(ball.dx, ball.dy));
        ball.captureTicksRemaining = 0;
        ball.capturedLauncher = null;
        ball.launcherIgnoreTicks = 0;
        ball.portalIgnoreTicks = 0;
        ghostBall = null;
    }

    // ------------------------------------------------------------------ power-ups

    private void trySpawnPowerUp(Brick brick) {
        if (rng.nextDouble() > POWERUP_DROP_CHANCE) return;
        PowerUpType[] types = PowerUpType.values();
        PowerUpType type = types[rng.nextInt(types.length)];
        double cx = brick.x + brick.width / 2.0 - POWERUP_WIDTH / 2.0;
        double cy = brick.y + brick.height / 2.0 - POWERUP_HEIGHT / 2.0;
        powerUps.add(new PowerUp(cx, cy, type));
    }

    private void updatePowerUps() {
        Iterator<PowerUp> it = powerUps.iterator();
        while (it.hasNext()) {
            PowerUp pu = it.next();
            pu.y += POWERUP_FALL_SPEED;

            boolean overlapsPaddleY = pu.y + POWERUP_HEIGHT >= paddle.y
                    && pu.y <= paddle.y + paddle.height;
            boolean overlapsPaddleX = pu.x + POWERUP_WIDTH >= paddle.x
                    && pu.x <= paddle.x + paddle.width;

            if (overlapsPaddleX && overlapsPaddleY) {
                applyPowerUp(pu.type);
                it.remove();
            } else if (pu.y > paddle.y + paddle.height) {
                it.remove();
            }
        }
    }

    private void applyPowerUp(PowerUpType type) {
        switch (type) {
            case BOMB       -> hasBomb = true;
            case EXTRA_LIFE -> lives = Math.min(lives + 1, 9);
            case CATCH_AIM  -> catchAimActive = true;
            case GHOST_BALL -> {
                if (ghostBall == null) {
                    ghostBallPendingSplit = true;
                }
            }
        }
    }

    public void grantPowerUpForTesting(PowerUpType type) {
        if (type == null) {
            throw new IllegalArgumentException("type cannot be null");
        }
        applyPowerUp(type);
    }

    private void updateCatchAimHold() {
        double paddleCenterX = paddle.x + (paddle.width / 2.0);
        double paddleTopY = paddle.y;
        ball.x = paddleCenterX;
        ball.y = paddleTopY - ball.radius - 2.0;
        ball.dx = 0.0;
        ball.dy = 0.0;
    }

    public void releaseCatchAim() {
        if (!catchAimHolding) return;
        releaseCatchAimBall(computeCatchAimReleaseAngleRadians());
    }

    public double getCatchAimReleaseAngleRadians() {
        return computeCatchAimReleaseAngleRadians();
    }

    private double computeCatchAimReleaseAngleRadians() {
        double paddleCenterX = paddle.x + (paddle.width / 2.0);
        double paddleTopY = paddle.y;
        double dx = catchAimMouseX - paddleCenterX;
        double dy = paddleTopY - catchAimMouseY;
        double angleDeg = Math.toDegrees(Math.atan2(dy, dx));
        return Math.toRadians(clamp(angleDeg, 30.0, 150.0));
    }

    private void releaseCatchAimBall(double angle) {
        double speed = getLaunchSpeedForCurrentLevel();
        ball.dx = speed * Math.cos(angle);
        ball.dy = -speed * Math.sin(angle);
        if (Math.abs(ball.dx) < 1.0) ball.dx = ball.dx < 0 ? -1.0 : 1.0;
        catchAimHolding = false;
        ball.targetSpeed = speed;
    }

    public void detonateBomb() {
        if (!hasBomb) return;

        double primaryBlastX = ball.x;
        double primaryBlastY = ball.y;
        boolean hasSecondaryBlast = ghostBall != null;
        double secondaryBlastX = hasSecondaryBlast ? ghostBall.x : 0.0;
        double secondaryBlastY = hasSecondaryBlast ? ghostBall.y : 0.0;

        hasBomb = false;
        bombEffectX = primaryBlastX;
        bombEffectY = primaryBlastY;
        secondaryBombEffectX = secondaryBlastX;
        secondaryBombEffectY = secondaryBlastY;
        secondaryBombEffectActive = hasSecondaryBlast;
        bombEffectTicks = BOMB_EFFECT_DURATION_TICKS;
        bombRespawnPending = true;
        shakeTicksRemaining = SHAKE_DURATION_TICKS;
        catchAimActive = false;
        catchAimHolding = false;
        waitingAimHolding = false;
        ghostBall = null;
        ghostBallPendingSplit = false;
        for (Brick brick : bricks) {
            if (!brick.active || brick.indestructible) continue;
            boolean hitByPrimary = blastHitsBrick(brick, primaryBlastX, primaryBlastY);
            boolean hitBySecondary = hasSecondaryBlast && blastHitsBrick(brick, secondaryBlastX, secondaryBlastY);
            if (hitByPrimary || hitBySecondary) {
                brick.active = false;
                score += brick.pointValue;
                if (score > highScore) highScore = score;
            }
        }
        gameState = GameState.WAITING;
        SoundPlayer.playExplosion();
    }

    private void splitBallOnPaddleBounce(double speed) {
        double baseAngle = Math.atan2(ball.dy, ball.dx);
        double splitOffset = Math.toRadians(10.0);
        double mainAngle = baseAngle + splitOffset;
        double ghostAngle = baseAngle - splitOffset;

        ball.dx = speed * Math.cos(mainAngle);
        ball.dy = speed * Math.sin(mainAngle);
        ghostBall = new GhostBall(
                ball.x,
                ball.y,
                speed * Math.cos(ghostAngle),
                speed * Math.sin(ghostAngle),
                BALL_RADIUS);
        ghostBallPendingSplit = false;
    }

    private void updateBombEffect() {
        if (bombEffectTicks > 0) {
            bombEffectTicks--;
            if (bombEffectTicks == 0 && bombRespawnPending) {
                secondaryBombEffectActive = false;
                respawnBallOnPaddleAfterBomb();
            }
        }
        if (shakeTicksRemaining > 0) shakeTicksRemaining--;
    }

    private boolean blastHitsBrick(Brick brick, double blastX, double blastY) {
        double closestX = Math.max(brick.x, Math.min(blastX, brick.x + brick.width));
        double closestY = Math.max(brick.y, Math.min(blastY, brick.y + brick.height));
        return Math.hypot(closestX - blastX, closestY - blastY) <= BOMB_RADIUS;
    }

    private void respawnBallOnPaddleAfterBomb() {
        ball.captureTicksRemaining = 0;
        ball.capturedLauncher = null;
        ball.launcherIgnoreTicks = 0;
        ball.portalIgnoreTicks = 0;
        ball.targetSpeed = getLaunchSpeedForCurrentLevel();
        paddle.x = (PANEL_WIDTH - paddle.width) / 2.0;
        paddle.y = PADDLE_Y;
        ball.x = paddle.x + (paddle.width / 2.0);
        ball.y = paddle.y - ball.radius - 2.0;
        ball.dx = 0.0;
        ball.dy = -getLaunchSpeedForCurrentLevel();
        waitingAimHolding = true;
        bombRespawnPending = false;
    }

    private void updateGhostBall() {
        if (ghostBall == null) return;
        ghostBall.x += ghostBall.dx;
        ghostBall.y += ghostBall.dy;
        if (ghostBall.x - ghostBall.radius < 0) { ghostBall.x = ghostBall.radius; ghostBall.dx = Math.abs(ghostBall.dx); }
        else if (ghostBall.x + ghostBall.radius > PANEL_WIDTH) { ghostBall.x = PANEL_WIDTH - ghostBall.radius; ghostBall.dx = -Math.abs(ghostBall.dx); }
        if (ghostBall.y - ghostBall.radius < 0) { ghostBall.y = ghostBall.radius; ghostBall.dy = Math.abs(ghostBall.dy); }
        if (ghostBall.dy > 0 && intersectsCircleRect(ghostBall, paddle.x, paddle.y, paddle.width, paddle.height)) {
            ghostBall.y = paddle.y - ghostBall.radius - 0.01;
            ghostBall.dy = -Math.abs(ghostBall.dy);
        }
        for (Brick brick : bricks) {
            if (!brick.active) continue;
            if (!intersectsCircleRect(ghostBall, brick.x, brick.y, brick.width, brick.height)) continue;
            double gL = ghostBall.x - ghostBall.radius, gR = ghostBall.x + ghostBall.radius;
            double gT = ghostBall.y - ghostBall.radius, gB = ghostBall.y + ghostBall.radius;
            double penX = Math.min(gR, brick.x + brick.width) - Math.max(gL, brick.x);
            double penY = Math.min(gB, brick.y + brick.height) - Math.max(gT, brick.y);
            if (penX < penY) ghostBall.dx = -ghostBall.dx; else ghostBall.dy = -ghostBall.dy;
            if (!brick.indestructible) {
                brick.hitsRemaining = Math.max(0, brick.hitsRemaining - 1);
                if (brick.hitsRemaining == 0) { brick.active = false; score += brick.pointValue; if (score > highScore) highScore = score; }
            }
            break;
        }
        // Life-loss handling for both balls is centralized in resolveLifeLossIfNeeded().
    }

    public List<PowerUp>  getPowerUps()         { return powerUps; }
    public boolean        hasBomb()              { return hasBomb; }
    public boolean        isBallVisible()        { return !bombRespawnPending; }
    public boolean        isCatchAimActive()     { return catchAimActive; }
    public boolean        isCatchAimHolding()    { return catchAimHolding; }
    public boolean        isWaitingAim()          { return waitingAimHolding; }
    public GhostBall      getGhostBall()         { return ghostBall; }
    public double         getCatchAimLineLength() { return CATCH_AIM_HOLD_DISTANCE; }
    public boolean        isBombEffectActive()   { return bombEffectTicks > 0; }
    public double         getBombEffectX()       { return bombEffectX; }
    public double         getBombEffectY()       { return bombEffectY; }
    public boolean        hasSecondaryBombEffect() { return secondaryBombEffectActive; }
    public double         getSecondaryBombEffectX() { return secondaryBombEffectX; }
    public double         getSecondaryBombEffectY() { return secondaryBombEffectY; }
    public double         getBombEffectRadius()  { return BOMB_RADIUS; }
    public double         getShakeIntensity()    { return shakeTicksRemaining > 0 ? (shakeTicksRemaining / (double) SHAKE_DURATION_TICKS) * SHAKE_MAX_INTENSITY : 0.0; }
    public double         getBombEffectProgress() {
        if (bombEffectTicks <= 0) {
            return 1.0;
        }
        return 1.0 - (bombEffectTicks / (double) BOMB_EFFECT_DURATION_TICKS);
    }
    public void           setCatchAimMousePosition(double x, double y) {
        catchAimMouseX = x;
        catchAimMouseY = y;
    }

    private double getLaunchSpeedForCurrentLevel() {
        return switch (currentLevel) {
            case 1 -> BALL_SPEED;
            case 2 -> BALL_SPEED + 1.1;
            case 3 -> BALL_SPEED + 2.2;
            default -> BALL_SPEED;
        };
    }

    private static boolean intersectsCircleRect(Ball b, double rx, double ry, double rw, double rh) {
        double closestX = clamp(b.x, rx, rx + rw);
        double closestY = clamp(b.y, ry, ry + rh);
        double dx = b.x - closestX;
        double dy = b.y - closestY;
        return (dx * dx) + (dy * dy) <= b.radius * b.radius;
    }

    private static boolean intersectsCircleRect(GhostBall b, double rx, double ry, double rw, double rh) {
        double closestX = clamp(b.x, rx, rx + rw);
        double closestY = clamp(b.y, ry, ry + rh);
        double dx = b.x - closestX;
        double dy = b.y - closestY;
        return (dx * dx) + (dy * dy) <= b.radius * b.radius;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public enum GameState {
        START_MENU,
        INSTRUCTIONS,
        TEST_MENU,
        WAITING,
        PLAYING,
        PAUSED,
        LEVEL_CLEAR,
        GAME_OVER,
        WIN
    }

    public static class Ball {
        public double x;
        public double y;
        public double dx;
        public double dy;
        public int captureTicksRemaining;
        public double captureAnchorX;
        public double captureAnchorY;
        public Brick capturedLauncher;
        public int launcherIgnoreTicks;
        public int portalIgnoreTicks;
        public double targetSpeed;
        public final double radius;

        public Ball(double x, double y, double dx, double dy, double radius) {
            this.x = x;
            this.y = y;
            this.dx = dx;
            this.dy = dy;
            this.captureTicksRemaining = 0;
            this.captureAnchorX = x;
            this.captureAnchorY = y;
            this.capturedLauncher = null;
            this.launcherIgnoreTicks = 0;
            this.portalIgnoreTicks = 0;
            this.targetSpeed = BALL_SPEED;
            this.radius = radius;
        }
    }

    public static class Paddle {
        public double x;
        public double y;
        public final double width;
        public final double height;
        public final double speed;

        public Paddle(double x, double y, double width, double height, double speed) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.speed = speed;
        }
    }

    public static class Brick {
        public double x;
        public double y;
        public final double width;
        public final double height;
        public final int hitsRequired;
        public int hitsRemaining;
        public final int pointValue;
        public final boolean indestructible;
        public boolean launcher;
        public boolean portal;
        public int portalGroup;
        public boolean moving;
        public double baseX;
        public double baseY;
        public double rangeX;
        public double rangeY;
        public double motionSpeed;
        public double motionOffset;
        public long motionTicks;
        public double rotationDegrees;
        public boolean active;

        public Brick(double x, double y, double width, double height, int hitsRequired, int pointValue) {
            this(x, y, width, height, hitsRequired, pointValue, false);
        }

        public Brick(double x, double y, double width, double height, int hitsRequired, int pointValue, boolean indestructible) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.hitsRequired = hitsRequired;
            this.indestructible = indestructible;
            this.hitsRemaining = indestructible ? -1 : hitsRequired;
            this.pointValue = indestructible ? 0 : pointValue;
            this.launcher = false;
            this.portal = false;
            this.portalGroup = 0;
            this.moving = false;
            this.baseX = x;
            this.baseY = y;
            this.rangeX = 0.0;
            this.rangeY = 0.0;
            this.motionSpeed = 0.0;
            this.motionOffset = 0.0;
            this.motionTicks = 0;
            this.rotationDegrees = 0.0;
            this.active = true;
        }
    }

    public enum PowerUpType { BOMB, EXTRA_LIFE, CATCH_AIM, GHOST_BALL }

    public static class PowerUp {
        public double x;
        public double y;
        public final PowerUpType type;
        public PowerUp(double x, double y, PowerUpType type) {
            this.x = x; this.y = y; this.type = type;
        }
    }

    public static class GhostBall {
        public double x, y, dx, dy;
        public final double radius;
        public GhostBall(double x, double y, double dx, double dy, double radius) {
            this.x = x; this.y = y; this.dx = dx; this.dy = dy; this.radius = radius;
        }
    }

    public class LevelManager {
        public List<Brick> loadLevel(int level) {
            List<Brick> layout = new ArrayList<>();
            switch (level) {
                case 1 -> buildOpenField(layout);
                case 2 -> buildFortress(layout);
                case 3 -> buildGauntlet(layout);
                default -> throw new IllegalArgumentException("Level must be between 1 and 3: " + level);
            }
            return layout;
        }

        private void buildOpenField(List<Brick> layout) {
            double brickWidth = 72.0;
            double brickHeight = 22.0;
            double gapX = 10.0;
            double gapY = 10.0;
            int cols = 9;
            int rows = 7;
            double totalWidth = cols * brickWidth + (cols - 1) * gapX;
            double startX = (PANEL_WIDTH - totalWidth) / 2.0;
            double startY = 92.0;

            for (int row = 0; row < rows; row++) {
                for (int col = 0; col < cols; col++) {
                    boolean outerCol  = (col == 0 || col == cols - 1);
                    boolean innerCol  = (col == 1 || col == cols - 2);
                    boolean topBottom = (row == 0 || row == rows - 1);
                    boolean inCenter  = (row == 2 && col == 4)
                                     || (row == 3 && col >= 3 && col <= 5)
                                     || (row == 4 && col == 4);

                    boolean draw = false;
                    if (topBottom) draw = true;
                    if (outerCol && row % 2 == 0) draw = true;  // alternating outer columns
                    if (innerCol) draw = true;                  // solid inner columns
                    if (inCenter) draw = true;
                    if (!draw) continue;

                    double x = startX + col * (brickWidth + gapX);
                    double y = startY + row * (brickHeight + gapY);

                    int hits   = inCenter ? 3 : 2;
                    int points = inCenter ? 300 : 200;
                    layout.add(new Brick(x, y, brickWidth, brickHeight, hits, points));
                }
            }

            // Alternating yellow bricks above and below the main perimeter
            double aboveY = startY - (brickHeight + gapY);
            double belowY = startY + rows * (brickHeight + gapY);
            for (int col = 0; col < cols; col += 2) {
                double x = startX + col * (brickWidth + gapX);
                layout.add(new Brick(x, aboveY, brickWidth, brickHeight, 2, 200));
                layout.add(new Brick(x, belowY, brickWidth, brickHeight, 2, 200));
            }
        }

        private void buildFortress(List<Brick> layout) {
            int rows = 6;
            int cols = 9;
            double brickWidth = 68.0;
            double brickHeight = 22.0;
            double gap = 8.0;
            double startX = 44.0;
            double startY = 50.0;

            for (int row = 0; row < rows; row++) {
                for (int col = 0; col < cols; col++) {
                    double x = startX + col * (brickWidth + gap);
                    double y = startY + row * (brickHeight + gap);

                    int diag = (row + col) % 3;
                    int hits;
                    int points;
                    switch (diag) {
                        case 0 -> {
                            hits = 1;
                            points = 100;
                        }
                        case 1 -> {
                            hits = 2;
                            points = 200;
                        }
                        default -> {
                            hits = 3;
                            points = 300;
                        }
                    }

                    layout.add(new Brick(x, y, brickWidth, brickHeight, hits, points));
                }
            }

            layout.add(new Brick(233.0, 320.0, 68.0, 22.0, -1, 0, true));
            layout.add(new Brick(499.0, 320.0, 68.0, 22.0, -1, 0, true));

            Brick movingLauncher = createLauncher(366.0, 230.0, 68.0, 22.0);
            movingLauncher.moving = true;
            movingLauncher.baseX = 366.0;
            movingLauncher.baseY = 230.0;
            movingLauncher.rangeX = 340.0;
            movingLauncher.rangeY = 0.0;
            movingLauncher.motionSpeed = 0.026;
            movingLauncher.motionOffset = 0.0;
            layout.add(movingLauncher);
        }

        private void buildGauntlet(List<Brick> layout) {
            double brickWidth = 64.0;
            double brickHeight = 20.0;
            double gap = 6.0;
            double topY = 150.0;
            int[] hitsByRow = {3, 3, 2, 2, 1, 1};

            for (int row = 0; row < 6; row++) {
                int bricksInRow = 4 + row;
                double totalRowWidth = (bricksInRow * brickWidth) + ((bricksInRow - 1) * gap);
                double startX = (PANEL_WIDTH - totalRowWidth) / 2.0;
                double y = topY + (row * (brickHeight + gap));

                for (int col = 0; col < bricksInRow; col++) {
                    double x = startX + col * (brickWidth + gap);
                    int hits = hitsByRow[row];
                    int points = hits * 100;
                    layout.add(new Brick(x, y, brickWidth, brickHeight, hits, points));
                }
            }

            Brick leftAngled = new Brick(140.0, 78.0, 64.0, 20.0, -1, 0, true);
            leftAngled.rotationDegrees = 45.0;
            leftAngled.portal = true;
            leftAngled.portalGroup = 3;
            layout.add(leftAngled);

            Brick rightAngled = new Brick(596.0, 78.0, 64.0, 20.0, -1, 0, true);
            rightAngled.rotationDegrees = -45.0;
            rightAngled.portal = true;
            rightAngled.portalGroup = 3;
            layout.add(rightAngled);

            layout.add(createMovingWall(368.0, 320.0, 64.0, 20.0, 340.0, 0.0, 0.022, Math.PI / 3.0));
        }

        private Brick createLauncher(double x, double y, double width, double height) {
            Brick brick = new Brick(x, y, width, height, -1, 0, true);
            brick.launcher = true;
            return brick;
        }

        private Brick createMovingWall(
                double x,
                double y,
                double width,
                double height,
                double rangeX,
                double rangeY,
                double motionSpeed,
                double motionOffset) {
            Brick brick = new Brick(x, y, width, height, -1, 0, true);
            brick.moving = true;
            brick.baseX = x;
            brick.baseY = y;
            brick.rangeX = rangeX;
            brick.rangeY = rangeY;
            brick.motionSpeed = motionSpeed;
            brick.motionOffset = motionOffset;
            return brick;
        }
    }
}
