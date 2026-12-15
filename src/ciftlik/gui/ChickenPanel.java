package ciftlik.gui;

import ciftlik.model.ChickenSnapshot;
import ciftlik.model.ChickenSpec;
import ciftlik.model.ChickenState;
import java.awt.Color;
import java.awt.Font;
import java.awt.GridLayout;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingConstants;
import javax.swing.plaf.basic.BasicProgressBarUI;

/** Tek bir tavuğun paneli: durum metni, arka plan rengi ve üç ilerleme çubuğu. */
final class ChickenPanel extends JPanel {

    private static final int SCALE = 1000;   // akıcı animasyon için ince çözünürlük
    private static final Color DEATH_ACTIVE = new Color(0xC62828);
    private static final Color DEATH_IDLE = new Color(0x757575);

    private final JLabel title = new JLabel("", SwingConstants.CENTER);
    private final JLabel status = new JLabel("", SwingConstants.CENTER);
    private final JLabel info = new JLabel("", SwingConstants.CENTER);
    private final JProgressBar eatingBar = createBar(new Color(0x2E7D32));
    private final JProgressBar satietyBar = createBar(new Color(0x1565C0));
    private final JProgressBar deathBar = createBar(DEATH_IDLE);
    private final JLabel[] captions = {
        new JLabel("Yeme ilerlemesi"), new JLabel("Kalan tokluk"), new JLabel("Ölüm eşiği geri sayımı")
    };

    ChickenPanel(ChickenSpec spec) {
        super(new GridLayout(0, 1, 0, 2));
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.LINE_COLORS[spec.id()], 3),
                BorderFactory.createEmptyBorder(4, 8, 6, 8)));
        title.setText(spec.name() + "  (C=" + spec.c() + " T=" + spec.t() + " S=" + spec.s() + ")");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 13f));
        status.setFont(status.getFont().deriveFont(Font.BOLD, 20f));
        info.setFont(info.getFont().deriveFont(Font.PLAIN, 11f));
        add(title);
        add(status);
        add(captions[0]);
        add(eatingBar);
        add(captions[1]);
        add(satietyBar);
        add(captions[2]);
        add(deathBar);
        add(info);
    }

    /**
     * @param fraction son saniye vuruşundan beri geçen süre (0..1); çubuklar
     *                 saniyeler arasında akıcı hareket etsin diye kullanılır
     */
    void render(ChickenSnapshot c, double fraction) {
        ChickenSpec spec = c.spec();
        ChickenState state = c.state();
        setBackground(Theme.background(state));
        Color fg = Theme.foreground(state);
        for (JLabel label : new JLabel[] {title, status, info, captions[0], captions[1], captions[2]}) {
            label.setForeground(fg);
        }
        status.setText(state.label());

        boolean eating = state == ChickenState.YIYOR;

        double eaten = eating ? c.eaten() + fraction : 0;
        set(eatingBar, eaten / spec.c(),
                eating ? c.eaten() + " / " + spec.c() + " sn" : "-");

       double satiety = switch (state) {
            case TOK -> Math.max(0, c.satietyLeft() - fraction);
            case YIYOR -> Math.min(spec.t(), (c.eaten() + fraction) * spec.t() / spec.c());
            default -> 0;
        };
        String satietyText = switch (state) {
            case TOK -> Math.max(0, c.satietyLeft()) + " / " + spec.t() + " sn";
            case YIYOR -> (int) Math.round(satiety) + " / " + spec.t() + " sn (doluyor)";
            default -> "-";
        };
        set(satietyBar, satiety / spec.t(), satietyText);
        double countdown = switch (state) {
            case ACIKTI -> c.countdown() - fraction;
            case OLU -> 0;
            default -> c.countdown();
        };
        String deathText = switch (state) {
            case ACIKTI -> c.countdown() + " / " + spec.s() + " sn";
            case YIYOR -> "durdu: " + c.countdown() + " sn";
            case TOK -> "beklemede (S=" + spec.s() + ")";
            case OLU -> "0 sn";
        };
        // Sayaç yalnızca aç tavukta işler (kırmızı); diğer durumlarda gri gösterilir.
        deathBar.setForeground(state == ChickenState.ACIKTI ? DEATH_ACTIVE : DEATH_IDLE);
        set(deathBar, countdown / spec.s(), deathText);

        info.setText("Mutlak D: " + (c.deadline() < 0 ? "-" : "t=" + c.deadline())
                + "   Öğün: " + c.meals() + "   Kovulma: " + c.preemptions());
    }

    private static void set(JProgressBar bar, double ratio, String text) {
        bar.setValue((int) Math.round(Math.max(0, Math.min(1, ratio)) * SCALE));
        bar.setString(text);
    }

    private static JProgressBar createBar(Color color) {
        JProgressBar bar = new JProgressBar(0, SCALE);
        // Tüm işletim sistemlerinde aynı görünüm için temel UI kullanılır.
        bar.setUI(new BasicProgressBarUI() {
            @Override
            protected Color getSelectionForeground() {
                return Color.WHITE;
            }

            @Override
            protected Color getSelectionBackground() {
                return Color.BLACK;
            }
        });
        bar.setForeground(color);
        bar.setBackground(Color.WHITE);
        bar.setStringPainted(true);
        bar.setFont(bar.getFont().deriveFont(Font.BOLD, 11f));
        return bar;
    }
}
