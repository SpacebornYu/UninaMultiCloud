package it.unina.multicloud.boundary;

import java.sql.SQLException;
import java.util.List;

import it.unina.multicloud.control.AmiciziaController;
import it.unina.multicloud.control.ContenutiController;
import it.unina.multicloud.entity.Amico;
import it.unina.multicloud.entity.Utente;
import it.unina.multicloud.entity.UtenteRef;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

class AmiciView extends HBox {

    private final Utente utente;
    private final AmiciziaController amicizie = new AmiciziaController();
    private final ContenutiController contenuti = new ContenutiController();
    private final TableView<Amico> tabella = Ui.tabella();
    private final TableView<UtenteRef> tabellaSuggeriti = Ui.tabella();

    AmiciView(Utente utente) {
        this.utente = utente;
        setSpacing(16);
        setPadding(new Insets(10));

        tabella.getColumns().add(Ui.colonna("Username", 150, a -> "@" + a.username()));
        tabella.getColumns().add(Ui.colonna("Nome", 120, Amico::nome));
        tabella.getColumns().add(Ui.colonna("Cognome", 120, Amico::cognome));
        tabella.getColumns().add(Ui.colonna("Amici dal", 105, a -> a.dataInizio().toString()));
        tabella.setPlaceholder(new Label("Non hai ancora aggiunto nessun amico"));
        VBox.setVgrow(tabella, Priority.ALWAYS);

        Button rimuovi = Ui.bottone("Rimuovi amicizia");
        rimuovi.disableProperty().bind(tabella.getSelectionModel().selectedItemProperty().isNull());
        rimuovi.getStyleClass().add("danger");
        rimuovi.setOnAction(e -> rimuovi());

        VBox sinistra = new VBox(10, Ui.titolo("I miei amici"), tabella, new HBox(10, rimuovi));
        sinistra.setMinWidth(0);
        HBox.setHgrow(sinistra, Priority.ALWAYS);

        tabellaSuggeriti.getColumns().add(Ui.colonna("Utente", 220, u -> "@" + u.username()));
        tabellaSuggeriti.setPlaceholder(new Label("Sei già amico di tutti gli utenti registrati!"));
        tabellaSuggeriti.setRowFactory(t -> {
            TableRow<UtenteRef> riga = new TableRow<>();
            riga.setOnMouseClicked(ev -> {
                if (ev.getClickCount() == 2 && !riga.isEmpty()) {
                    aggiungiSelezionato();
                }
            });
            return riga;
        });
        VBox.setVgrow(tabellaSuggeriti, Priority.ALWAYS);

        Button aggiungi = Ui.bottone("+ Stringi amicizia");
        aggiungi.getStyleClass().add("primary");
        aggiungi.disableProperty().bind(tabellaSuggeriti.getSelectionModel().selectedItemProperty().isNull());
        aggiungi.setOnAction(e -> aggiungiSelezionato());

        VBox destra = new VBox(10, Ui.titolo("Altri utenti della piattaforma"),
                tabellaSuggeriti, new HBox(10, aggiungi));
        destra.setPrefWidth(340);
        destra.setMinWidth(0);

        getChildren().addAll(sinistra, destra);
    }

    void aggiorna() {
        try {
            List<Amico> listaAmici = amicizie.amici(utente.id());
            tabella.setItems(FXCollections.observableArrayList(listaAmici));
            List<Integer> giaAmici = listaAmici.stream().map(Amico::id).toList();
            List<UtenteRef> candidati = contenuti.elencoUtenti().stream()
                    .filter(u -> u.id() != utente.id() && !giaAmici.contains(u.id())).toList();
            tabellaSuggeriti.setItems(FXCollections.observableArrayList(candidati));
            if (!candidati.isEmpty()) {
                tabellaSuggeriti.getSelectionModel().selectFirst();
            }
        } catch (SQLException e) {
            Ui.errore(e);
        }
    }

    private void aggiungiSelezionato() {
        UtenteRef u = tabellaSuggeriti.getSelectionModel().getSelectedItem();
        if (u == null) {
            return;
        }
        try {
            amicizie.aggiungi(utente.id(), u.id());
            Ui.toast("Ora sei amico di @" + u.username());
            aggiorna();
        } catch (SQLException ex) {
            Ui.errore(ex);
        }
    }

    private void rimuovi() {
        Amico a = tabella.getSelectionModel().getSelectedItem();
        if (a == null) {
            return;
        }
        Ui.conferma("Rimuovi amicizia",
                "Vuoi interrompere l'amicizia con @" + a.username() + "?\n"
                        + "(Eventuali permessi di modifica collaborativa sulle playlist condivise saranno revocati)",
                "Rimuovi", () -> {
                    try {
                        amicizie.rimuovi(utente.id(), a.id());
                        Ui.toast("Amicizia rimossa");
                        aggiorna();
                    } catch (SQLException e) {
                        Ui.errore(e);
                    }
                });
    }
}
