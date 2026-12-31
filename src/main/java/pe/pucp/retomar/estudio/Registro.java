package pe.pucp.retomar.estudio;

import pe.pucp.retomar.core.ArchivoEstado;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Properties;

public record Registro(int mascara, int ultimo) {
    public Registro {
        if (mascara < 0 || mascara > 3 || ultimo < -1 || ultimo > 1
                || (ultimo == -1 ? mascara != 0 && mascara != 3 : (mascara & (1 << ultimo)) == 0)) {
            throw new IllegalArgumentException("Hito inválido");
        }
    }

    public static Registro vacio() { return new Registro(0, -1); }

    public Registro observar(int actual) {
        if (actual == mascara) { return this; }
        int incorporados = actual & ~mascara;
        if (incorporados == 3) { return new Registro(actual, -1); }
        int candidatos = incorporados != 0 ? incorporados : actual;
        if (incorporados == 0 && ultimo >= 0 && (actual & (1 << ultimo)) != 0) {
            return new Registro(actual, ultimo);
        }
        int reciente = candidatos == 0 ? -1 : Integer.numberOfTrailingZeros(candidatos);
        return new Registro(actual, reciente);
    }

    public static Registro leer(Path ruta, Escenario escenario) throws IOException {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(ruta)) {
            p.load(r);
            String version = p.getProperty("version");
            if (!("2".equals(version) || "3".equals(version)) || !escenario.name().equals(p.getProperty("escenario"))) {
                throw new IllegalArgumentException("Versión o escenario incoherente");
            }
            int mascara = Integer.parseInt(p.getProperty("mascara"));
            int ultimo = Integer.parseInt(p.getProperty("ultimo"));
            // La versión 2 podía desempatar arbitrariamente con ambas metas.
            return new Registro(mascara, "2".equals(version) && mascara == 3 ? -1 : ultimo);
        } catch (NoSuchFileException e) {
            return vacio();
        } catch (IllegalArgumentException e) {
            throw new IOException("Registro del escenario inválido", e);
        }
    }

    public void guardar(Path ruta, Escenario escenario) throws IOException {
        ArchivoEstado.escribirAtomico(ruta, "version=3\nescenario=" + escenario.name()
            + "\nmascara=" + mascara + "\nultimo=" + ultimo + "\n");
    }
}
