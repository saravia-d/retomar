import pe.pucp.retomar.estudio.AlmacenSesion;
import pe.pucp.retomar.estudio.AlmacenSesion.Estado;
import pe.pucp.retomar.estudio.AlmacenSesion.Fase;
import pe.pucp.retomar.estudio.Configuracion;
import pe.pucp.retomar.estudio.Configuracion.Finalidad;
import pe.pucp.retomar.estudio.Kit;
import pe.pucp.retomar.estudio.PlanCerrado;
import pe.pucp.retomar.estudio.SesionEstudio;
import pe.pucp.retomar.estudio.Configuracion.Modo;
import pe.pucp.retomar.estudio.Escenario;
import pe.pucp.retomar.estudio.Escenario.Material;
import pe.pucp.retomar.estudio.Registro;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Comparator;
import java.util.UUID;
import java.util.Map;
import java.util.function.ToIntFunction;

import static pe.pucp.retomar.estudio.Escenario.EXPLORACION;
import static pe.pucp.retomar.estudio.Escenario.TALLER;
import static pe.pucp.retomar.estudio.Escenario.Material.*;

public final class VerificarEstudio {
    private static final List<String> CASOS = new ArrayList<>();

    private static void verificar(String caso, boolean correcto) {
        if (!correcto) { throw new AssertionError(caso); }
        CASOS.add(caso + ",ok");
    }

    private static ToIntFunction<Material> contar(Map<Material, Integer> items) {
        return m -> items.getOrDefault(m, 0);
    }

    private static void paso(String caso, Escenario e, Map<Material, Integer> items, String texto) {
        verificar(caso, e.siguiente(contar(items)).orElseThrow().accion().equals(texto));
    }

    private static void expedicion() {
        paso("E1_planchas", EXPLORACION, Map.of(ESCUDO, 1, CARBON, 2, TRONCO, 2), "Fabrica 4 tablones de roble");
        paso("E1_palos", EXPLORACION, Map.of(ESCUDO, 1, CARBON, 2, TABLON, 4), "Fabrica 4 palos");
        paso("E1_ocho", EXPLORACION, Map.of(ESCUDO, 1, CARBON, 2, PALO, 4), "Fabrica 8 antorchas");
        paso("E1_una_tanda_restante", EXPLORACION, Map.of(ESCUDO, 1, CARBON, 1, PALO, 3, ANTORCHA, 4),
            "Fabrica 4 antorchas");
        verificar("E1_termina", EXPLORACION.siguiente(contar(Map.of(ESCUDO, 1, ANTORCHA, 8))).isEmpty());
        paso("E2_fabricar_lingote", EXPLORACION, Map.of(ANTORCHA, 8, PEPITA, 9, TABLON, 6),
            "Fabrica 1 lingote de hierro");
        paso("E2_escudo", EXPLORACION, Map.of(ANTORCHA, 8, HIERRO, 1, TRONCO, 1, TABLON, 6),
            "Fabrica 1 escudo");
        paso("E2_insumo_faltante", EXPLORACION, Map.of(ANTORCHA, 8, TABLON, 6), "Busca 9 pepitas de hierro");
        verificar("E2_meta_orden_alterno", EXPLORACION.metasEnMochila(contar(Map.of(ANTORCHA, 8))) == 2);
    }

    private static void taller() {
        paso("T1_dos_tandas_tablones", TALLER, Map.of(BARRIL, 1, PALO, 1, TRONCO, 2), "Fabrica 8 tablones de roble");
        paso("T1_letreros", TALLER, Map.of(BARRIL, 1, PALO, 1, TABLON, 8), "Fabrica 3 letreros de roble");
        paso("T2_reserva_6_tablones", TALLER, Map.of(LETRERO, 3, TRONCO, 2, TABLON, 6), "Fabrica 4 tablones de roble");
        paso("T2_losas", TALLER, Map.of(LETRERO, 3, TRONCO, 1, TABLON, 10), "Fabrica 6 losas de roble");
        paso("T2_barril", TALLER, Map.of(LETRERO, 3, TRONCO, 1, TABLON, 7, LOSA, 6), "Fabrica 1 barril");
        paso("T2_orden_alterno_losas_primero", TALLER, Map.of(LETRERO, 3, TRONCO, 2, TABLON, 3, LOSA, 6),
            "Fabrica 4 tablones de roble");
        paso("T2_receta_sin_recursos", TALLER, Map.of(LETRERO, 3, TABLON, 6), "Busca 1 tronco de roble");
        verificar("T2_termina", TALLER.siguiente(contar(Map.of(BARRIL, 1, LETRERO, 3))).isEmpty());
        paso("T2_barril_perdido", TALLER, Map.of(LETRERO, 3, LOSA, 4, TABLON, 6), "Fabrica 1 barril");
    }

