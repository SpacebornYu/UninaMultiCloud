package it.unina.multicloud.boundary;

import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import it.unina.multicloud.entity.Recensione;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

// Pannello modale riutilizzabile per leggere e pubblicare recensioni
final class RecensioniDialog {

    private static final DateTimeFormatter DATA_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final String[] GIUDIZI = {
        "", "1/5 - Scarso", "2/5 - Mediocre", "3/5 - Discreto", "4/5 - Molto buono", "5/5 - Eccellente"
    };

    @FunctionalInterface
    interface Caricamento {
        List<Recensione> carica() throws SQLException;
    }

    @FunctionalInterface
    interface Invio {
        void invia(int punteggio, String testo) throws SQLException;
    }

    private RecensioniDialog() {
    }

    static void mostra(String titolo, Caricamento carica, Invio invio, Runnable dopoInvio) {
        Label riepilogo = new Label();
        riepilogo.getStyleClass().add("badge");
        riepilogo.setMinWidth(Region.USE_PREF_SIZE);

        Region spazioLista = new Region();
        HBox.setHgrow(spazioLista, Priority.ALWAYS);
        HBox barraLista = new HBox(10, Ui.campo("Valutazioni ricevute"), spazioLista, riepilogo);
        barraLista.setAlignment(Pos.CENTER_LEFT);

        ListView<String> lista = new ListView<>();
        lista.setPrefHeight(190);
        Label vuoto = new Label("Nessuna recensione presente.");
        vuoto.getStyleClass().add("muted");
        lista.setPlaceholder(vuoto);

        Runnable ricarica = () -> {
            try {
                List<Recensione> rec = carica.carica();
                List<String> righe = new ArrayList<>();
                double somma = 0;
                for (Recensione r : rec) {
                    somma += r.punteggio();
                    String data = r.data() == null ? "" : " (" + r.data().format(DATA_FMT) + ")";
                    righe.add("★".repeat(r.punteggio()) + "☆".repeat(5 - r.punteggio())
                            + "  @" + r.autoreUsername() + data + " - "
                            + (r.testo() == null || r.testo().isBlank() ? "(nessun commento)" : r.testo()));
                }
                lista.setItems(FXCollections.observableArrayList(righe));
                if (rec.isEmpty()) {
                    riepilogo.setText("0 recensioni");
                } else {
                    riepilogo.setText(String.format("%d recensioni - Media %.1f / 5",
                            rec.size(), somma / rec.size()));
                }
            } catch (SQLException ex) {
                Ui.errore(ex);
            }
        };
        ricarica.run();

        int[] votoScelto = {5};
        Button[] stelle = new Button[5];
        Label etichettaVoto = new Label(GIUDIZI[5]);
        etichettaVoto.getStyleClass().add("rating");
        etichettaVoto.setMinWidth(Region.USE_PREF_SIZE);

        Runnable aggiornaStelle = () -> {
            for (int i = 0; i < 5; i++) {
                stelle[i].getStyleClass().remove("star-btn-active");
                if (i < votoScelto[0]) {
                    stelle[i].getStyleClass().add("star-btn-active");
                }
            }
            etichettaVoto.setText(GIUDIZI[votoScelto[0]]);
        };

        HBox barraStelle = new HBox(2);
        barraStelle.setAlignment(Pos.CENTER_LEFT);
        barraStelle.setMinWidth(Region.USE_PREF_SIZE);
        for (int i = 0; i < 5; i++) {
            final int valore = i + 1;
            Button s = new Button("★");
            s.getStyleClass().add("star-btn");
            s.setMinWidth(Region.USE_PREF_SIZE);
            s.setMinHeight(Region.USE_PREF_SIZE);
            s.setOnAction(e -> {
                votoScelto[0] = valore;
                aggiornaStelle.run();
            });
            stelle[i] = s;
            barraStelle.getChildren().add(s);
        }
        aggiornaStelle.run();

        HBox rigaVoto = new HBox(10, Ui.campo("Il tuo voto:"), barraStelle, etichettaVoto);
        rigaVoto.setAlignment(Pos.CENTER_LEFT);

        TextArea testo = new TextArea();
        testo.setPromptText("Scrivi un commento (opzionale)...");
        testo.setPrefRowCount(3);
        Button invia = Ui.bottone("Pubblica recensione");
        invia.getStyleClass().add("primary");
        invia.setOnAction(ev -> {
            try {
                invio.invia(votoScelto[0], testo.getText().trim());
                testo.clear();
                ricarica.run();
                dopoInvio.run();
                Ui.toast("Recensione pubblicata");
            } catch (SQLException ex) {
                Ui.errore(ex);
            }
        });

        VBox contenuto = new VBox(10, barraLista, lista, rigaVoto, testo, invia);
        Ui.mostraPannello(titolo, contenuto, 580);
    }
}
