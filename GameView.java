import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import javax.swing.JPanel;

public class GameView extends JPanel {
    private static final Color BG_COLOR = Color.BLACK;

    private static final Color BRICK_ONE_HIT = new Color(65, 185, 255);
    private static final Color BRICK_TWO_HIT = new Color(255, 165, 30);
    private static final Color BRICK_THREE_HIT = new Color(235, 55, 55);

    private static final Color HUD_TEXT_COLOR = Color.WHITE;
    private static final Color OVERLAY_COLOR = new Color(0, 0, 0, 150);
    private static final Color OVERLAY_TEXT_COLOR = Color.WHITE;

    private static final Font HUD_FONT           = new Font("Segoe UI Semibold", Font.PLAIN, 20);
    private static final Font OVERLAY_TITLE_FONT  = new Font("Segoe UI Semibold", Font.PLAIN, 36);
    private static final Font OVERLAY_SUBTITLE_FONT = new Font("Segoe UI Semibold", Font.PLAIN, 20);

    private final GameModel model;

    public GameView(GameModel model) {
        if (model == null) {
            throw new IllegalArgumentException("model cannot be null");
        }
        this.model = model;
        setPreferredSize(new Dimension(GameModel.PANEL_WIDTH, GameModel.PANEL_HEIGHT));
        setBackground(BG_COLOR);
        setDoubleBuffered(true);
        setFocusable(true);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);

        Graphics2D g2 = (Graphics2D) graphics.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            // Screen shake
            double shakeIntensity = model.getShakeIntensity();
            if (shakeIntensity > 0.5) {
                double dx = (Math.random() - 0.5) * 2.0 * shakeIntensity;
                double dy = (Math.random() - 0.5) * 2.0 * shakeIntensity;
                g2.translate(dx, dy);
            }

            drawLevelBackdrop(g2);