    private static void estado(Path tmp) throws IOException {
        Path archivo = tmp.resolve("hito");
        verificar("R_archivo_ausente", Registro.leer(archivo, TALLER).equals(Registro.vacio()));
        var soloBarril = Registro.vacio().observar(1);
        var ambos = soloBarril.observar(3);
        verificar("R_primero_barril", soloBarril.ultimo() == 0);
        verificar("R_letreros_posteriores", ambos.ultimo() == 1);
        verificar("R_permanece_ultimo", ambos.observar(3).equals(ambos));
        verificar("R_retiro_ultimo", ambos.observar(1).equals(soloBarril));
        verificar("R_retiro_primero", ambos.observar(2).equals(new Registro(2, 1)));
        verificar("R_sin_metas", ambos.observar(0).equals(Registro.vacio()));
        ambos.guardar(archivo, TALLER);
        verificar("R_sin_identidad_en_registro", !Files.readString(archivo).contains("jugador"));
        verificar("R_lectura_misma_version", Registro.leer(archivo, TALLER).equals(ambos));
        try {
            Registro.leer(archivo, EXPLORACION);
            throw new AssertionError("Un escenario debe rechazar un registro ajeno");
        } catch (IOException e) {
            verificar("R_escenario_ajeno", e.getCause() instanceof IllegalArgumentException);
        }
        Files.writeString(archivo, "version=2\nescenario=TALLER\nmascara=1\nultimo=1\n");
        try {
            Registro.leer(archivo, TALLER);
            throw new AssertionError("Registro inconsistente aceptado");
        } catch (IOException e) {
            verificar("R_mascara_incoherente", e.getCause() instanceof IllegalArgumentException);
        }
        var simultaneo = Registro.vacio().observar(3);
        verificar("R_simultaneo_sin_orden", simultaneo.ultimo() == -1);
        Files.writeString(archivo, "version=2\nescenario=TALLER\nmascara=3\nultimo=1\n");
        verificar("R_legado_ambas_metas_sin_orden", Registro.leer(archivo, TALLER).equals(simultaneo));
        simultaneo.guardar(archivo, TALLER);
        verificar("R_simultaneo_persistido", Registro.leer(archivo, TALLER).equals(simultaneo));
        Files.delete(archivo);
    }

    private static void configuracion(Path tmp) throws IOException {
        verificar("C_mundo_cotidiano", Configuracion.leer(tmp).isEmpty());
        Path archivo = tmp.resolve(Configuracion.ARCHIVO);
        UUID id = UUID.randomUUID();
        UUID ensayo = UUID.randomUUID();
        Files.writeString(tmp.resolve(Configuracion.MARCA), "version=1\nmundo_id=" + id + "\n");
        for (Kit kit : Kit.values()) {
            for (Modo modo : Modo.values()) {
                var c = new Configuracion(kit, modo, Finalidad.ESTUDIO, id, ensayo);
                Files.writeString(archivo, textoConfig(c));
                verificar("C_" + kit + "_" + modo, Configuracion.leer(tmp).orElseThrow().equals(c));
            }
        }
        Files.writeString(archivo, "version=2\nescenario=TALLER\nmodo=FIJA\n");
        try {
            Configuracion.leer(tmp);
            throw new AssertionError("Configuración antigua aceptada");
        } catch (IOException e) {
            verificar("C_laboratorio_antiguo_invalido", e.getCause() instanceof IllegalArgumentException);
        }
        var c = new Configuracion(Kit.T1, Modo.FIJA, Finalidad.ESTUDIO, id, ensayo);
        Files.writeString(archivo, textoConfig(c).replace("variante=1", "variante=2"));
        try {
            Configuracion.leer(tmp);
            throw new AssertionError("Variante incoherente aceptada");
        } catch (IOException e) {
            verificar("C_variante_incoherente", e.getCause() instanceof IllegalArgumentException);
        }
        Files.writeString(archivo, textoConfig(c));
        UUID jugador = UUID.randomUUID();
        Path mundo = tmp.resolve("mundo");
        Path movido = tmp.resolve("movido");
        var fase = new Estado(Fase.RETORNO, new Registro(1, 0), false);
        new AlmacenSesion(c.archivoSesion(mundo, jugador), c).actualizar(fase, 1);
        Files.move(mundo, movido);
        verificar("C_mover_partida_conserva", new AlmacenSesion(c.archivoSesion(movido, jugador), c).actual().equals(fase));
        verificar("C_otro_perfil", new AlmacenSesion(c.archivoSesion(movido, UUID.randomUUID()), c).actual().equals(Estado.inicial()));
        var nuevo = new Configuracion(c.kit(), c.modo(), c.finalidad(), UUID.randomUUID(), UUID.randomUUID());
        verificar("C_clon_nuevo_sin_estado", new AlmacenSesion(nuevo.archivoSesion(movido, jugador), nuevo).actual().equals(Estado.inicial()));
        verificar("C_misma_ruta_partida_recreada", new AlmacenSesion(c.archivoSesion(mundo, jugador), c).actual().equals(Estado.inicial()));
    }

