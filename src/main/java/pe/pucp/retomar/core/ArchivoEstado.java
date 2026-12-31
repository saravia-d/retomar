package pe.pucp.retomar.core;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Properties;

public final class ArchivoEstado {
    private ArchivoEstado() {}

    public static Path paraMundo(Path carpeta, Path mundo, String idJugador) {
        String id = mundo.toAbsolutePath().normalize() + "\n" + idJugador;
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                .digest(id.getBytes(StandardCharsets.UTF_8));
            return carpeta.resolve(HexFormat.of().formatHex(hash) + ".properties");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static Estado leer(Path path) throws IOException {
        String entrada;
        try {
            entrada = Files.readString(path);
        } catch (NoSuchFileException e) {
            return Estado.inicial();
        }
        Properties datos = new Properties();
        try {
            datos.load(new StringReader(entrada));
            if (!"1".equals(datos.getProperty("version"))) {
                throw new IllegalArgumentException("Versión desconocida");
            }
            String nombre = datos.getProperty("ruta", "");
            Ruta ruta = nombre.isEmpty() ? null : Ruta.valueOf(nombre);
            String panel = datos.getProperty("panel");
            if (!"true".equals(panel) && !"false".equals(panel)) {
                throw new IllegalArgumentException("Visibilidad inválida");
            }
            return new Estado(ruta, Integer.parseInt(datos.getProperty("herramientas")),
                Integer.parseInt(datos.getProperty("luz")), Boolean.parseBoolean(panel));
        } catch (IllegalArgumentException e) {
            throw new IOException("Archivo de progreso inválido", e);
        }
    }

    public static void guardar(Path path, Estado estado) throws IOException {
        String nombre = estado.ruta() == null ? "" : estado.ruta().name();
        escribirAtomico(path, "version=1\nruta=" + nombre + "\nherramientas="
            + estado.herramientas() + "\nluz=" + estado.luz() + "\npanel=" + estado.panel() + "\n");
    }

    public static void escribirAtomico(Path path, String contenido) throws IOException {
        Path carpeta = path.toAbsolutePath().getParent();
        Files.createDirectories(carpeta);
        Path temporal = Files.createTempFile(carpeta, "retomar-", ".tmp");
        try {
            Files.writeString(temporal, contenido);
            try {
                Files.move(temporal, path, StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporal, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporal);
        }
    }
}
