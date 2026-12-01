package simulador.ui.circuito;

/**
 * Cable entre dos terminales (dos pines del micro, un componente y un pin,
 * dos componentes…).
 *
 * <p>El cable sólo <em>une redes</em>: quién manda en cada red lo decide
 * {@link ResolvedorCircuito} según la alimentación y los puertos en salida.</p>
 */
public final class Cable {

    private final Terminal a;
    private final Terminal b;
    private boolean seleccionado;

    public Cable(Terminal a, Terminal b) {
        this.a = a;
        this.b = b;
    }

    public Terminal getA() {
        return a;
    }

    public Terminal getB() {
        return b;
    }

    public boolean isSeleccionado() {
        return seleccionado;
    }

    public void setSeleccionado(boolean seleccionado) {
        this.seleccionado = seleccionado;
    }

    /** ¿Une exactamente estos dos terminales? */
    public boolean une(Terminal x, Terminal y) {
        return (a == x && b == y) || (a == y && b == x);
    }

    /** ¿Pasa el cable por el punto? (distancia perpendicular al segmento). */
    public boolean contiene(double px, double py, double tolerancia) {
        double x1 = a.getX(), y1 = a.getY();
        double x2 = b.getX(), y2 = b.getY();
        double dx = x2 - x1, dy = y2 - y1;
        double longitud2 = dx * dx + dy * dy;
        double t = 0;
        if (longitud2 > 0) {
            t = ((px - x1) * dx + (py - y1) * dy) / longitud2;
            t = Math.max(0, Math.min(1, t));
        }
        double cx = x1 + t * dx;
        double cy = y1 + t * dy;
        return Math.hypot(px - cx, py - cy) <= tolerancia;
    }

    @Override
    public String toString() {
        return "cable " + a + " ↔ " + b;
    }
}
