package it.unina.multicloud.boundary;

import java.sql.SQLException;
import java.util.Optional;

import it.unina.multicloud.control.AuthController;
import it.unina.multicloud.entity.Utente;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.Stage;

class LoginView extends StackPane {

    private final AuthController auth = new AuthController();

    LoginView(Stage stage) {
        Ui.registraRadice(this);
        HBox corpo = new HBox(pannelloBrand(), pannelloForm(stage));
        corpo.getStyleClass().add("login-root");
        getChildren().add(corpo);
    }

    private StackPane pannelloBrand() {
        Pane decorazioni = new Pane();
        decorazioni.setMouseTransparent(true);
        decorazioni.getChildren().addAll(
                cerchio(330, 60, 170, 0.10), cerchio(-30, 520, 150, 0.08),
                cerchio(430, 470, 90, 0.07), cerchio(60, 130, 40, 0.07));

        Label titolo = new Label("UninaMultiCloud");
        titolo.getStyleClass().add("brand-title");
        Label slogan = new Label("Piattaforma universitaria per la gestione\ne condivisione di contenuti audio e video.");
        slogan.getStyleClass().add("brand-tagline");
        slogan.setWrapText(true);

        VBox vantaggi = new VBox(12,
                vantaggio("Pubblica brani e video e raccoglili in album"),
                vantaggio("Crea playlist private, pubbliche o condivise"),
                vantaggio("Recensisci e scopri i contenuti dei tuoi amici"));

        VBox contenuto = new VBox(16, new Logo(76, true), titolo, slogan, spazio(10), vantaggi);
        contenuto.setAlignment(Pos.CENTER_LEFT);
        contenuto.setPadding(new Insets(0, 56, 0, 56));

        StackPane p = new StackPane(decorazioni, contenuto);
        StackPane.setAlignment(contenuto, Pos.CENTER_LEFT);
        p.getStyleClass().add("login-brand");
        p.setPrefWidth(440);
        p.setMinWidth(440);
        p.setMaxWidth(440);
        return p;
    }

    private static Circle cerchio(double x, double y, double raggio, double opacita) {
        return new Circle(x, y, raggio, Color.rgb(255, 255, 255, opacita));
    }

    private static HBox vantaggio(String testo) {
        Label spunta = new Label("✓");
        spunta.getStyleClass().add("benefit-check");
        Label l = new Label(testo);
        l.getStyleClass().add("benefit-text");
        l.setWrapText(true);
        HBox h = new HBox(12, spunta, l);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    private StackPane pannelloForm(Stage stage) {
        Label benvenuto = new Label("Accesso");
        benvenuto.getStyleClass().add("login-title");
        Label sottotitolo = new Label("Inserisci le tue credenziali");
        sottotitolo.getStyleClass().add("muted");

        TextField username = new TextField();
        username.setPromptText("es. mario.rossi");
        PasswordField password = new PasswordField();
        password.setPromptText("Password");
        username.setOnAction(e -> password.requestFocus());

        Label errore = new Label();
        errore.getStyleClass().add("login-error");
        errore.setWrapText(true);
        errore.setManaged(false);
        errore.setVisible(false);

        Button accedi = Ui.bottone("Accedi");
        accedi.setDefaultButton(true);
        accedi.setMaxWidth(Double.MAX_VALUE);
        accedi.getStyleClass().add("login-button");

        Label etichettaDemo = new Label("Account di prova (clicca per accedere):");
        etichettaDemo.getStyleClass().add("muted");
        FlowPane profiliDemo = new FlowPane(6, 6);
        for (String demo : new String[]{"mario.rossi", "giulia.verdi", "luca.bianchi",
                "sara.neri", "paolo.esposito", "anna.russo"}) {
            Button chip = new Button("@" + demo);
            chip.getStyleClass().add("quick-chip");
            chip.setOnAction(e -> {
                username.setText(demo);
                password.setText("password");
                accedi.fire();
            });
            profiliDemo.getChildren().add(chip);
        }
        VBox boxDemo = new VBox(6, etichettaDemo, profiliDemo);
        boxDemo.getStyleClass().add("login-hint");

        VBox form = new VBox(6, benvenuto, sottotitolo, spazio(18),
                Ui.campo("Username"), username, spazio(6),
                Ui.campo("Password"), password, spazio(6), errore, spazio(8), accedi,
                spazio(16), boxDemo);
        form.setMaxWidth(360);
        form.setMaxHeight(Region.USE_PREF_SIZE);

        StackPane p = new StackPane(form);
        p.getStyleClass().add("login-form-panel");
        HBox.setHgrow(p, Priority.ALWAYS);

        username.textProperty().addListener((o, a, b) -> nascondi(errore));
        password.textProperty().addListener((o, a, b) -> nascondi(errore));

        accedi.setOnAction(e -> {
            if (username.getText().isBlank() || password.getText().isEmpty()) {
                mostra(errore, "Inserisci username e password");
                Ui.scuoti(form);
                return;
            }
            accedi.setDisable(true);
            accedi.setText("Accesso in corso...");
            try {
                Optional<Utente> u = auth.login(username.getText().trim(), password.getText());
                if (u.isPresent()) {
                    App.mostraPrincipale(stage, u.get());
                    return;
                }
                mostra(errore, "Username o password non corretti");
                password.clear();
                password.requestFocus();
                Ui.scuoti(form);
            } catch (SQLException ex) {
                Ui.errore(ex);
            }
            accedi.setDisable(false);
            accedi.setText("Accedi");
        });
        return p;
    }

    private static void mostra(Label errore, String testo) {
        errore.setText(testo);
        errore.setManaged(true);
        errore.setVisible(true);
    }

    private static void nascondi(Label errore) {
        errore.setManaged(false);
        errore.setVisible(false);
    }

    private static Region spazio(double altezza) {
        Region r = new Region();
        r.setMinHeight(altezza);
        r.setPrefHeight(altezza);
        return r;
    }
}