            drawCatchAimLine(g2);
            drawBall(g2);
            drawPaddle(g2);
            drawBricks(g2);
            drawBombEffect(g2);
            drawHud(g2);
            drawStateOverlay(g2);
            drawGhostBall(g2);
            drawPowerUps(g2);
        } finally {
            g2.dispose();
        }
    }

    private void drawBall(Graphics2D g2) {
        if (!model.isBallVisible()) {
            return;
        }
        GameModel.Ball ball = model.getBall();
        drawStandardBall(g2, ball.x, ball.y, ball.radius);
    }

    private void drawStandardBall(Graphics2D g2, double cx, double cy, double radius) {
        int diameter = (int) Math.round(radius * 2.0);
        int x = (int) Math.round(cx - radius);
        int y = (int) Math.round(cy - radius);
        int r = diameter / 2;

        // Base metallic sphere — bright white chrome with only subtle shading.
        java.awt.RadialGradientPaint metalBase = new java.awt.RadialGradientPaint(
                new java.awt.geom.Point2D.Float(x + r * 0.55f, y + r * 0.45f),
                diameter * 0.72f,
                new float[]{ 0.0f, 0.40f, 0.75f, 1.0f },
                new Color[]{
                    new Color(255, 255, 255),      // pure white specular centre
                    new Color(235, 240, 248),       // near-white bright silver
                    new Color(175, 188, 205),       // cool light grey
                    new Color(110, 120, 138)        // soft blue-grey edge (not dark)
                });
        g2.setPaint(metalBase);
        g2.fillOval(x, y, diameter, diameter);

        // Very subtle rim shading — keeps the sphere feeling round without going dark.
        java.awt.RadialGradientPaint rim = new java.awt.RadialGradientPaint(
                new java.awt.geom.Point2D.Float(x + r, y + r),
                r,
                new float[]{ 0.65f, 1.0f },
                new Color[]{
                    new Color(0, 0, 0, 0),
                    new Color(0, 10, 30, 70)
                });
        g2.setPaint(rim);
        g2.fillOval(x, y, diameter, diameter);

        // Sharp specular catch-light — top-left.
        java.awt.RadialGradientPaint specular = new java.awt.RadialGradientPaint(
                new java.awt.geom.Point2D.Float(x + r * 0.36f, y + r * 0.28f),
                r * 0.36f,
                new float[]{ 0.0f, 1.0f },
                new Color[]{
                    new Color(255, 255, 255, 255),
                    new Color(255, 255, 255, 0)
                });
        g2.setPaint(specular);
        g2.fillOval(x, y, diameter, diameter);

        g2.setPaint(null);
    }

    private void drawPaddle(Graphics2D g2) {
        GameModel.Paddle paddle = model.getPaddle();
        int x = (int) Math.round(paddle.x);
        int y = (int) Math.round(paddle.y);
        int width = (int) Math.round(paddle.width);
        int height = (int) Math.round(paddle.height);

        // Gradient fill
        GradientPaint paddleGradient = new GradientPaint(
                x, y, new Color(200, 200, 210),
                x, y + height, new Color(100, 100, 115));
        g2.setPaint(paddleGradient);
        g2.fillRoundRect(x, y, width, height, 10, 10);

        // Highlight
        g2.setPaint(null);
        g2.setColor(new Color(255, 255, 255, 100));
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawLine(x + 4, y + 2, x + width - 5, y + 2);
        g2.setStroke(new BasicStroke(1.0f));

        // Border
        g2.setColor(new Color(60, 60, 75));
        g2.setStroke(new BasicStroke(1.2f));
        g2.drawRoundRect(x, y, width - 1, height - 1, 10, 10);
        g2.setStroke(new BasicStroke(1.0f));

        // Corner rivets
        drawRivet(g2, x + 6, y + 5);
        drawRivet(g2, x + width - 7, y + 5);
        drawRivet(g2, x + 6, y + height - 6);
        drawRivet(g2, x + width - 7, y + height - 6);
    }

    private void drawBricks(Graphics2D g2) {
        for (GameModel.Brick brick : model.getBricks()) {
            if (!brick.active) {
                continue;
            }

            int x = (int) Math.round(brick.x);
            int y = (int) Math.round(brick.y);
            int width = (int) Math.round(brick.width);
            int height = (int) Math.round(brick.height);

            if (brick.portal) {
                if (Math.abs(brick.rotationDegrees) > 0.01) {
                    drawRotatedLinkedPortalBrick(g2, x, y, width, height, brick.rotationDegrees);
                } else {
                    drawLinkedPortalBrick(g2, x, y, width, height);
                }
                continue;
            }

            if (brick.launcher) {
                drawPortalBrick(g2, x, y, width, height);
                continue;
            }

            if (brick.indestructible) {
                if (Math.abs(brick.rotationDegrees) > 0.01) {
                    drawRotatedReinforcedBrick(g2, x, y, width, height, brick.rotationDegrees);
                } else {
                    drawReinforcedBrick(g2, x, y, width, height);
                }
                continue;
            }

            Color baseColor = getBrickThemeColor(brick.hitsRemaining);

            drawBrick(g2, x, y, width, height, baseColor);
        }
    }

    private void drawLevelBackdrop(Graphics2D g2) {
        int width = getWidth();
        int height = getHeight();
        int level = model.getCurrentLevel();

        switch (level) {
            case 1 -> drawEarthBackdrop(g2, width, height);
            case 2 -> drawOceanBackdrop(g2, width, height);
            case 3 -> drawVolcanoBackdrop(g2, width, height);
            default -> {
                GradientPaint fallback = new GradientPaint(
                        0, 0, new Color(22, 24, 30),
                        0, height, new Color(6, 8, 14));
                g2.setPaint(fallback);
                g2.fillRect(0, 0, width, height);
            }
        }
    }

    private void drawEarthBackdrop(Graphics2D g2, int width, int height) {
        // --- Sky gradient: warm sunset tones ---
        GradientPaint sky = new GradientPaint(
            0, 0,      new Color(58, 108, 188),
            0, height, new Color(255, 174, 116));
        g2.setPaint(sky);
        g2.fillRect(0, 0, width, height);
        g2.setPaint(null);

        int farHillBase = height - 132;
        int nearHillBase = height - 78;

        // --- Sun rays radiating behind the disc ---
        int sunCX  = width / 2;
        int sunRadius = 120;
        int sunCY  = farHillBase - 54;
        {
            java.awt.Composite prevComp = g2.getComposite();
            int rayLen = (int) Math.sqrt(width * (double) width + height * (double) height) + 40;
            for (int ri = 0; ri < 14; ri++) {
                double angle = (ri / 14.0) * Math.PI * 2.0 + 0.18;
                double half  = Math.PI / 28.0;  // thin wedge half-angle
                int[] rx = {
                    sunCX,
                    sunCX + (int) (Math.cos(angle - half) * rayLen),
                    sunCX + (int) (Math.cos(angle + half) * rayLen)
                };
                int[] ry = {
                    sunCY,
                    sunCY + (int) (Math.sin(angle - half) * rayLen),
                    sunCY + (int) (Math.sin(angle + half) * rayLen)
                };
                float alpha = (ri % 2 == 0) ? 0.10f : 0.06f;
                g2.setComposite(java.awt.AlphaComposite.getInstance(
                    java.awt.AlphaComposite.SRC_OVER, alpha));
                g2.setColor(new Color(255, 235, 140));
                g2.fillPolygon(rx, ry, 3);
            }
            g2.setComposite(prevComp);
        }

        // --- Sun: centered and peeking over the far hills ---
        float[] sunFractions = {0f, 0.35f, 0.65f, 1f};
        Color[] sunColors = {
            new Color(255, 252, 204, 245),
            new Color(255, 236, 136, 198),
            new Color(255, 212, 74,  104),
            new Color(255, 212, 74,   0)
        };
        java.awt.RadialGradientPaint sunGlow = new java.awt.RadialGradientPaint(
            sunCX, sunCY, sunRadius, sunFractions, sunColors);
        g2.setPaint(sunGlow);
        g2.fillOval(sunCX - sunRadius, sunCY - sunRadius, sunRadius * 2, sunRadius * 2);
        g2.setColor(new Color(255, 246, 170, 184));
        g2.fillOval(sunCX - 40, sunCY - 40, 80, 80);
        g2.setPaint(null);

        // --- Horizon glow band (warm atmospheric haze above far hills) ---
        GradientPaint horizonGlow = new GradientPaint(
            0, farHillBase - 110, new Color(255, 200, 80,   0),
            0, farHillBase -  18, new Color(255, 170, 50, 110));
        g2.setPaint(horizonGlow);
        g2.fillRect(0, farHillBase - 110, width, 110);
        g2.setPaint(null);

        // --- Silhouette birds scattered in the open sky ---
        g2.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int bi = 0; bi < 9; bi++) {
            int bx = (int) (noise01(bi * 8.31 + 20.0) * (width - 60)) + 30;
            int by = (int) (noise01(bi * 6.73 + 21.0) * (farHillBase - 80 - 40)) + 30;
            // size varies — smaller birds read as more distant
            int sz = 4 + (int) (noise01(bi * 11.17 + 22.0) * 6);
            int alpha = 160 + (int) (noise01(bi * 14.59 + 23.0) * 70);
            g2.setColor(new Color(30, 22, 46, alpha));
            // Two arcs forming a V / wing silhouette
            g2.drawArc(bx - sz,      by - sz / 2, sz,     sz / 2 + 2, 10, 160);
            g2.drawArc(bx,           by - sz / 2, sz,     sz / 2 + 2, 10, 160);
        }

        // --- Distant hill layer (rolling curvy far hills) ---
        int[] farX = new int[width + 2];
        int[] farY = new int[width + 2];
        for (int x = 0; x <= width; x++) {
            double t = x / (double) width;
            double h2 = Math.sin(t * Math.PI * 0.8  + 0.30) * 62.0
                      + Math.sin(t * Math.PI * 1.75 + 1.10) * 34.0
                      + Math.sin(t * Math.PI * 3.60 + 0.65) * 14.0
                      + Math.sin(t * Math.PI * 6.20 + 2.10) * 5.0;
            farX[x] = x;
            farY[x] = (int) Math.round(farHillBase - h2);
        }
        farX[width]     = width;  farY[width]     = height;
        farX[width + 1] = 0;      farY[width + 1] = height;
        GradientPaint farHill = new GradientPaint(
            0, farHillBase - 56, new Color(148, 188, 128),
            0, height,           new Color(100, 140, 80));
        g2.setPaint(farHill);
        g2.fillPolygon(farX, farY, width + 2);
        g2.setPaint(null);

        // Shadow strip along far hill crest
        GradientPaint farShadow = new GradientPaint(
            0, farHillBase - 56, new Color(30, 80, 20, 80),
            0, farHillBase,      new Color(30, 80, 20, 0));
        g2.setPaint(farShadow);
        g2.fillPolygon(farX, farY, width + 2);
        g2.setPaint(null);

        // Grass blades along far hill crest
        g2.setStroke(new BasicStroke(1.0f));
        for (int gi = 0; gi < 110; gi++) {
            double gt = noise01(gi * 5.17 + 9.0);
            int gx = (int) (gt * width);
            double tt = gx / (double) width;
            int baseY = (int) Math.round(farHillBase
                - (Math.sin(tt * Math.PI * 0.8  + 0.30) * 62.0
                 + Math.sin(tt * Math.PI * 1.75 + 1.10) * 34.0
                 + Math.sin(tt * Math.PI * 3.60 + 0.65) * 14.0
                 + Math.sin(tt * Math.PI * 6.20 + 2.10) * 5.0));
            int bladeH = 4 + (int) (noise01(gi * 13.41 + 10.0) * 6);
            int lean   = (int) (noise01(gi * 19.67 + 11.0) * 6) - 3;
            int alpha  = 90 + (int) (noise01(gi * 31.09 + 12.0) * 70);
            int green  = 155 + (int) (noise01(gi * 37.53 + 13.0) * 40);
            g2.setColor(new Color(45, green, 35, alpha));
            g2.drawLine(gx, baseY, gx + lean, baseY - bladeH);
        }

        // --- Near hill layer (rich green, main ground) ---
        int[] nearX = new int[width + 2];
        int[] nearY = new int[width + 2];
        for (int x = 0; x <= width; x++) {
            double t = x / (double) width;
            double h3 = Math.sin(t * Math.PI * 3.4 + 2.8) * 30.0
                      + Math.sin(t * Math.PI * 1.6 + 0.7) * 18.0
                      + Math.exp(-Math.pow((t - 0.5) / 0.20, 2.0)) * 28.0;
            nearX[x] = x;
            nearY[x] = (int) Math.round(nearHillBase - h3);
        }
        nearX[width]     = width;  nearY[width]     = height;
        nearX[width + 1] = 0;      nearY[width + 1] = height;
        GradientPaint nearHill = new GradientPaint(
            0, nearHillBase - 36, new Color(72, 148, 56),
            0, height,            new Color(40, 96, 30));
        g2.setPaint(nearHill);
        g2.fillPolygon(nearX, nearY, width + 2);
        g2.setPaint(null);

        // Darker shadow strip along near hill crest
        GradientPaint hillShadow = new GradientPaint(
            0, nearHillBase - 36, new Color(30, 80, 20, 100),
            0, nearHillBase,      new Color(30, 80, 20, 0));
        g2.setPaint(hillShadow);
        g2.fillPolygon(nearX, nearY, width + 2);
        g2.setPaint(null);

        // --- Grass blades in the valley between the hills ---
        // Placed on the far-hill surface in the band visible above the near hill
        g2.setStroke(new BasicStroke(1.0f));
        for (int gi = 0; gi < 90; gi++) {
            double gt = noise01(gi * 6.53 + 50.0);
            int gx = (int) (gt * width);
            double tt = gx / (double) width;
            // Far hill surface Y at this x
            int valleyY = (int) Math.round(farHillBase
                - (Math.sin(tt * Math.PI * 0.8  + 0.30) * 62.0
                 + Math.sin(tt * Math.PI * 1.75 + 1.10) * 34.0
                 + Math.sin(tt * Math.PI * 3.60 + 0.65) * 14.0
                 + Math.sin(tt * Math.PI * 6.20 + 2.10) * 5.0));
            // Only draw in the band between the two hill crests
            int nearSurface = (int) Math.round(nearHillBase
                - (Math.sin(tt * Math.PI * 3.4 + 2.8) * 30.0
                 + Math.sin(tt * Math.PI * 1.6 + 0.7) * 18.0
                 + Math.exp(-Math.pow((tt - 0.5) / 0.20, 2.0)) * 28.0));
            if (valleyY >= nearSurface - 4) continue; // hidden under near hill
            int bladeH = 4 + (int) (noise01(gi * 9.71 + 51.0) * 5);
            int lean   = (int) (noise01(gi * 15.33 + 52.0) * 5) - 2;
            int alpha  = 80 + (int) (noise01(gi * 21.87 + 53.0) * 60);
            int green  = 150 + (int) (noise01(gi * 27.43 + 54.0) * 35);
            g2.setColor(new Color(45, green, 35, alpha));
            g2.drawLine(gx, valleyY, gx + lean, valleyY - bladeH);
        }

        // --- Grass blade texture along near hill crest ---
        g2.setStroke(new BasicStroke(1.0f));
        for (int gi = 0; gi < 140; gi++) {
            double gt = noise01(gi * 7.31 + 1.0);
            int gx = (int) (gt * width);
            // Find the hill Y at this x
            double tt = gx / (double) width;
            int baseHillY = (int) Math.round(nearHillBase
                - (Math.sin(tt * Math.PI * 3.4 + 2.8) * 30.0
                 + Math.sin(tt * Math.PI * 1.6 + 0.7) * 18.0
                 + Math.exp(-Math.pow((tt - 0.5) / 0.20, 2.0)) * 28.0));
            int bladeH = 5 + (int) (noise01(gi * 11.57 + 2.0) * 7);
            int lean   = (int) (noise01(gi * 17.83 + 3.0) * 6) - 3;
            int alpha  = 120 + (int) (noise01(gi * 23.41 + 4.0) * 80);
            int green  = 160 + (int) (noise01(gi * 29.19 + 5.0) * 40);
            g2.setColor(new Color(50, green, 40, alpha));
            g2.drawLine(gx, baseHillY, gx + lean, baseHillY - bladeH);
        }

        // --- Foreground grass strip at the very bottom of the panel ---
        g2.setColor(new Color(34, 100, 24));
        g2.fillRect(0, height - 14, width, 14);
        GradientPaint fgGrassPaint = new GradientPaint(
            0, height - 14, new Color(50, 130, 35),
            0, height,      new Color(28, 80, 18));
        g2.setPaint(fgGrassPaint);
        g2.fillRect(0, height - 14, width, 14);
        g2.setPaint(null);
        g2.setStroke(new BasicStroke(1.0f));
        for (int gi = 0; gi < 160; gi++) {
            int gx = (int) (noise01(gi * 4.97 + 60.0) * width);
            int bladeH = 6 + (int) (noise01(gi * 8.43 + 61.0) * 8);
            int lean   = (int) (noise01(gi * 14.29 + 62.0) * 8) - 4;
            int alpha  = 140 + (int) (noise01(gi * 22.61 + 63.0) * 80);
            int green  = 160 + (int) (noise01(gi * 31.77 + 64.0) * 50);
            g2.setColor(new Color(50, green, 36, alpha));
            g2.drawLine(gx, height - 14, gx + lean, height - 14 - bladeH);
        }

        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    }

    private void drawOceanBackdrop(Graphics2D g2, int width, int height) {
        // Deep base: dark abyss fills everything first
        g2.setColor(new Color(2, 10, 28));
        g2.fillRect(0, 0, width, height);

        // Multi-stop vertical gradient simulating sunlight filtering into depth
        java.awt.LinearGradientPaint waterGrad = new java.awt.LinearGradientPaint(
            0, 0, 0, height,
            new float[]{ 0.0f, 0.18f, 0.42f, 0.72f, 1.0f },
            new Color[]{
                new Color(28, 130, 195),   // near-surface: bright reef blue
                new Color(14, 90, 158),    // mid-upper: classic ocean blue
                new Color(6,  52, 110),    // mid: darker
                new Color(3,  24,  58),    // deep: very dark navy
                new Color(1,   8,  22)     // abyss
            });
        g2.setPaint(waterGrad);
        g2.fillRect(0, 0, width, height);

        // Soft caustic light cone from the surface centre — simulates sunlight shaft
        java.awt.RadialGradientPaint caustic = new java.awt.RadialGradientPaint(
            new java.awt.geom.Point2D.Float(width * 0.5f, -height * 0.15f),
            height * 1.1f,
            new float[]{ 0.0f, 0.38f, 1.0f },
            new Color[]{
                new Color(100, 200, 255, 60),
                new Color(30, 120, 200, 28),
                new Color(0,   0,   0,   0)
            });
        g2.setPaint(caustic);
        g2.fillRect(0, 0, width, height);
        g2.setPaint(null);

        double t = System.nanoTime() / 1_000_000_000.0;
        for (int i = 0; i < 16; i++) {
            double seedA = 0.19 + (i * 1.73);
            double seedB = 0.43 + (i * 2.41);
            double speed = 0.07 + (noise01(seedA) * 0.045);
            double phase = (noise01(seedB) + (t * speed)) % 1.0;
            double xBase = 36.0 + (noise01(seedA * 7.1) * (width - 72.0));
            double sway = Math.sin((t * 0.40) + (i * 2.2)) * (4.0 + (noise01(seedB * 3.6) * 9.0));
            int bx = (int) Math.round(xBase + sway);
            int by = (int) Math.round(height - 84.0 - (phase * (height * 0.71)));
            int size = 2 + (int) Math.floor(noise01(seedA * 5.1) * 4.0);
            int alpha = 34 + (int) Math.floor(noise01(seedB * 4.6) * 44.0);
            g2.setColor(new Color(190, 235, 255, alpha));
            g2.drawOval(bx, by, size, size);

            if (noise01(seedA * 9.3) > 0.58) {
                int ox = bx + 4 + (int) Math.round(noise01(seedB * 6.7) * 10.0);
                int oy = by + 3 + (int) Math.round(noise01(seedA * 3.9) * 7.0);
                int os = Math.max(2, size - 1);
                g2.setColor(new Color(195, 240, 255, Math.max(24, alpha - 12)));
                g2.drawOval(ox, oy, os, os);
            }
        }

        drawOceanFloorPixelArt(g2, width, height);
        g2.setStroke(new BasicStroke(1.0f));
    }

    private void drawOceanFloorPixelArt(Graphics2D g2, int width, int height) {
        int floorTop = height - 108;

        // Background seaweed — drawn before the opaque sand so it is fully hidden beneath it.
        drawPixelSeaweed(g2, 34,  floorTop - 20, 5, 0.0);
        drawPixelSeaweed(g2, 118, floorTop - 32, 6, 0.6);
        drawPixelSeaweed(g2, 208, floorTop - 18, 6, 1.2);
        drawPixelSeaweed(g2, 302, floorTop - 36, 5, 1.8);
        drawPixelSeaweed(g2, 392, floorTop - 24, 6, 2.4);
        drawPixelSeaweed(g2, 484, floorTop - 14, 6, 3.0);
        drawPixelSeaweed(g2, 576, floorTop - 30, 6, 3.6);
        drawPixelSeaweed(g2, 670, floorTop - 22, 5, 4.2);
        drawPixelSeaweed(g2, 744, floorTop - 34, 4, 4.8);

        // --- Wavy sand floor with texture and shading ---
        // Build a polygon whose top edge undulates across the screen.
        int segments = 60;
        int[] polyX = new int[segments + 2];
        int[] polyY = new int[segments + 2];
        for (int s = 0; s <= segments; s++) {
            double t = s / (double) segments;
            int px = (int) Math.round(t * width);
            // Two overlapping sine waves give varied dune shapes
            double bump = Math.sin(t * Math.PI * 5.3 + 1.1) * 9.0
                        + Math.sin(t * Math.PI * 2.7 + 2.6) * 6.0;
            polyX[s] = px;
            polyY[s] = (int) Math.round(floorTop + bump);
        }
        // Close the polygon at the bottom corners
        polyX[segments + 1] = 0;
        polyY[segments + 1] = height;
        // Shift the first two corner points to close properly
        // (last segment point is at width, close down-right then down-left)
        // Fix: close bottom-right then bottom-left
        int[] sandPolyX = new int[segments + 4];
        int[] sandPolyY = new int[segments + 4];
        for (int s = 0; s <= segments; s++) {
            sandPolyX[s] = polyX[s];
            sandPolyY[s] = polyY[s];
        }
        sandPolyX[segments + 1] = width;
        sandPolyY[segments + 1] = height;
        sandPolyX[segments + 2] = 0;
        sandPolyY[segments + 2] = height;
        sandPolyX[segments + 3] = polyX[0];
        sandPolyY[segments + 3] = polyY[0];

        int minWaveY = floorTop - 10;  // topmost the wave ever reaches
        GradientPaint sand = new GradientPaint(
            0, minWaveY, new Color(168, 142, 92),
            0, height,   new Color(88, 68, 40));
        g2.setPaint(sand);
        g2.fillPolygon(sandPolyX, sandPolyY, segments + 4);
        g2.setPaint(null);

        // Subtle shadow strip along the wave crest
        for (int s = 0; s < segments; s++) {
            int x0 = sandPolyX[s];
            int y0 = sandPolyY[s];
            int x1 = sandPolyX[s + 1];
            int y1 = sandPolyY[s + 1];
            GradientPaint crestShadow = new GradientPaint(
                0, y0,      new Color(60, 44, 20, 90),
                0, y0 + 18, new Color(60, 44, 20, 0));
            g2.setPaint(crestShadow);
            java.awt.Polygon strip = new java.awt.Polygon(
                new int[]{x0, x1, x1, x0},
                new int[]{y0, y1, y1 + 18, y0 + 18}, 4);
            g2.fill(strip);
        }
        g2.setPaint(null);

        // Mid-tone sheen highlight along the upper third of the sand
        GradientPaint sheen = new GradientPaint(
            0, minWaveY,        new Color(220, 195, 140, 55),
            0, minWaveY + 28,   new Color(220, 195, 140, 0));
        g2.setPaint(sheen);
        g2.fillPolygon(sandPolyX, sandPolyY, segments + 4);
        g2.setPaint(null);

        // Sand grain speckles — deterministic via noise01, drawn once per call
        for (int si = 0; si < 200; si++) {
            double sx = noise01(si * 7.391 + 1.0) * width;
            double sy = noise01(si * 13.817 + 2.0) * (height - floorTop - 4) + floorTop + 8;
            int gr = 140 + (int) (noise01(si * 19.243 + 3.0) * 60);
            int alpha = 60 + (int) (noise01(si * 23.571 + 4.0) * 70);
            int sz = 1 + (int) (noise01(si * 31.109 + 5.0) * 3);
            g2.setColor(new Color(gr, gr - 10, gr - 30, alpha));
            g2.fillOval((int) sx, (int) sy, sz, sz);
        }

        // Small pebble clusters
        for (int pi = 0; pi < 18; pi++) {
            int px2 = (int) (noise01(pi * 41.3 + 6.0) * width);
            int py2 = floorTop + 14 + (int) (noise01(pi * 53.7 + 7.0) * (height - floorTop - 22));
            int pr = 2 + (int) (noise01(pi * 67.1 + 8.0) * 4);
            int dark = 70 + (int) (noise01(pi * 79.9 + 9.0) * 40);
            g2.setColor(new Color(dark, dark - 8, dark - 20, 160));
            g2.fillOval(px2 - pr, py2 - pr / 2, pr * 2, pr);
        }

        // Foreground seaweed — drawn after the sand so fronds are visibly in front of it.
        drawPixelSeaweed(g2, 76,  floorTop - 18, 4, 0.3);
        drawPixelSeaweed(g2, 180, floorTop -  6, 5, 0.9);
        drawPixelSeaweed(g2, 272, floorTop - 22, 4, 1.5);
        drawPixelSeaweed(g2, 356, floorTop -  5, 5, 2.1);
        drawPixelSeaweed(g2, 450, floorTop - 16, 4, 2.7);
        drawPixelSeaweed(g2, 538, floorTop -  8, 5, 3.3);
        drawPixelSeaweed(g2, 632, floorTop - 20, 4, 3.9);
        drawPixelSeaweed(g2, 722, floorTop -  7, 4, 4.5);
    }

    private void drawPixelSeaweed(Graphics2D g2, int baseX, int baseY, int stalks, double swayOffset) {
        int p = 7;
        double time = System.nanoTime() / 600_000_000.0;
        for (int i = 0; i < stalks; i++) {
            int baseSway = (int) (Math.sin(time + i * 0.8 + swayOffset) * 3.0);
            int x = baseX + (i * 8) + baseSway;
            int h = 54 + ((i * 11) % 26);

            g2.setColor(new Color(22, 72, 56, 188));
            for (int yStep = 0; yStep < h; yStep += 5) {
                double t = yStep / (double) h;
                double ripple = Math.sin((time * 1.25) + swayOffset + (i * 0.95) + (yStep * 0.17));
                int bend = (int) Math.round(ripple * (2.0 + (t * 5.0)));
                int px = x + bend;
                int py = baseY + yStep;
                g2.fillOval(px, py, p, 7);
            }

            g2.setColor(new Color(34, 96, 72, 120));
            int midY = baseY + (h / 2);
            g2.fillOval(x - 8, midY, 8, 14);
            g2.fillOval(x + 7, midY + 10, 8, 14);

            g2.setColor(new Color(82, 160, 126, 96));
            g2.fillOval(x + 2, baseY + 8, 2, Math.max(20, h - 16));
        }
    }

    private static double noise01(double v) {
        double n = Math.sin((v * 12.9898) + 78.233) * 43758.5453;
        return n - Math.floor(n);
    }

    private void drawVolcanoBackdrop(Graphics2D g2, int width, int height) {
        GradientPaint sky = new GradientPaint(
                0, 0, new Color(64, 20, 14),
                0, height, new Color(10, 8, 12));
        g2.setPaint(sky);
        g2.fillRect(0, 0, width, height);

        java.awt.RadialGradientPaint lavaGlow = new java.awt.RadialGradientPaint(
                new java.awt.geom.Point2D.Float(width * 0.5f, height * 0.94f),
                (float) (height * 0.62),
                new float[]{ 0.0f, 0.45f, 1.0f },
                new Color[]{
                    new Color(255, 108, 30, 180),
                    new Color(210, 50, 18, 100),
                    new Color(0, 0, 0, 0)
                });
        g2.setPaint(lavaGlow);
        g2.fillRect(0, 0, width, height);

        double t = System.nanoTime() / 1_000_000_000.0;
        for (int i = 0; i < 34; i++) {
            double seed = (i * 2.173) + 0.67;
            double speed = 0.14 + (noise01(seed * 3.2) * 0.36);
            double phase = (noise01(seed * 4.7) + (t * speed)) % 1.0;
            double life = Math.pow(1.0 - phase, 1.45);
            int ex = (int) Math.round(24
                    + (noise01(seed * 8.3) * (width - 48.0))
                    + (Math.sin((t * (0.5 + noise01(seed * 2.1))) + seed) * (8.0 + noise01(seed * 6.4) * 18.0)));
            int ey = (int) Math.round(height - 12 - (phase * (112.0 + (noise01(seed * 1.7) * 180.0))));
            int size = 1 + (int) Math.floor(noise01(seed * 5.9) * 4.0);
            int alpha = Math.max(0, (int) Math.round((70.0 + (noise01(seed * 9.2) * 140.0)) * life));
            g2.setColor(new Color(255, 156 + (int) (noise01(seed * 7.6) * 70.0), 62, Math.min(220, alpha)));
            g2.fillOval(ex, ey, size, size);
        }
    }

    private Color getBrickThemeColor(int hitsRemaining) {
        int level = model.getCurrentLevel();
        if (level == 1) {
            if (hitsRemaining >= 3) {
                return new Color(220, 80, 40);
            }
            if (hitsRemaining == 2) {
                return new Color(240, 185, 30);
            }
            return new Color(80, 200, 80);
        }

        if (level == 2) {
            if (hitsRemaining >= 3) {
                return new Color(20, 76, 130);
            }
            if (hitsRemaining == 2) {
                return new Color(45, 126, 185);
            }
            return new Color(90, 188, 220);
        }

        if (level == 3) {
            if (hitsRemaining >= 3) {
                return new Color(170, 38, 24);
            }
            if (hitsRemaining == 2) {
                return new Color(220, 78, 26);
            }
            return new Color(255, 156, 44);
        }

        if (hitsRemaining >= 3) {
            return BRICK_THREE_HIT;
        }
        if (hitsRemaining == 2) {
            return BRICK_TWO_HIT;
        }
        return BRICK_ONE_HIT;
    }

    private void drawHud(Graphics2D g2) {
        g2.setFont(HUD_FONT);
        g2.setColor(HUD_TEXT_COLOR);
        FontMetrics fm = g2.getFontMetrics();

        String scoreText = String.format("SCORE: %d", model.getScore());
        String levelText = String.format("LEVEL: %d", model.getCurrentLevel());
        String livesText = String.format("LIVES: %d", model.getLives());

        int y = 30;
        drawHudTextPill(g2, fm, scoreText, 14, y);

        int levelX = (getWidth() - fm.stringWidth(levelText)) / 2;
        drawHudTextPill(g2, fm, levelText, levelX, y);

        int livesX = getWidth() - fm.stringWidth(livesText) - 14;
        drawHudTextPill(g2, fm, livesText, livesX, y);

        drawTopPowerIndicators(g2, livesX, y);
    }

    private void drawHudTextPill(Graphics2D g2, FontMetrics fm, String text, int textX, int baselineY) {
        int padX = 8;
        int padY = 4;
        int rectX = textX - padX;
        int rectY = baselineY - fm.getAscent() - padY;
        int rectW = fm.stringWidth(text) + (padX * 2);
        int rectH = fm.getHeight() + (padY * 2);

        Color original = g2.getColor();
        g2.setColor(new Color(0, 0, 0, 110));
        g2.fillRoundRect(rectX, rectY, rectW, rectH, 8, 8);
        g2.setColor(HUD_TEXT_COLOR);
        g2.drawString(text, textX, baselineY);
        g2.setColor(original);
    }

    private void drawTopPowerIndicators(Graphics2D g2, int livesTextX, int baselineY) {
        boolean showBomb = model.hasBomb();
        boolean showCatch = model.isCatchAimActive() || model.isCatchAimHolding();
        boolean showGhost = model.getGhostBall() != null;

        int count = 0;
        if (showBomb) count++;
        if (showCatch) count++;
        if (showGhost) count++;
        if (count == 0) {
            return;
        }

        int w = 20;
        int h = 14;
        int gap = 6;
        int totalWidth = (count * w) + ((count - 1) * gap);
        int startX = livesTextX - 10 - totalWidth;
        int y = baselineY - h + 2;

        if (showBomb) {
            drawHudPowerCapsule(g2, startX, y, w, h, new Color(220, 50, 50), GameModel.PowerUpType.BOMB);
            startX += w + gap;
        }
        if (showCatch) {
            drawHudPowerCapsule(g2, startX, y, w, h, new Color(40, 200, 220), GameModel.PowerUpType.CATCH_AIM);
            startX += w + gap;
        }
        if (showGhost) {
            drawHudPowerCapsule(g2, startX, y, w, h, new Color(130, 50, 220), GameModel.PowerUpType.GHOST_BALL);
        }
    }

    private void drawHudPowerCapsule(Graphics2D g2, int x, int y, int w, int h, Color base, GameModel.PowerUpType type) {
        GradientPaint cap = new GradientPaint(x, y, base.brighter(), x, y + h, base.darker().darker());
        g2.setPaint(cap);
        g2.fillRoundRect(x, y, w, h, 7, 7);
        g2.setPaint(null);
        g2.setColor(new Color(255, 255, 255, 170));
        g2.drawRoundRect(x, y, w - 1, h - 1, 7, 7);

        int cx = x + (w / 2);
        int cy = y + (h / 2);
        switch (type) {
            case BOMB -> drawBombIcon(g2, cx, cy);
            case CATCH_AIM -> drawMittIcon(g2, cx, cy);
            case GHOST_BALL -> drawDoubleBallIcon(g2, cx, cy);
            case EXTRA_LIFE -> {
                // Not shown in top indicator bar by design.
            }
        }
    }

    private void drawStateOverlay(Graphics2D g2) {
        GameModel.GameState state = model.getGameState();
        if (state != GameModel.GameState.WAITING && state != GameModel.GameState.LEVEL_CLEAR) {
            return;
        }

        switch (state) {
            case WAITING:
                g2.setColor(new Color(0, 0, 0, 110));
                g2.fillRoundRect((getWidth() / 2) - 220, (getHeight() / 2) - 58, 440, 92, 18, 18);
                g2.setFont(OVERLAY_TITLE_FONT);
                drawCenteredShadowedString(g2, "PRESS SPACE TO LAUNCH", (getHeight() / 2) - 18, OVERLAY_TEXT_COLOR);
                g2.setColor(OVERLAY_TEXT_COLOR);
                drawCenteredString(g2, "PRESS SPACE TO LAUNCH", (getHeight() / 2) - 18);
                g2.setFont(OVERLAY_SUBTITLE_FONT);
                drawCenteredShadowedString(g2, "LEVEL " + model.getCurrentLevel(), (getHeight() / 2) + 18, OVERLAY_TEXT_COLOR);
                g2.setColor(OVERLAY_TEXT_COLOR);
                drawCenteredString(g2, "LEVEL " + model.getCurrentLevel(), (getHeight() / 2) + 18);
                break;
            case LEVEL_CLEAR:
                g2.setColor(OVERLAY_COLOR);
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor(OVERLAY_TEXT_COLOR);
                g2.setFont(OVERLAY_TITLE_FONT);
                drawCenteredString(g2, "LEVEL CLEAR!", (getHeight() / 2) - 10);
                g2.setFont(OVERLAY_SUBTITLE_FONT);
                drawCenteredString(g2, "GET READY...", (getHeight() / 2) + 28);
                break;
            case PLAYING:
            default:
                break;
        }
    }

    private void drawBrick(Graphics2D g2, int x, int y, int width, int height, Color base) {
        // Gradient fill
        GradientPaint gradient = new GradientPaint(
                x, y, base.brighter().brighter(),
                x, y + height, base.darker());
        g2.setPaint(gradient);
        g2.fillRoundRect(x, y, width, height, 8, 8);

        // Inner highlight
        g2.setPaint(null);
        g2.setColor(new Color(255, 255, 255, 80));
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawLine(x + 3, y + 2, x + width - 4, y + 2);
        g2.setStroke(new BasicStroke(1.0f));

        // Border
        g2.setColor(base.darker().darker());
        g2.setStroke(new BasicStroke(1.2f));
        g2.drawRoundRect(x, y, width - 1, height - 1, 8, 8);
        g2.setStroke(new BasicStroke(1.0f));
    }


    private void drawPortalBrick(Graphics2D g2, int x, int y, int width, int height) {
        // Purple fan glow widening downward from the bottom (catch) face
        float dist = 38f;
        float flare = 22f;
        Path2D.Float fan = new Path2D.Float();
        fan.moveTo(x + 4,         y + height);
        fan.lineTo(x + width - 4, y + height);
        fan.lineTo(x + width + flare, y + height + dist);
        fan.lineTo(x - flare,     y + height + dist);
        fan.closePath();
        g2.setPaint(new GradientPaint(
                x, y + height, new Color(180, 80, 255, 175),
                x, y + height + dist, new Color(180, 80, 255, 0)));
        g2.fill(fan);
        // Brighter inner layer
        Path2D.Float fanInner = new Path2D.Float();
        fanInner.moveTo(x + 5,         y + height);
        fanInner.lineTo(x + width - 5, y + height);
        fanInner.lineTo(x + width + 9, y + height + 18);
        fanInner.lineTo(x - 9,         y + height + 18);
        fanInner.closePath();
        g2.setPaint(new GradientPaint(
                x, y + height, new Color(230, 150, 255, 150),
                x, y + height + 18, new Color(230, 150, 255, 0)));
        g2.fill(fanInner);
        g2.setPaint(null);

        // Gradient fill — same shading style as drawBrick(), purple base
        Color base = new Color(130, 50, 220);
        GradientPaint gradient = new GradientPaint(
                x, y, base.brighter().brighter(),
                x, y + height, base.darker());
        g2.setPaint(gradient);
        g2.fillRoundRect(x, y, width, height, 8, 8);

        // Inner highlight
        g2.setPaint(null);
        g2.setColor(new Color(255, 255, 255, 80));
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawLine(x + 3, y + 2, x + width - 4, y + 2);
        g2.setStroke(new BasicStroke(1.0f));

        // Border
        g2.setColor(base.darker().darker());
        g2.setStroke(new BasicStroke(1.2f));
        g2.drawRoundRect(x, y, width - 1, height - 1, 8, 8);
        g2.setStroke(new BasicStroke(1.0f));

        // Bright bottom catch-edge indicator.
        g2.setColor(new Color(255, 240, 110));
        g2.drawLine(x + 2, y + height - 3, x + width - 3, y + height - 3);
        g2.drawLine(x + 2, y + height - 2, x + width - 3, y + height - 2);

        // Subtle fading pixels from catch edge (bottom).
        drawBottomEdgePixelTrail(g2, x + 3, y + height - 2, Math.max(6, width - 6));
    }

    private void drawLinkedPortalBrick(Graphics2D g2, int x, int y, int width, int height) {
        // Neon green fan glow from the BOTTOM face in local space.
        // After the ±45° rotation this maps to the outer-screen-edge long face.
        float dist = 38f;
        float flare = 22f;
        Path2D.Float fan = new Path2D.Float();
        fan.moveTo(x + 4,             y + height);
        fan.lineTo(x + width - 4,     y + height);
        fan.lineTo(x + width + flare, y + height + dist);
        fan.lineTo(x - flare,         y + height + dist);
        fan.closePath();
        GradientPaint gp = new GradientPaint(
                x, y + height, new Color(60, 255, 90, 175),
                x, y + height + dist, new Color(60, 255, 90, 0));
        g2.setPaint(gp);
        g2.fill(fan);
        Path2D.Float fanInner = new Path2D.Float();
        fanInner.moveTo(x + 5,         y + height);
        fanInner.lineTo(x + width - 5, y + height);
        fanInner.lineTo(x + width + 9, y + height + 18);
        fanInner.lineTo(x - 9,         y + height + 18);
        fanInner.closePath();
        GradientPaint gpInner = new GradientPaint(
                x, y + height, new Color(170, 255, 190, 150),
                x, y + height + 18, new Color(170, 255, 190, 0));
        g2.setPaint(gpInner);
        g2.fill(fanInner);
        g2.setPaint(null);

        // Gradient fill — same shading style as drawBrick(), neon green base
        Color base = new Color(30, 180, 60);
        GradientPaint gradient = new GradientPaint(
                x, y, base.brighter().brighter(),
                x, y + height, base.darker());
        g2.setPaint(gradient);
        g2.fillRoundRect(x, y, width, height, 8, 8);

        // Inner highlight
        g2.setPaint(null);
        g2.setColor(new Color(255, 255, 255, 80));
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawLine(x + 3, y + 2, x + width - 4, y + 2);
        g2.setStroke(new BasicStroke(1.0f));

        // Border
        g2.setColor(base.darker().darker());
        g2.setStroke(new BasicStroke(1.2f));
        g2.drawRoundRect(x, y, width - 1, height - 1, 8, 8);
        g2.setStroke(new BasicStroke(1.0f));

        // Bright bottom entry-edge indicator (mirrors catcher block's yellow line).
        g2.setColor(new Color(255, 255, 255, 220));
        g2.drawLine(x + 2, y + height - 3, x + width - 3, y + height - 3);
        g2.drawLine(x + 2, y + height - 2, x + width - 3, y + height - 2);

        // Particles shoot downward from the bottom face in local space.
        drawTopEdgePixelTrail(g2, x + 3, y + height, Math.max(6, width - 6));
    }

    private void drawBottomEdgePixelTrail(Graphics2D g2, int startX, int edgeY, int edgeWidth) {
        double t = System.nanoTime() / 1_000_000_000.0;
        int numParticles = 24;
        for (int i = 0; i < numParticles; i++) {
            double cycleSpeed = 1.4 + (i * 0.09);
            double phase = ((t * cycleSpeed) + (i * (1.0 / numParticles))) % 1.0;

            // X drifts along edge with slight horizontal spread.
            double xFrac = (Math.sin(i * 2.3 + t * 0.35) * 0.5) + 0.5;
            double xDrift = Math.sin(i * 1.7 + t * 0.9) * 2.5;
            int px = startX + (int) (xFrac * Math.max(1, edgeWidth - 1) + xDrift);

            // Particle shoots downward up to 22px.
            int dy = (int) (phase * 22);

            int alpha = (int) (210 * (1.0 - phase));
            if (alpha < 8) continue;

            // Size varies: large near surface, shrinks as it travels.
            int sz = (int) Math.max(1, 3 * (1.0 - phase));

            // Glow halo (wider, lower alpha).
            g2.setColor(new Color(200, 100, 255, alpha / 3));
            g2.fillRect(px - 1, edgeY + dy - 1, sz + 2, sz + 2);

            // Core particle — bright purple.
            g2.setColor(new Color(230, 160, 255, alpha));
            g2.fillRect(px, edgeY + dy, sz, sz);

            // Hot white core on fresh particles.
            if (phase < 0.25) {
                int whiteAlpha = (int) (180 * (1.0 - phase / 0.25));
                g2.setColor(new Color(255, 240, 255, whiteAlpha));
                g2.fillRect(px, edgeY + dy, Math.max(1, sz - 1), Math.max(1, sz - 1));
            }
        }
    }

    private void drawTopEdgePixelTrail(Graphics2D g2, int startX, int edgeY, int edgeWidth) {
        double t = System.nanoTime() / 1_000_000_000.0;
        int numParticles = 24;
        for (int i = 0; i < numParticles; i++) {
            double cycleSpeed = 1.4 + (i * 0.09);
            double phase = ((t * cycleSpeed) + (i * (1.0 / numParticles))) % 1.0;

            double xFrac = (Math.sin(i * 2.3 + t * 0.35) * 0.5) + 0.5;
            double xDrift = Math.sin(i * 1.7 + t * 0.9) * 2.5;
            int px = startX + (int) (xFrac * Math.max(1, edgeWidth - 1) + xDrift);

            // Particle shoots downward up to 22px.
            int dy = (int) (phase * 22);

            int alpha = (int) (210 * (1.0 - phase));
            if (alpha < 8) continue;

            int sz = (int) Math.max(1, 3 * (1.0 - phase));

            // Glow halo — neon green.
            g2.setColor(new Color(40, 200, 80, alpha / 3));
            g2.fillRect(px - 1, edgeY + dy - 1, sz + 2, sz + 2);

            // Core particle.
            g2.setColor(new Color(100, 255, 140, alpha));
            g2.fillRect(px, edgeY + dy, sz, sz);

            // Hot white core on fresh particles.
            if (phase < 0.25) {
                int whiteAlpha = (int) (180 * (1.0 - phase / 0.25));
                g2.setColor(new Color(220, 255, 230, whiteAlpha));
                g2.fillRect(px, edgeY + dy, Math.max(1, sz - 1), Math.max(1, sz - 1));
            }
        }
    }

    private void drawRotatedLinkedPortalBrick(Graphics2D g2, int x, int y, int width, int height, double degrees) {
        AffineTransform original = g2.getTransform();
        double cx = x + (width / 2.0);
        double cy = y + (height / 2.0);
        g2.rotate(Math.toRadians(degrees), cx, cy);
        drawLinkedPortalBrick(g2, x, y, width, height);
        g2.setTransform(original);
    }

    private void drawReinforcedBrick(Graphics2D g2, int x, int y, int width, int height) {
        // Same colors as the paddle
        GradientPaint steelGradient = new GradientPaint(
                x, y, new Color(200, 200, 210),
                x, y + height, new Color(100, 100, 115));
        g2.setPaint(steelGradient);
        g2.fillRoundRect(x, y, width, height, 8, 8);

        // Inner highlight
        g2.setPaint(null);
        g2.setColor(new Color(255, 255, 255, 100));
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawLine(x + 3, y + 2, x + width - 4, y + 2);
        g2.setStroke(new BasicStroke(1.0f));

        // Border
        g2.setColor(new Color(60, 60, 75));
        g2.setStroke(new BasicStroke(1.2f));
        g2.drawRoundRect(x, y, width - 1, height - 1, 8, 8);
        g2.setStroke(new BasicStroke(1.0f));

        // Corner rivets/screws
        drawRivet(g2, x + 6, y + 6);
        drawRivet(g2, x + width - 7, y + 6);
        drawRivet(g2, x + 6, y + height - 7);
        drawRivet(g2, x + width - 7, y + height - 7);
    }

    private void drawRotatedReinforcedBrick(Graphics2D g2, int x, int y, int width, int height, double degrees) {
        AffineTransform original = g2.getTransform();
        double cx = x + (width / 2.0);
        double cy = y + (height / 2.0);
        g2.rotate(Math.toRadians(degrees), cx, cy);
        drawReinforcedBrick(g2, x, y, width, height);
        g2.setTransform(original);
    }

    private void drawRivet(Graphics2D g2, int cx, int cy) {
        g2.setColor(new Color(220, 220, 228));
        g2.fillOval(cx - 2, cy - 2, 4, 4);
        g2.setColor(new Color(60, 60, 75));
        g2.drawOval(cx - 2, cy - 2, 4, 4);
    }

    private void drawCenteredString(Graphics2D g2, String text, int y) {
        FontMetrics metrics = g2.getFontMetrics();
        int x = (getWidth() - metrics.stringWidth(text)) / 2;
        g2.drawString(text, x, y);
    }

    private void drawCenteredShadowedString(Graphics2D g2, String text, int y, Color color) {
        FontMetrics metrics = g2.getFontMetrics();
        int x = (getWidth() - metrics.stringWidth(text)) / 2;
        Color original = g2.getColor();
        g2.setColor(new Color(0, 0, 0, 180));
        g2.drawString(text, x + 2, y + 2);
        g2.setColor(color);
        g2.drawString(text, x, y);
        g2.setColor(original);
    }

    // ---------------------------------------------------------------- ghost ball

    private void drawGhostBall(Graphics2D g2) {
        GameModel.GhostBall gb = model.getGhostBall();
        if (gb == null) return;
        drawStandardBall(g2, gb.x, gb.y, gb.radius);
    }

    private void drawBombEffect(Graphics2D g2) {
        if (!model.isBombEffectActive()) {
            return;
        }

        double progress = model.getBombEffectProgress();
        double maxRadius = model.getBombEffectRadius();

        // --- Full-screen white flash (first ~20% of animation) ---
        if (progress < 0.20) {
            int flashAlpha = (int) ((1.0 - progress / 0.20) * 220.0);
            g2.setColor(new Color(255, 255, 240, Math.max(0, flashAlpha)));
            g2.fillRect(-20, -20, getWidth() + 40, getHeight() + 40);
        }

        drawSingleBombEffect(g2, model.getBombEffectX(), model.getBombEffectY(), progress, maxRadius);
        if (model.hasSecondaryBombEffect()) {
            drawSingleBombEffect(g2, model.getSecondaryBombEffectX(), model.getSecondaryBombEffectY(), progress, maxRadius);
        }
    }

    private void drawSingleBombEffect(Graphics2D g2, double cx, double cy, double progress, double maxRadius) {
        double radius = 15.0 + (maxRadius * progress);

        // --- Outer fast shockwave ring ---
        double outerR = 20.0 + (maxRadius * 1.7 * progress);
        int outerAlpha = (int) (210.0 * Math.max(0.0, 1.0 - progress * 1.3));
        if (outerAlpha > 0) {
            g2.setColor(new Color(255, 210, 100, outerAlpha));
            g2.setStroke(new BasicStroke(3.5f));
            int or = (int) outerR;
            g2.drawOval((int) (cx - or), (int) (cy - or), or * 2, or * 2);
        }

        // --- Secondary mid shockwave ring ---
        double midR = 15.0 + (maxRadius * 1.25 * progress);
        int midAlpha = (int) (235.0 * Math.max(0.0, 1.0 - progress * 1.5));
        if (midAlpha > 0) {
            g2.setColor(new Color(255, 120, 30, midAlpha));
            g2.setStroke(new BasicStroke(5.5f));
            int mr = (int) midR;
            g2.drawOval((int) (cx - mr), (int) (cy - mr), mr * 2, mr * 2);
        }

        // --- Main fireball fill ---
        int fillAlpha = (int) (170.0 * (1.0 - progress));
        if (fillAlpha > 0) {
            g2.setColor(new Color(255, 75, 15, fillAlpha));
            int r = (int) radius;
            g2.fillOval((int) (cx - r), (int) (cy - r), r * 2, r * 2);
        }

        // --- Inner white-yellow core ---
        double coreR = radius * 0.52 * Math.max(0.0, 1.0 - progress * 2.0);
        int coreAlpha = (int) (255.0 * Math.max(0.0, 1.0 - progress * 3.0));
        if (coreAlpha > 0 && coreR > 2.0) {
            g2.setColor(new Color(255, 255, 220, coreAlpha));
            int cr = (int) coreR;
            g2.fillOval((int) (cx - cr), (int) (cy - cr), cr * 2, cr * 2);
        }

        // --- Main fireball ring ---
        int ringAlpha = (int) (255.0 * (1.0 - progress));
        if (ringAlpha > 0) {
            g2.setColor(new Color(255, 70, 35, ringAlpha));
            g2.setStroke(new BasicStroke(7.0f));
            int r = (int) radius;
            g2.drawOval((int) (cx - r), (int) (cy - r), r * 2, r * 2);
        }

        // --- Inner golden ring ---
        double innerR = radius * 0.62;
        int innerAlpha = (int) (220.0 * (1.0 - progress));
        if (innerAlpha > 0 && innerR > 6.0) {
            g2.setColor(new Color(255, 215, 70, innerAlpha));
            g2.setStroke(new BasicStroke(3.5f));
            int ir = (int) innerR;
            g2.drawOval((int) (cx - ir), (int) (cy - ir), ir * 2, ir * 2);
        }

        // --- Spark lines (16) ---
        int sparkAlpha = (int) (240.0 * (1.0 - progress));
        if (sparkAlpha > 0) {
            g2.setColor(new Color(255, 245, 140, sparkAlpha));
            g2.setStroke(new BasicStroke(2.5f));
            for (int i = 0; i < 16; i++) {
                double angle = (Math.PI * 2.0 * i) / 16.0;
                int x1 = (int) (cx + Math.cos(angle) * radius * 0.48);
                int y1 = (int) (cy + Math.sin(angle) * radius * 0.48);
                int x2 = (int) (cx + Math.cos(angle) * radius * 1.18);
                int y2 = (int) (cy + Math.sin(angle) * radius * 1.18);
                g2.drawLine(x1, y1, x2, y2);
            }
        }

        // --- Ember dots (12 scattered outward) ---
        int emberAlpha = (int) (255.0 * Math.max(0.0, 1.0 - progress * 1.6));
        if (emberAlpha > 0) {
            g2.setColor(new Color(255, 175, 55, emberAlpha));
            for (int i = 0; i < 12; i++) {
                double angle = (Math.PI * 2.0 * i) / 12.0 + 0.26;
                double dist = radius * (0.65 + (i % 3) * 0.22);
                int ex = (int) (cx + Math.cos(angle) * dist);
                int ey = (int) (cy + Math.sin(angle) * dist);
                int esize = 4 + (i % 3) * 2;
                g2.fillOval(ex - esize / 2, ey - esize / 2, esize, esize);
            }
        }

        g2.setStroke(new BasicStroke(1.0f));
    }

    // ---------------------------------------------------------------- power-up capsules

    private static final Color[] PU_COLORS = {
        new Color(220, 50,  50),   // BOMB       — red
        new Color(230, 80, 160),   // EXTRA_LIFE — pink
        new Color(40,  200, 220),  // CATCH_AIM  — cyan
        new Color(130, 50,  220),  // GHOST_BALL — purple
    };

    private void drawPowerUps(Graphics2D g2) {
        for (GameModel.PowerUp pu : model.getPowerUps()) {
            int x = (int) Math.round(pu.x);
            int y = (int) Math.round(pu.y);
            int w = 28, h = 18;
            int idx = pu.type.ordinal();
            Color col = PU_COLORS[idx];
            // Capsule background
            GradientPaint cap = new GradientPaint(x, y, col.brighter(), x, y + h, col.darker().darker());
            g2.setPaint(cap);
            g2.fillRoundRect(x, y, w, h, 8, 8);
            g2.setPaint(null);
            // Icon
            int cx = x + w / 2, cy = y + h / 2;
            switch (pu.type) {
                case BOMB       -> drawBombIcon(g2, cx, cy);
                case EXTRA_LIFE -> drawHeartIcon(g2, cx, cy);
                case CATCH_AIM  -> drawMittIcon(g2, cx, cy);
                case GHOST_BALL -> drawDoubleBallIcon(g2, cx, cy);
            }
            // Capsule outline drawn last so it sits on top of icon content.
            g2.setColor(col.brighter().brighter());
            g2.setStroke(new BasicStroke(1.0f));
            g2.drawRoundRect(x, y, w - 1, h - 1, 8, 8);
        }
    }

    private void drawBombIcon(Graphics2D g2, int cx, int cy) {
        // Fuse drawn first so ball body overlaps fuse base.
        g2.setColor(new Color(200, 170, 80));
        g2.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.drawLine(cx + 2, cy - 3, cx + 5, cy - 7);
        g2.setColor(new Color(255, 220, 60));
        g2.fillOval(cx + 4, cy - 8, 3, 3);
        // Solid black ball body.
        g2.setColor(Color.BLACK);
        g2.setStroke(new BasicStroke(1.0f));
        g2.fillOval(cx - 5, cy - 3, 10, 8);
    }

    private void drawHeartIcon(Graphics2D g2, int cx, int cy) {
        Path2D.Float heart = new Path2D.Float();
        heart.moveTo(cx, cy + 4);
        heart.curveTo(cx - 6, cy - 1, cx - 6, cy - 6, cx, cy - 3);
        heart.curveTo(cx + 6, cy - 6, cx + 6, cy - 1, cx, cy + 4);
        heart.closePath();
        g2.setColor(Color.WHITE);
        g2.fill(heart);
        g2.setColor(new Color(200, 20, 60));
        g2.setStroke(new BasicStroke(1.2f));
        g2.draw(heart);
        g2.setStroke(new BasicStroke(1.0f));
    }

    private void drawMittIcon(Graphics2D g2, int cx, int cy) {
        // Crosshair matching instruction menu icon.
        int r = 5;   // circle radius
        int arm = 3; // arm length outside circle
        g2.setColor(Color.WHITE);
        g2.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.drawOval(cx - r, cy - r, r * 2, r * 2);
        g2.drawLine(cx, cy - r - arm, cx, cy + r + arm);
        g2.drawLine(cx - r - arm, cy, cx + r + arm, cy);
        g2.fillOval(cx - 1, cy - 1, 2, 2);
        g2.setStroke(new BasicStroke(1.0f));
    }

    private void drawDoubleBallIcon(Graphics2D g2, int cx, int cy) {
        // Dark ball contrasting the purple capsule background.
        int br = 6;
        g2.setColor(new Color(15, 10, 40));
        g2.fillOval(cx - br, cy - br, br * 2, br * 2);
        g2.setColor(new Color(190, 160, 255));
        g2.setStroke(new BasicStroke(1.0f));
        g2.drawOval(cx - br, cy - br, br * 2, br * 2);
        // White x2 centered on ball.
        Font prev = g2.getFont();
        g2.setFont(new Font("Segoe UI Semibold", Font.BOLD, 8));
        FontMetrics fm = g2.getFontMetrics();
        String label = "x2";
        int tx = cx - fm.stringWidth(label) / 2;
        int ty = cy + (fm.getAscent() - fm.getDescent()) / 2;
        g2.setColor(Color.WHITE);
        g2.drawString(label, tx, ty);
        g2.setFont(prev);
        g2.setStroke(new BasicStroke(1.0f));
    }

    // ---------------------------------------------------------------- catch-aim line

    private void drawCatchAimLine(Graphics2D g2) {
        if (!model.isCatchAimHolding() && !model.isWaitingAim()) return;

        GameModel.Paddle paddle = model.getPaddle();
        int startX = (int) Math.round(paddle.x + (paddle.width / 2.0));
        int startY = (int) Math.round(paddle.y);
        double angle = model.getCatchAimReleaseAngleRadians();
        double lineLength = model.getCatchAimLineLength();
        int arrowGap = (int) Math.round(model.getBall().radius) + 4;
        int endX = (int) Math.round(startX + Math.cos(angle) * (lineLength - arrowGap));
        int endY = (int) Math.round(startY - Math.sin(angle) * (lineLength - arrowGap));

        g2.setColor(new Color(220, 40, 40));
        g2.setStroke(new BasicStroke(3.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.drawLine(startX, startY, endX, endY);

        double arrowAngle = Math.atan2(endY - startY, endX - startX);
        int headLen = 14;
        int wingLen = 8;
        Path2D.Float arrowHead = new Path2D.Float();
        arrowHead.moveTo(endX, endY);
        arrowHead.lineTo(
            endX - (float) (Math.cos(arrowAngle) * headLen) + (float) (Math.sin(arrowAngle) * wingLen),
            endY - (float) (Math.sin(arrowAngle) * headLen) - (float) (Math.cos(arrowAngle) * wingLen));
        arrowHead.lineTo(
            endX - (float) (Math.cos(arrowAngle) * headLen) - (float) (Math.sin(arrowAngle) * wingLen),
            endY - (float) (Math.sin(arrowAngle) * headLen) + (float) (Math.cos(arrowAngle) * wingLen));
        arrowHead.closePath();
        g2.fill(arrowHead);

        g2.setStroke(new BasicStroke(1.0f));
    }

}
