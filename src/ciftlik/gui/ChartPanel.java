package ciftlik.gui;

import ciftlik.core.SatietyRecorder;
import ciftlik.core.SimulationResult;

import javax.imageio.ImageIO;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/** Zaman (0-90 sn) / Doygunluk (-%100 .. +%100) çizgi grafiği. */
public final class ChartPanel extends JPanel {

    private static final int LEFT = 75, RIGHT = 190, TOP = 50, BOTTOM = 60;

    private final transient SimulationResult result;
    private final String title;

    public ChartPanel(SimulationResult result, String title) {
        this.result = result;
        this.title = title;
        setPreferredSize(new Dimension(1200, 700));
        setBackground(Color.WHITE);
    }

    /** Grafiği 2 kat çözünürlükte PNG olarak kaydeder (ekran gerektirmez). */
    public void savePng(Path file) throws IOException {
        Dimension size = getPreferredSize();
        BufferedImage image = new BufferedImage(size.width * 2, size.height * 2,
                BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.scale(2, 2);
        draw(g, size.width, size.height);
        g.dispose();
        ImageIO.write(image, "png", file.toFile());
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        draw(g, getWidth(), getHeight());
        g.dispose();
    }

    private void draw(Graphics2D g, int width, int height) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, width, height);

        SatietyRecorder data = result.recorder();
        int duration = data.duration();
        int w = width - LEFT - RIGHT;
        int h = height - TOP - BOTTOM;

        // Açlık bölgesi (0'ın altı) hafif kırmızı
        g.setColor(new Color(255, 235, 238));
        g.fillRect(LEFT, TOP + h / 2, w, h - h / 2);

        drawAxes(g, duration, w, h);

        for (int i = 0; i < data.chickenCount(); i++) {
            Path2D line = new Path2D.Double();
            line.moveTo(x(0, duration, w), y(data.value(i, 0), h));
            for (int t = 1; t <= duration; t++) {
                line.lineTo(x(t, duration, w), y(data.value(i, t), h));
            }
            g.setColor(Theme.LINE_COLORS[i]);
            g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(line);
        }
        drawDeaths(g, data, duration, w, h);
        drawLegend(g, data.chickenCount(), width);

        g.setColor(Color.BLACK);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 17));
        g.drawString(title, LEFT, 30);
    }

    private void drawAxes(Graphics2D g, int duration, int w, int h) {
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        FontMetrics fm = g.getFontMetrics();
        g.setStroke(new BasicStroke(1f));
        for (int percent = -100; percent <= 100; percent += 25) {
            int py = (int) y(percent, h);
            g.setColor(percent == 0 ? Color.DARK_GRAY : new Color(0xD0D0D0));
            g.drawLine(LEFT, py, LEFT + w, py);
            String label = (percent > 0 ? "+" : "") + percent + "%";
            g.setColor(Color.BLACK);
            g.drawString(label, LEFT - 8 - fm.stringWidth(label), py + 4);
        }
        for (int t = 0; t <= duration; t += 5) {
            int px = (int) x(t, duration, w);
            g.setColor(new Color(0xE4E4E4));
            g.drawLine(px, TOP, px, TOP + h);
            g.setColor(Color.BLACK);
            String label = String.valueOf(t);
            g.drawString(label, px - fm.stringWidth(label) / 2, TOP + h + 18);
        }
        g.setColor(Color.BLACK);
        g.drawRect(LEFT, TOP, w, h);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        g.drawString("Zaman (sn)", LEFT + w / 2 - 35, TOP + h + 42);
        AffineTransform original = g.getTransform();
        g.rotate(-Math.PI / 2);
        g.drawString("Doygunluk (%)   -100 = açlıktan ölüm, +100 = tam tok",
                -(TOP + h / 2 + 175), 18);
        g.setTransform(original);
    }

    /** Ölüm anlarını çarpı işareti ve etiketle gösterir. */
    private void drawDeaths(Graphics2D g, SatietyRecorder data, int duration, int w, int h) {
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
        // Ölümler zamana göre sıralanır; yakın etiketler üst üste binmesin diye basamaklanır.
        List<Integer> dead = IntStream.range(0, data.chickenCount()).boxed()
                .filter(i -> result.deathTime(i) >= 0)
                .sorted(Comparator.comparingInt(result::deathTime)).toList();
        int level = 0;
        int previous = -100;
        for (int i : dead) {
            int t = result.deathTime(i);
            level = t - previous < 6 ? level + 1 : 0;
            previous = t;
            int px = (int) x(t, duration, w);
            int py = (int) y(-100, h);
            g.setColor(Theme.LINE_COLORS[i]);
            g.setStroke(new BasicStroke(3f));
            g.drawLine(px - 5, py - 5, px + 5, py + 5);
            g.drawLine(px - 5, py + 5, px + 5, py - 5);
            g.drawString("T" + i + " öldü (t=" + t + ")", px + 4, py - 10 - 15 * level);
        }
    }

    private void drawLegend(Graphics2D g, int count, int width) {
        int lx = width - RIGHT + 20;
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        for (int i = 0; i < count; i++) {
            int ly = TOP + 10 + i * 24;
            g.setColor(Theme.LINE_COLORS[i]);
            g.fillRect(lx, ly - 6, 26, 5);
            g.setColor(Color.BLACK);
            int death = result.deathTime(i);
            g.drawString("Tavuk " + i + (death < 0 ? "" : " (ölü t=" + death + ")"), lx + 34, ly);
        }
        g.drawString("✕ : ölüm anı", lx, TOP + 10 + count * 24 + 8);
    }

    private static double x(int t, int duration, int w) {
        return LEFT + (double) t * w / duration;
    }

    private static double y(double percent, int h) {
        return TOP + (100 - percent) / 200.0 * h;
    }
}
