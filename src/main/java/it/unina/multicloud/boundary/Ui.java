package it.unina.multicloud.boundary;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;

import it.unina.multicloud.control.Database;
import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.SequentialTransition;
import javafx.animation.TranslateTransition;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

// Componenti grafici, tabelle, notifiche e pannelli modali condivisi tra le viste
final class Ui {

    private static StackPane radice;

    private Ui() {
    }

    static void registraRadice(StackPane r) {
        radice = r;
    }

    static void applicaStile(Dialog<?> dialog) {
        dialog.getDialogPane().getStylesheets().add(App.STILE);
    }

    static Button bottone(String testo) {
        Button b = new Button(testo);
        b.setMinWidth(Region.USE_PREF_SIZE);
        return b;
    }

    static Label titolo(String testo) {
        Label l = new Label(testo);
        l.getStyleClass().add("section-title");
        l.setMinWidth(Region.USE_PREF_SIZE);
        return l;
    }

    static Label campo(String testo) {
        Label l = new Label(testo.toUpperCase());
        l.getStyleClass().add("field-label");
        l.setMinWidth(Region.USE_PREF_SIZE);
        return l;
    }

    static void errore(Exception e) {
        if (radice == null) {
            Alert a = new Alert(Alert.AlertType.ERROR, Database.messaggio(e));
            a.setHeaderText("Operazione non riuscita");
            applicaStile(a);
            a.showAndWait();
            return;
        }
        Label msg = new Label(Database.messaggio(e));
        msg.setWrapText(true);
        mostraPannello("Operazione non riuscita", msg, 420);
    }

    static void info(String messaggio) {
        if (radice == null) {
            Alert a = new Alert(Alert.AlertType.INFORMATION, messaggio);
            a.setHeaderText(null);
            applicaStile(a);
            a.showAndWait();
            return;
        }
        Label msg = new Label(messaggio);
        msg.setWrapText(true);
        mostraPannello("Avviso", msg, 400);
    }

