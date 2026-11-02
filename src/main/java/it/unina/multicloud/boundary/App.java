package it.unina.multicloud.boundary;

import it.unina.multicloud.entity.Utente;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class App extends Application {

    static final String STILE = App.class.getResource("/style.css").toExternalForm();

    @Override
    public void start(Stage stage) {
        stage.setTitle("UninaMultiCloud");
        mostraLogin(stage);
        stage.show();
    }

    static void mostraLogin(Stage stage) {
        Ui.registraRadice(null);
        stage.setMinWidth(0);
        stage.setMinHeight(0);
        Scene scena = new Scene(new LoginView(stage), 940, 600);
        scena.getStylesheets().add(STILE);
        stage.setScene(scena);
        if (!stage.isFullScreen()) {
            stage.centerOnScreen();
        }
    }

    static void mostraPrincipale(Stage stage, Utente utente) {
        Scene scena = new Scene(new MainView(stage, utente), 1200, 740);
        scena.getStylesheets().add(STILE);
        stage.setScene(scena);
        stage.setMinWidth(960);
        stage.setMinHeight(600);
        if (!stage.isFullScreen()) {
            stage.centerOnScreen();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
