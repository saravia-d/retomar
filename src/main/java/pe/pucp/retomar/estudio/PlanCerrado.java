package pe.pucp.retomar.estudio;

import java.util.Optional;
import java.util.function.ToIntFunction;
import pe.pucp.retomar.estudio.Escenario.Material;
import pe.pucp.retomar.estudio.Escenario.Pista;

public final class PlanCerrado {
    public enum Estado { COMPLETO, FACTIBLE, BLOQUEADO }

    public record Resultado(Estado estado, Optional<Pista> pista) { }

    private static final Material[] MATERIALES = Material.values();

    private PlanCerrado() { }

    public static boolean hayRuta(Escenario escenario, ToIntFunction<Material> inventario) {
        long[] demanda = new long[MATERIALES.length];
        escenario.metas().forEach(meta -> demanda[meta.material().ordinal()] = meta.unidades());
        // Los insumos de cada receta preceden a su producto en Material.
        // Al recorrer a la inversa, toda la demanda de un insumo ya está agregada.
        for (int i = MATERIALES.length - 1; i >= 0; i--) {
            Material material = MATERIALES[i];
            long faltan = demanda[i] - inventario.applyAsInt(material);
            if (faltan <= 0) { continue; }
            var receta = Escenario.recetaDe(material);
            if (receta == null) { return false; }
            long tandas = Math.ceilDiv(faltan, receta.rinde());
            for (var ingrediente : receta.ingredientes()) {
                demanda[ingrediente.material().ordinal()] += tandas * ingrediente.unidades();
            }
        }
        return true;
    }

    public static Resultado evaluar(Escenario escenario, ToIntFunction<Material> inventario) {
        if (escenario.metasEnMochila(inventario) == 3) {
            return new Resultado(Estado.COMPLETO, Optional.empty());
        }
        if (!hayRuta(escenario, inventario)) {
            return new Resultado(Estado.BLOQUEADO, Optional.empty());
        }
        var sugerida = escenario.siguiente(inventario);
        if (sugerida.filter(p -> conserva(escenario, inventario, p.material(), p.unidades())).isPresent()) {
            return new Resultado(Estado.FACTIBLE, sugerida);
        }
        // Si la reserva local de la pista no bastó, usa un paso de un plan global.
        return new Resultado(Estado.FACTIBLE, siguienteGlobal(escenario, inventario));
    }

    private static Optional<Pista> siguienteGlobal(Escenario escenario, ToIntFunction<Material> inventario) {
        long[] demanda = new long[MATERIALES.length];
        escenario.metas().forEach(meta -> demanda[meta.material().ordinal()] = meta.unidades());
        Material elegido = null;
        for (int i = MATERIALES.length - 1; i >= 0; i--) {
            Material producto = MATERIALES[i];
            long faltan = demanda[i] - inventario.applyAsInt(producto);
            var receta = Escenario.recetaDe(producto);
            if (faltan <= 0 || receta == null) { continue; }
            if (conserva(escenario, inventario, producto, receta.rinde())) { elegido = producto; }
            long tandas = Math.ceilDiv(faltan, receta.rinde());
            for (var ingrediente : receta.ingredientes()) {
                demanda[ingrediente.material().ordinal()] += tandas * ingrediente.unidades();
            }
        }
        if (elegido == null) {
            throw new IllegalStateException("Se esperaba una tanda de un plan factible");
        }
        int rinde = Escenario.recetaDe(elegido).rinde();
        return Optional.of(new Pista(elegido, rinde, "Fabrica " + elegido.cantidad(rinde)));
    }

    private static boolean conserva(Escenario escenario, ToIntFunction<Material> inventario,
                                     Material producto, int unidades) {
        var receta = Escenario.recetaDe(producto);
        if (receta == null || unidades <= 0 || unidades % receta.rinde() != 0) { return false; }
        int tandas = unidades / receta.rinde();
        int[] posterior = new int[MATERIALES.length];
        for (Material material : MATERIALES) {
            posterior[material.ordinal()] = inventario.applyAsInt(material);
        }
        for (var ingrediente : receta.ingredientes()) {
            int restante = posterior[ingrediente.material().ordinal()] - tandas * ingrediente.unidades();
            if (restante < 0) { return false; }
            posterior[ingrediente.material().ordinal()] = restante;
        }
        posterior[producto.ordinal()] += unidades;
        return hayRuta(escenario, material -> posterior[material.ordinal()]);
    }
}
