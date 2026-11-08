package it.unina.multicloud.boundary;

import java.sql.SQLException;
import java.util.List;
import java.util.function.IntConsumer;

import it.unina.multicloud.control.ContenutiController;
import it.unina.multicloud.control.PlaylistController;
import it.unina.multicloud.control.RecensioneController;
import it.unina.multicloud.entity.ElementoMultimediale;
import it.unina.multicloud.entity.Playlist;
import it.unina.multicloud.entity.Utente;
import it.unina.multicloud.entity.UtenteRef;
import it.unina.multicloud.entity.VocePlaylist;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

class PlaylistView extends HBox {

    private final Utente utente;
    private final IntConsumer apriStorico;
    private final PlaylistController playlist = new PlaylistController();
    private final ContenutiController contenuti = new ContenutiController();
    private final RecensioneController recensioni = new RecensioneController();
    private final TableView<Playlist> tabellaPlaylist = Ui.tabella();
    private final TableView<VocePlaylist> tabellaContenuto = Ui.tabella();
    private final Label titoloDestra = Ui.titolo("Contenuto della playlist");

    PlaylistView(Utente utente, IntConsumer apriStorico) {
        this.utente = utente;
        this.apriStorico = apriStorico;
        setSpacing(16);
        setPadding(new Insets(10));

        tabellaPlaylist.getColumns().add(Ui.colonna("Nome", 140, Playlist::nome));
        tabellaPlaylist.getColumns().add(Ui.colonnaBadge("Tipo", 75, Playlist::tipo));
        tabellaPlaylist.getColumns().add(Ui.colonna("Elem.", 50, p -> String.valueOf(p.nElementi())));
        tabellaPlaylist.getColumns().add(Ui.colonna("Ultima modifica", 155, Playlist::ultimaModificaFormattata));
        tabellaPlaylist.getSelectionModel().selectedItemProperty()
                .addListener((o, a, b) -> caricaContenuto());
        tabellaPlaylist.setRowFactory(t -> {
            TableRow<Playlist> riga = new TableRow<>();
            riga.setOnMouseClicked(ev -> {
                if (ev.getClickCount() == 2 && !riga.isEmpty()) {
                    dialogPlaylist(riga.getItem());
                }
            });
            return riga;
        });
        VBox.setVgrow(tabellaPlaylist, Priority.ALWAYS);

        Button nuova = Ui.bottone("+ Nuova");
        nuova.getStyleClass().add("primary");
        nuova.setOnAction(e -> dialogPlaylist(null));
        Button modifica = Ui.bottone("Modifica");
        modifica.disableProperty().bind(tabellaPlaylist.getSelectionModel().selectedItemProperty().isNull());
        modifica.setOnAction(e -> {
            Playlist sel = tabellaPlaylist.getSelectionModel().getSelectedItem();
            if (sel != null) {
                dialogPlaylist(sel);
            }
        });
        Button condividi = Ui.bottone("Condividi");
        condividi.disableProperty().bind(tabellaPlaylist.getSelectionModel().selectedItemProperty().isNull());
        condividi.setOnAction(e -> condividi());
        Button storico = Ui.bottone("Storico");
        storico.disableProperty().bind(tabellaPlaylist.getSelectionModel().selectedItemProperty().isNull());
        storico.setOnAction(e -> vaiAlloStorico());
        Button btnRecensioni = Ui.bottone("Recensioni");
        btnRecensioni.disableProperty().bind(tabellaPlaylist.getSelectionModel().selectedItemProperty().isNull());
        btnRecensioni.setOnAction(e -> dialogRecensioni());
        Button elimina = Ui.bottone("Elimina");
        elimina.disableProperty().bind(tabellaPlaylist.getSelectionModel().selectedItemProperty().isNull());
        elimina.getStyleClass().add("danger");
        elimina.setOnAction(e -> elimina());

        FlowPane bottoniSinistra = new FlowPane(8, 8, nuova, modifica, condividi, storico, btnRecensioni, elimina);
        VBox sinistra = new VBox(10, Ui.titolo("Le mie playlist"), tabellaPlaylist, bottoniSinistra);
        sinistra.setMinWidth(0);
        HBox.setHgrow(sinistra, Priority.ALWAYS);

        tabellaContenuto.getColumns().add(Ui.colonna("#", 40, v -> String.valueOf(v.posizione())));
        tabellaContenuto.getColumns().add(Ui.colonna("Titolo", 190, VocePlaylist::titolo));
        tabellaContenuto.getColumns().add(Ui.colonnaBadge("Tipo", 60, VocePlaylist::tipo));
        tabellaContenuto.getColumns().add(Ui.colonna("Durata", 60, VocePlaylist::durataFormattata));
        tabellaContenuto.getColumns().add(Ui.colonna("Autore", 105, VocePlaylist::autoreUsername));
        VBox.setVgrow(tabellaContenuto, Priority.ALWAYS);
        tabellaContenuto.setPlaceholder(new Label("Questa playlist è vuota: clicca \"+ Aggiungi\""));

        Button aggiungiElem = Ui.bottone("+ Aggiungi");
        aggiungiElem.getStyleClass().add("primary");
        aggiungiElem.disableProperty().bind(tabellaPlaylist.getSelectionModel().selectedItemProperty().isNull());
        aggiungiElem.setOnAction(e -> dialogAggiungiElemento());

        Button spostaSu = Ui.bottone("Sposta su");
        spostaSu.disableProperty().bind(tabellaContenuto.getSelectionModel().selectedItemProperty().isNull());
        spostaSu.setOnAction(e -> spostaElemento(-1));
        Button spostaGiu = Ui.bottone("Sposta giù");
        spostaGiu.disableProperty().bind(tabellaContenuto.getSelectionModel().selectedItemProperty().isNull());
        spostaGiu.setOnAction(e -> spostaElemento(1));
        Button rimuovi = Ui.bottone("Rimuovi");
        rimuovi.disableProperty().bind(tabellaContenuto.getSelectionModel().selectedItemProperty().isNull());
        rimuovi.getStyleClass().add("danger");
        rimuovi.setOnAction(e -> rimuoviElemento());

        FlowPane bottoniDestra = new FlowPane(8, 8, aggiungiElem, spostaSu, spostaGiu, rimuovi);
        VBox destra = new VBox(10, titoloDestra, tabellaContenuto, bottoniDestra);
        destra.setMinWidth(0);
        HBox.setHgrow(destra, Priority.ALWAYS);

        getChildren().addAll(sinistra, destra);
    }

