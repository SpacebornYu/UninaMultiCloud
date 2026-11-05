package it.unina.multicloud.boundary;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import it.unina.multicloud.control.ContenutiController;
import it.unina.multicloud.control.PlaylistController;
import it.unina.multicloud.control.RecensioneController;
import it.unina.multicloud.entity.Album;
import it.unina.multicloud.entity.ElementoMultimediale;
import it.unina.multicloud.entity.Playlist;
import it.unina.multicloud.entity.Utente;
import it.unina.multicloud.entity.UtenteRef;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

class ElementiView extends VBox {

    private static final UtenteRef TUTTI = new UtenteRef(0, "Tutti gli autori");
    private static final Album NESSUN_ALBUM = new Album(0, "- Nessun album -", "", null, 0, "", 0, 0);

    private final Utente utente;
    private final ContenutiController contenuti = new ContenutiController();
    private final PlaylistController playlist = new PlaylistController();
    private final RecensioneController recensioni = new RecensioneController();

    private final TableView<ElementoMultimediale> tabella = Ui.tabella();
    private final ComboBox<UtenteRef> filtroAutore = new ComboBox<>();
    private final ComboBox<String> filtroTipo = new ComboBox<>();
    private final ObservableList<ElementoMultimediale> dati = FXCollections.observableArrayList();
    private final TextField ricerca = new TextField();
    private final Label contatore = new Label();

    ElementiView(Utente utente) {
        this.utente = utente;
        setSpacing(12);

        filtroTipo.getItems().addAll("Qualsiasi playlist", "privata", "pubblica", "condivisa");
        filtroTipo.getSelectionModel().selectFirst();
        filtroTipo.setMinWidth(Region.USE_PREF_SIZE);
        filtroAutore.getItems().add(TUTTI);
        try {
            filtroAutore.getItems().addAll(contenuti.elencoUtenti());
        } catch (SQLException e) {
            Ui.errore(e);
        }
        filtroAutore.getSelectionModel().selectFirst();
        filtroAutore.setMinWidth(Region.USE_PREF_SIZE);
        filtroAutore.valueProperty().addListener((o, a, b) -> aggiorna());
        filtroTipo.valueProperty().addListener((o, a, b) -> aggiorna());

        ricerca.setPromptText("Cerca per titolo, autore o album...");
        ricerca.setPrefWidth(250);
        FilteredList<ElementoMultimediale> filtrati = new FilteredList<>(dati, e -> true);
        ricerca.textProperty().addListener((o, a, testo) -> {
            String q = testo == null ? "" : testo.trim().toLowerCase();
            filtrati.setPredicate(e -> q.isEmpty()
                    || e.titolo().toLowerCase().contains(q)
                    || e.autoreUsername().toLowerCase().contains(q)
                    || (e.albumTitolo() != null && e.albumTitolo().toLowerCase().contains(q)));
            aggiornaContatore(filtrati.size());
        });
        tabella.setItems(filtrati);

        Button reset = Ui.bottone("Reset");
        reset.getStyleClass().add("ghost");
        reset.setOnAction(e -> {
            ricerca.clear();
            filtroAutore.getSelectionModel().selectFirst();
            filtroTipo.getSelectionModel().selectFirst();
        });

        contatore.getStyleClass().add("badge");
        contatore.setMinWidth(Region.USE_PREF_SIZE);

        Button carica = Ui.bottone("+ Carica elemento");
        carica.getStyleClass().add("primary");
        carica.setOnAction(e -> dialogCarica());
        Region spazio = new Region();
        HBox.setHgrow(spazio, Priority.ALWAYS);
        HBox filtri = new HBox(10, ricerca, filtroAutore, filtroTipo, reset, spazio, contatore, carica);
        filtri.setAlignment(Pos.CENTER_LEFT);
        filtri.getStyleClass().add("toolbar-card");

        tabella.getColumns().add(Ui.colonna("Titolo", 200, ElementoMultimediale::titolo));
        tabella.getColumns().add(Ui.colonnaBadge("Tipo", 80, ElementoMultimediale::tipo));
        tabella.getColumns().add(Ui.colonna("Durata", 70, ElementoMultimediale::durataFormattata));
        tabella.getColumns().add(Ui.colonna("Autore", 120, ElementoMultimediale::autoreUsername));
        tabella.getColumns().add(Ui.colonna("Album", 150,
                e -> e.albumTitolo() == null ? "-" : e.albumTitolo()));
        tabella.getColumns().add(Ui.colonnaVoto("Voto", 110,
                e -> e.nRecensioni() == 0 ? "-" : String.format("%.1f (%d)", e.mediaPunteggio(), e.nRecensioni())));
        tabella.getColumns().add(Ui.colonna("Descrizione", 240, ElementoMultimediale::descrizione));
        VBox.setVgrow(tabella, Priority.ALWAYS);

        tabella.setRowFactory(t -> {
            TableRow<ElementoMultimediale> riga = new TableRow<>();
            riga.setOnMouseClicked(ev -> {
                if (ev.getClickCount() == 2 && !riga.isEmpty()) {
                    dialogRecensioni();
                }
            });
            return riga;
        });

        Button inPlaylist = Ui.bottone("+ Aggiungi a playlist");
        inPlaylist.getStyleClass().add("primary");
        inPlaylist.setOnAction(e -> dialogAggiungiAPlaylist());
        inPlaylist.disableProperty().bind(tabella.getSelectionModel().selectedItemProperty().isNull());

        Button cambiaAlbum = Ui.bottone("Assegna ad album");
        cambiaAlbum.setOnAction(e -> dialogAssegnaAlbum());
        cambiaAlbum.disableProperty().bind(Bindings.createBooleanBinding(() -> {
            ElementoMultimediale sel = tabella.getSelectionModel().getSelectedItem();
            return sel == null || sel.autoreId() != utente.id();
        }, tabella.getSelectionModel().selectedItemProperty()));

        Button recensisci = Ui.bottone("Recensioni");
        recensisci.setOnAction(e -> dialogRecensioni());
        recensisci.disableProperty().bind(tabella.getSelectionModel().selectedItemProperty().isNull());

        Label suggerimento = new Label("Doppio clic su un elemento per leggere o lasciare recensioni");
        suggerimento.getStyleClass().add("muted");

        HBox azioni = new HBox(10, inPlaylist, cambiaAlbum, recensisci, suggerimento);
        azioni.setAlignment(Pos.CENTER_LEFT);

        getChildren().addAll(filtri, tabella, azioni);
    }

