import java.awt.BasicStroke;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;

public class MenuView extends JPanel {
    private static final Color BG_COLOR = Color.BLACK;
    private static final Color TEXT_COLOR = Color.WHITE;
    private static final Color ACCENT_COLOR = Color.YELLOW;

    private static final String TITLE_FONT = "Bernard MT Condensed";
    private static final String UI_FONT    = "Segoe UI Semibold";

    // Close-up wall settings used by pause / game over / win screens.
    private static final int CLOSE_WALL_BRICK_W = 168;
    private static final int CLOSE_WALL_BRICK_H = 58;
    private static final int CLOSE_WALL_MORTAR = 6;

    private final GameModel model;
    private final CardLayout cardLayout;
    private final JPanel cardPanel;

    private GameController controller;

    public MenuView(GameModel model) {
        if (model == null) {
            throw new IllegalArgumentException("model cannot be null");
        }

        this.model = model;
        this.cardLayout = new CardLayout();
        this.cardPanel = new JPanel(cardLayout);

        setLayout(new CardLayout());
        setPreferredSize(new Dimension(GameModel.PANEL_WIDTH, GameModel.PANEL_HEIGHT));
        setBackground(BG_COLOR);

        cardPanel.setBackground(BG_COLOR);
        cardPanel.add(createStartScreen(), "start");
        cardPanel.add(createInstructionsScreen(), "instructions");
        cardPanel.add(createTestMenuScreen(), "test");
        cardPanel.add(createPausedScreen(), "paused");
        cardPanel.add(createGameOverScreen(), "gameover");
        cardPanel.add(createWinScreen(), "win");

        add(cardPanel, "cards");
        cardLayout.show(cardPanel, "start");
    }

    public void setController(GameController controller) {
        this.controller = controller;
    }

    public void showScreen(String name) {
        cardLayout.show(cardPanel, name);
    }

    public void syncToModel() {
        switch (model.getGameState()) {
            case START_MENU -> showScreen("start");
            case INSTRUCTIONS -> showScreen("instructions");
            case TEST_MENU -> showScreen("test");
            case PAUSED -> showScreen("paused");
            case GAME_OVER -> showScreen("gameover");
            case WIN -> showScreen("win");
            default -> {
            }
        }
    }

