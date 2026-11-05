package it.unina.multicloud.boundary;

import java.sql.SQLException;
import java.util.List;

import it.unina.multicloud.control.ContenutiController;
import it.unina.multicloud.control.RecensioneController;
import it.unina.multicloud.entity.Album;
import it.unina.multicloud.entity.ElementoMultimediale;
import it.unina.multicloud.entity.Utente;
import it.unina.multicloud.entity.UtenteRef;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

class AlbumView extends VBox {

    private static final UtenteRef TUTTI = new UtenteRef(0, "Tutti gli autori");

    private final Utente utente;
    private final ContenutiController contenuti = new ContenutiController();
    private final RecensioneController recensioni = new RecensioneController();
    private final TableView<Album> tabella = Ui.tabella();
    private final TableView<ElementoMultimediale> tracce = Ui.tabella();
    private final ComboBox<UtenteRef> filtroAutore = new ComboBox<>();
    private final Label titoloDestra = Ui.titolo("Elementi nell'album");

    AlbumView(Utente utente) {
        this.utente = utente;
        setSpacing(12);

        filtroAutore.getItems().add(TUTTI);
        try {
            filtroAutore.getItems().addAll(contenuti.elencoUtenti());
        } catch (SQLException e) {
            Ui.errore(e);
        }
        filtroAutore.getSelectionModel().selectFirst();
        filtroAutore.setMinWidth(Region.USE_PREF_SIZE);
        filtroAutore.valueProperty().addListener((o, a, b) -> aggiorna());

        Button nuovo = Ui.bottone("+ Nuovo album");
        nuovo.getStyleClass().add("primary");
        nuovo.setOnAction(e -> dialogNuovo());

        Region spazio = new Region();
        HBox.setHgrow(spazio, Priority.ALWAYS);
        HBox filtri = new HBox(10, filtroAutore, spazio, nuovo);
        filtri.setAlignment(Pos.CENTER_LEFT);
        filtri.getStyleClass().add("toolbar-card");

        tabella.getColumns().add(Ui.colonna("Titolo", 160, Album::titolo));
        tabella.getColumns().add(Ui.colonna("Autore", 110, Album::autoreUsername));
        tabella.getColumns().add(Ui.colonna("Elem.", 55, a -> String.valueOf(a.nElementi())));
        tabella.getColumns().add(Ui.colonnaVoto("Voto", 75,
                a -> a.mediaPunteggio() == 0 ? "-" : String.format("%.2f", a.mediaPunteggio())));
        tabella.getColumns().add(Ui.colonna("Descrizione", 180, Album::descrizione));
        VBox.setVgrow(tabella, Priority.ALWAYS);

        tabella.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> caricaTracce());
        tabella.setRowFactory(t -> {
            TableRow<Album> riga = new TableRow<>();
            riga.setOnMouseClicked(ev -> {
                if (ev.getClickCount() == 2 && !riga.isEmpty()) {
                    dialogRecensioni();
                }
            });
            return riga;
        });

        Button recensisci = Ui.bottone("Recensioni album");
        recensisci.disableProperty().bind(tabella.getSelectionModel().selectedItemProperty().isNull());
        recensisci.setOnAction(e -> dialogRecensioni());
        HBox azioniSinistra = new HBox(10, recensisci);
        azioniSinistra.setAlignment(Pos.CENTER_LEFT);

        VBox sinistra = new VBox(10, Ui.titolo("Catalogo album"), tabella, azioniSinistra);
        sinistra.setMinWidth(0);
        HBox.setHgrow(sinistra, Priority.ALWAYS);

        tracce.getColumns().add(Ui.colonna("Titolo", 170, ElementoMultimediale::titolo));
        tracce.getColumns().add(Ui.colonnaBadge("Tipo", 65, ElementoMultimediale::tipo));
        tracce.getColumns().add(Ui.colonna("Durata", 60, ElementoMultimediale::durataFormattata));
        tracce.getColumns().add(Ui.colonnaVoto("Voto", 80,
                e -> e.nRecensioni() == 0 ? "-" : String.format("%.1f (%d)", e.mediaPunteggio(), e.nRecensioni())));
        tracce.setPlaceholder(new Label("Nessun elemento in questo album"));
        VBox.setVgrow(tracce, Priority.ALWAYS);

        Button assegna = Ui.bottone("+ Aggiungi elemento");
        assegna.getStyleClass().add("primary");
        assegna.disableProperty().bind(Bindings.createBooleanBinding(() -> {
            Album sel = tabella.getSelectionModel().getSelectedItem();
            return sel == null || sel.autoreId() != utente.id();
        }, tabella.getSelectionModel().selectedItemProperty()));
        assegna.setOnAction(e -> dialogAssegna());

        Button rimuoviDaAlbum = Ui.bottone("Rimuovi dall'album");
        rimuoviDaAlbum.getStyleClass().add("danger");
        rimuoviDaAlbum.disableProperty().bind(Bindings.createBooleanBinding(() -> {
            Album sel = tabella.getSelectionModel().getSelectedItem();
            ElementoMultimediale traccia = tracce.getSelectionModel().getSelectedItem();
            return sel == null || sel.autoreId() != utente.id() || traccia == null;
        }, tabella.getSelectionModel().selectedItemProperty(),
                tracce.getSelectionModel().selectedItemProperty()));
        rimuoviDaAlbum.setOnAction(e -> rimuoviTraccia());

