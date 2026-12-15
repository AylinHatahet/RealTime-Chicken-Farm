package ciftlik.gui;

import ciftlik.core.FeederMonitor;
import ciftlik.core.Simulation;
import ciftlik.core.SimulationListener;
import ciftlik.core.SimulationResult;
import ciftlik.model.ChickenSnapshot;
import ciftlik.model.ChickenSpec;
import ciftlik.model.ChickenState;
import ciftlik.model.DataSet;
import ciftlik.model.SimulationEvent;
import ciftlik.model.Snapshot;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** Ana pencere: 10 tavuk paneli, yemlik/kuyruk bilgisi ve olay günlüğü. */
public final class MainFrame extends JFrame {

    private final JComboBox<DataSet> dataSetBox = new JComboBox<>(DataSet.values());
    private final JCheckBox strictBox = new JCheckBox("Katı deadline (yerken de ölebilir)");
    private final JButton startButton = new JButton("Başlat");
    private final JButton chartButton = new JButton("Grafiği göster");
    private final JLabel clockLabel = new JLabel();
    private final JLabel feederLabel = new JLabel(" ");
    private final JLabel queueLabel = new JLabel(" ");
    private final JPanel grid = new JPanel(new GridLayout(2, 5, 6, 6));
    private final JTextArea logArea = new JTextArea(8, 100);
    private final List<ChickenPanel> panels = new ArrayList<>();

    private transient Simulation simulation;
    private transient Snapshot snapshot;
    private transient SimulationResult result;
    private long snapshotNanos;
    private boolean running;
    private int generation;   // eski koşumdan gelen gecikmiş mesajları ayıklar

