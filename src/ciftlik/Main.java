package ciftlik;

import ciftlik.core.Simulation;
import ciftlik.core.SimulationListener;
import ciftlik.core.SimulationResult;
import ciftlik.gui.ChartPanel;
import ciftlik.gui.MainFrame;
import ciftlik.model.DataSet;
import ciftlik.model.SimulationEvent;
import ciftlik.model.Snapshot;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Giriş noktası.
 *
 * <pre>
 *   java -jar TavukCiftligi.jar                  arayüzü açar
 *   --set=degistirilmis                          değiştirilmiş veri seti
 *   --kati                                       katı deadline yorumu
 *   --otomatik                                   arayüz açılır açılmaz başlatır
 *   --konsol                                     arayüzsüz, hızlı test (dosya üretir)
 * </pre>
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) throws Exception {
        List<String> options = Arrays.asList(args);
        DataSet set = options.contains("--set=degistirilmis") ? DataSet.DEGISTIRILMIS : DataSet.ORIJINAL;
        boolean strict = options.contains("--kati");

        if (options.contains("--konsol")) {
            runConsole(set, strict);
            return;
        }
        UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        SwingUtilities.invokeLater(() -> {
            MainFrame frame = new MainFrame(set, strict);
            frame.setVisible(true);
            if (options.contains("--otomatik")) {
                frame.startSimulation();
            }
        });
    }

    private static void runConsole(DataSet set, boolean strict) throws InterruptedException {
        Path folder = Path.of("ciktilar", set.key() + (strict ? "-kati" : ""));
        Simulation simulation = new Simulation(set.specs(), 0, strict, new SimulationListener() {
            @Override
            public void onSecond(Snapshot snapshot) {
                for (SimulationEvent event : snapshot.events()) {
                    System.out.println(event);
                }
            }

            @Override
            public void onFinished(SimulationResult result) {
                System.out.println(result.summary());
                try {
                    result.export(folder);
                    new ChartPanel(result, "Doygunluk - Zaman Grafiği | " + set
                            + (strict ? " | katı deadline" : "")).savePng(folder.resolve("grafik.png"));
                } catch (IOException e) {
                    System.err.println("Dosyalar kaydedilemedi: " + e.getMessage());
                }
            }
        });
        simulation.start();
        simulation.await();
    }
}
