package pe.pucp.retomar.estudio;

import java.util.Map;
import java.util.function.ToIntFunction;

import static pe.pucp.retomar.estudio.Escenario.Material.*;

public enum Kit {
    E1(Escenario.EXPLORACION, 1, Map.of(TABLON, 6, HIERRO, 1, TRONCO, 2, CARBON, 2),
        Map.of(ESCUDO, 1, TRONCO, 2, CARBON, 2)),
    E2(Escenario.EXPLORACION, 2, Map.of(TABLON, 6, PEPITA, 9, CARBON, 2, PALO, 2),
        Map.of(ANTORCHA, 8, TABLON, 6, PEPITA, 9)),
    T1(Escenario.TALLER, 1, Map.of(TABLON, 6, LOSA, 2, PALO, 1, TRONCO, 2),
        Map.of(BARRIL, 1, PALO, 1, TRONCO, 2)),
    T2(Escenario.TALLER, 2, Map.of(TABLON, 12, PALO, 1, TRONCO, 2),
        Map.of(LETRERO, 3, TABLON, 6, TRONCO, 2));

    public static final int REVISION = 1;
    private static final Escenario.Material[] MATERIALES = Escenario.Material.values();
    private final Escenario escenario;
    private final int variante;
    private final Map<Escenario.Material, Integer> inicio;
    private final Map<Escenario.Material, Integer> pausa;

    Kit(Escenario escenario, int variante, Map<Escenario.Material, Integer> inicio,
        Map<Escenario.Material, Integer> pausa) {
        this.escenario = escenario;
        this.variante = variante;
        this.inicio = inicio;
        this.pausa = pausa;
    }

    public Escenario escenario() { return escenario; }
    public int variante() { return variante; }

    public Map<Escenario.Material, Integer> inicio() { return inicio; }
    public Map<Escenario.Material, Integer> pausa() { return pausa; }

    public boolean coincide(ToIntFunction<Escenario.Material> mochila, boolean desdePausa, int ajenos) {
        if (ajenos != 0) { return false; }
        var esperado = desdePausa ? pausa : inicio;
        for (var material : MATERIALES) {
            if (esperado.getOrDefault(material, 0) != mochila.applyAsInt(material)) { return false; }
        }
        return true;
    }
}