        VBox destra = new VBox(10, titoloDestra, tracce, new HBox(8, assegna, rimuoviDaAlbum));
        destra.setMinWidth(0);
        HBox.setHgrow(destra, Priority.ALWAYS);

        HBox corpo = new HBox(16, sinistra, destra);
        VBox.setVgrow(corpo, Priority.ALWAYS);

        getChildren().addAll(filtri, corpo);
    }

    void aggiorna() {
        try {
            Album precedente = tabella.getSelectionModel().getSelectedItem();
            UtenteRef a = filtroAutore.getValue();
            List<Album> lista = contenuti.elencoAlbum(a == null || a == TUTTI ? null : a.id());
            tabella.setItems(FXCollections.observableArrayList(lista));
            if (precedente != null) {
                tabella.getItems().stream().filter(x -> x.id() == precedente.id()).findFirst()
                        .ifPresent(x -> tabella.getSelectionModel().select(x));
            }
            if (tabella.getSelectionModel().getSelectedItem() == null && !lista.isEmpty()) {
                tabella.getSelectionModel().selectFirst();
            }
        } catch (SQLException e) {
            Ui.errore(e);
        }
    }

    private void caricaTracce() {
        Album a = tabella.getSelectionModel().getSelectedItem();
        if (a == null) {
            tracce.getItems().clear();
            titoloDestra.setText("Elementi nell'album");
            return;
        }
        titoloDestra.setText("Elementi: " + a.titolo());
        try {
            List<ElementoMultimediale> elementiAlbum = contenuti.elencoElementi(utente.id(), a.autoreId(), null)
                    .stream().filter(e -> a.titolo().equals(e.albumTitolo())).toList();
            tracce.setItems(FXCollections.observableArrayList(elementiAlbum));
        } catch (SQLException e) {
            Ui.errore(e);
        }
    }

    private void rimuoviTraccia() {
        Album a = tabella.getSelectionModel().getSelectedItem();
        ElementoMultimediale e = tracce.getSelectionModel().getSelectedItem();
        if (a == null || e == null || a.autoreId() != utente.id()) {
            return;
        }
        try {
            contenuti.assegnaAlbum(utente.id(), e.id(), null);
            Ui.toast("Elemento rimosso da \"" + a.titolo() + "\"");
            aggiorna();
        } catch (SQLException ex) {
            Ui.errore(ex);
        }
    }

    private void dialogRecensioni() {
        Album a = tabella.getSelectionModel().getSelectedItem();
        if (a == null) {
            Ui.info("Seleziona prima un album");
            return;
        }
        RecensioniDialog.mostra("Recensioni - " + a.titolo(),
                () -> recensioni.recensioniAlbum(a.id()),
                (p, t) -> recensioni.recensisciAlbum(utente.id(), a.id(), p, t),
                this::aggiorna);
    }

    private void dialogNuovo() {
        TextField titolo = new TextField();
        titolo.setPromptText("es. Notti Napoletane");
        TextArea descrizione = new TextArea();
        descrizione.setPromptText("Descrizione dell'album...");
        descrizione.setPrefRowCount(3);
        TextField copertina = new TextField();
        copertina.setPromptText("Opzionale (es. covers/album.jpg)");
        GridPane g = new GridPane();
        g.setHgap(12);
        g.setVgap(10);
        g.addRow(0, Ui.campo("Titolo *"), titolo);
        g.addRow(1, Ui.campo("Descrizione"), descrizione);
        g.addRow(2, Ui.campo("Copertina"), copertina);

        Ui.mostraModale("Crea nuovo album", g, "Crea album", () -> {
            if (titolo.getText().isBlank()) {
                Ui.info("Il titolo è obbligatorio");
                return false;
            }
            try {
                contenuti.creaAlbum(utente.id(), titolo.getText().trim(), descrizione.getText(),
                        copertina.getText().isBlank() ? null : copertina.getText().trim());
                Ui.toast("Album creato");
                aggiorna();
                return true;
            } catch (SQLException ex) {
                Ui.errore(ex);
                return false;
            }
        });
    }

    private void dialogAssegna() {
        Album album = tabella.getSelectionModel().getSelectedItem();
        if (album == null) {
            Ui.info("Seleziona prima un album");
            return;
        }
        if (album.autoreId() != utente.id()) {
            Ui.info("Puoi aggiungere elementi solo ai tuoi album");
            return;
        }
        try {
            List<ElementoMultimediale> miei = contenuti.elencoElementi(utente.id(), utente.id(), null)
                    .stream().filter(e -> !album.titolo().equals(e.albumTitolo())).toList();
            if (miei.isEmpty()) {
                Ui.info("Tutti i tuoi elementi fanno già parte di questo album (o non ne hai ancora pubblicati)");
                return;
            }
            Ui.scelta("Aggiungi all'album",
                    "Scegli il tuo elemento da inserire in \"" + album.titolo() + "\"",
                    miei, e -> {
                        try {
                            contenuti.assegnaAlbum(utente.id(), e.id(), album.id());
                            Ui.toast("Elemento assegnato a \"" + album.titolo() + "\"");
                            aggiorna();
                        } catch (SQLException ex) {
                            Ui.errore(ex);
                        }
                    });
        } catch (SQLException ex) {
            Ui.errore(ex);
        }
    }
}
