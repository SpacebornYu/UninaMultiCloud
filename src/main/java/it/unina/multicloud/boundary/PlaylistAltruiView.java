package it.unina.multicloud.boundary;

import java.sql.SQLException;
import java.util.List;
import java.util.function.IntConsumer;

import it.unina.multicloud.control.ContenutiController;
import it.unina.multicloud.control.PlaylistController;
import it.unina.multicloud.control.RecensioneController;
import it.unina.multicloud.entity.ElementoMultimediale;
import it.unina.multicloud.entity.PlaylistVisibile;
import it.unina.multicloud.entity.Utente;
import it.unina.multicloud.entity.VocePlaylist;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

// Playlist pubbliche o condivise da altri utenti (con modifica collaborativa per gli amici)
class PlaylistAltruiView extends HBox {

    private final Utente utente;
    private final IntConsumer apriStorico;
    private final PlaylistController playlist = new PlaylistController();
    private final ContenutiController contenuti = new ContenutiController();
    private final RecensioneController recensioni = new RecensioneController();
    private final TableView<PlaylistVisibile> tabella = Ui.tabella();
    private final TableView<VocePlaylist> contenuto = Ui.tabella();
    private final Label titoloDestra = Ui.titolo("Contenuto della playlist");

    PlaylistAltruiView(Utente utente, IntConsumer apriStorico) {
        this.utente = utente;
        this.apriStorico = apriStorico;
        setSpacing(16);
        setPadding(new Insets(10));

        tabella.getColumns().add(Ui.colonna("Nome", 135, PlaylistVisibile::nome));
        tabella.getColumns().add(Ui.colonnaBadge("Tipo", 75, PlaylistVisibile::tipo));
        tabella.getColumns().add(Ui.colonna("Proprietario", 105, PlaylistVisibile::proprietarioUsername));
        tabella.getColumns().add(Ui.colonna("Elem.", 50, p -> String.valueOf(p.nElementi())));
        tabella.getColumns().add(Ui.colonnaVoto("Voto", 65,
                p -> p.mediaPunteggio() == 0 ? "-" : String.format("%.2f", p.mediaPunteggio())));
        tabella.getColumns().add(Ui.colonna("Ultima modifica", 150, PlaylistVisibile::ultimaModificaFormattata));
        tabella.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> caricaContenuto());
        VBox.setVgrow(tabella, Priority.ALWAYS);

        tabella.setRowFactory(t -> {
            TableRow<PlaylistVisibile> riga = new TableRow<>();
            riga.setOnMouseClicked(ev -> {
                if (ev.getClickCount() == 2 && !riga.isEmpty()) {
                    dialogRecensioni();
                }
            });
            return riga;
        });

        Button recensisci = Ui.bottone("Recensioni");
        recensisci.getStyleClass().add("primary");
        recensisci.disableProperty().bind(tabella.getSelectionModel().selectedItemProperty().isNull());
        recensisci.setOnAction(e -> dialogRecensioni());

        Button storico = Ui.bottone("Storico modifiche");
        storico.disableProperty().bind(tabella.getSelectionModel().selectedItemProperty().isNull());
        storico.setOnAction(e -> vaiAlloStorico());

        VBox sinistra = new VBox(10, Ui.titolo("Playlist di altri utenti"), tabella,
                new FlowPane(8, 8, recensisci, storico));
        sinistra.setMinWidth(0);
        HBox.setHgrow(sinistra, Priority.ALWAYS);

        contenuto.getColumns().add(Ui.colonna("#", 40, v -> String.valueOf(v.posizione())));
        contenuto.getColumns().add(Ui.colonna("Titolo", 190, VocePlaylist::titolo));
        contenuto.getColumns().add(Ui.colonnaBadge("Tipo", 60, VocePlaylist::tipo));
        contenuto.getColumns().add(Ui.colonna("Durata", 60, VocePlaylist::durataFormattata));
        contenuto.getColumns().add(Ui.colonna("Autore", 105, VocePlaylist::autoreUsername));
        VBox.setVgrow(contenuto, Priority.ALWAYS);
        contenuto.setPlaceholder(new Label("Nessun elemento presente in questa playlist"));

        Button aggiungi = Ui.bottone("+ Aggiungi");
        aggiungi.getStyleClass().add("primary");
        aggiungi.disableProperty().bind(Bindings.createBooleanBinding(() -> {
            PlaylistVisibile p = tabella.getSelectionModel().getSelectedItem();
            return p == null || !p.collaborativa();
        }, tabella.getSelectionModel().selectedItemProperty()));
        aggiungi.setOnAction(e -> dialogAggiungiElemento());

        Button spostaSu = Ui.bottone("Sposta su");
        spostaSu.disableProperty().bind(Bindings.createBooleanBinding(() -> {
            PlaylistVisibile p = tabella.getSelectionModel().getSelectedItem();
            VocePlaylist v = contenuto.getSelectionModel().getSelectedItem();
            return p == null || !p.collaborativa() || v == null;
        }, tabella.getSelectionModel().selectedItemProperty(),
                contenuto.getSelectionModel().selectedItemProperty()));
        spostaSu.setOnAction(e -> spostaElemento(-1));

        Button spostaGiu = Ui.bottone("Sposta giù");
        spostaGiu.disableProperty().bind(Bindings.createBooleanBinding(() -> {
            PlaylistVisibile p = tabella.getSelectionModel().getSelectedItem();
            VocePlaylist v = contenuto.getSelectionModel().getSelectedItem();
            return p == null || !p.collaborativa() || v == null;
        }, tabella.getSelectionModel().selectedItemProperty(),
                contenuto.getSelectionModel().selectedItemProperty()));
        spostaGiu.setOnAction(e -> spostaElemento(1));