    public MainFrame(DataSet initialSet, boolean strict) {
        super("Tavuk Çiftliği - Kesintili EDF Simülasyonu");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        dataSetBox.setSelectedItem(initialSet);
        strictBox.setSelected(strict);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 4));
        controls.add(dataSetBox);
        controls.add(strictBox);
        controls.add(startButton);
        controls.add(chartButton);
        clockLabel.setFont(clockLabel.getFont().deriveFont(Font.BOLD, 18f));
        controls.add(clockLabel);

        JPanel header = new JPanel(new GridLayout(0, 1));
        header.add(controls);
        feederLabel.setFont(feederLabel.getFont().deriveFont(Font.BOLD, 14f));
        feederLabel.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 0));
        queueLabel.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 0));
        header.add(feederLabel);
        header.add(queueLabel);

        grid.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        logArea.setEditable(false);
        logArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));

        add(header, BorderLayout.NORTH);
        add(grid, BorderLayout.CENTER);
        add(new JScrollPane(logArea), BorderLayout.SOUTH);

        startButton.addActionListener(e -> startSimulation());
        chartButton.addActionListener(e -> showChart());
        dataSetBox.addActionListener(e -> resetView());
        // Saniye vuruşları arasında çubukları akıcı ilerletir (20 kare/sn).
        new Timer(50, e -> refresh()).start();

        resetView();
        // Küçük ekranlarda pencere ekrana sığacak şekilde küçültülür.
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setSize(Math.min(1500, screen.width), Math.min(900, screen.height));
        setLocationRelativeTo(null);
    }

    /** Panelleri seçili veri setine göre sıfırlar. */
    private void resetView() {
        if (running) {
            return;
        }
        grid.removeAll();
        panels.clear();
        for (ChickenSpec spec : selectedSet().specs()) {
            ChickenPanel panel = new ChickenPanel(spec);
            panel.render(new ChickenSnapshot(spec, ChickenState.TOK, 0, spec.t(),
                    spec.s(), -1, 0, 0), 0);
            panels.add(panel);
            grid.add(panel);
        }
        snapshot = null;
        result = null;
        chartButton.setEnabled(false);
        clockLabel.setText("Zaman: 0 / " + Simulation.DURATION_SECONDS + " sn");
        feederLabel.setText("Yemlik (0/" + FeederMonitor.CAPACITY + "): boş");
        queueLabel.setText("EDF bekleme kuyruğu: boş");
        logArea.setText("");
        grid.revalidate();
        grid.repaint();
    }

    public void startSimulation() {
        if (running) {
            return;
        }
        resetView();
        running = true;
        setControlsEnabled(false);
        final int run = ++generation;
        simulation = new Simulation(selectedSet().specs(), 1000, strictBox.isSelected(),
                new SimulationListener() {
                    // Saat thread'inden gelen veriler Swing thread'ine aktarılır.
                    @Override
                    public void onSecond(Snapshot s) {
                        SwingUtilities.invokeLater(() -> {
                            if (run == generation) {
                                apply(s);
                            }
                        });
                    }

                    @Override
                    public void onFinished(SimulationResult r) {
                        SwingUtilities.invokeLater(() -> {
                            if (run == generation) {
                                finish(r);
                            }
                        });
                    }
                });
        simulation.start();
    }

    private void apply(Snapshot s) {
        snapshot = s;
        snapshotNanos = System.nanoTime();
        clockLabel.setText("Zaman: " + s.time() + " / " + Simulation.DURATION_SECONDS + " sn");
        feederLabel.setText("Yemlik (" + s.eating().size() + "/" + FeederMonitor.CAPACITY + "): "
                + describe(s, s.eating(), ", "));
        queueLabel.setText("EDF bekleme kuyruğu: " + describe(s, s.queue(), "  →  "));
        for (SimulationEvent event : s.events()) {
            logArea.append(event + "\n");
        }
        logArea.setCaretPosition(logArea.getDocument().getLength());
        refresh();
    }

    private static String describe(Snapshot s, List<Integer> ids, String separator) {
        if (ids.isEmpty()) {
            return "boş";
        }
        return ids.stream()
                .map(id -> "Tavuk " + id + " (D=" + s.chickens().get(id).deadline() + ")")
                .collect(Collectors.joining(separator));
    }

    private void refresh() {
        if (snapshot == null) {
            return;
        }
        double fraction = running
                ? Math.min(1.0, (System.nanoTime() - snapshotNanos) / 1_000_000_000.0) : 0;
        for (int i = 0; i < panels.size(); i++) {
            panels.get(i).render(snapshot.chickens().get(i), fraction);
        }
    }

    /** 90 saniye dolunca: özet yazdır, dosyaları kaydet ve grafiği otomatik aç. */
    private void finish(SimulationResult r) {
        result = r;
        running = false;
        setControlsEnabled(true);
        chartButton.setEnabled(true);
        refresh();
        System.out.println(r.summary());
        Path folder = Path.of("ciktilar",
                selectedSet().key() + (strictBox.isSelected() ? "-kati" : ""));
        try {
            r.export(folder);
            createChart().savePng(folder.resolve("grafik.png"));
            logArea.append("Simülasyon bitti. Kayıtlar: " + folder.toAbsolutePath() + "\n");
        } catch (IOException e) {
            logArea.append("Dosyalar kaydedilemedi: " + e.getMessage() + "\n");
        }
        showChart();
    }

    private ChartPanel createChart() {
        return new ChartPanel(result, "Doygunluk - Zaman Grafiği | " + selectedSet()
                + (strictBox.isSelected() ? " | katı deadline" : ""));
    }

    private void showChart() {
        if (result == null) {
            return;
        }
        JFrame frame = new JFrame("90 Saniyelik Doygunluk Grafiği");
        frame.add(createChart());
        frame.pack();
        frame.setLocationRelativeTo(this);
        frame.setVisible(true);
    }

    private void setControlsEnabled(boolean enabled) {
        startButton.setEnabled(enabled);
        dataSetBox.setEnabled(enabled);
        strictBox.setEnabled(enabled);
    }

    private DataSet selectedSet() {
        return (DataSet) dataSetBox.getSelectedItem();
    }
}
