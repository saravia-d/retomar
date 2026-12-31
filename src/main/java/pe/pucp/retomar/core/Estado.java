package pe.pucp.retomar.core;

import java.util.Optional;
import java.util.function.ToIntFunction;

public record Estado(Ruta ruta, int herramientas, int luz, boolean panel) {
    public Estado {
        if (herramientas < 0 || herramientas > Ruta.HERRAMIENTAS.pasos().size()
                || luz < 0 || luz > Ruta.LUZ.pasos().size()) {
            throw new IllegalArgumentException("Progreso fuera de rango");
        }
    }

    public static Estado inicial() { return new Estado(null, 0, 0, true); }

    public int progreso(Ruta objetivo) {
        return objetivo == Ruta.HERRAMIENTAS ? herramientas : luz;
    }

    public Estado elegir(Ruta elegida) {
        return new Estado(elegida, herramientas, luz, panel);
    }

    public Estado alternarPanel() {
        return new Estado(ruta, herramientas, luz, !panel);
    }

    public Optional<Ruta.Paso> siguiente() {
        if (ruta == null || progreso(ruta) == ruta.pasos().size()) {
            return Optional.empty();
        }
        return Optional.of(ruta.pasos().get(progreso(ruta)));
    }

    public Estado observar(ToIntFunction<Ruta.Recurso> inventario) {
        return siguiente()
            .filter(paso -> inventario.applyAsInt(paso.recurso()) >= paso.cantidad())
            .map(paso -> ruta == Ruta.HERRAMIENTAS
                ? new Estado(ruta, herramientas + 1, luz, panel)
                : new Estado(ruta, herramientas, luz + 1, panel))
            .orElse(this);
    }
}