    private static String textoConfig(Configuracion c) {
        return "version=3\nkit_version=1\nkit=" + c.kit() + "\nescenario=" + c.escenario()
            + "\nvariante=" + c.kit().variante() + "\nmodo=" + c.modo() + "\nfinalidad=" + c.finalidad()
            + "\nmundo_id=" + c.mundoId() + "\nensayo=" + c.ensayo() + "\n";
    }

    private static void sesionNueva(Path tmp) throws IOException {
        var c = new Configuracion(Kit.E2, Modo.DINAMICA, Finalidad.ESTUDIO, UUID.randomUUID(), UUID.randomUUID());
        var carpeta = tmp.resolve("interrupcion");
        var ruta = carpeta.resolve("sesion");
        var datos = new AlmacenSesion(ruta, c);
        var s = new SesionEstudio(c, datos);
        s.observar(contar(c.kit().pausa()), 0, 1);
        verificar("S_checkpoint_sin_preparacion", s.panel() == SesionEstudio.Panel.PREPARAR);
        s.observar(contar(c.kit().inicio()), 1, 2);
        verificar("S_rechaza_objeto_extra", s.panel() == SesionEstudio.Panel.PREPARAR);
        s.observar(contar(c.kit().inicio()), 0, 3);
        verificar("S_kit_exacto", s.panel() == SesionEstudio.Panel.FABRICAR_HITO);
        Files.writeString(carpeta, "Simula una ubicación momentáneamente inaccesible");
        s.observar(contar(c.kit().pausa()), 0, 4);
        verificar("S_distingue_fallo_escritura", s.aviso() == AlmacenSesion.Aviso.ESCRITURA);
        Files.delete(carpeta);
        s.observar(contar(c.kit().pausa()), 0, 15);
        verificar("S_espera_antes_de_reintentar", !Files.exists(ruta));
        s.observar(contar(c.kit().pausa()), 0, 24);
        verificar("S_reintenta_mismo_estado", s.aviso() == AlmacenSesion.Aviso.NINGUNO && Files.isRegularFile(ruta));
        var retorno = new SesionEstudio(c, new AlmacenSesion(ruta, c));
        for (int tick = 1; tick <= 81; tick++) {
            retorno.observar(contar(c.kit().inicio()), 0, tick);
        }
        verificar("S_desviacion_retorno", retorno.panel() == SesionEstudio.Panel.DESVIACION);
        var reentrada = new SesionEstudio(c, new AlmacenSesion(ruta, c));
        reentrada.observar(contar(c.kit().pausa()), 0, 1);
        verificar("S_retorno_correcto", reentrada.panel() == SesionEstudio.Panel.JUGAR);
        var planInicial = reentrada.resultado().orElseThrow();
        reentrada.observar(contar(c.kit().pausa()), 0, 2);
        verificar("S_reutiliza_plan_sin_cambios", reentrada.resultado().orElseThrow() == planInicial);
        var perdida = contar(Map.of(TABLON, 4, HIERRO, 1, ANTORCHA, 8));
        reentrada.observar(perdida, 0, 3);
        verificar("S_E2_lingote_tardio_bloqueado",
            reentrada.resultado().orElseThrow().estado() == PlanCerrado.Estado.BLOQUEADO
            && reentrada.resultado().orElseThrow().pista().isEmpty());
        verificar("S_bloqueo_persistido", new AlmacenSesion(ruta, c).actual().huboBloqueo());
        var planBloqueado = reentrada.resultado().orElseThrow();
        reentrada.observar(perdida, 0, 4);
        verificar("S_reutiliza_plan_bloqueado", reentrada.resultado().orElseThrow() == planBloqueado);
        reentrada.observar(contar(c.kit().pausa()), 0, 5);
        verificar("S_recalcula_al_recuperar_recursos",
            reentrada.resultado().orElseThrow().equals(planInicial));
        reentrada.observar(contar(Map.of(ESCUDO, 1, ANTORCHA, 8)), 0, 6);
        verificar("S_recalcula_al_completar",
            reentrada.resultado().orElseThrow().estado() == PlanCerrado.Estado.COMPLETO);
        verificar("S_conserva_bloqueo_historico", new AlmacenSesion(ruta, c).actual().huboBloqueo());
        Files.delete(ruta);
        Files.createDirectory(ruta);
        reentrada.observar(perdida, 0, 7);
        verificar("S_fallo_guardado_en_juego", reentrada.aviso() == AlmacenSesion.Aviso.ESCRITURA);
        Files.delete(ruta);
        var pendiente = reentrada.resultado().orElseThrow();
        reentrada.observar(perdida, 0, 26);
        verificar("S_respeta_espera_en_juego", !Files.exists(ruta));
        reentrada.observar(perdida, 0, 27);
        verificar("S_reintenta_con_plan_en_cache",
            reentrada.resultado().orElseThrow() == pendiente
            && reentrada.aviso() == AlmacenSesion.Aviso.NINGUNO && Files.isRegularFile(ruta));
        Files.writeString(ruta, "incoherente");
        var corrupto = new AlmacenSesion(ruta, c);
        corrupto.actualizar(Estado.inicial(), 50);
        verificar("S_invalido_intacto", corrupto.aviso() == AlmacenSesion.Aviso.INVALIDO
            && Files.readString(ruta).equals("incoherente"));
        Files.delete(ruta);
        Files.createDirectory(ruta);
        var lectura = new AlmacenSesion(ruta, c);
        verificar("S_distingue_fallo_lectura", lectura.aviso() == AlmacenSesion.Aviso.LECTURA);
        Files.delete(ruta);
        lectura.actualizar(Estado.inicial(), 30);
        verificar("S_lectura_recuperable", lectura.disponible());
    }

