package it.unina.multicloud.boundary;

import java.sql.SQLException;
import java.util.List;

import it.unina.multicloud.control.ReportController;
import it.unina.multicloud.entity.Report;
import it.unina.multicloud.entity.Utente;
import javafx.geometry.Insets;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

class ReportView extends VBox {

    private final Utente utente;
    private final ReportController report = new ReportController();
    private final Label valBrani = new Label();
    private final Label valAlbum = new Label();
    private final Label valPlaylist = new Label();
    private final Label valMedia = new Label();
    private final BarChart<String, Number> grafico;

    ReportView(Utente utente) {
        this.utente = utente;
        setSpacing(16);
        setPadding(new Insets(10));

        HBox statistiche = new HBox(14,
                statistica(valBrani, "Brani pubblicati"),
                statistica(valAlbum, "Album creati"),
                statistica(valPlaylist, "Playlist possedute"),
                statistica(valMedia, "Recensioni medie per elemento"));

        CategoryAxis x = new CategoryAxis();
        NumberAxis y = new NumberAxis();
        grafico = new BarChart<>(x, y);
        grafico.setTitle("Il mio report");
        grafico.setLegendVisible(false);
        grafico.setAnimated(false);
        grafico.setCategoryGap(40);
        grafico.getStyleClass().add("card");
        grafico.setPadding(new Insets(14));
        VBox.setVgrow(grafico, Priority.ALWAYS);

        Button aggiorna = Ui.bottone("Aggiorna");
        aggiorna.setOnAction(e -> aggiorna());
        getChildren().addAll(statistiche, grafico, aggiorna);
    }

    private static VBox statistica(Label valore, String etichetta) {
        valore.getStyleClass().add("stat-value");
        Label l = new Label(etichetta);
        l.getStyleClass().add("stat-label");
        VBox card = new VBox(2, valore, l);
        card.getStyleClass().addAll("card", "stat-card");
        HBox.setHgrow(card, Priority.ALWAYS);
        card.setMaxWidth(Double.MAX_VALUE);
        return card;
    }

    void aggiorna() {
        try {
            Report r = report.report(utente.id());
            valBrani.setText(String.valueOf(r.nBrani()));
            valAlbum.setText(String.valueOf(r.nAlbum()));
            valPlaylist.setText(String.valueOf(r.nPlaylist()));
            valMedia.setText(String.format("%.2f", r.mediaRecensioni()));

            XYChart.Series<String, Number> s = new XYChart.Series<>();
            s.getData().add(new XYChart.Data<>("Brani pubblicati", r.nBrani()));
            s.getData().add(new XYChart.Data<>("Album creati", r.nAlbum()));
            s.getData().add(new XYChart.Data<>("Playlist possedute", r.nPlaylist()));
            s.getData().add(new XYChart.Data<>("Media recensioni", r.mediaRecensioni()));

            String[] colori = {"#F97316", "#F59E0B", "#14B8A6", "#FB7185"};
            int i = 0;
            for (XYChart.Data<String, Number> d : s.getData()) {
                String c = colori[i++];
                d.nodeProperty().addListener((o, a, n) -> {
                    if (n != null) {
                        n.setStyle("-fx-bar-fill: " + c + ";");
                    }
                });
            }
            grafico.getData().setAll(List.of(s));
        } catch (SQLException e) {
            Ui.errore(e);
        }
    }
}