    private void aggiornaContatore(int n) {
        contatore.setText(n == 1 ? "1 elemento" : n + " elementi");
    }

    void aggiorna() {
        try {
            UtenteRef a = filtroAutore.getValue();
            Integer autore = (a == null || a == TUTTI) ? null : a.id();
            String tipo = filtroTipo.getSelectionModel().getSelectedIndex() <= 0 ? null : filtroTipo.getValue();
            dati.setAll(contenuti.elencoElementi(utente.id(), autore, tipo));
            aggiornaContatore(tabella.getItems().size());
        } catch (SQLException e) {
            Ui.errore(e);
        }
    }

    private void dialogCarica() {
        TextField titolo = new TextField();
        titolo.setPromptText("es. Tramonto a Posillipo");
        ComboBox<String> tipo = new ComboBox<>(FXCollections.observableArrayList("audio", "video"));
        tipo.getSelectionModel().selectFirst();

        Spinner<Integer> minuti = new Spinner<>(0, 599, 3);
        minuti.setEditable(true);
        minuti.setPrefWidth(85);
        Spinner<Integer> secondi = new Spinner<>(0, 59, 30);
        secondi.setEditable(true);
        secondi.setPrefWidth(85);
        HBox boxDurata = new HBox(8, minuti, new Label("min"), secondi, new Label("sec"));
        boxDurata.setAlignment(Pos.CENTER_LEFT);

        TextArea descrizione = new TextArea();
        descrizione.setPromptText("Breve descrizione del brano o video...");
        descrizione.setPrefRowCount(3);
        TextField copertina = new TextField();
        copertina.setPromptText("Opzionale (es. covers/copertina.jpg)");
        ComboBox<Album> album = new ComboBox<>();
        album.getItems().add(NESSUN_ALBUM);
        try {
            album.getItems().addAll(contenuti.elencoAlbum(utente.id()));
        } catch (SQLException e) {
            Ui.errore(e);
        }
        album.getSelectionModel().selectFirst();

        GridPane g = new GridPane();
        g.setHgap(12);
        g.setVgap(10);
        g.addRow(0, Ui.campo("Titolo *"), titolo);
        g.addRow(1, Ui.campo("Tipo"), tipo);
        g.addRow(2, Ui.campo("Durata"), boxDurata);
        g.addRow(3, Ui.campo("Album"), album);
        g.addRow(4, Ui.campo("Descrizione"), descrizione);
        g.addRow(5, Ui.campo("Copertina"), copertina);

        Ui.mostraModale("Pubblica nuovo elemento multimediale", g, "Pubblica", () -> {
            if (titolo.getText().isBlank()) {
                Ui.info("Il titolo è obbligatorio");
                return false;
            }
            try {
                minuti.commitValue();
                secondi.commitValue();
                int durataTotale = minuti.getValue() * 60 + secondi.getValue();
                if (durataTotale <= 0) {
                    Ui.info("La durata deve essere di almeno 1 secondo");
                    return false;
                }
                Album a = album.getValue();
                Integer albumId = (a == null || a == NESSUN_ALBUM) ? null : a.id();
                contenuti.caricaElemento(utente.id(), titolo.getText().trim(), tipo.getValue(),
                        durataTotale, descrizione.getText(),
                        copertina.getText().isBlank() ? null : copertina.getText().trim(),
                        albumId);
                Ui.toast("Elemento pubblicato");
                aggiorna();
                return true;
            } catch (NumberFormatException ex) {
                Ui.info("Inserisci valori validi per minuti e secondi");
                return false;
            } catch (SQLException ex) {
                Ui.errore(ex);
                return false;
            }
        });
    }

