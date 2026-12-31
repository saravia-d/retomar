import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import pe.pucp.retomar.core.ArchivoEstado;
import pe.pucp.retomar.core.Estado;
import pe.pucp.retomar.core.Ruta;
import pe.pucp.retomar.core.Ruta.Recurso;

public final class Verificacion {
    private final List<String> filas = new ArrayList<>();
    public static void main(String[] args) throws IOException {
        var verificacion = new Verificacion();
        Path resultados = Path.of(args[0]).toAbsolutePath();
        resultados.getParent().toFile().mkdirs();
        verificacion.limitesYRecursos();
        verificacion.invariantes();
        verificacion.persistencia();
        verificacion.recorridos();
        var salida = new ArrayList<String>();
        salida.add("id,familia,ruta,paso,entrada,esperado,observado,correcto");
        salida.addAll(verificacion.filas);
        Files.write(resultados, salida);
        System.out.printf("%d verificaciones correctas%n", verificacion.filas.size());
    }

    private void validar(String caso, String familia, String ruta, int paso,
                         String entrada, Object esperado, Object observado) {
        boolean ok = esperado.equals(observado);
        filas.add(String.join(",", caso, familia, ruta, "" + paso, entrada,
            csv(esperado), csv(observado), String.valueOf(ok)));
        if (!ok) {
            throw new AssertionError(caso + ": " + esperado + " frente a " + observado);
        }
    }

    private static String csv(Object dato) {
        return "\"" + String.valueOf(dato).replace("\"", "\"\"") + "\"";
    }

    private void limitesYRecursos() {
        for (Ruta ruta : Ruta.values()) {
            for (int p = 0; p < ruta.pasos().size(); p++) {
                Ruta.Paso paso = ruta.pasos().get(p);
                for (boolean visible : new boolean[]{true, false}) {
                    Estado previo = ruta == Ruta.HERRAMIENTAS
                        ? new Estado(ruta, p, 2, visible) : new Estado(ruta, 2, p, visible);
                    for (Recurso item : Recurso.values()) {
                        int borde = paso.cantidad() == 1 ? 2 : paso.cantidad() - 1;
                        for (int valor : new int[]{0, borde, paso.cantidad(), 64}) {
                            Estado nuevo = previo.observar(rec -> rec == item ? valor : 0);
                            boolean avance = paso.recurso() == item && valor >= paso.cantidad();
                            String key = ruta.name() + "-" + p + "-" + visible + "-" + item + "-" + valor;
                            validar(key, "matriz", ruta.name(), p + 1,
                                item + ":" + valor + ":" + visible,
                                p + (avance ? 1 : 0), nuevo.progreso(ruta));
                        }
                    }
                }
            }
        }
    }

    private void invariantes() {
        Ruta[] rutas = {null, Ruta.HERRAMIENTAS, Ruta.LUZ};
        for (Ruta activa : rutas) {
            for (int a = 0; a <= Ruta.HERRAMIENTAS.pasos().size(); a++) {
                for (int b = 0; b <= Ruta.LUZ.pasos().size(); b++) {
                    for (boolean visible : new boolean[]{true, false}) {
                        Estado actual = new Estado(activa, a, b, visible);
                        String id = activa + "-" + a + "-" + b + "-" + visible;
                        Estado oculto = actual.alternarPanel();
                        validar("UI-" + id, "invariantes", "" + activa, 0,
                            "alternar_dos_veces", actual, oculto.alternarPanel());
                        Estado otras = actual.elegir(Ruta.LUZ).elegir(Ruta.HERRAMIENTAS).elegir(activa);
                        validar("R-" + id, "invariantes", "" + activa, 0,
                            "cambiar_y_restaurar", actual, otras);
                        validar("V-" + id, "invariantes", "" + activa, 0,
                            "inventario_vacio", actual, actual.observar(rec -> 0));
                    }
                }
            }
        }
    }

    private void persistencia() throws IOException {
        Path carpeta = Files.createTempDirectory("retomar-prueba-");
        try {
            Path archivo = ArchivoEstado.paraMundo(carpeta, carpeta.resolve("mundoA"), "jugadorA");
            Path otroMundo = ArchivoEstado.paraMundo(carpeta, carpeta.resolve("mundoB"), "jugadorA");
            Path otroJugador = ArchivoEstado.paraMundo(carpeta, carpeta.resolve("mundoA"), "jugadorB");
            validar("P-inicial", "persistencia", "", 0, "sin_archivo", Estado.inicial(), ArchivoEstado.leer(archivo));
            for (int a = 0; a <= 5; a++) {
                for (int b = 0; b <= 4; b++) {
                    for (Ruta r : Ruta.values()) {
                        boolean visible = (a + b) % 2 == 0;
                        Estado real = new Estado(r, a, b, visible);
                        ArchivoEstado.guardar(archivo, real);
                        validar("P-" + r + "-" + a + "-" + b, "persistencia", r.name(), 0,
                            "cerrar_y_leer", real, ArchivoEstado.leer(archivo));
                    }
                }
            }
            validar("P-mundo", "persistencia", "", 0, "otro_mundo", Estado.inicial(), ArchivoEstado.leer(otroMundo));
            validar("P-jugador", "persistencia", "", 0, "otro_jugador", Estado.inicial(), ArchivoEstado.leer(otroJugador));
            String[] corruptos = {"version=4", "version=1\npanel=talvez", "version=1\npanel=true\nherramientas=99\nluz=0"};
            for (int i = 0; i < corruptos.length; i++) {
                Files.writeString(archivo, corruptos[i]);
                boolean rechazo = false;
                try { ArchivoEstado.leer(archivo); }
                catch (IOException e) { rechazo = true; }
                validar("P-corrupcion-" + i, "persistencia", "", 0, "archivo_invalido",
                    true, rechazo && Files.readString(archivo).equals(corruptos[i]));
            }
        } finally {
            try (var archivos = Files.list(carpeta)) {
                for (Path p : archivos.toList()) { Files.deleteIfExists(p); }
            }
            Files.deleteIfExists(carpeta);
        }
    }

    private void recorridos() {
        for (Ruta ruta : Ruta.values()) {
            Estado estado = Estado.inicial().elegir(ruta);
            for (int i = 0; i < ruta.pasos().size(); i++) {
                Estado posterior = estado.observar(r -> 64);
                validar("T-" + ruta + "-" + i, "recorridos", ruta.name(), i + 1,
                    "inventario_lleno_un_evento", i + 1, posterior.progreso(ruta));
                estado = posterior;
            }
            validar("T-terminal-" + ruta, "recorridos", ruta.name(), 0,
                "repetir_inventario_lleno", estado, estado.observar(r -> 64));
        }
    }
}
