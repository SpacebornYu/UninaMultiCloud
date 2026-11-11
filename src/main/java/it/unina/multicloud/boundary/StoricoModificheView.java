package it.unina.multicloud.boundary;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import it.unina.multicloud.control.PlaylistController;
import it.unina.multicloud.entity.ModificaPlaylist;
import it.unina.multicloud.entity.Playlist;
import it.unina.multicloud.entity.PlaylistVisibile;
import it.unina.multicloud.entity.Utente;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

// Sezione dedicata allo storico delle modifiche sulle playlist
class StoricoModificheView extends VBox {

    private record SceltaPlaylist(int id, String nome, String tipo, String proprietario, String ultimaModifica) {
        @Override
        public String toString() {
            return nome + " (" + tipo + " - " + proprietario + ")";
        }
    }

    private final Utente utente;
    private final PlaylistController playlist = new PlaylistController();
    private final ComboBox<SceltaPlaylist> selettore = new ComboBox<>();
    private final TextField filtroTesto = new TextField();
    private final ObservableList<ModificaPlaylist> dati = FXCollections.observableArrayList();
    private final Label riepilogo = new Label();
    private final TableView<ModificaPlaylist> tabella = Ui.tabella();
    private Integer playlistDaSelezionare;

    StoricoModificheView(Utente utente) {
        this.utente = utente;
        setSpacing(12);
        setPadding(new Insets(10));

        selettore.setPrefWidth(300);
        selettore.setMinWidth(Region.USE_PREF_SIZE);
        selettore.setPromptText("Scegli una playlist...");
        selettore.setOnAction(e -> caricaStorico());

        filtroTesto.setPromptText("Filtra per utente o operazione...");
        filtroTesto.setPrefWidth(230);
        FilteredList<ModificaPlaylist> filtrati = new FilteredList<>(dati, m -> true);
        filtroTesto.textProperty().addListener((o, a, testo) -> {
            String q = testo == null ? "" : testo.trim().toLowerCase();
            filtrati.setPredicate(m -> q.isEmpty()
                    || m.utenteUsername().toLowerCase().contains(q)
                    || m.azione().toLowerCase().contains(q));
        });
        tabella.setItems(filtrati);

        Button ricarica = Ui.bottone("Aggiorna");
        ricarica.setOnAction(e -> aggiorna());

        riepilogo.getStyleClass().add("badge");
        riepilogo.setMinWidth(Region.USE_PREF_SIZE);
        Region spazio = new Region();
        HBox.setHgrow(spazio, Priority.ALWAYS);

        HBox barra = new HBox(10, Ui.campo("Playlist:"), selettore, filtroTesto,
                spazio, riepilogo, ricarica);
        barra.setAlignment(Pos.CENTER_LEFT);
        barra.getStyleClass().add("toolbar-card");

        tabella.getColumns().add(Ui.colonna("Utente", 160, m -> "@" + m.utenteUsername()));
        tabella.getColumns().add(Ui.colonna("Data e ora", 160, ModificaPlaylist::dataFormattata));
        tabella.getColumns().add(Ui.colonna("Operazione effettuata", 420, ModificaPlaylist::azione));
        tabella.setPlaceholder(new Label("Nessuna modifica registrata per questa playlist"));
        VBox.setVgrow(tabella, Priority.ALWAYS);

        getChildren().addAll(barra, tabella);
    }

    void apriPerPlaylist(int playlistId) {
        this.playlistDaSelezionare = playlistId;
    }

    void aggiorna() {
        try {
            Integer targetId = playlistDaSelezionare;
            if (targetId == null && selettore.getValue() != null) {
                targetId = selettore.getValue().id();
            }
            playlistDaSelezionare = null;

            List<SceltaPlaylist> voci = new ArrayList<>();
            for (Playlist p : playlist.proprie(utente.id())) {
                voci.add(new SceltaPlaylist(p.id(), p.nome(), p.tipo(), "mia", p.ultimaModificaFormattata()));
            }
            for (PlaylistVisibile p : playlist.visibili(utente.id())) {
                voci.add(new SceltaPlaylist(p.id(), p.nome(), p.tipo(), "@" + p.proprietarioUsername(),
                        p.ultimaModificaFormattata()));
            }

            selettore.setItems(FXCollections.observableArrayList(voci));
            if (!voci.isEmpty()) {
                SceltaPlaylist scelta = voci.get(0);
                if (targetId != null) {
                    int idCercato = targetId;
                    scelta = voci.stream().filter(v -> v.id() == idCercato).findFirst().orElse(voci.get(0));
                }
                selettore.getSelectionModel().select(scelta);
                caricaStorico();
            } else {
                dati.clear();
                riepilogo.setText("0 modifiche");
            }
        } catch (SQLException e) {
            Ui.errore(e);
        }
    }

    private void caricaStorico() {
        SceltaPlaylist sel = selettore.getValue();
        if (sel == null) {
            dati.clear();
            riepilogo.setText("0 modifiche");
            return;
        }
        try {
            List<ModificaPlaylist> righe = playlist.storicoModifiche(sel.id());
            dati.setAll(righe);
            riepilogo.setText("Modifiche registrate: " + righe.size());
        } catch (SQLException e) {
            Ui.errore(e);
        }
    }
}
