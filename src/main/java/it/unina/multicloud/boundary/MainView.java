package it.unina.multicloud.boundary;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.IntConsumer;

import it.unina.multicloud.entity.Utente;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

class MainView extends StackPane {

    private record Sezione(String icona, String titolo, String descrizione, Node contenuto, Runnable aggiorna) {
    }

    private final StackPane area = new StackPane();
    private final Label titoloPagina = new Label();
    private final Label descrizionePagina = new Label();

    MainView(Stage stage, Utente utente) {
        Ui.registraRadice(this);

        ToggleGroup gruppo = new ToggleGroup();
        Map<String, ToggleButton> bottoniMenu = new LinkedHashMap<>();

        StoricoModificheView storico = new StoricoModificheView(utente);
        IntConsumer apriStorico = playlistId -> {
            storico.apriPerPlaylist(playlistId);
            ToggleButton tb = bottoniMenu.get("storico");
            if (tb != null) {
                if (gruppo.getSelectedToggle() == tb) {
                    storico.aggiorna();
                } else {
                    gruppo.selectToggle(tb);
                }
            }
        };

        ElementiView elementi = new ElementiView(utente);
        AlbumView album = new AlbumView(utente);
        PlaylistView playlist = new PlaylistView(utente, apriStorico);
        PlaylistAltruiView playlistAltrui = new PlaylistAltruiView(utente, apriStorico);
        AmiciView amici = new AmiciView(utente);
        ReportView report = new ReportView(utente);

        Map<String, Sezione> sezioni = new LinkedHashMap<>();
        sezioni.put("elementi", new Sezione("♫", "Elementi", "Brani e video pubblicati sulla piattaforma",
                elementi, elementi::aggiorna));
        sezioni.put("album", new Sezione("❖", "Album", "Raccolte di elementi dello stesso autore",
                album, album::aggiorna));
        sezioni.put("playlist", new Sezione("☰", "Le mie playlist", "Crea, organizza e condividi le tue playlist",
                playlist, playlist::aggiorna));
        sezioni.put("altri", new Sezione("✦", "Playlist di altri", "Playlist pubbliche o condivise con te",
                playlistAltrui, playlistAltrui::aggiorna));
        sezioni.put("storico", new Sezione("◷", "Storico modifiche",
                "Cronologia di chi e quando ha modificato le playlist", storico, storico::aggiorna));
        sezioni.put("amici", new Sezione("☺", "Amici", "Le persone con cui sei in contatto",
                amici, amici::aggiorna));
        sezioni.put("report", new Sezione("☷", "Report", "Un riepilogo della tua attività",
                report, report::aggiorna));

        VBox navigazione = new VBox(4);
        for (Map.Entry<String, Sezione> entry : sezioni.entrySet()) {
            Sezione s = entry.getValue();
            ToggleButton b = new ToggleButton(s.titolo());
            Label icona = new Label(s.icona());
            icona.getStyleClass().add("nav-icon");
            b.setGraphic(icona);
            b.setGraphicTextGap(12);
            b.getStyleClass().add("nav-item");
            b.setToggleGroup(gruppo);
            b.setMaxWidth(Double.MAX_VALUE);
            b.setAlignment(Pos.CENTER_LEFT);
            b.setUserData(s);
            bottoniMenu.put(entry.getKey(), b);
            navigazione.getChildren().add(b);
        }

        gruppo.selectedToggleProperty().addListener((o, vecchio, nuovo) -> {
            if (nuovo == null) {
                vecchio.setSelected(true);
            } else {
                mostra((Sezione) nuovo.getUserData());
            }
        });

        Logo logo = new Logo(38);
        Label brand = new Label("UninaMultiCloud");
        brand.getStyleClass().add("brand");
        HBox marchio = new HBox(10, logo, brand);
        marchio.setAlignment(Pos.CENTER_LEFT);
        marchio.setPadding(new Insets(0, 0, 22, 6));

        String iniziali = ("" + utente.nome().charAt(0) + utente.cognome().charAt(0)).toUpperCase();
        StackPane avatar = new StackPane(new Label(iniziali));
        avatar.getStyleClass().add("avatar");
        Label nome = new Label(utente.nome() + " " + utente.cognome());
        nome.getStyleClass().add("user-name");
        Label username = new Label("@" + utente.username());
        username.getStyleClass().addAll("muted", "user-handle");
        VBox identita = new VBox(0, nome, username);
        HBox.setHgrow(identita, Priority.ALWAYS);
        Button esci = Ui.bottone("Esci");
        esci.getStyleClass().add("ghost");
        esci.setTooltip(new Tooltip("Cambia utente / Torna al login"));
        esci.setOnAction(e -> App.mostraLogin(stage));
        HBox profilo = new HBox(10, avatar, identita, esci);
        profilo.getStyleClass().add("profile-box");
        profilo.setAlignment(Pos.CENTER_LEFT);

        Region spazio = new Region();
        VBox.setVgrow(spazio, Priority.ALWAYS);
        VBox laterale = new VBox(0, marchio, navigazione, spazio, profilo);
        laterale.getStyleClass().add("sidebar");
        laterale.setPrefWidth(236);
        laterale.setMinWidth(236);
        laterale.setMaxWidth(236);

        titoloPagina.getStyleClass().add("page-title");
        descrizionePagina.getStyleClass().add("muted");
        VBox testata = new VBox(2, titoloPagina, descrizionePagina);
        testata.setPadding(new Insets(26, 28, 0, 28));

        area.setMinWidth(0);
        BorderPane contenuto = new BorderPane();
        contenuto.setMinWidth(0);
        contenuto.setTop(testata);
        contenuto.setCenter(area);

        BorderPane layout = new BorderPane();
        layout.setLeft(laterale);
        layout.setCenter(contenuto);
        getChildren().add(layout);

        for (Sezione s : sezioni.values()) {
            s.contenuto().getStyleClass().add("view");
        }
        gruppo.selectToggle(gruppo.getToggles().get(0));
    }

    private void mostra(Sezione s) {
        titoloPagina.setText(s.titolo());
        descrizionePagina.setText(s.descrizione());
        s.aggiorna().run();
        area.getChildren().setAll(s.contenuto());
        Ui.dissolvi(s.contenuto());
    }
}
