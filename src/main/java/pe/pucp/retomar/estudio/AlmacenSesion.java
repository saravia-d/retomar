package pe.pucp.retomar.estudio;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Properties;
import pe.pucp.retomar.core.ArchivoEstado;

public final class AlmacenSesion {
    public enum Fase { PREPARACION, RETORNO, JUEGO }
    public enum Aviso { NINGUNO, LECTURA, INVALIDO, ESCRITURA }

    public record Estado(Fase fase, Registro registro, boolean huboBloqueo) {
        public static Estado inicial() { return new Estado(Fase.PREPARACION, Registro.vacio(), false); }
    }

    private final Path archivo;
    private final Kit kit;
    private final java.util.UUID ensayo;
    private Estado actual = Estado.inicial();
    private Estado persistido = actual;
    private Aviso aviso = Aviso.NINGUNO;
    private long reintentar;

    public AlmacenSesion(Path archivo, Configuracion config) {
        this.archivo = archivo;
        kit = config.kit();
        ensayo = config.ensayo();
        cargar();
    }

    public Estado actual() { return actual; }
    public Aviso aviso() { return aviso; }
    public boolean disponible() { return aviso != Aviso.LECTURA && aviso != Aviso.INVALIDO; }
    public boolean guardado() { return disponible() && actual.equals(persistido); }

    public void actualizar(Estado valor, long tick) {
        if (aviso == Aviso.LECTURA && tick >= reintentar) {
            cargar();
            reintentar = tick + 20;
            return;
        }
        if (!disponible()) { return; }
        actual = valor;
        if (actual.equals(persistido)) {
            if (aviso == Aviso.ESCRITURA) { aviso = Aviso.NINGUNO; }
            return;
        }
        if (tick < reintentar) { return; }
        try {
            guardar(valor);
            persistido = valor;
            aviso = Aviso.NINGUNO;
        } catch (IOException e) {
            aviso = Aviso.ESCRITURA;
            reintentar = tick + 20;
        }
    }

    private void cargar() {
        var p = new Properties();
        try (var lector = Files.newBufferedReader(archivo)) {
            p.load(lector);
            if (!"3".equals(p.getProperty("version")) || !kit.name().equals(p.getProperty("kit"))
                    || !ensayo.toString().equals(p.getProperty("ensayo"))) {
                throw new IllegalArgumentException("Identidad incompatible");
            }
            var nivel = Fase.valueOf(p.getProperty("fase", ""));
            String bloqueo = p.getProperty("bloqueo", "");
            if (!"true".equals(bloqueo) && !"false".equals(bloqueo)) {
                throw new IllegalArgumentException("Indicador de bloqueo inválido");
            }
            var registro = new Registro(Integer.parseInt(p.getProperty("mascara", "")),
                Integer.parseInt(p.getProperty("ultimo", "")));
            actual = new Estado(nivel, registro, Boolean.parseBoolean(bloqueo));
            persistido = actual;
            aviso = Aviso.NINGUNO;
        } catch (NoSuchFileException e) {
            aviso = Aviso.NINGUNO;
        } catch (IllegalArgumentException e) {
            aviso = Aviso.INVALIDO;
        } catch (IOException e) {
            aviso = Aviso.LECTURA;
        }
    }

    private void guardar(Estado valor) throws IOException {
        ArchivoEstado.escribirAtomico(archivo,
            "version=3\nkit=" + kit + "\nensayo=" + ensayo
            + "\nfase=" + valor.fase() + "\nmascara=" + valor.registro().mascara()
            + "\nultimo=" + valor.registro().ultimo()
            + "\nbloqueo=" + valor.huboBloqueo() + "\n");
    }
}
