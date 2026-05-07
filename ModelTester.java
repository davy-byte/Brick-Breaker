public class ModelTester {
    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        testLeftWallReflection();
        testCeilingReflection();
        testGameOverAfterLosingAllLives();
        testLevelClearWhenAllBricksCleared();
        testScoreIncreasesWhenBrickDestroyed();
        testBombDetonatesAtBothBallPositions();

        System.out.println("----------------------------------------");
        System.out.println("Passed: " + passed);
        System.out.println("Failed: " + failed);
    }

    private static void testLeftWallReflection() {
        GameModel model = new GameModel();
        GameModel.Ball ball = model.getBall();

        model.launchBall();
        ball.x = ball.radius - 1.0;
        ball.y = 300.0;
        ball.dx = -5.0;
        ball.dy = 0.0;

        model.update();

        boolean ok = ball.dx > 0.0 && nearlyEquals(ball.x, ball.radius);
        report("Ball reflects off left wall", ok);
    }

    private static void testCeilingReflection() {
        GameModel model = new GameModel();
        GameModel.Ball ball = model.getBall();

        model.launchBall();
        ball.x = 400.0;
        ball.y = ball.radius - 1.0;
        ball.dx = 0.0;
        ball.dy = -4.0;

        model.update();

        boolean ok = ball.dy > 0.0 && nearlyEquals(ball.y, ball.radius);
        report("Ball reflects off ceiling", ok);
    }

    private static void testGameOverAfterLosingAllLives() {
        GameModel model = new GameModel();
        GameModel.Ball ball = model.getBall();

        for (int i = 0; i < 3; i++) {
            model.launchBall();
            ball.x = 400.0;
            ball.y = GameModel.PANEL_HEIGHT + ball.radius + 2.0;
            ball.dx = 0.0;
            ball.dy = 1.0;
            model.update();
        }

        boolean ok = model.getLives() == 0 && model.getGameState() == GameModel.GameState.GAME_OVER;
        report("Losing all lives triggers GAME_OVER", ok);
    }

    private static void testLevelClearWhenAllBricksCleared() {
        GameModel model = new GameModel();

        for (GameModel.Brick brick : model.getBricks()) {
            brick.active = false;
            brick.hitsRemaining = 0;
        }

        model.launchBall();
        model.update();

        boolean ok = model.getGameState() == GameModel.GameState.LEVEL_CLEAR;
        report("Clearing all bricks triggers LEVEL_CLEAR", ok);
    }

    private static void testScoreIncreasesWhenBrickDestroyed() {
        GameModel model = new GameModel();
        GameModel.Ball ball = model.getBall();

        GameModel.Brick target = null;
        for (GameModel.Brick brick : model.getBricks()) {
            if (brick.active) {
                target = brick;
                break;
            }
        }

        if (target == null) {
            report("Score increases when a brick is destroyed", false);
            return;
        }

        target.hitsRemaining = 1;
        int startScore = model.getScore();

        model.launchBall();
        ball.x = target.x + (target.width / 2.0);
        ball.y = target.y + (target.height / 2.0);
        ball.dx = 0.0;
        ball.dy = 1.0;

        model.update();

        boolean ok = !target.active && model.getScore() > startScore;
        report("Score increases when a brick is destroyed", ok);
    }

    private static void testBombDetonatesAtBothBallPositions() {
        GameModel model = new GameModel();
        GameModel.Ball ball = model.getBall();
        GameModel.Paddle paddle = model.getPaddle();

        model.grantPowerUpForTesting(GameModel.PowerUpType.GHOST_BALL);
        model.launchBall();

        ball.x = paddle.x + (paddle.width / 2.0);
        ball.y = paddle.y - ball.radius;
        ball.dx = 0.0;
        ball.dy = 1.0;
        model.update();

        GameModel.GhostBall ghostBall = model.getGhostBall();
        if (ghostBall == null) {
            report("Bomb detonates at both ball positions", false);
            return;
        }

        GameModel.Brick first = null;
        GameModel.Brick second = null;
        for (GameModel.Brick brick : model.getBricks()) {
            if (!brick.active || brick.indestructible) {
                continue;
            }
            if (first == null) {
                first = brick;
            } else {
                second = brick;
                break;
            }
        }

        if (first == null || second == null) {
            report("Bomb detonates at both ball positions", false);
            return;
        }

        ball.x = first.x + (first.width / 2.0);
        ball.y = first.y + (first.height / 2.0);
        ghostBall.x = second.x + (second.width / 2.0);
        ghostBall.y = second.y + (second.height / 2.0);

        model.grantPowerUpForTesting(GameModel.PowerUpType.BOMB);
        model.detonateBomb();

        boolean ok = !first.active
                && !second.active
                && model.isBombEffectActive()
                && model.hasSecondaryBombEffect();
        report("Bomb detonates at both ball positions", ok);
    }

    private static boolean nearlyEquals(double a, double b) {
        return Math.abs(a - b) < 0.0001;
    }

    private static void report(String testName, boolean success) {
        if (success) {
            passed++;
            System.out.println("PASS: " + testName);
        } else {
            failed++;
            System.out.println("FAIL: " + testName);
        }
    }
}