    void aggiorna() {
        try {
            Playlist sel = tabellaPlaylist.getSelectionModel().getSelectedItem();
            List<Playlist> proprie = playlist.proprie(utente.id());
            tabellaPlaylist.setItems(FXCollections.observableArrayList(proprie));
            if (sel != null) {
                tabellaPlaylist.getItems().stream().filter(p -> p.id() == sel.id()).findFirst()
                        .ifPresent(p -> tabellaPlaylist.getSelectionModel().select(p));
            }
            if (tabellaPlaylist.getSelectionModel().getSelectedItem() == null && !proprie.isEmpty()) {
                tabellaPlaylist.getSelectionModel().selectFirst();
            }
        } catch (SQLException e) {
            Ui.errore(e);
        }
    }

    private void caricaContenuto() {
        Playlist p = tabellaPlaylist.getSelectionModel().getSelectedItem();
        if (p == null) {
            tabellaContenuto.getItems().clear();
            titoloDestra.setText("Contenuto della playlist");
            return;
        }
        titoloDestra.setText("Contenuto: " + p.nome());
        try {
            tabellaContenuto.setItems(FXCollections.observableArrayList(playlist.contenuto(p.id())));
        } catch (SQLException e) {
            Ui.errore(e);
        }
    }

    private void dialogAggiungiElemento() {
        Playlist p = tabellaPlaylist.getSelectionModel().getSelectedItem();
        if (p == null) {
            return;
        }
        try {
            List<Integer> giaPresenti = tabellaContenuto.getItems().stream().map(VocePlaylist::elementoId).toList();
            List<ElementoMultimediale> disponibili = contenuti.elencoElementi(utente.id(), null, null).stream()
                    .filter(e -> !giaPresenti.contains(e.id())).toList();
            if (disponibili.isEmpty()) {
                Ui.info("Tutti gli elementi del catalogo sono già presenti in questa playlist");
                return;
            }
            Ui.scelta("Aggiungi a \"" + p.nome() + "\"",
                    "Scegli un brano o video dal catalogo (doppio clic per aggiungerlo subito):",
                    disponibili, elem -> {
                        try {
                            playlist.aggiungiElemento(utente.id(), p.id(), elem.id());
                            Ui.toast("Aggiunto \"" + elem.titolo() + "\" a \"" + p.nome() + "\"");
                            aggiorna();
                        } catch (SQLException ex) {
                            Ui.errore(ex);
                        }
                    });
        } catch (SQLException e) {
            Ui.errore(e);
        }
    }

    private void dialogPlaylist(Playlist esistente) {
        TextField nome = new TextField(esistente == null ? "" : esistente.nome());
        nome.setPromptText("es. Playlist studio");
        ComboBox<String> tipo = new ComboBox<>(FXCollections.observableArrayList("privata", "pubblica", "condivisa"));
        tipo.getSelectionModel().select(esistente == null ? "privata" : esistente.tipo());
        Label guida = new Label("• privata: visibile solo a te\n"
                + "• pubblica: visibile e recensibile da tutti\n"
                + "• condivisa: gli amici con cui la condividi possono collaborare ai brani");
        guida.getStyleClass().add("muted");

        GridPane g = new GridPane();
        g.setHgap(12);
        g.setVgap(10);
        g.addRow(0, Ui.campo("Nome *"), nome);
        g.addRow(1, Ui.campo("Visibilità"), tipo);

        VBox corpo = new VBox(12, g, guida);
        Ui.mostraModale(esistente == null ? "Nuova playlist" : "Modifica playlist", corpo, "Salva", () -> {
            if (nome.getText().isBlank()) {
                Ui.info("Il nome è obbligatorio");
                return false;
            }
            try {
                if (esistente == null) {
                    playlist.crea(utente.id(), nome.getText().trim(), tipo.getValue());
                    Ui.toast("Playlist creata");
                } else {
                    playlist.modifica(utente.id(), esistente.id(), nome.getText().trim(), tipo.getValue());
                    Ui.toast("Playlist aggiornata");
                }
                aggiorna();
                return true;
            } catch (SQLException ex) {
                Ui.errore(ex);
                return false;
            }
        });
    }

