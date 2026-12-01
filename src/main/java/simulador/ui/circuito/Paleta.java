package simulador.ui.circuito;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.VBox;

/**
 * Panel lateral con los componentes disponibles (LED, botón, interruptor,
 * potenciómetro, resistencia, display 7 seg, VCC y GND).
 *
 * <p>Dos formas de colocar un componente en el {@link Lienzo}:</p>
 * <ol>
 *   <li><b>clic</b> en el elemento → se activa el modo de colocación y el
 *       siguiente clic en el lienzo lo deja allí;</li>
 *   <li><b>arrastre</b> del elemento hasta el lienzo (drag &amp; drop).</li>
 * </ol>
 */
public class Paleta extends VBox {

    /** Se invoca cuando el usuario elige un tipo para colocar. */
    private java.util.function.Consumer<TipoComponente> onElegir = t -> { };

    public Paleta() {
        getStyleClass().add("paleta");
        setPadding(new Insets(8));
        setSpacing(6);
        setPrefWidth(168);

        Label titulo = new Label("Componentes");
        titulo.getStyleClass().add("subtitulo");
        getChildren().add(titulo);

        Label ayuda = new Label("Clic para colocar,\no arrastra al lienzo");
        ayuda.getStyleClass().add("etiqueta-tenue");
        ayuda.setWrapText(true);
        getChildren().add(ayuda);

        for (TipoComponente tipo : TipoComponente.values()) {
            if (!tipo.enPaleta()) {
                continue; // el microcontrolador no se coloca
            }
            getChildren().add(ficha(tipo));
        }
    }

    public void setOnElegir(java.util.function.Consumer<TipoComponente> onElegir) {
        this.onElegir = onElegir;
    }

    /** Ficha de un componente: clic = colocar; arrastre = drag & drop. */
    private VBox ficha(TipoComponente tipo) {
        VBox caja = new VBox(2);
        caja.getStyleClass().add("paleta-item");
        caja.setAlignment(Pos.CENTER_LEFT);
        caja.setPadding(new Insets(6, 8, 6, 8));

        Label nombre = new Label(icono(tipo) + "  " + tipo.getNombre());
        nombre.getStyleClass().add("etiqueta");
        Label tam = new Label((int) tipo.getAncho() + " × " + (int) tipo.getAlto() + " px");
        tam.getStyleClass().add("etiqueta-tenue");
        caja.getChildren().addAll(nombre, tam);

        caja.setOnMouseClicked(e -> {
            if (e.getClickCount() == 1 && e.getButton() == javafx.scene.input.MouseButton.PRIMARY) {
                onElegir.accept(tipo);
            }
        });
        caja.setOnDragDetected(e -> {
            Dragboard db = caja.startDragAndDrop(TransferMode.COPY);
            ClipboardContent contenido = new ClipboardContent();
            contenido.putString(tipo.name());
            db.setContent(contenido);
            e.consume();
        });
        Tooltip.install(caja, new Tooltip("Clic: modo colocación\n"
                + "Arrastre: suelta en el lienzo"));
        return caja;
    }

    /** Pequeño icono de texto por tipo (sin imágenes externas). */
    private String icono(TipoComponente tipo) {
        return switch (tipo) {
            case LED -> "●";
            case BOTON -> "◉";
            case INTERRUPTOR -> "⏻";
            case POTENCIOMETRO -> "🎛";
            case RESISTENCIA -> "∿";
            case DISPLAY -> "8";
            case VCC -> "▲";
            case GND -> "▼";
            default -> "■";
        };
    }
}