    private JButton makeButton(String label, Runnable action) {
        JButton button = new JButton(label);
        button.setBackground(new Color(30, 30, 30));
        button.setForeground(Color.WHITE);
        button.setFont(new Font(UI_FONT, Font.PLAIN, 18));
        button.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        button.setFocusable(false);
        button.setContentAreaFilled(false);
        button.setOpaque(true);
        button.setPreferredSize(new Dimension(260, 44));
        button.setMaximumSize(new Dimension(260, 44));
        button.setAlignmentX(Component.CENTER_ALIGNMENT);
        button.addActionListener(e -> action.run());
        button.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseEntered(java.awt.event.MouseEvent e) {
                button.setForeground(ACCENT_COLOR);
                button.setBorder(BorderFactory.createLineBorder(ACCENT_COLOR));
            }
            @Override
            public void mouseExited(java.awt.event.MouseEvent e) {
                button.setForeground(Color.WHITE);
                button.setBorder(BorderFactory.createLineBorder(Color.GRAY));
            }
        });
        return button;
    }

    private JPanel createScreenPanel() {
        JPanel panel = new JPanel();
        panel.setBackground(BG_COLOR);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        return panel;
    }

    private JLabel makeLabel(String text, int size, Color color) {
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setFont(new Font(UI_FONT, Font.PLAIN, size));
        label.setForeground(color);
        label.setAlignmentX(Component.CENTER_ALIGNMENT);
        return label;
    }

    // ── Helpers for brick-wall overlay screens ────────────────────────────────

    /** Draws a solid brick wall (no hole) into g2. Uses a fixed RNG seed so it
     *  always produces the same pattern regardless of screen. */
    private void drawBrickWall(Graphics2D g2, int W, int H) {
        g2.setColor(new Color(38, 32, 28));
        g2.fillRect(0, 0, W, H);
        int bW = 76, bH = 26, mortar = 5;
        int stepX = bW + mortar, stepY = bH + mortar;
        Random rng = new Random(31415L);
        for (int row = 0; row <= H / stepY + 1; row++) {
            int offX = (row % 2 == 0) ? 0 : -(stepX / 2);
            for (int col = -1; col <= W / stepX + 1; col++) {
                int bx = offX + col * stepX;
                int by = row * stepY;
                int rv = 128 + rng.nextInt(32);
                int gv = 48 + rng.nextInt(24);
                int bv = 28 + rng.nextInt(18);
                g2.setColor(new Color(rv, gv, bv));
                g2.fillRect(bx, by, bW, bH);
                g2.setStroke(new BasicStroke(1.5f));
                g2.setColor(new Color(Math.min(255, rv + 38), Math.min(255, gv + 24), Math.min(255, bv + 16)));
                g2.drawLine(bx, by, bx + bW, by);
                g2.drawLine(bx, by, bx, by + bH);
                g2.setColor(new Color(Math.max(0, rv - 32), Math.max(0, gv - 22), Math.max(0, bv - 14)));
                g2.drawLine(bx + bW, by + 1, bx + bW, by + bH);
                g2.drawLine(bx + 1, by + bH, bx + bW, by + bH);
            }
        }
    }

    /**
     * Larger brick wall variant for close-up screens (pause / win / game over).
     * Even rows are anchored so one brick is centered horizontally.
     * Odd rows are shifted so the seam between two bricks is centered.
     */
    private void drawBrickWallLarge(Graphics2D g2, int W, int H) {
        g2.setColor(new Color(38, 32, 28));
        g2.fillRect(0, 0, W, H);
        int bW = CLOSE_WALL_BRICK_W, bH = CLOSE_WALL_BRICK_H, mortar = CLOSE_WALL_MORTAR;
        int stepX = bW + mortar, stepY = bH + mortar;
        Random rng = new Random(27182L);
        int centerBrickX = (W - bW) / 2;
        for (int row = 0; row <= H / stepY + 1; row++) {
            int rowAnchorX = (row % 2 == 0) ? centerBrickX : (centerBrickX - (stepX / 2));
            for (int col = -3; col <= W / stepX + 3; col++) {
                int bx = rowAnchorX + col * stepX;
                int by = row * stepY;
                int rv = 128 + rng.nextInt(32);
                int gv = 48 + rng.nextInt(24);
                int bv = 28 + rng.nextInt(18);
                g2.setColor(new Color(rv, gv, bv));
                g2.fillRect(bx, by, bW, bH);
                g2.setStroke(new BasicStroke(1.5f));
                g2.setColor(new Color(Math.min(255, rv + 38), Math.min(255, gv + 24), Math.min(255, bv + 16)));
                g2.drawLine(bx, by, bx + bW, by);
                g2.drawLine(bx, by, bx, by + bH);
                g2.setColor(new Color(Math.max(0, rv - 32), Math.max(0, gv - 22), Math.max(0, bv - 14)));
                g2.drawLine(bx + bW, by + 1, bx + bW, by + bH);
                g2.drawLine(bx + 1, by + bH, bx + bW, by + bH);
            }
        }
    }

    /** Draws the title string in TITLE_FONT centered near the top of the wall image. */
    private void drawWallTitle(Graphics2D g2, int W, String title, int fontSize) {
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Font titleFont = new Font(TITLE_FONT, Font.BOLD, fontSize);
        g2.setFont(titleFont);
        FontMetrics fm = g2.getFontMetrics();
        int tx = (W - fm.stringWidth(title)) / 2;
        int ty = 112;
        g2.setColor(new Color(0, 0, 0, 190));
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                if (dx != 0 || dy != 0) g2.drawString(title, tx + dx, ty + dy);
            }
        }
        g2.setColor(Color.WHITE);
        g2.drawString(title, tx, ty);
    }

    /** A button painted as an embedded brick (reddish-brown with highlight/shadow edges). */
    private JButton makeBrickButton(String label, Runnable action) {
        return makeBrickButton(label, action, 280, 44, 18);
    }

    private JButton makeBrickButton(String label, Runnable action, int width, int height, int fontSize) {
        boolean[] hovered = {false};

        final JButton[] buttonRef = new JButton[1];
        Runnable syncHoverFromPointer = () -> {
            if (!buttonRef[0].isShowing()) return;
            java.awt.PointerInfo pointerInfo = java.awt.MouseInfo.getPointerInfo();
            if (pointerInfo == null) return;
            java.awt.Point mouse = pointerInfo.getLocation();
            java.awt.Point loc;
            try {
                loc = buttonRef[0].getLocationOnScreen();
            } catch (java.awt.IllegalComponentStateException ex) {
                return;
            }
            int bw = buttonRef[0].getWidth();
            int bh = buttonRef[0].getHeight();
            boolean inside = mouse.x >= loc.x && mouse.x < loc.x + bw
                    && mouse.y >= loc.y && mouse.y < loc.y + bh;
            if (inside != hovered[0]) {
                hovered[0] = inside;
                buttonRef[0].repaint();
            }
        };

        JButton button = new JButton(label) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                int w = getWidth(), h = getHeight();
                boolean hov = hovered[0];

                // Fill brick face edge-to-edge.
                int rv = hov ? 178 : 148;
                int gv = hov ? 72 : 56;
                int bv = hov ? 44 : 32;
                g2.setColor(new Color(rv, gv, bv));
                g2.fillRect(0, 0, w, h);

                // Bevel: highlight on top+left, shadow drawn at w/h (outside bounds).
                // Drawing at coordinate w / h mirrors the wall's convention of placing
                // shadows at bx+bW / by+bH (in the mortar). The anti-alias clip produces
                // the same soft 0.75px bleed inward at the edge, closing the visual gap.
                g2.setStroke(new BasicStroke(1.5f));
                g2.setColor(new Color(Math.min(255, rv + 38), Math.min(255, gv + 24), Math.min(255, bv + 16)));
                g2.drawLine(0, 0, w - 1, 0);  // top highlight
                g2.drawLine(0, 0, 0, h - 1);  // left highlight
                g2.setColor(new Color(Math.max(0, rv - 32), Math.max(0, gv - 22), Math.max(0, bv - 14)));
                g2.drawLine(w, 1, w, h);       // right shadow (clips to w-1, matches wall)
                g2.drawLine(1, h, w, h);       // bottom shadow (clips to h-1, matches wall)

                // Label text with soft shadow.
                String text = getText();
                Font baseFont = getFont();
                Font drawFont = baseFont;
                int size = baseFont.getSize();
                FontMetrics fm = g2.getFontMetrics(drawFont);
                while (size > 12 && fm.stringWidth(text) > w - 14) {
                    size--;
                    drawFont = baseFont.deriveFont((float) size);
                    fm = g2.getFontMetrics(drawFont);
                }
                g2.setFont(drawFont);
                int tx = (w - fm.stringWidth(text)) / 2;
                int ty = (h + fm.getAscent() - fm.getDescent()) / 2;
                g2.setColor(new Color(0, 0, 0, 80));
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dy = -2; dy <= 2; dy++) {
                        if (dx != 0 || dy != 0) g2.drawString(text, tx + dx, ty + dy);
                    }
                }
                g2.setColor(hov ? ACCENT_COLOR : Color.WHITE);
                g2.drawString(text, tx, ty);
                g2.dispose();
            }
        };
        button.setFont(new Font(UI_FONT, Font.PLAIN, fontSize));
        button.setPreferredSize(new Dimension(width, height));
        button.setMaximumSize(new Dimension(width, height));
        button.setAlignmentX(Component.CENTER_ALIGNMENT);
        button.setFocusable(false);
        button.setContentAreaFilled(false);
        button.setOpaque(false);
        button.setBorderPainted(false);
        button.setBorder(null);
        button.setRolloverEnabled(false);
        button.addActionListener(e -> action.run());
        buttonRef[0] = button;
        javax.swing.Timer hoverPoller = new javax.swing.Timer(33, e -> syncHoverFromPointer.run());
        hoverPoller.setRepeats(true);
        button.addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0) {
                if (button.isShowing()) {
                    hoverPoller.start();
                    javax.swing.SwingUtilities.invokeLater(syncHoverFromPointer);
                } else {
                    hoverPoller.stop();
                    if (hovered[0]) {
                        hovered[0] = false;
                        button.repaint();
                    }
                }
            }
        });
        button.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseEntered(java.awt.event.MouseEvent e) {
                hovered[0] = true;
                button.repaint();
            }
            @Override public void mouseExited(java.awt.event.MouseEvent e) {
                hovered[0] = false;
                button.repaint();
            }
        });
        return button;
    }

    // Non-interactive brick tile used for static menu text blocks.
    private JLabel makeBrickDisplayLabel(String text, int width, int height, int fontSize) {
        JLabel label = new JLabel(text, SwingConstants.CENTER) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                int w = getWidth(), h = getHeight();
                int rv = 148, gv = 56, bv = 32;
                g2.setColor(new Color(rv, gv, bv));
                g2.fillRect(0, 0, w, h);

                g2.setStroke(new BasicStroke(1.5f));
                g2.setColor(new Color(Math.min(255, rv + 38), Math.min(255, gv + 24), Math.min(255, bv + 16)));
                g2.drawLine(0, 0, w - 1, 0);
                g2.drawLine(0, 0, 0, h - 1);
                g2.setColor(new Color(Math.max(0, rv - 32), Math.max(0, gv - 22), Math.max(0, bv - 14)));
                g2.drawLine(w, 1, w, h);
                g2.drawLine(1, h, w, h);

                String t = getText();
                Font baseFont = getFont();
                Font drawFont = baseFont;
                int size = baseFont.getSize();
                FontMetrics fm = g2.getFontMetrics(drawFont);
                while (size > 12 && fm.stringWidth(t) > w - 14) {
                    size--;
                    drawFont = baseFont.deriveFont((float) size);
                    fm = g2.getFontMetrics(drawFont);
                }
                g2.setFont(drawFont);
                int tx = (w - fm.stringWidth(t)) / 2;
                int ty = (h + fm.getAscent() - fm.getDescent()) / 2;
                g2.setColor(new Color(0, 0, 0, 80));
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dy = -2; dy <= 2; dy++) {
                        if (dx != 0 || dy != 0) g2.drawString(t, tx + dx, ty + dy);
                    }
                }
                g2.setColor(Color.WHITE);
                g2.drawString(t, tx, ty);
                g2.dispose();
            }
        };

        label.setFont(new Font(UI_FONT, Font.PLAIN, fontSize));
        label.setPreferredSize(new Dimension(width, height));
        label.setMaximumSize(new Dimension(width, height));
        label.setAlignmentX(Component.CENTER_ALIGNMENT);
        label.setOpaque(false);
        return label;
    }

    // Transparent option button: exact brick-sized hit area with text only.
    private JButton makeBrickTextButton(String label, Runnable action, int width, int height, int fontSize) {
        boolean[] hovered = {false};

        final JButton[] buttonRef = new JButton[1];
        Runnable syncHoverFromPointer = () -> {
            if (!buttonRef[0].isShowing()) return;
            java.awt.PointerInfo pointerInfo = java.awt.MouseInfo.getPointerInfo();
            if (pointerInfo == null) return;
            java.awt.Point mouse = pointerInfo.getLocation();
            java.awt.Point loc;
            try {
                loc = buttonRef[0].getLocationOnScreen();
            } catch (java.awt.IllegalComponentStateException ex) {
                return;
            }
            int bw = buttonRef[0].getWidth();
            int bh = buttonRef[0].getHeight();
            boolean inside = mouse.x >= loc.x && mouse.x < loc.x + bw
                    && mouse.y >= loc.y && mouse.y < loc.y + bh;
            if (inside != hovered[0]) {
                hovered[0] = inside;
                buttonRef[0].repaint();
            }
        };

        JButton button = new JButton(label) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                int w = getWidth(), h = getHeight();
                boolean hov = hovered[0];

                String text = getText();
                Font baseFont = getFont();
                Font drawFont = baseFont;
                int size = baseFont.getSize();
                FontMetrics fm = g2.getFontMetrics(drawFont);
                while (size > 12 && fm.stringWidth(text) > w - 14) {
                    size--;
                    drawFont = baseFont.deriveFont((float) size);
                    fm = g2.getFontMetrics(drawFont);
                }

                g2.setFont(drawFont);
                int tx = (w - fm.stringWidth(text)) / 2;
                int ty = (h + fm.getAscent() - fm.getDescent()) / 2;

                g2.setColor(new Color(0, 0, 0, 80));
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dy = -2; dy <= 2; dy++) {
                        if (dx != 0 || dy != 0) g2.drawString(text, tx + dx, ty + dy);
                    }
                }
                g2.setColor(hov ? ACCENT_COLOR : Color.WHITE);
                g2.drawString(text, tx, ty);

                g2.dispose();
            }
        };

        button.setFont(new Font(UI_FONT, Font.PLAIN, fontSize));
        button.setPreferredSize(new Dimension(width, height));
        button.setMaximumSize(new Dimension(width, height));
        button.setAlignmentX(Component.CENTER_ALIGNMENT);
        button.setFocusable(false);
        button.setContentAreaFilled(false);
        button.setOpaque(false);
        button.setBorderPainted(false);
        button.setBorder(null);
        button.setRolloverEnabled(false);
        button.addActionListener(e -> action.run());
        buttonRef[0] = button;
        javax.swing.Timer hoverPoller = new javax.swing.Timer(33, e -> syncHoverFromPointer.run());
        hoverPoller.setRepeats(true);
        button.addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0) {
                if (button.isShowing()) {
                    hoverPoller.start();
                    javax.swing.SwingUtilities.invokeLater(syncHoverFromPointer);
                } else {
                    hoverPoller.stop();
                    if (hovered[0]) {
                        hovered[0] = false;
                        button.repaint();
                    }
                }
            }
        });
        button.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseEntered(java.awt.event.MouseEvent e) {
                hovered[0] = true;
                button.repaint();
            }
            @Override public void mouseExited(java.awt.event.MouseEvent e) {
                hovered[0] = false;
                button.repaint();
            }
        });
        return button;
    }

    /** A JLabel that paints its text with a soft multi-pass drop shadow so it is
     *  readable against a busy brick-wall background. */
    private JLabel makeShadowLabel(String text, int size, Color color) {
        JLabel label = new JLabel(text, SwingConstants.CENTER) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setFont(getFont());
                FontMetrics fm = g2.getFontMetrics();
                String t = getText();
                int lx = (getWidth() - fm.stringWidth(t)) / 2;
                int ly = fm.getAscent() + (getHeight() - fm.getHeight()) / 2;
                g2.setColor(new Color(0, 0, 0, 80));
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dy = -2; dy <= 2; dy++) {
                        if (dx != 0 || dy != 0) g2.drawString(t, lx + dx, ly + dy);
                    }
                }
                g2.setColor(getForeground());
                g2.drawString(t, lx, ly);
                g2.dispose();
            }
        };
        label.setFont(new Font(UI_FONT, Font.PLAIN, size));
        label.setForeground(color);
        label.setOpaque(false);
        label.setAlignmentX(Component.CENTER_ALIGNMENT);
        return label;
    }

    /** Heading that always paints its text at the horizontal midpoint of a 630px-wide slot,
     *  regardless of how BoxLayout positions it. */
    private JComponent makeFullWidthHeading(String text, int size, Color color) {
        JComponent c = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setFont(getFont());
                FontMetrics fm = g2.getFontMetrics();
                int lx = (getWidth() - fm.stringWidth(text)) / 2;
                int ly = fm.getAscent() + (getHeight() - fm.getHeight()) / 2;
                g2.setColor(new Color(0, 0, 0, 80));
                for (int dx = -2; dx <= 2; dx++)
                    for (int dy = -2; dy <= 2; dy++)
                        if (dx != 0 || dy != 0) g2.drawString(text, lx + dx, ly + dy);
                g2.setColor(color);
                g2.drawString(text, lx, ly);
                g2.dispose();
            }
        };
        c.setFont(new Font(UI_FONT, Font.PLAIN, size));
        c.setOpaque(false);
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        int h = new FontMetrics(c.getFont()) {}.getHeight() + 8;
        c.setPreferredSize(new Dimension(630, h));
        c.setMinimumSize(new Dimension(630, h));
        c.setMaximumSize(new Dimension(630, h));
        return c;
    }

    // Structured instruction card: fixed icon slot + title + description.
    private JPanel makeInstructionItemPanel(JComponent icon, String title, String description) {
        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(new Font(UI_FONT, Font.PLAIN, 18));
        titleLabel.setForeground(ACCENT_COLOR);

        JLabel descLabel = new JLabel();
        descLabel.setFont(new Font(UI_FONT, Font.PLAIN, 16));
        descLabel.setForeground(TEXT_COLOR);

        JPanel card = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(0, 0, 0, 92));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                g2.setColor(new Color(255, 255, 255, 26));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        card.setOpaque(false);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel topRow = new JPanel();
        topRow.setOpaque(false);
        topRow.setLayout(new BoxLayout(topRow, BoxLayout.X_AXIS));
        topRow.setBorder(BorderFactory.createEmptyBorder(8, 6, 2, 6));

        int iconSlotH = Math.max(36, icon.getPreferredSize().height);
        int iconSlotW = icon.getPreferredSize().width + 8; // tight fit + small right gap
        int descIndent = 6 + iconSlotW + 10;              // left border + slot + strut
        int descHtmlW  = 630 - descIndent - 6;             // card width − indent − right border

        JPanel iconSlot = new JPanel();
        iconSlot.setOpaque(false);
        iconSlot.setLayout(new BoxLayout(iconSlot, BoxLayout.X_AXIS));
        iconSlot.setMinimumSize(new Dimension(iconSlotW, iconSlotH));
        iconSlot.setPreferredSize(new Dimension(iconSlotW, iconSlotH));
        iconSlot.setMaximumSize(new Dimension(iconSlotW, iconSlotH));
        iconSlot.add(icon);
        iconSlot.add(Box.createHorizontalGlue());

        topRow.add(iconSlot);
        topRow.add(Box.createHorizontalStrut(10));
        topRow.add(titleLabel);
        topRow.add(Box.createHorizontalGlue());

        JPanel descRow = new JPanel();
        descRow.setOpaque(false);
        descRow.setLayout(new BoxLayout(descRow, BoxLayout.X_AXIS));
        descRow.setBorder(BorderFactory.createEmptyBorder(0, descIndent, 8, 6));
        descLabel.setText("<html><body style='width:" + descHtmlW + "px'>" + description + "</body></html>");
        descRow.add(descLabel);
        descRow.add(Box.createHorizontalGlue());

        card.setMaximumSize(new Dimension(630, Short.MAX_VALUE));
        card.setPreferredSize(null);
        card.add(topRow);
        card.add(descRow);
        return card;
    }

    private JComponent makePowerUpModelIcon(GameModel.PowerUpType type) {
        // Keep source ratio from gameplay power-up capsules: 28x18.
        int w = 56;
        int h = 36;
        JComponent icon = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                Color base;
                switch (type) {
                    case BOMB -> base = new Color(220, 50, 50);
                    case EXTRA_LIFE -> base = new Color(230, 80, 160);
                    case CATCH_AIM -> base = new Color(40, 200, 220);
                    case GHOST_BALL -> base = new Color(130, 50, 220);
                    default -> base = new Color(160, 160, 160);
                }

                GradientPaint cap = new GradientPaint(0, 0, base.brighter(), 0, h, base.darker().darker());
                g2.setPaint(cap);
                g2.fillRoundRect(0, 0, w, h, 16, 16);
                g2.setPaint(null);

                int cx = w / 2;
                int cy = h / 2;
                switch (type) {
                    case BOMB -> drawBombIconLarge(g2, cx, cy);
                    case EXTRA_LIFE -> drawHeartIconLarge(g2, cx, cy);
                    case CATCH_AIM -> drawMittIconLarge(g2, cx, cy);
                    case GHOST_BALL -> drawDoubleBallIconLarge(g2, cx, cy);
                    default -> { }
                }

                // Draw capsule outline last so it sits on top of all icon content.
                g2.setColor(base.brighter().brighter());
                g2.setStroke(new BasicStroke(1.2f));
                g2.drawRoundRect(0, 0, w - 1, h - 1, 16, 16);

                g2.dispose();
            }
        };
        icon.setPreferredSize(new Dimension(w, h));
        icon.setMaximumSize(new Dimension(w, h));
        icon.setMinimumSize(new Dimension(w, h));
        return icon;
    }

    private JComponent makeObstacleModelIcon(String kind) {
        // Keep source ratio from gameplay bricks: 72x22.
        int w = 108;
        int h = 33;
        JComponent icon = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                switch (kind) {
                    case "reinforced" -> drawInstructionReinforcedBrick(g2, 0, 0, w, h);
                    case "launcher" -> drawInstructionLauncherBrick(g2, 0, 0, w, h);
                    case "portal" -> drawInstructionPortalBrick(g2, 0, 0, w, h);
                    default -> drawInstructionReinforcedBrick(g2, 0, 0, w, h);
                }
                g2.dispose();
            }
        };
        icon.setPreferredSize(new Dimension(w, h));
        icon.setMaximumSize(new Dimension(w, h));
        icon.setMinimumSize(new Dimension(w, h));
        return icon;
    }

    // Animated obstacle icon with fan glow + particle trail below the brick.
    private JComponent makeAnimatedObstacleIcon(String kind) {
        int w = 108;
        int brickH = 33;
        int glowH = 20;
        int h = brickH + glowH;
        JComponent icon = new JComponent() {
            private javax.swing.Timer animTimer;

            @Override
            public void addNotify() {
                super.addNotify();
                if (animTimer == null) {
                    animTimer = new javax.swing.Timer(33, e -> repaint());
                }
                animTimer.start();
            }

            @Override
            public void removeNotify() {
                super.removeNotify();
                if (animTimer != null) animTimer.stop();
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                // Fan glow below brick
                Color glowColor = kind.equals("launcher") ? new Color(180, 80, 255) : new Color(60, 255, 90);
                Color coreColor = kind.equals("launcher") ? new Color(230, 160, 255) : new Color(100, 255, 140);
                Color haloColor = kind.equals("launcher") ? new Color(200, 100, 255) : new Color(40, 200, 80);
                drawIconGlowFan(g2, 0, brickH, w, glowH, glowColor);
                drawIconParticleTrail(g2, 3, brickH, w - 6, glowH, coreColor, haloColor);
                // Brick drawn on top
                if (kind.equals("launcher")) drawInstructionLauncherBrick(g2, 0, 0, w, brickH);
                else drawInstructionPortalBrick(g2, 0, 0, w, brickH);
                g2.dispose();
            }
        };
        icon.setPreferredSize(new Dimension(w, h));
        icon.setMaximumSize(new Dimension(w, h));
        icon.setMinimumSize(new Dimension(w, h));
        return icon;
    }

    private void drawIconGlowFan(Graphics2D g2, int x, int edgeY, int w, int dist, Color color) {
        float flare = w * 0.1f;
        Path2D.Float fan = new Path2D.Float();
        fan.moveTo(x + 4, edgeY);
        fan.lineTo(x + w - 4, edgeY);
        fan.lineTo(x + w + flare, edgeY + dist);
        fan.lineTo(x - flare, edgeY + dist);
        fan.closePath();
        g2.setPaint(new GradientPaint(x, edgeY,
                new Color(color.getRed(), color.getGreen(), color.getBlue(), 180),
                x, edgeY + dist,
                new Color(color.getRed(), color.getGreen(), color.getBlue(), 0)));
        g2.fill(fan);
        // Brighter inner layer
        Path2D.Float fanInner = new Path2D.Float();
        fanInner.moveTo(x + 5, edgeY);
        fanInner.lineTo(x + w - 5, edgeY);
        fanInner.lineTo(x + w + flare * 0.4f, edgeY + dist * 0.5f);
        fanInner.lineTo(x - flare * 0.4f, edgeY + dist * 0.5f);
        fanInner.closePath();
        g2.setPaint(new GradientPaint(x, edgeY,
                new Color(color.getRed(), color.getGreen(), color.getBlue(), 155),
                x, edgeY + (int)(dist * 0.5f),
                new Color(color.getRed(), color.getGreen(), color.getBlue(), 0)));
        g2.fill(fanInner);
        g2.setPaint(null);
    }

    private void drawIconParticleTrail(Graphics2D g2, int startX, int edgeY, int edgeWidth,
                                        int maxDist, Color core, Color halo) {
        double t = System.nanoTime() / 1_000_000_000.0;
        int numParticles = 18;
        for (int i = 0; i < numParticles; i++) {
            double cycleSpeed = 1.4 + (i * 0.09);
            double phase = ((t * cycleSpeed) + (i * (1.0 / numParticles))) % 1.0;
            double xFrac = (Math.sin(i * 2.3 + t * 0.35) * 0.5) + 0.5;
            double xDrift = Math.sin(i * 1.7 + t * 0.9) * 2.0;
            int px = startX + (int)(xFrac * Math.max(1, edgeWidth - 1) + xDrift);
            int dy = (int)(phase * maxDist);
            int alpha = (int)(210 * (1.0 - phase));
            if (alpha < 8) continue;
            int sz = (int)Math.max(1, 3 * (1.0 - phase));
            g2.setColor(new Color(halo.getRed(), halo.getGreen(), halo.getBlue(), alpha / 3));
            g2.fillRect(px - 1, edgeY + dy - 1, sz + 2, sz + 2);
            g2.setColor(new Color(core.getRed(), core.getGreen(), core.getBlue(), alpha));
            g2.fillRect(px, edgeY + dy, sz, sz);
            if (phase < 0.25) {
                int wa = (int)(180 * (1.0 - phase / 0.25));
                g2.setColor(new Color(255, 255, 255, wa));
                g2.fillRect(px, edgeY + dy, Math.max(1, sz - 1), Math.max(1, sz - 1));
            }
        }
    }

    private void drawBombIconLarge(Graphics2D g2, int cx, int cy) {
        // Fuse drawn first (behind ball body).
        g2.setColor(new Color(235, 205, 120));
        g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.drawLine(cx + 5, cy - 2, cx + 12, cy - 13);
        g2.setColor(new Color(255, 240, 145));
        g2.fillOval(cx + 10, cy - 16, 6, 6);

        // Ball body: solid black, no highlight arc.
        g2.setColor(Color.BLACK);
        g2.setStroke(new BasicStroke(1.0f));
        g2.fillOval(cx - 13, cy - 2, 26, 24);
        g2.setStroke(new BasicStroke(1.0f));
    }

    private void drawHeartIconLarge(Graphics2D g2, int cx, int cy) {
        // Well-defined heart with classic V-notch at top and pointed bottom tip.
        Path2D.Float heart = new Path2D.Float();
        heart.moveTo(cx, cy + 11);                                        // bottom tip
        // Left lobe
        heart.curveTo(cx - 14, cy + 5, cx - 14, cy - 8, cx - 6, cy - 8);
        // Left lobe top → center dip
        heart.curveTo(cx - 3, cy - 8, cx, cy - 4, cx, cy - 4);
        // Center dip → right lobe top
        heart.curveTo(cx, cy - 4, cx + 3, cy - 8, cx + 6, cy - 8);
        // Right lobe
        heart.curveTo(cx + 14, cy - 8, cx + 14, cy + 5, cx, cy + 11);    // back to tip
        heart.closePath();

        g2.setColor(new Color(255, 255, 255));
        g2.fill(heart);
        g2.setColor(new Color(220, 30, 80));
        g2.setStroke(new BasicStroke(2.0f));
        g2.draw(heart);
        g2.setStroke(new BasicStroke(1.0f));
    }

    private void drawMittIconLarge(Graphics2D g2, int cx, int cy) {
        // Crosshair icon for Catch + Aim — lines cut fully through the circle.
        int r = 10;  // circle radius
        int arm = 5; // arm length outside circle

        g2.setColor(new Color(255, 255, 255));
        g2.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        // Circle
        g2.drawOval(cx - r, cy - r, r * 2, r * 2);
        // Vertical line through full circle
        g2.drawLine(cx, cy - r - arm, cx, cy + r + arm);
        // Horizontal line through full circle
        g2.drawLine(cx - r - arm, cy, cx + r + arm, cy);
        // Center dot
        g2.fillOval(cx - 2, cy - 2, 4, 4);
        g2.setStroke(new BasicStroke(1.0f));
    }

    private void drawDoubleBallIconLarge(Graphics2D g2, int cx, int cy) {
        // Large ball filling most of the capsule — dark so it pops against the purple background.
        int br = 13;
        g2.setColor(new Color(15, 10, 40));
        g2.fillOval(cx - br, cy - br, br * 2, br * 2);
        g2.setColor(new Color(190, 160, 255));
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawOval(cx - br, cy - br, br * 2, br * 2);
        // Highlight glint
        g2.setColor(new Color(255, 255, 255, 130));
        g2.setStroke(new BasicStroke(1.2f));
        g2.drawArc(cx - br + 3, cy - br + 3, br - 2, br - 2, 40, 80);

        // x2 label centered on the ball.
        Font prev = g2.getFont();
        g2.setFont(new Font(UI_FONT, Font.BOLD, 14));
        FontMetrics fm = g2.getFontMetrics();
        String label = "x2";
        int tx = cx - fm.stringWidth(label) / 2;
        int ty = cy + (fm.getAscent() - fm.getDescent()) / 2;
        g2.setColor(new Color(0, 0, 0, 140));
        g2.drawString(label, tx + 1, ty + 1);
        g2.setColor(Color.WHITE);
        g2.drawString(label, tx, ty);
        g2.setFont(prev);
        g2.setStroke(new BasicStroke(1.0f));
    }

    private void drawInstructionReinforcedBrick(Graphics2D g2, int x, int y, int width, int height) {
        GradientPaint steelGradient = new GradientPaint(
                x, y, new Color(200, 200, 210),
                x, y + height, new Color(100, 100, 115));
        g2.setPaint(steelGradient);
        g2.fillRoundRect(x, y, width, height, 8, 8);
        g2.setPaint(null);

        g2.setColor(new Color(255, 255, 255, 100));
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawLine(x + 3, y + 2, x + width - 4, y + 2);

        g2.setColor(new Color(60, 60, 75));
        g2.setStroke(new BasicStroke(1.2f));
        g2.drawRoundRect(x, y, width - 1, height - 1, 8, 8);

        drawInstructionRivet(g2, x + 8, y + 8);
        drawInstructionRivet(g2, x + width - 9, y + 8);
        drawInstructionRivet(g2, x + 8, y + height - 9);
        drawInstructionRivet(g2, x + width - 9, y + height - 9);
        g2.setStroke(new BasicStroke(1.0f));
    }

    private void drawInstructionLauncherBrick(Graphics2D g2, int x, int y, int width, int height) {
        Color base = new Color(130, 50, 220);
        GradientPaint gradient = new GradientPaint(
                x, y, base.brighter().brighter(),
                x, y + height, base.darker());
        g2.setPaint(gradient);
        g2.fillRoundRect(x, y, width, height, 8, 8);
        g2.setPaint(null);

        g2.setColor(new Color(255, 255, 255, 80));
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawLine(x + 3, y + 2, x + width - 4, y + 2);

        g2.setColor(base.darker().darker());
        g2.setStroke(new BasicStroke(1.2f));
        g2.drawRoundRect(x, y, width - 1, height - 1, 8, 8);

        g2.setColor(new Color(255, 240, 110));
        g2.drawLine(x + 2, y + height - 3, x + width - 3, y + height - 3);
        g2.drawLine(x + 2, y + height - 2, x + width - 3, y + height - 2);
        g2.setStroke(new BasicStroke(1.0f));
    }

    private void drawInstructionPortalBrick(Graphics2D g2, int x, int y, int width, int height) {
        Color base = new Color(30, 180, 60);
        GradientPaint gradient = new GradientPaint(
                x, y, base.brighter().brighter(),
                x, y + height, base.darker());
        g2.setPaint(gradient);
        g2.fillRoundRect(x, y, width, height, 8, 8);
        g2.setPaint(null);

        g2.setColor(new Color(255, 255, 255, 80));
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawLine(x + 3, y + 2, x + width - 4, y + 2);

        g2.setColor(base.darker().darker());
        g2.setStroke(new BasicStroke(1.2f));
        g2.drawRoundRect(x, y, width - 1, height - 1, 8, 8);

        g2.setColor(new Color(255, 255, 255, 220));
        g2.drawLine(x + 2, y + height - 3, x + width - 3, y + height - 3);
        g2.drawLine(x + 2, y + height - 2, x + width - 3, y + height - 2);
        g2.setStroke(new BasicStroke(1.0f));
    }

    private void drawInstructionRivet(Graphics2D g2, int cx, int cy) {
        g2.setColor(new Color(220, 220, 228));
        g2.fillOval(cx - 2, cy - 2, 4, 4);
        g2.setColor(new Color(60, 60, 75));
        g2.drawOval(cx - 2, cy - 2, 4, 4);
    }

    private JScrollPane makeInstructionScrollPane(JPanel content) {
        JScrollPane sp = new JScrollPane(content,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.getVerticalScrollBar().setUnitIncrement(24);
        sp.setAlignmentX(Component.CENTER_ALIGNMENT);
        sp.setPreferredSize(new Dimension(640, 332));
        sp.setMaximumSize(new Dimension(640, 332));
        return sp;
    }

    private JPanel createStartScreen() {
        // Precompute jagged hole shape with a fixed seed so it's deterministic
        final int holeCY = 368;
        final int holeRX = 226, holeRY = 198;
        final int numHolePts = 52;
        final double[] holeAngles = new double[numHolePts];
        final double[] holeScales = new double[numHolePts];
        {
            Random rng = new Random(8675309L);
            for (int i = 0; i < numHolePts; i++) {
                holeAngles[i] = 2.0 * Math.PI * i / numHolePts;
                holeScales[i] = 0.86 + rng.nextDouble() * 0.28;
            }
        }

        JPanel panel = new JPanel() {
            private BufferedImage wallCache;

            private Path2D buildHolePath(int cx) {
                Path2D.Float path = new Path2D.Float();
                for (int i = 0; i < numHolePts; i++) {
                    double px = cx + Math.cos(holeAngles[i]) * holeRX * holeScales[i];
                    double py = holeCY + Math.sin(holeAngles[i]) * holeRY * holeScales[i];
                    if (i == 0) path.moveTo(px, py);
                    else path.lineTo(px, py);
                }
                path.closePath();
                return path;
            }

            private BufferedImage buildWallImage(int W, int H) {
                final int cx = W / 2;
                BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g2 = img.createGraphics();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                Path2D holePath = buildHolePath(cx);
                Area wallArea = new Area(new Rectangle(0, 0, W, H));
                wallArea.subtract(new Area(holePath));

                // Mortar background
                g2.setColor(new Color(38, 32, 28));
                g2.fill(wallArea);

                // Brick grid
                int bW = 76, bH = 26, mortar = 5;
                int stepX = bW + mortar, stepY = bH + mortar;
                Random rng = new Random(31415L);
                for (int row = 0; row <= H / stepY + 1; row++) {
                    int offX = (row % 2 == 0) ? 0 : -(stepX / 2);
                    for (int col = -1; col <= W / stepX + 1; col++) {
                        int bx = offX + col * stepX;
                        int by = row * stepY;
                        Area ba = new Area(new Rectangle(bx, by, bW, bH));
                        ba.intersect(wallArea);
                        if (ba.isEmpty()) continue;
                        int rv = 128 + rng.nextInt(32);
                        int gv = 48 + rng.nextInt(24);
                        int bv = 28 + rng.nextInt(18);
                        g2.setColor(new Color(rv, gv, bv));
                        g2.fill(ba);
                        Shape prevClip = g2.getClip();
                        g2.setClip(ba);
                        g2.setStroke(new BasicStroke(1.5f));
                        g2.setColor(new Color(Math.min(255, rv + 38), Math.min(255, gv + 24), Math.min(255, bv + 16)));
                        g2.drawLine(bx, by, bx + bW, by);
                        g2.drawLine(bx, by, bx, by + bH);
                        g2.setColor(new Color(Math.max(0, rv - 32), Math.max(0, gv - 22), Math.max(0, bv - 14)));
                        g2.drawLine(bx + bW, by + 1, bx + bW, by + bH);
                        g2.drawLine(bx + 1, by + bH, bx + bW, by + bH);
                        g2.setClip(prevClip);
                    }
                }

                // Sunrise horizon backdrop inside the cavity.
                Shape prevHoleClip = g2.getClip();
                g2.setClip(holePath);
                int skyTop = holeCY - (int) Math.ceil(holeRY * 1.16);
                int skyBottom = holeCY + (int) Math.ceil(holeRY * 1.16);
                LinearGradientPaint sky = new LinearGradientPaint(
                    0, skyTop, 0, skyBottom,
                    new float[] {0.0f, 0.34f, 0.62f, 0.80f, 1.0f},
                    new Color[] {
                        new Color(62, 108, 176),
                        new Color(116, 164, 218),
                        new Color(250, 206, 152),
                        new Color(255, 176, 116),
                        new Color(214, 128, 114)
                    });
                g2.setPaint(sky);
                g2.fillRect(0, 0, W, H);

                // Soft sunrise sun near the horizon.
                int sunX = cx;
                int sunY = holeCY - holeRY + 76;

                // Sun rays radiating behind the disc (same style as level 1).
                {
                    java.awt.Composite prevComp = g2.getComposite();
                    int rayLen = (int) Math.sqrt(W * (double) W + H * (double) H) + 40;
                    for (int ri = 0; ri < 14; ri++) {
                        double angle = (ri / 14.0) * Math.PI * 2.0 + 0.18;
                        double half  = Math.PI / 28.0;
                        int[] rx = {
                            sunX,
                            sunX + (int) (Math.cos(angle - half) * rayLen),
                            sunX + (int) (Math.cos(angle + half) * rayLen)
                        };
                        int[] ry = {
                            sunY,
                            sunY + (int) (Math.sin(angle - half) * rayLen),
                            sunY + (int) (Math.sin(angle + half) * rayLen)
                        };
                        float alpha = (ri % 2 == 0) ? 0.10f : 0.06f;
                        g2.setComposite(java.awt.AlphaComposite.getInstance(
                            java.awt.AlphaComposite.SRC_OVER, alpha));
                        g2.setColor(new Color(255, 235, 140));
                        g2.fillPolygon(rx, ry, 3);
                    }
                    g2.setComposite(prevComp);
                }

                // Sun disc — radial gradient matching level 1.
                float sunGlowRadius = 118f;
                RadialGradientPaint sunGlow = new RadialGradientPaint(
                    sunX, sunY, sunGlowRadius,
                    new float[] {0f, 0.35f, 0.65f, 1f},
                    new Color[] {
                        new Color(255, 252, 204, 245),
                        new Color(255, 236, 136, 198),
                        new Color(255, 212, 74,  104),
                        new Color(255, 212, 74,    0)
                    });
                g2.setPaint(sunGlow);
                g2.fillOval((int) (sunX - sunGlowRadius), (int) (sunY - sunGlowRadius), (int) (sunGlowRadius * 2), (int) (sunGlowRadius * 2));

                // Bright core disc.
                g2.setColor(new Color(255, 246, 170, 184));
                g2.fillOval(sunX - 40, sunY - 40, 80, 80);

                // Very light atmospheric haze bands.
                g2.setColor(new Color(255, 228, 190, 38));
                g2.fillOval(cx - 220, holeCY - 18, 440, 70);
                g2.setColor(new Color(255, 205, 168, 28));
                g2.fillOval(cx - 240, holeCY + 26, 480, 64);

                // Gentle edge darkening keeps focus on center menu elements.
                float vignetteRadius = (float) Math.max(holeRX, holeRY) * 1.16f;
                RadialGradientPaint vignette = new RadialGradientPaint(
                    cx, holeCY, vignetteRadius,
                    new float[] {0.0f, 0.52f, 0.82f, 1.0f},
                    new Color[] {
                        new Color(0, 0, 0, 0),
                        new Color(0, 0, 0, 0),
                        new Color(0, 0, 0, 58),
                        new Color(0, 0, 0, 132)
                    });
                g2.setPaint(vignette);
                g2.fillOval(
                    (int) (cx - vignetteRadius),
                    (int) (holeCY - vignetteRadius),
                    (int) (vignetteRadius * 2),
                    (int) (vignetteRadius * 2));
                g2.setClip(prevHoleClip);

                // Dark double-stroke rim to distinguish the opening from brickwork.
                g2.setStroke(new BasicStroke(6.0f));
                g2.setColor(new Color(12, 8, 6, 210));
                g2.draw(holePath);
                g2.setStroke(new BasicStroke(2.5f));
                g2.setColor(new Color(30, 18, 12, 160));
                g2.draw(holePath);

                // Rubble fragments at jagged hole edge
                Random rubble = new Random(27182L);
                g2.setStroke(new BasicStroke(1.0f));
                for (int i = 0; i < numHolePts; i++) {
                    double sc = holeScales[i];
                    if (sc < 0.94 || sc > 1.06) {
                        double px = cx + Math.cos(holeAngles[i]) * holeRX * sc;
                        double py = holeCY + Math.sin(holeAngles[i]) * holeRY * sc;
                        int fw = 8 + rubble.nextInt(22);
                        int fh = 5 + rubble.nextInt(14);
                        int fx = (int) px - fw / 2 + rubble.nextInt(8) - 4;
                        int fy = (int) py - fh / 2 + rubble.nextInt(8) - 4;
                        int rv2 = 118 + rubble.nextInt(44);
                        int gv2 = 43 + rubble.nextInt(27);
                        int bv2 = 25 + rubble.nextInt(22);
                        g2.setColor(new Color(rv2, gv2, bv2));
                        g2.fillRect(fx, fy, fw, fh);
                        g2.setColor(new Color(Math.max(0, rv2 - 28), Math.max(0, gv2 - 18), Math.max(0, bv2 - 12)));
                        g2.drawRect(fx, fy, fw - 1, fh - 1);
                    }
                }

                // Title text drawn directly into the wall image
                Font titleFont = new Font(TITLE_FONT, Font.BOLD, 92);
                g2.setFont(titleFont);
                FontMetrics fm = g2.getFontMetrics();
                String titleText = "BRICK BREAKER";
                int tx = (W - fm.stringWidth(titleText)) / 2;
                int ty = 112;
                // Multi-pass shadow
                g2.setColor(new Color(0, 0, 0, 190));
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dy = -3; dy <= 3; dy++) {
                        if (dx != 0 || dy != 0) {
                            g2.drawString(titleText, tx + dx, ty + dy);
                        }
                    }
                }
                // Main title pass
                g2.setColor(Color.WHITE);
                g2.drawString(titleText, tx, ty);

                g2.dispose();
                return img;
            }

            @Override
            protected void paintComponent(Graphics g) {
                int W = getWidth(), H = getHeight();
                if (W <= 0 || H <= 0) return;
                if (wallCache == null || wallCache.getWidth() != W || wallCache.getHeight() != H) {
                    wallCache = buildWallImage(W, H);
                }
                g.drawImage(wallCache, 0, 0, this);
            }
        };

        panel.setOpaque(true);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

        JLabel highScore = makeBrickDisplayLabel("HIGH SCORE: " + model.getHighScore(), 280, 44, 18);
        panel.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentShown(ComponentEvent e) {
                highScore.setText("HIGH SCORE: " + model.getHighScore());
                highScore.repaint();
            }
        });

        panel.add(Box.createVerticalStrut(295));
        panel.add(makeBrickButton("PLAY", () -> {
            model.startLevel(1);
            if (controller != null) controller.switchToGame();
        }));
        panel.add(Box.createVerticalStrut(12));
        panel.add(makeBrickButton("INSTRUCTIONS", () -> {
            model.goToInstructions();
            showScreen("instructions");
        }));
        panel.add(Box.createVerticalStrut(18));
        panel.add(highScore);
        panel.add(Box.createVerticalStrut(12));
        panel.add(makeShadowLabel("PRESS T FOR TEST MENU", 15, new Color(245, 235, 190)));
        panel.add(Box.createVerticalGlue());
        return panel;
    }

    private JPanel createInstructionsScreen() {
        JPanel panel = new JPanel() {
            private BufferedImage wallCache;

            @Override
            protected void paintComponent(Graphics g) {
                int W = getWidth(), H = getHeight();
                if (W <= 0 || H <= 0) return;
                if (wallCache == null || wallCache.getWidth() != W || wallCache.getHeight() != H) {
                    wallCache = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D g2 = wallCache.createGraphics();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    drawBrickWall(g2, W, H);
                    drawWallTitle(g2, W, "HOW TO PLAY", 80);
                    g2.dispose();
                }
                g.drawImage(wallCache, 0, 0, this);
                // Semi-transparent dark backing behind the content block for readability
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setColor(new Color(0, 0, 0, 100));
                g2.fillRoundRect(80, 140, W - 160, H - 155, 16, 16);
                g2.dispose();
            }
        };
        panel.setOpaque(true);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

        final int totalPages = 3;
        final int[] pageIndex = {0};

        CardLayout pagesLayout = new CardLayout();
        JPanel pagesPanel = new JPanel(pagesLayout);
        pagesPanel.setOpaque(false);
        pagesPanel.setAlignmentX(Component.CENTER_ALIGNMENT);
        pagesPanel.setPreferredSize(new Dimension(640, 332));
        pagesPanel.setMaximumSize(new Dimension(640, 332));

        final int instructionHeadingSize = 20;
        final int instructionBodySize = 17;

        JPanel page1 = new JPanel();
        page1.setOpaque(false);
        page1.setLayout(new BoxLayout(page1, BoxLayout.Y_AXIS));
        page1.add(makeShadowLabel("GOAL", instructionHeadingSize, ACCENT_COLOR));
        page1.add(Box.createVerticalStrut(6));
        page1.add(makeShadowLabel("Clear all breakable bricks to advance to the next level.", instructionBodySize, TEXT_COLOR));
        page1.add(makeShadowLabel("Protect your lives by keeping the ball in play.", instructionBodySize, TEXT_COLOR));
        page1.add(makeShadowLabel("Darker bricks require multiple hits to break.", instructionBodySize, TEXT_COLOR));
        page1.add(Box.createVerticalStrut(18));
        page1.add(makeShadowLabel("CONTROLS", instructionHeadingSize, ACCENT_COLOR));
        page1.add(Box.createVerticalStrut(6));
        page1.add(makeShadowLabel("LEFT/RIGHT ARROWS or A/D  -  Move Paddle", instructionBodySize, TEXT_COLOR));
        page1.add(makeShadowLabel("SPACE  -  Launch Ball", instructionBodySize, TEXT_COLOR));
        page1.add(makeShadowLabel("SPACE  -  Detonate Bomb (when owned)", instructionBodySize, TEXT_COLOR));
        page1.add(makeShadowLabel("ALT  -  Pause / Resume", instructionBodySize, TEXT_COLOR));
        page1.add(makeShadowLabel("T  -  Open Test Menu", instructionBodySize, TEXT_COLOR));

        JPanel page2 = new JPanel();
        page2.setOpaque(false);
        page2.setLayout(new BoxLayout(page2, BoxLayout.Y_AXIS));
        page2.setAlignmentX(Component.LEFT_ALIGNMENT);
        page2.add(makeFullWidthHeading("POWER UPS", instructionHeadingSize, ACCENT_COLOR));
        page2.add(Box.createVerticalStrut(8));
        page2.add(makeInstructionItemPanel(makePowerUpModelIcon(GameModel.PowerUpType.BOMB), "Bomb", "Detonate with SPACE to clear nearby bricks."));
        page2.add(Box.createVerticalStrut(6));
        page2.add(makeInstructionItemPanel(makePowerUpModelIcon(GameModel.PowerUpType.EXTRA_LIFE), "Extra Life", "Adds one life to extend your run."));
        page2.add(Box.createVerticalStrut(6));
        page2.add(makeInstructionItemPanel(makePowerUpModelIcon(GameModel.PowerUpType.CATCH_AIM), "Catch + Aim", "Paddle catches the ball and player can aim before relaunch."));
        page2.add(Box.createVerticalStrut(6));
        page2.add(makeInstructionItemPanel(makePowerUpModelIcon(GameModel.PowerUpType.GHOST_BALL), "Double Ball", "Spawns a second active ball for faster clears."));

        JPanel page3 = new JPanel();
        page3.setOpaque(false);
        page3.setLayout(new BoxLayout(page3, BoxLayout.Y_AXIS));
        page3.setAlignmentX(Component.LEFT_ALIGNMENT);
        page3.add(makeFullWidthHeading("OBSTACLES", instructionHeadingSize, ACCENT_COLOR));
        page3.add(Box.createVerticalStrut(8));
        page3.add(makeInstructionItemPanel(makeObstacleModelIcon("reinforced"), "Unbreakable Bricks", "Unbreakable bricks are obstacles that cannot be destroyed."));
        page3.add(Box.createVerticalStrut(6));
        page3.add(makeInstructionItemPanel(makeAnimatedObstacleIcon("launcher"), "Launchers", "Launchers catch and redirect the ball at a briefly faster pace."));
        page3.add(Box.createVerticalStrut(6));
        page3.add(makeInstructionItemPanel(makeAnimatedObstacleIcon("portal"), "Portals", "If a ball enters the surface of a portal, it exits through the other."));

        JScrollPane page2Scroll = makeInstructionScrollPane(page2);
        JScrollPane page3Scroll = makeInstructionScrollPane(page3);
        JScrollPane[] scrollPages = {null, page2Scroll, page3Scroll};

        pagesPanel.add(page1, "p0");
        pagesPanel.add(page2Scroll, "p1");
        pagesPanel.add(page3Scroll, "p2");

        JLabel pageIndicator = makeShadowLabel("PAGE 1/3", 17, ACCENT_COLOR);
        JLabel navHint = makeShadowLabel("A/D OR L/R ARROWS TO SCROLL", 15, TEXT_COLOR);

        Runnable refreshPage = () -> {
            pagesLayout.show(pagesPanel, "p" + pageIndex[0]);
            pageIndicator.setText("PAGE " + (pageIndex[0] + 1) + "/" + totalPages);
            pageIndicator.repaint();
            JScrollPane current = scrollPages[pageIndex[0]];
            if (current != null) {
                current.getVerticalScrollBar().setValue(0);
            }
        };

        Runnable prevPage = () -> {
            if (pageIndex[0] > 0) {
                pageIndex[0]--;
                refreshPage.run();
            }
        };

        Runnable nextPage = () -> {
            if (pageIndex[0] < totalPages - 1) {
                pageIndex[0]++;
                refreshPage.run();
            }
        };

        Runnable scrollUp = () -> {
            JScrollPane current = scrollPages[pageIndex[0]];
            if (current == null) return;
            JScrollBar bar = current.getVerticalScrollBar();
            bar.setValue(Math.max(bar.getMinimum(), bar.getValue() - 26));
        };

        Runnable scrollDown = () -> {
            JScrollPane current = scrollPages[pageIndex[0]];
            if (current == null) return;
            JScrollBar bar = current.getVerticalScrollBar();
            bar.setValue(Math.min(bar.getMaximum(), bar.getValue() + 26));
        };

        panel.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentShown(ComponentEvent e) {
                pageIndex[0] = 0;
                refreshPage.run();
                panel.requestFocusInWindow();
            }
        });

        javax.swing.InputMap im = panel.getInputMap(javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
        javax.swing.ActionMap am = panel.getActionMap();
        im.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_LEFT, 0), "instrPrev");
        im.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_A, 0), "instrPrev");
        im.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_A, java.awt.event.InputEvent.SHIFT_DOWN_MASK), "instrPrev");
        im.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_RIGHT, 0), "instrNext");
        im.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_D, 0), "instrNext");
        im.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_D, java.awt.event.InputEvent.SHIFT_DOWN_MASK), "instrNext");
        im.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_UP, 0), "instrScrollUp");
        im.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_W, 0), "instrScrollUp");
        im.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_W, java.awt.event.InputEvent.SHIFT_DOWN_MASK), "instrScrollUp");
        im.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_DOWN, 0), "instrScrollDown");
        im.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_S, 0), "instrScrollDown");
        im.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_S, java.awt.event.InputEvent.SHIFT_DOWN_MASK), "instrScrollDown");
        im.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_T, 0), "instrTestMenu");
        im.put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_T, java.awt.event.InputEvent.SHIFT_DOWN_MASK), "instrTestMenu");
        am.put("instrPrev", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                prevPage.run();
            }
        });
        am.put("instrNext", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                nextPage.run();
            }
        });
        am.put("instrScrollUp", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                scrollUp.run();
            }
        });
        am.put("instrScrollDown", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                scrollDown.run();
            }
        });
        am.put("instrTestMenu", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (controller != null) {
                    controller.openTestMenuFromShortcut();
                } else {
                    model.goToTestMenu();
                    showScreen("test");
                }
            }
        });

        panel.add(Box.createVerticalStrut(148));
        panel.add(pagesPanel);
        panel.add(Box.createVerticalStrut(8));
        panel.add(pageIndicator);
        panel.add(Box.createVerticalStrut(4));
        panel.add(navHint);
        panel.add(Box.createVerticalStrut(10));
        panel.add(makeBrickButton("BACK", () -> {
            if (model.getGameState() == GameModel.GameState.PAUSED) {
                showScreen("paused");
            } else {
                model.returnToStartMenu();
                showScreen("start");
            }
        }));
        panel.add(Box.createVerticalStrut(12));

        refreshPage.run();

        return panel;
    }

    private JPanel createTestMenuScreen() {
        JPanel panel = createScreenPanel();
        panel.setLayout(new java.awt.BorderLayout());

        JPanel content = createScreenPanel();
        content.setBorder(BorderFactory.createEmptyBorder(18, 0, 18, 0));

        content.add(makeLabel("TEST MENU", 36, TEXT_COLOR));
        content.add(Box.createVerticalStrut(14));

        content.add(makeLabel("LEVELS", 18, ACCENT_COLOR));
        content.add(Box.createVerticalStrut(8));
        content.add(makeButton("LEVEL 1", () -> {
            if (controller != null) {
                controller.selectTestLevel(1);
            } else {
                model.startLevel(1);
            }
        }));
        content.add(Box.createVerticalStrut(8));
        content.add(makeButton("LEVEL 2", () -> {
            if (controller != null) {
                controller.selectTestLevel(2);
            } else {
                model.startLevel(2);
            }
        }));
        content.add(Box.createVerticalStrut(8));
        content.add(makeButton("LEVEL 3", () -> {
            if (controller != null) {
                controller.selectTestLevel(3);
            } else {
                model.startLevel(3);
            }
        }));
        content.add(Box.createVerticalStrut(12));

        content.add(makeLabel("POWER-UPS", 18, ACCENT_COLOR));
        content.add(Box.createVerticalStrut(8));
        content.add(makeButton("TEST BOMB", () -> activateTestPowerUp(GameModel.PowerUpType.BOMB)));
        content.add(Box.createVerticalStrut(8));
        content.add(makeButton("TEST EXTRA LIFE", () -> activateTestPowerUp(GameModel.PowerUpType.EXTRA_LIFE)));
        content.add(Box.createVerticalStrut(8));
        content.add(makeButton("TEST CATCH + AIM", () -> activateTestPowerUp(GameModel.PowerUpType.CATCH_AIM)));
        content.add(Box.createVerticalStrut(8));
        content.add(makeButton("TEST DOUBLE BALL", () -> activateTestPowerUp(GameModel.PowerUpType.GHOST_BALL)));
        content.add(Box.createVerticalStrut(12));

        content.add(makeLabel("MENUS", 18, ACCENT_COLOR));
        content.add(Box.createVerticalStrut(8));
        content.add(makeButton("START MENU", () -> {
            model.returnToStartMenu();
            showScreen("start");
        }));
        content.add(Box.createVerticalStrut(8));
        content.add(makeButton("INSTRUCTIONS", () -> {
            model.goToInstructions();
            showScreen("instructions");
        }));
        content.add(Box.createVerticalStrut(8));
        content.add(makeButton("GAME OVER MENU", () -> {
            model.goToGameOverMenu();
            showScreen("gameover");
        }));
        content.add(Box.createVerticalStrut(8));
        content.add(makeButton("WIN MENU", () -> {
            model.goToWinMenu();
            showScreen("win");
        }));
        content.add(Box.createVerticalStrut(12));

        content.add(makeLabel("TOOLS", 18, ACCENT_COLOR));
        content.add(Box.createVerticalStrut(8));
        content.add(makeButton("FONT OPTIONS", this::showFontOptionsDialog));
        content.add(Box.createVerticalStrut(16));

        content.add(makeButton("BACK", () -> {
            if (controller != null) {
                controller.handleTestMenuBack();
            } else {
                model.returnToStartMenu();
                showScreen("start");
            }
        }));

        JPanel centeredContent = new JPanel();
        centeredContent.setOpaque(false);
        centeredContent.setLayout(new BoxLayout(centeredContent, BoxLayout.X_AXIS));
        centeredContent.setBorder(BorderFactory.createEmptyBorder(16, 24, 16, 24));
        centeredContent.add(Box.createHorizontalGlue());
        centeredContent.add(content);
        centeredContent.add(Box.createHorizontalGlue());

        JScrollPane scrollPane = new JScrollPane(
                centeredContent,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.getVerticalScrollBar().setUnitIncrement(24);
        scrollPane.getVerticalScrollBar().setOpaque(false);

        panel.add(scrollPane, java.awt.BorderLayout.CENTER);

        return panel;
    }

    private void activateTestPowerUp(GameModel.PowerUpType type) {
        if (controller != null) {
            controller.grantTestPowerUp(type);
            return;
        }

        model.startLevel(1);
        model.grantPowerUpForTesting(type);
    }

    private void showFontOptionsDialog() {
        String[] curatedFamilies = getCuratedFontFamilies();

        JPanel listPanel = new JPanel();
        listPanel.setBackground(new Color(12, 12, 12));
        listPanel.setLayout(new BoxLayout(listPanel, BoxLayout.Y_AXIS));

        JLabel header = new JLabel("Curated Font Preview", SwingConstants.CENTER);
        header.setAlignmentX(Component.CENTER_ALIGNMENT);
        header.setForeground(new Color(255, 220, 80));
        header.setFont(new Font(UI_FONT, Font.PLAIN, 18));
        listPanel.add(Box.createVerticalStrut(8));
        listPanel.add(header);
        listPanel.add(Box.createVerticalStrut(8));

        for (String family : curatedFamilies) {
            JPanel row = new JPanel();
            row.setBackground(new Color(20, 20, 20));
            row.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(60, 60, 60)),
                    BorderFactory.createEmptyBorder(8, 10, 8, 10)));
            row.setLayout(new BoxLayout(row, BoxLayout.Y_AXIS));

            JLabel name = new JLabel(family);
            name.setForeground(new Color(255, 255, 180));
            name.setFont(new Font(Font.MONOSPACED, Font.BOLD, 14));

            JLabel preview = new JLabel("BRICK BREAKER  |  CATCH + PORTAL  |  012345");
            preview.setForeground(Color.WHITE);
            preview.setFont(new Font(family, Font.BOLD, 26));

            row.add(name);
            row.add(Box.createVerticalStrut(5));
            row.add(preview);

            listPanel.add(row);
            listPanel.add(Box.createVerticalStrut(8));
        }

        JScrollPane scrollPane = new JScrollPane(listPanel);
        scrollPane.setPreferredSize(new Dimension(760, 520));
        scrollPane.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        JScrollBar horizontalBar = scrollPane.getHorizontalScrollBar();
        horizontalBar.setUnitIncrement(16);

        JDialog dialog = new JDialog();
        dialog.setTitle("Font Preview (Curated " + curatedFamilies.length + ")");
        dialog.setModal(true);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.setContentPane(scrollPane);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private String[] getCuratedFontFamilies() {
        String[] available = GraphicsEnvironment
                .getLocalGraphicsEnvironment()
                .getAvailableFontFamilyNames();
        Arrays.sort(available, String.CASE_INSENSITIVE_ORDER);

        String[] priorityNames = {
                "Bahnschrift",
                "Franklin Gothic Medium",
                "Impact",
                "Segoe UI",
                "Segoe UI Black",
                "Segoe UI Semibold",
                "Trebuchet MS",
                "Verdana",
                "Tahoma",
                "Arial Black",
                "Century Gothic",
                "Tw Cen MT",
                "Rockwell"
        };

        String[] thematicKeywords = {
                "black",
                "bold",
                "condensed",
                "impact",
                "gothic",
                "headline",
                "display",
                "narrow",
                "heavy",
                "sans"
        };

        List<String> curated = new ArrayList<>();

        for (String preferred : priorityNames) {
            for (String family : available) {
                if (family.equalsIgnoreCase(preferred) && !curated.contains(family)) {
                    curated.add(family);
                }
            }
        }

        for (String family : available) {
            if (curated.contains(family)) {
                continue;
            }
            String lower = family.toLowerCase(Locale.ROOT);
            for (String keyword : thematicKeywords) {
                if (lower.contains(keyword)) {
                    curated.add(family);
                    break;
                }
            }
            if (curated.size() >= 18) {
                break;
            }
        }

        if (curated.isEmpty()) {
            curated.add("Dialog");
            curated.add("SansSerif");
            curated.add("Monospaced");
        }

        return curated.toArray(String[]::new);
    }

    private JPanel createPausedScreen() {
        JPanel panel = new JPanel() {
            private BufferedImage wallCache;

            @Override
            protected void paintComponent(Graphics g) {
                int W = getWidth(), H = getHeight();
                if (W <= 0 || H <= 0) return;
                if (wallCache == null || wallCache.getWidth() != W || wallCache.getHeight() != H) {
                    wallCache = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D g2 = wallCache.createGraphics();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    drawBrickWallLarge(g2, W, H);
                    drawWallTitle(g2, W, "PAUSED", 92);
                    g2.dispose();
                }
                g.drawImage(wallCache, 0, 0, this);
            }
        };
        panel.setOpaque(true);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        int closeStepY = CLOSE_WALL_BRICK_H + CLOSE_WALL_MORTAR;
        int centeredRowGap = (closeStepY * 2) - CLOSE_WALL_BRICK_H;
        panel.add(Box.createVerticalStrut(closeStepY * 4));
        panel.add(makeBrickTextButton("RESUME", () -> {
            if (controller != null) controller.resumeGame();
        }, CLOSE_WALL_BRICK_W, CLOSE_WALL_BRICK_H, 24));
        panel.add(Box.createVerticalStrut(centeredRowGap));
        panel.add(makeBrickTextButton("INSTRUCTIONS", () -> showScreen("instructions"), CLOSE_WALL_BRICK_W, CLOSE_WALL_BRICK_H, 24));
        panel.add(Box.createVerticalStrut(centeredRowGap));
        panel.add(makeBrickTextButton("MAIN MENU", () -> {
            model.returnToStartMenu();
            if (controller != null) controller.switchToMenu();
        }, CLOSE_WALL_BRICK_W, CLOSE_WALL_BRICK_H, 24));
        panel.add(Box.createVerticalGlue());

        return panel;
    }

    private JPanel createGameOverScreen() {
        JLabel scoreLabel = makeShadowLabel("SCORE: " + model.getScore(), 24, TEXT_COLOR);
        scoreLabel.setPreferredSize(new Dimension(CLOSE_WALL_BRICK_W, CLOSE_WALL_BRICK_H));
        scoreLabel.setMaximumSize(new Dimension(CLOSE_WALL_BRICK_W, CLOSE_WALL_BRICK_H));

        JPanel panel = new JPanel() {
            private BufferedImage wallCache;

            @Override
            protected void paintComponent(Graphics g) {
                int W = getWidth(), H = getHeight();
                if (W <= 0 || H <= 0) return;
                if (wallCache == null || wallCache.getWidth() != W || wallCache.getHeight() != H) {
                    wallCache = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D g2 = wallCache.createGraphics();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    drawBrickWallLarge(g2, W, H);
                    drawWallTitle(g2, W, "GAME OVER", 92);
                    g2.dispose();
                }
                g.drawImage(wallCache, 0, 0, this);
            }
        };
        panel.setOpaque(true);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

        panel.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentShown(ComponentEvent e) {
                scoreLabel.setText("SCORE: " + model.getScore());
            }
        });

        int closeStepY = CLOSE_WALL_BRICK_H + CLOSE_WALL_MORTAR;
        int centeredRowGap = (closeStepY * 2) - CLOSE_WALL_BRICK_H;
        panel.add(Box.createVerticalStrut(closeStepY * 2));
        panel.add(scoreLabel);
        panel.add(Box.createVerticalStrut(closeStepY * 2 - CLOSE_WALL_BRICK_H));
        panel.add(makeBrickTextButton("PLAY AGAIN", () -> {
            model.startLevel(1);
            if (controller != null) controller.switchToGame();
        }, CLOSE_WALL_BRICK_W, CLOSE_WALL_BRICK_H, 24));
        panel.add(Box.createVerticalStrut(centeredRowGap));
        panel.add(makeBrickTextButton("MAIN MENU", () -> {
            model.returnToStartMenu();
            if (controller != null) controller.switchToMenu();
        }, CLOSE_WALL_BRICK_W, CLOSE_WALL_BRICK_H, 24));
        panel.add(Box.createVerticalGlue());

        return panel;
    }

    private JPanel createWinScreen() {
        JLabel scoreLabel = makeShadowLabel("SCORE: " + model.getScore(), 24, TEXT_COLOR);
        scoreLabel.setPreferredSize(new Dimension(CLOSE_WALL_BRICK_W, CLOSE_WALL_BRICK_H));
        scoreLabel.setMaximumSize(new Dimension(CLOSE_WALL_BRICK_W, CLOSE_WALL_BRICK_H));

        JPanel panel = new JPanel() {
            private BufferedImage wallCache;

            @Override
            protected void paintComponent(Graphics g) {
                int W = getWidth(), H = getHeight();
                if (W <= 0 || H <= 0) return;
                if (wallCache == null || wallCache.getWidth() != W || wallCache.getHeight() != H) {
                    wallCache = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D g2 = wallCache.createGraphics();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    drawBrickWallLarge(g2, W, H);
                    drawWallTitle(g2, W, "YOU WIN!", 92);
                    g2.dispose();
                }
                g.drawImage(wallCache, 0, 0, this);
            }
        };
        panel.setOpaque(true);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

        panel.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentShown(ComponentEvent e) {
                scoreLabel.setText("SCORE: " + model.getScore());
            }
        });

        int closeStepY = CLOSE_WALL_BRICK_H + CLOSE_WALL_MORTAR;
        int centeredRowGap = (closeStepY * 2) - CLOSE_WALL_BRICK_H;
        panel.add(Box.createVerticalStrut(closeStepY * 2));
        panel.add(scoreLabel);
        panel.add(Box.createVerticalStrut(closeStepY * 2 - CLOSE_WALL_BRICK_H));
        panel.add(makeBrickTextButton("PLAY AGAIN", () -> {
            model.startLevel(1);
            if (controller != null) controller.switchToGame();
        }, CLOSE_WALL_BRICK_W, CLOSE_WALL_BRICK_H, 24));
        panel.add(Box.createVerticalStrut(centeredRowGap));
        panel.add(makeBrickTextButton("MAIN MENU", () -> {
            model.returnToStartMenu();
            if (controller != null) controller.switchToMenu();
        }, CLOSE_WALL_BRICK_W, CLOSE_WALL_BRICK_H, 24));
        panel.add(Box.createVerticalGlue());

        return panel;
    }
}
