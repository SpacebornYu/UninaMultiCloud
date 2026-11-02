package it.unina.multicloud.boundary;

import javafx.scene.Group;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Shape;
import javafx.scene.effect.DropShadow;

// Icona vettoriale UninaMultiCloud (griglia 100x100 scalata alla dimensione richiesta)
final class Logo extends StackPane {

    Logo(double dimensione) {
        this(dimensione, false);
    }

    Logo(double dimensione, boolean invertito) {
        double scala = dimensione / 100.0;

        Rectangle sfondo = new Rectangle(100, 100);
        sfondo.setArcWidth(30);
        sfondo.setArcHeight(30);
        Color c1 = Color.web("#8D8DF7");
        Color c2 = Color.web("#4A4AC2");
        sfondo.setFill(invertito ? Color.WHITE
                : new LinearGradient(0, 0, 1, 1, true, CycleMethod.NO_CYCLE, new Stop(0, c1), new Stop(1, c2)));

        Shape nuvola = new Circle(37, 58, 15);
        nuvola = Shape.union(nuvola, new Circle(54, 47, 21));
        nuvola = Shape.union(nuvola, new Circle(73, 58, 13));
        Rectangle base = new Rectangle(26, 58, 60, 15);
        base.setArcWidth(15);
        base.setArcHeight(15);
        nuvola = Shape.union(nuvola, base);
        nuvola.setFill(invertito
                ? new LinearGradient(0, 0, 1, 1, true, CycleMethod.NO_CYCLE, new Stop(0, c1), new Stop(1, c2))
                : Color.WHITE);
        nuvola.setEffect(new DropShadow(8, 0, 3, Color.rgb(30, 30, 110, invertito ? 0.25 : 0.35)));

        Group barre = new Group(barra(43, 14, invertito), barra(51.5, 25, invertito), barra(60, 18, invertito));
        barre.setTranslateY(0);

        Group disegno = new Group(sfondo, nuvola, barre);
        disegno.setScaleX(scala);
        disegno.setScaleY(scala);

        // Contenitore a dimensione fissa per adattare il Group scalato al layout
        StackPane contenitore = new StackPane(disegno);
        contenitore.setMinSize(dimensione, dimensione);
        contenitore.setPrefSize(dimensione, dimensione);
        contenitore.setMaxSize(dimensione, dimensione);
        contenitore.setEffect(new DropShadow(dimensione * 0.22, 0, dimensione * 0.08,
                Color.rgb(74, 74, 194, 0.40)));
        getChildren().add(contenitore);
        setMinSize(dimensione, dimensione);
        setPrefSize(dimensione, dimensione);
        setMaxSize(dimensione, dimensione);
    }

    private static Rectangle barra(double x, double altezza, boolean invertito) {
        Rectangle r = new Rectangle(5.5, altezza);
        r.setArcWidth(5.5);
        r.setArcHeight(5.5);
        r.setX(x);
        r.setY(60 - altezza / 2);
        r.setFill(invertito ? Color.WHITE : Color.web("#5B5BD6"));
        return r;
    }
}
