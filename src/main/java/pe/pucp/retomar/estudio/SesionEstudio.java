package pe.pucp.retomar.estudio;

import java.util.Optional;
import java.util.function.ToIntFunction;
import pe.pucp.retomar.estudio.AlmacenSesion.Estado;
import pe.pucp.retomar.estudio.AlmacenSesion.Fase;
import pe.pucp.retomar.estudio.Escenario.Material;

public final class SesionEstudio {
    public enum Panel { PREPARAR, FABRICAR_HITO, PAUSA_LISTA, VERIFICAR_RETORNO, DESVIACION, JUGAR }

    private static final Material[] MATERIALES = Material.values();

    private final Configuracion config;
    private final AlmacenSesion almacen;
    private final int[] cantidades = new int[MATERIALES.length];
    private final ToIntFunction<Material> inventario = m -> cantidades[m.ordinal()];
    private boolean montajeVisto;
    private boolean checkpointEnEstaApertura;
    private int espera;
    private PlanCerrado.Resultado resultado;
    private Panel panel = Panel.PREPARAR;

    public SesionEstudio(Configuracion config, AlmacenSesion almacen) {
        this.config = config;
        this.almacen = almacen;
    }

    public Configuracion config() { return config; }
    public Panel panel() { return panel; }
    public Registro registro() { return almacen.actual().registro(); }
    public AlmacenSesion.Aviso aviso() { return almacen.aviso(); }
    public Optional<PlanCerrado.Resultado> resultado() { return Optional.ofNullable(resultado); }

    public void observar(ToIntFunction<Material> mochila, int ajenos, long tick) {
        Estado anterior = almacen.actual();
        if (!almacen.disponible()) {
            almacen.actualizar(anterior, tick);
            return;
        }
        if (panel == Panel.DESVIACION) { return; }
        if (anterior.fase() == Fase.PREPARACION) {
            preparar(anterior, mochila, ajenos, tick);
        } else if (anterior.fase() == Fase.RETORNO && !checkpointEnEstaApertura) {
            verificarRetorno(anterior, mochila, ajenos, tick);
        } else if (anterior.fase() == Fase.RETORNO) {
            // Una vez observado el checkpoint, exige que se mantenga antes de salir.
            if (!config.kit().coincide(mochila, true, ajenos)) {
                checkpointEnEstaApertura = false;
                almacen.actualizar(Estado.inicial(), tick);
                panel = Panel.FABRICAR_HITO;
                return;
            }
            almacen.actualizar(anterior, tick);
            panel = Panel.PAUSA_LISTA;
        } else {
            jugar(anterior, mochila, tick);
        }
    }

    private void preparar(Estado anterior, ToIntFunction<Material> mochila, int ajenos, long tick) {
        montajeVisto |= config.kit().coincide(mochila, false, ajenos);
        if (montajeVisto && config.kit().coincide(mochila, true, ajenos)) {
            var hito = anterior.registro().observar(config.escenario().metasEnMochila(mochila));
            checkpointEnEstaApertura = true;
            almacen.actualizar(new Estado(Fase.RETORNO, hito, false), tick);
            panel = Panel.PAUSA_LISTA;
        } else {
            panel = montajeVisto ? Panel.FABRICAR_HITO : Panel.PREPARAR;
            almacen.actualizar(anterior, tick);
        }
    }

    private void verificarRetorno(Estado anterior, ToIntFunction<Material> mochila, int ajenos, long tick) {
        if (config.kit().coincide(mochila, true, ajenos)) {
            jugar(anterior, mochila, tick);
            return;
        }
        panel = ++espera >= 80 ? Panel.DESVIACION : Panel.VERIFICAR_RETORNO;
    }

    private void jugar(Estado anterior, ToIntFunction<Material> mochila, long tick) {
        boolean cambio = resultado == null;
        for (Material material : MATERIALES) {
            int i = material.ordinal();
            int cantidad = mochila.applyAsInt(material);
            if (cantidades[i] != cantidad) {
                cantidades[i] = cantidad;
                cambio = true;
            }
        }
        if (cambio) {
            resultado = PlanCerrado.evaluar(config.escenario(), inventario);
        }
        var registro = anterior.registro().observar(config.escenario().metasEnMochila(inventario));
        boolean bloqueo = anterior.huboBloqueo() || resultado.estado() == PlanCerrado.Estado.BLOQUEADO;
        Estado propuesto = anterior.fase() == Fase.JUEGO && registro == anterior.registro()
            && bloqueo == anterior.huboBloqueo()
            ? anterior : new Estado(Fase.JUEGO, registro, bloqueo);
        // El guardado conserva sus reintentos aunque el inventario no cambie.
        almacen.actualizar(propuesto, tick);
        panel = Panel.JUGAR;
    }
}
