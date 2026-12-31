package pe.pucp.retomar.estudio;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.ToIntFunction;

import static pe.pucp.retomar.estudio.Escenario.Material.*;

public enum Escenario {
    EXPLORACION("Equipo de exploración", List.of(pedir(ESCUDO, 1), pedir(ANTORCHA, 8))),
    TALLER("Equipo de taller", List.of(pedir(BARRIL, 1), pedir(LETRERO, 3)));

    public enum Material {
        TRONCO("tronco de roble", "troncos de roble"),
        TABLON("tablón de roble", "tablones de roble"),
        PALO("palo", "palos"),
        PEPITA("pepita de hierro", "pepitas de hierro"),
        HIERRO("lingote de hierro", "lingotes de hierro"),
        CARBON("carbón", "unidades de carbón"),
        LOSA("losa de roble", "losas de roble"),
        ESCUDO("escudo", "escudos"),
        ANTORCHA("antorcha", "antorchas"),
        BARRIL("barril", "barriles"),
        LETRERO("letrero de roble", "letreros de roble");

        private final String singular;
        private final String plural;

        Material(String singular, String plural) {
            this.singular = singular;
            this.plural = plural;
        }

        public String cantidad(int n) {
            return n + " " + (n == 1 ? singular : plural);
        }
    }

    public record Cantidad(Material material, int unidades) {
        public String texto() { return material.cantidad(unidades); }
    }

    record Receta(int rinde, List<Cantidad> ingredientes) { }

    public record Pista(Material material, int unidades, String accion) { }

    private static final Map<Material, Receta> RECETAS = Map.of(
        HIERRO, receta(1, pedir(PEPITA, 9)),
        TABLON, receta(4, pedir(TRONCO, 1)),
        PALO, receta(4, pedir(TABLON, 2)),
        LOSA, receta(6, pedir(TABLON, 3)),
        ESCUDO, receta(1, pedir(TABLON, 6), pedir(HIERRO, 1)),
        ANTORCHA, receta(4, pedir(CARBON, 1), pedir(PALO, 1)),
        BARRIL, receta(1, pedir(TABLON, 6), pedir(LOSA, 2)),
        LETRERO, receta(3, pedir(TABLON, 6), pedir(PALO, 1))
    );

    private final String titulo;
    private final List<Cantidad> metas;

    Escenario(String titulo, List<Cantidad> metas) {
        this.titulo = titulo;
        this.metas = metas;
    }

    public String titulo() { return titulo; }

    public List<Cantidad> metas() { return metas; }

    public String objetivo() {
        return metas.getFirst().texto() + " y " + metas.getLast().texto();
    }

    public int metasEnMochila(ToIntFunction<Material> inventario) {
        int mascara = 0;
        for (int i = 0; i < metas.size(); i++) {
            Cantidad meta = metas.get(i);
            if (inventario.applyAsInt(meta.material()) >= meta.unidades()) {
                mascara |= 1 << i;
            }
        }
        return mascara;
    }

    static Receta recetaDe(Material material) { return RECETAS.get(material); }

    public Optional<Pista> siguiente(ToIntFunction<Material> inventario) {
        for (Cantidad meta : metas) {
            if (inventario.applyAsInt(meta.material()) < meta.unidades()) {
                return Optional.of(pendiente(meta, inventario));
            }
        }
        return Optional.empty();
    }

    private static Pista pendiente(Cantidad meta, ToIntFunction<Material> inventario) {
        Material material = meta.material();
        int faltan = meta.unidades() - inventario.applyAsInt(material);
        Receta receta = RECETAS.get(material);
        if (receta == null) {
            return new Pista(material, faltan, "Busca " + material.cantidad(faltan));
        }
        int tandas = Math.ceilDiv(faltan, receta.rinde());
        for (Cantidad ingrediente : receta.ingredientes()) {
            int necesarias = ingrediente.unidades() * tandas;
            if (inventario.applyAsInt(ingrediente.material()) < necesarias) {
                // Un subproducto no debe consumir los insumos reservados para sus hermanos.
                ToIntFunction<Material> libre = recurso -> {
                    int reservado = receta.ingredientes().stream()
                        .filter(otro -> otro != ingrediente && otro.material() == recurso)
                        .mapToInt(otro -> otro.unidades() * tandas)
                        .sum();
                    return Math.max(0, inventario.applyAsInt(recurso) - reservado);
                };
                return pendiente(pedir(ingrediente.material(), necesarias), libre);
            }
        }
        return new Pista(material, tandas * receta.rinde(), "Fabrica " + material.cantidad(tandas * receta.rinde()));
    }

    public List<String> fichas() {
        return this == EXPLORACION ? List.of(
            "Escudo: 6 tablones y 1 lingote de hierro.",
            "Hierro: 9 pepitas producen 1 lingote.",
            "Antorchas: 1 carbón y 1 palo producen 4.",
            "Tablones: 1 tronco de roble produce 4.",
            "Palos: 2 tablones producen 4."
        ) : List.of(
            "Barril: 6 tablones de roble y 2 losas.",
            "Letreros: 6 tablones de roble y 1 palo producen 3.",
            "Losas: 3 tablones de roble producen 6.",
            "Tablones: 1 tronco de roble produce 4.",
            "Palos: 2 tablones producen 4."
        );
    }

    private static Cantidad pedir(Material material, int cantidad) { return new Cantidad(material, cantidad); }

    private static Receta receta(int rinde, Cantidad... ingredientes) {
        return new Receta(rinde, List.of(ingredientes));
    }
}