    private void elimina() {
        Playlist p = tabellaPlaylist.getSelectionModel().getSelectedItem();
        if (p == null) {
            return;
        }
        Ui.conferma("Elimina playlist",
                "Vuoi davvero eliminare la playlist \"" + p.nome() + "\"?",
                "Elimina", () -> {
                    try {
                        playlist.elimina(utente.id(), p.id());
                        tabellaPlaylist.getSelectionModel().clearSelection();
                        Ui.toast("Playlist eliminata");
                        aggiorna();
                    } catch (SQLException e) {
                        Ui.errore(e);
                    }
                });
    }

    private void condividi() {
        Playlist p = tabellaPlaylist.getSelectionModel().getSelectedItem();
        if (p == null) {
            return;
        }
        if (!"condivisa".equals(p.tipo())) {
            Ui.conferma("Passa a playlist condivisa",
                    "La playlist \"" + p.nome() + "\" è attualmente \"" + p.tipo() + "\".\n"
                            + "Vuoi impostarla come \"condivisa\" per scegliere subito con quale utente condividerla?",
                    "Rendi condivisa", () -> {
                        try {
                            playlist.modifica(utente.id(), p.id(), p.nome(), "condivisa");
                            aggiorna();
                            apriSelettoreCondivisione(p.id(), p.nome());
                        } catch (SQLException ex) {
                            Ui.errore(ex);
                        }
                    });
            return;
        }
        apriSelettoreCondivisione(p.id(), p.nome());
    }

    private void apriSelettoreCondivisione(int playlistId, String nomePlaylist) {
        try {
            List<UtenteRef> altri = contenuti.elencoUtenti().stream()
                    .filter(u -> u.id() != utente.id()).toList();
            if (altri.isEmpty()) {
                Ui.info("Non ci sono altri utenti");
                return;
            }
            Ui.scelta("Condividi playlist",
                    "Scegli l'utente con cui condividere \"" + nomePlaylist
                            + "\" (se è tuo amico potrà anche aggiungere o riordinare i brani):",
                    altri, u -> {
                        try {
                            playlist.condividi(utente.id(), playlistId, u.id());
                            Ui.toast("Playlist condivisa con @" + u.username());
                        } catch (SQLException ex) {
                            Ui.errore(ex);
                        }
                    });
        } catch (SQLException e) {
            Ui.errore(e);
        }
    }

    private void dialogRecensioni() {
        Playlist p = tabellaPlaylist.getSelectionModel().getSelectedItem();
        if (p == null) {
            return;
        }
        if ("privata".equals(p.tipo())) {
            Ui.info("Le playlist private non possono ricevere recensioni (rendila pubblica o condivisa per ricevere voti)");
            return;
        }
        RecensioniDialog.mostra("Recensioni - " + p.nome(),
                () -> recensioni.recensioniPlaylist(p.id()),
                (punti, testo) -> recensioni.recensisciPlaylist(utente.id(), p.id(), punti, testo),
                this::aggiorna);
    }

    private void rimuoviElemento() {
        Playlist p = tabellaPlaylist.getSelectionModel().getSelectedItem();
        VocePlaylist v = tabellaContenuto.getSelectionModel().getSelectedItem();
        if (p == null || v == null) {
            return;
        }
        try {
            playlist.rimuoviElemento(utente.id(), p.id(), v.elementoId());
            Ui.toast("Elemento rimosso dalla playlist");
            aggiorna();
        } catch (SQLException e) {
            Ui.errore(e);
        }
    }

    private void spostaElemento(int delta) {
        Playlist p = tabellaPlaylist.getSelectionModel().getSelectedItem();
        VocePlaylist v = tabellaContenuto.getSelectionModel().getSelectedItem();
        if (p == null || v == null) {
            return;
        }
        int nuovaPos = v.posizione() + delta;
        if (nuovaPos < 1 || nuovaPos > tabellaContenuto.getItems().size()) {
            return;
        }
        try {
            playlist.spostaElemento(utente.id(), p.id(), v.elementoId(), nuovaPos);
            aggiorna();
            tabellaContenuto.getItems().stream().filter(x -> x.elementoId() == v.elementoId()).findFirst()
                    .ifPresent(x -> tabellaContenuto.getSelectionModel().select(x));
        } catch (SQLException e) {
            Ui.errore(e);
        }
    }

    private void vaiAlloStorico() {
        Playlist p = tabellaPlaylist.getSelectionModel().getSelectedItem();
        if (p == null) {
            return;
        }
        apriStorico.accept(p.id());
    }
}