    // Pannello modale interno con solo pulsante Chiudi (evita problemi con finestre native in fullscreen)
    static void mostraPannello(String titolo, Node contenuto, double larghezza) {
        if (radice == null) {
            return;
        }
        StackPane sfondo = new StackPane();
        sfondo.getStyleClass().add("modal-backdrop");

        Label intestazione = new Label(titolo);
        intestazione.getStyleClass().add("modal-title");

        Button chiudi = bottone("Chiudi");
        chiudi.setCancelButton(true);
        chiudi.setOnAction(e -> radice.getChildren().remove(sfondo));
        HBox barraBottoni = new HBox(10, chiudi);
        barraBottoni.setAlignment(Pos.CENTER_RIGHT);

        VBox scheda = new VBox(16, intestazione, contenuto, barraBottoni);
        scheda.getStyleClass().add("modal-card");
        scheda.setPrefWidth(larghezza);
        scheda.setMaxWidth(larghezza);
        scheda.setMaxHeight(Region.USE_PREF_SIZE);

        sfondo.setOnMouseClicked(e -> {
            if (e.getTarget() == sfondo) {
                radice.getChildren().remove(sfondo);
            }
        });
        sfondo.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                radice.getChildren().remove(sfondo);
            }
        });

        sfondo.getChildren().add(scheda);
        radice.getChildren().add(sfondo);
        dissolvi(scheda);
    }

    static void mostraModale(String titolo, Node contenuto, String testoConferma, BooleanSupplier onConferma) {
        mostraModale(titolo, contenuto, testoConferma, false, onConferma);
    }

    static void mostraModale(String titolo, Node contenuto, String testoConferma, boolean pericolo,
                             BooleanSupplier onConferma) {
        if (radice == null) {
            return;
        }
        StackPane sfondo = new StackPane();
        sfondo.getStyleClass().add("modal-backdrop");

        Label intestazione = new Label(titolo);
        intestazione.getStyleClass().add("modal-title");

        Button annulla = bottone("Annulla");
        annulla.setCancelButton(true);
        annulla.setOnAction(e -> radice.getChildren().remove(sfondo));

        Button conferma = bottone(testoConferma);
        conferma.getStyleClass().add(pericolo ? "danger" : "primary");
        if (!pericolo) {
            conferma.setDefaultButton(true);
        }
        conferma.setOnAction(e -> {
            if (onConferma.getAsBoolean()) {
                radice.getChildren().remove(sfondo);
            }
        });

        HBox barraBottoni = new HBox(10, annulla, conferma);
        barraBottoni.setAlignment(Pos.CENTER_RIGHT);

        VBox scheda = new VBox(16, intestazione, contenuto, barraBottoni);
        scheda.getStyleClass().add("modal-card");
        scheda.setPrefWidth(480);
        scheda.setMaxWidth(480);
        scheda.setMaxHeight(Region.USE_PREF_SIZE);

        sfondo.setOnMouseClicked(e -> {
            if (e.getTarget() == sfondo) {
                radice.getChildren().remove(sfondo);
            }
        });
        sfondo.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                radice.getChildren().remove(sfondo);
            }
        });

        sfondo.getChildren().add(scheda);
        radice.getChildren().add(sfondo);
        dissolvi(scheda);
    }

    static void conferma(String titolo, String messaggio, String testoConferma, Runnable onConferma) {
        Label testo = new Label(messaggio);
        testo.setWrapText(true);
        mostraModale(titolo, testo, testoConferma, true, () -> {
            onConferma.run();
            return true;
        });
    }

    // Selettore con filtro testuale e doppio clic
    static <T> void scelta(String titolo, String sottotitolo, List<T> opzioni, Consumer<T> onConferma) {
        if (opzioni == null || opzioni.isEmpty()) {
            return;
        }
        Label desc = new Label(sottotitolo);
        desc.setWrapText(true);
        desc.getStyleClass().add("muted");

        FilteredList<T> filtrate = new FilteredList<>(FXCollections.observableArrayList(opzioni), x -> true);
        TextField cerca = new TextField();
        cerca.setPromptText("Filtra...");

        ListView<T> lista = new ListView<>(filtrate);
        lista.setPrefHeight(Math.min(220, Math.max(110, opzioni.size() * 38.0)));
        lista.getSelectionModel().selectFirst();

        cerca.textProperty().addListener((o, a, testo) -> {
            String q = testo == null ? "" : testo.trim().toLowerCase();
            filtrate.setPredicate(item -> q.isEmpty() || item.toString().toLowerCase().contains(q));
            if (!filtrate.isEmpty()) {
                lista.getSelectionModel().selectFirst();
            }
        });

        VBox corpo = opzioni.size() > 4
                ? new VBox(10, desc, cerca, lista)
                : new VBox(10, desc, lista);

        mostraModale(titolo, corpo, "Conferma", () -> {
            T selezionato = lista.getSelectionModel().getSelectedItem();
            if (selezionato == null) {
                info("Seleziona un elemento dall'elenco");
                return false;
            }
            onConferma.accept(selezionato);
            return true;
        });

        lista.setOnMouseClicked(ev -> {
            if (ev.getClickCount() == 2 && lista.getSelectionModel().getSelectedItem() != null) {
                T selezionato = lista.getSelectionModel().getSelectedItem();
                if (radice != null && !radice.getChildren().isEmpty()) {
                    Node ultimo = radice.getChildren().get(radice.getChildren().size() - 1);
                    if (ultimo.getStyleClass().contains("modal-backdrop")) {
                        radice.getChildren().remove(ultimo);
                    }
                }
                onConferma.accept(selezionato);
            }
        });
    }

    static void toast(String messaggio) {
        if (radice == null) {
            info(messaggio);
            return;
        }
        Label t = new Label("✓ " + messaggio);
        t.getStyleClass().add("toast");
        StackPane.setAlignment(t, Pos.BOTTOM_CENTER);
        StackPane.setMargin(t, new Insets(0, 0, 28, 0));
        t.setOpacity(0);
        t.setMouseTransparent(true);
        radice.getChildren().add(t);

        FadeTransition entra = new FadeTransition(Duration.millis(180), t);
        entra.setToValue(1);
        TranslateTransition sale = new TranslateTransition(Duration.millis(180), t);
        sale.setFromY(14);
        sale.setToY(0);
        PauseTransition attesa = new PauseTransition(Duration.millis(2200));
        FadeTransition esce = new FadeTransition(Duration.millis(300), t);
        esce.setToValue(0);
        SequentialTransition s = new SequentialTransition(new ParallelTransition(entra, sale),
                attesa, esce);
        s.setOnFinished(e -> radice.getChildren().remove(t));
        s.play();
    }

    static void scuoti(Node n) {
        TranslateTransition t = new TranslateTransition(Duration.millis(60), n);
        t.setFromX(0);
        t.setByX(9);
        t.setCycleCount(6);
        t.setAutoReverse(true);
        t.setOnFinished(e -> n.setTranslateX(0));
        t.play();
    }

    static void dissolvi(Node n) {
        n.setOpacity(0);
        FadeTransition f = new FadeTransition(Duration.millis(220), n);
        f.setToValue(1);
        f.play();
    }

    static <T> TableView<T> tabella() {
        TableView<T> t = new TableView<>();
        t.setMinWidth(0);
        t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        Label vuoto = new Label("Nessun elemento da mostrare");
        vuoto.getStyleClass().add("muted");
        t.setPlaceholder(vuoto);
        return t;
    }

    static <S> TableColumn<S, String> colonna(String titolo, double larghezza, Function<S, String> valore) {
        TableColumn<S, String> c = new TableColumn<>(titolo);
        c.setPrefWidth(larghezza);
        c.setMinWidth(45);
        c.setCellValueFactory(cell -> new SimpleStringProperty(valore.apply(cell.getValue())));
        return c;
    }

    static <S> TableColumn<S, String> colonnaBadge(String titolo, double larghezza, Function<S, String> valore) {
        TableColumn<S, String> c = colonna(titolo, larghezza, valore);
        c.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                Label b = new Label(item);
                b.getStyleClass().addAll("badge", "badge-" + item.toLowerCase());
                b.setMinWidth(Region.USE_PREF_SIZE);
                setGraphic(b);
                setText(null);
            }
        });
        return c;
    }

    static <S> TableColumn<S, String> colonnaVoto(String titolo, double larghezza, Function<S, String> valore) {
        TableColumn<S, String> c = colonna(titolo, larghezza, valore);
        c.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                if ("-".equals(item)) {
                    Label l = new Label("-");
                    l.getStyleClass().add("muted");
                    setGraphic(l);
                } else {
                    Label l = new Label("★ " + item);
                    l.getStyleClass().add("rating");
                    setGraphic(l);
                }
                setText(null);
            }
        });
        return c;
    }
}