    private void dialogAssegnaAlbum() {
        ElementoMultimediale e = tabella.getSelectionModel().getSelectedItem();
        if (e == null || e.autoreId() != utente.id()) {
            return;
        }
        try {
            List<Album> opzioni = new ArrayList<>();
            opzioni.add(NESSUN_ALBUM);
            opzioni.addAll(contenuti.elencoAlbum(utente.id()));
            Ui.scelta("Assegna ad album",
                    "Scegli l'album per \"" + e.titolo() + "\" (oppure seleziona \"Nessun album\" per rimuoverlo):",
                    opzioni, scelto -> {
                        try {
                            Integer idAlbum = scelto == NESSUN_ALBUM ? null : scelto.id();
                            contenuti.assegnaAlbum(utente.id(), e.id(), idAlbum);
                            Ui.toast(idAlbum == null ? "Rimosso dall'album" : "Assegnato a \"" + scelto.titolo() + "\"");
                            aggiorna();
                        } catch (SQLException ex) {
                            Ui.errore(ex);
                        }
                    });
        } catch (SQLException ex) {
            Ui.errore(ex);
        }
    }

    private void dialogAggiungiAPlaylist() {
        ElementoMultimediale e = tabella.getSelectionModel().getSelectedItem();
        if (e == null) {
            Ui.info("Seleziona prima un elemento");
            return;
        }
        try {
            List<Playlist> disponibili = playlist.modificabili(utente.id());
            if (disponibili.isEmpty()) {
                Ui.info("Non ci sono playlist disponibili: creane una dalla sezione Playlist");
                return;
            }
            Ui.scelta("Aggiungi a playlist",
                    "Scegli la playlist (propria o condivisa da un amico) per \"" + e.titolo() + "\"",
                    disponibili, p -> {
                        try {
                            playlist.aggiungiElemento(utente.id(), p.id(), e.id());
                            Ui.toast("Elemento aggiunto a \"" + p.nome() + "\"");
                        } catch (SQLException ex) {
                            Ui.errore(ex);
                        }
                    });
        } catch (SQLException ex) {
            Ui.errore(ex);
        }
    }

    private void dialogRecensioni() {
        ElementoMultimediale e = tabella.getSelectionModel().getSelectedItem();
        if (e == null) {
            Ui.info("Seleziona prima un elemento");
            return;
        }
        RecensioniDialog.mostra("Recensioni - " + e.titolo(),
                () -> recensioni.recensioniElemento(e.id()),
                (p, t) -> recensioni.recensisciElemento(utente.id(), e.id(), p, t),
                this::aggiorna);
    }
}
