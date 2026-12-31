package pe.pucp.retomar.estudio;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Properties;
import java.util.UUID;

public record Configuracion(Kit kit, Modo modo, Finalidad finalidad, UUID mundoId, UUID ensayo) {
    public static final String ARCHIVO = "retomar-lab.properties";
    public static final String MARCA = ".retomar-laboratorio.properties";
    public enum Modo { FIJA, DINAMICA }
    public enum Finalidad { ESTUDIO, DEMO }

    public Escenario escenario() { return kit.escenario(); }

    public Path archivoSesion(Path mundo, UUID jugador) {
        return mundo.resolve("retomar-estado").resolve(mundoId + "-" + ensayo + "-" + jugador + ".properties");
    }

    private static Properties datos(Path archivo) throws IOException {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(archivo)) { p.load(r); }
        return p;
    }

    public static Optional<Configuracion> leer(Path mundo) throws IOException {
        Properties p;
        try {
            p = datos(mundo.resolve(ARCHIVO));
        } catch (NoSuchFileException e) {
            return Optional.empty();
        } catch (IllegalArgumentException e) {
            throw new IOException("Configuración del laboratorio inválida", e);
        }
        try {
            if (!"3".equals(p.getProperty("version")) || !Integer.toString(Kit.REVISION).equals(p.getProperty("kit_version"))) {
                throw new IllegalArgumentException("Versión de laboratorio desconocida");
            }
            var marca = datos(mundo.resolve(MARCA));
            var id = UUID.fromString(p.getProperty("mundo_id", ""));
            if (!"1".equals(marca.getProperty("version")) || !id.toString().equals(marca.getProperty("mundo_id"))) {
                throw new IllegalArgumentException("El mundo no coincide con la copia marcada");
            }
            var kit = Kit.valueOf(p.getProperty("kit", ""));
            if (!kit.escenario().name().equals(p.getProperty("escenario"))
                    || !Integer.toString(kit.variante()).equals(p.getProperty("variante"))) {
                throw new IllegalArgumentException("Kit y variante no corresponden");
            }
            return Optional.of(new Configuracion(kit, Modo.valueOf(p.getProperty("modo", "")),
                Finalidad.valueOf(p.getProperty("finalidad", "")), id, UUID.fromString(p.getProperty("ensayo", ""))));
        } catch (IllegalArgumentException e) {
            throw new IOException("Configuración del laboratorio inválida", e);
        }
    }
}