    private static void limites() {
        // Estados de mochila dentro de los rangos acotados del banco, no sesiones de juego.
        for (Escenario e : Escenario.values()) {
            for (int a = 0; a <= 1; a++) {
                int umbral = e.metas().getLast().unidades();
                for (int b : new int[]{0, umbral - 1, umbral, umbral + 1}) {
                    for (int madera = 0; madera <= 10; madera++) {
                        var inventario = new EnumMap<Material, Integer>(Material.class);
                        inventario.put(e.metas().getFirst().material(), a);
                        inventario.put(e.metas().getLast().material(), b);
                        inventario.put(TABLON, madera);
                        boolean satisfecho = a == 1 && b >= umbral;
                        verificar("L_" + e + "_" + a + "_" + b + "_" + madera,
                            e.siguiente(contar(inventario)).isEmpty() == satisfecho);
                    }
                }
            }
        }
    }

    public static void main(String[] args) throws IOException {
        expedicion();
        taller();
        limites();
        Path tmp = Files.createTempDirectory("retomar-pruebas-");
        try {
            estado(tmp);
            configuracion(tmp);
            sesionNueva(tmp);
        } finally {
            try (var archivos = Files.walk(tmp)) {
                for (Path p : archivos.sorted(Comparator.reverseOrder()).toList()) { Files.delete(p); }
            }
        }
        Files.writeString(Path.of(args[0]), "caso,resultado\n" + String.join("\n", CASOS) + "\n");
        System.out.println(CASOS.size() + " comprobaciones del modo de estudio correctas.");
    }
}