        Button rimuovi = Ui.bottone("Rimuovi");
        rimuovi.getStyleClass().add("danger");
        rimuovi.disableProperty().bind(Bindings.createBooleanBinding(() -> {
            PlaylistVisibile p = tabella.getSelectionModel().getSelectedItem();
            VocePlaylist v = contenuto.getSelectionModel().getSelectedItem();
            return p == null || !p.collaborativa() || v == null;
        }, tabella.getSelectionModel().selectedItemProperty(),
                contenuto.getSelectionModel().selectedItemProperty()));
        rimuovi.setOnAction(e -> rimuoviElemento());

        VBox destra = new VBox(10, titoloDestra, contenuto,
                new FlowPane(8, 8, aggiungi, spostaSu, spostaGiu, rimuovi));
        destra.setMinWidth(0);
        HBox.setHgrow(destra, Priority.ALWAYS);

        getChildren().addAll(sinistra, destra);
    }

    void aggiorna() {
        try {
            PlaylistVisibile sel = tabella.getSelectionModel().getSelectedItem();
            List<PlaylistVisibile> visibili = playlist.visibili(utente.id());
            tabella.setItems(FXCollections.observableArrayList(visibili));
            if (sel != null) {
                tabella.getItems().stream().filter(p -> p.id() == sel.id()).findFirst()
                        .ifPresent(p -> tabella.getSelectionModel().select(p));
            }
            if (tabella.getSelectionModel().getSelectedItem() == null && !visibili.isEmpty()) {
                tabella.getSelectionModel().selectFirst();
            }
        } catch (SQLException e) {
            Ui.errore(e);
        }
    }

    private void caricaContenuto() {
        PlaylistVisibile p = tabella.getSelectionModel().getSelectedItem();
        if (p == null) {
            contenuto.getItems().clear();
            titoloDestra.setText("Contenuto della playlist");
            return;
        }
        titoloDestra.setText("Contenuto: " + p.nome() + (p.collaborativa() ? " (collaborativa)" : ""));
        try {
            contenuto.setItems(FXCollections.observableArrayList(playlist.contenuto(p.id())));
        } catch (SQLException e) {
            Ui.errore(e);
        }
    }

    private void dialogAggiungiElemento() {
        PlaylistVisibile p = tabella.getSelectionModel().getSelectedItem();
        if (p == null || !p.collaborativa()) {
            Ui.info("Puoi modificare solo le playlist condivise con te da un tuo amico");
            return;
        }
        try {
            List<Integer> giaPresenti = contenuto.getItems().stream().map(VocePlaylist::elementoId).toList();
            List<ElementoMultimediale> tutti = contenuti.elencoElementi(utente.id(), null, null).stream()
                    .filter(e -> !giaPresenti.contains(e.id())).toList();
            if (tutti.isEmpty()) {
                Ui.info("Tutti gli elementi del catalogo sono già presenti in questa playlist");
                return;
            }
            Ui.scelta("Collabora alla playlist condivisa",
                    "Scegli l'elemento da aggiungere a \"" + p.nome() + "\" di @" + p.proprietarioUsername(),
                    tutti, elem -> {
                        try {
                            playlist.aggiungiElemento(utente.id(), p.id(), elem.id());
                            Ui.toast("Elemento aggiunto a \"" + p.nome() + "\"");
                            aggiorna();
                        } catch (SQLException ex) {
                            Ui.errore(ex);
                        }
                    });
        } catch (SQLException e) {
            Ui.errore(e);
        }
    }

    private void rimuoviElemento() {
        PlaylistVisibile p = tabella.getSelectionModel().getSelectedItem();
        VocePlaylist v = contenuto.getSelectionModel().getSelectedItem();
        if (p == null || v == null || !p.collaborativa()) {
            return;
        }
        try {
            playlist.rimuoviElemento(utente.id(), p.id(), v.elementoId());
            Ui.toast("Elemento rimosso da \"" + p.nome() + "\"");
            aggiorna();
        } catch (SQLException e) {
            Ui.errore(e);
        }
    }

    private void spostaElemento(int delta) {
        PlaylistVisibile p = tabella.getSelectionModel().getSelectedItem();
        VocePlaylist v = contenuto.getSelectionModel().getSelectedItem();
        if (p == null || v == null || !p.collaborativa()) {
            return;
        }
        int nuovaPos = v.posizione() + delta;
        if (nuovaPos < 1 || nuovaPos > contenuto.getItems().size()) {
            return;
        }
        try {
            playlist.spostaElemento(utente.id(), p.id(), v.elementoId(), nuovaPos);
            aggiorna();
            contenuto.getItems().stream().filter(x -> x.elementoId() == v.elementoId()).findFirst()
                    .ifPresent(x -> contenuto.getSelectionModel().select(x));
        } catch (SQLException e) {
            Ui.errore(e);
        }
    }

    private void vaiAlloStorico() {
        PlaylistVisibile p = tabella.getSelectionModel().getSelectedItem();
        if (p == null) {
            Ui.info("Seleziona prima una playlist");
            return;
        }
        apriStorico.accept(p.id());
    }

    private void dialogRecensioni() {
        PlaylistVisibile p = tabella.getSelectionModel().getSelectedItem();
        if (p == null) {
            Ui.info("Seleziona prima una playlist");
            return;
        }
        RecensioniDialog.mostra("Recensioni - " + p.nome(),
                () -> recensioni.recensioniPlaylist(p.id()),
                (punti, testo) -> recensioni.recensisciPlaylist(utente.id(), p.id(), punti, testo),
                this::aggiorna);
    }
}
