package pe.pucp.retomar.client;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import pe.pucp.retomar.estudio.AlmacenSesion;
import pe.pucp.retomar.estudio.Configuracion;
import pe.pucp.retomar.estudio.Escenario.Material;
import pe.pucp.retomar.estudio.PlanCerrado;
import pe.pucp.retomar.estudio.SesionEstudio;

import static pe.pucp.retomar.estudio.Escenario.Material.*;

final class ModoEstudio {
    private static final int FONDO = 0xF0172425;
    private static final int TEXTO = 0xFFFFFFFF;
    private static final int CLARO = 0xFFD8EEEA;
    private static final Material[] MATERIALES = Material.values();
    private static final Map<Item, Material> OBJETOS = Map.ofEntries(
        Map.entry(Items.OAK_LOG, TRONCO), Map.entry(Items.OAK_PLANKS, TABLON),
        Map.entry(Items.STICK, PALO), Map.entry(Items.IRON_INGOT, HIERRO),
        Map.entry(Items.IRON_NUGGET, PEPITA), Map.entry(Items.COAL, CARBON),
        Map.entry(Items.OAK_SLAB, LOSA), Map.entry(Items.SHIELD, ESCUDO),
        Map.entry(Items.TORCH, ANTORCHA), Map.entry(Items.BARREL, BARRIL),
        Map.entry(Items.OAK_SIGN, LETRERO));

    private final SesionEstudio sesion;
    private final KeyBinding abrir;
    private final KeyBinding panel;
    private final int[] cantidades = new int[MATERIALES.length];
    private final ToIntFunction<Material> inventario = m -> cantidades[m.ordinal()];
    private boolean visible = true;
    private long tick;

    ModoEstudio(Configuracion config, Path ruta, KeyBinding abrir, KeyBinding panel) {
        sesion = new SesionEstudio(config, new AlmacenSesion(ruta, config));
        this.abrir = abrir;
        this.panel = panel;
    }

    private boolean dinamica() { return sesion.config().modo() == Configuracion.Modo.DINAMICA; }

    void actualizar(MinecraftClient cliente, boolean guia, boolean alternar) {
        tick++;
        if (cliente.currentScreen == null) {
            int ajenos = contar(cliente.player);
            sesion.observar(inventario, ajenos, tick);
        }
        if (alternar && controlesDistintos(cliente)) { alternarPanel(); }
        if (guia && cliente.currentScreen == null && controlesDistintos(cliente)
                && sesion.panel() == SesionEstudio.Panel.JUGAR) {
            cliente.setScreen(new Ficha());
        }
    }

    void alternarPanel() { visible = !visible; }

    private int contar(ClientPlayerEntity jugador) {
        Arrays.fill(cantidades, 0);
        int ajenos = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack objeto = jugador.getInventory().getStack(i);
            if (objeto.isEmpty()) { continue; }
            Material material = OBJETOS.get(objeto.getItem());
            if (material == null) { ajenos += objeto.getCount(); }
            else { cantidades[material.ordinal()] += objeto.getCount(); }
        }
        var secundaria = jugador.getOffHandStack();
        if (secundaria.isOf(Items.SHIELD)) { cantidades[ESCUDO.ordinal()] += secundaria.getCount(); }
        else if (!secundaria.isEmpty()) { ajenos += secundaria.getCount(); }
        for (var pila : jugador.getArmorItems()) {
            if (!pila.isEmpty()) { ajenos += pila.getCount(); }
        }
        return ajenos;
    }

    private String instruccion() {
        if (sesion.aviso() == AlmacenSesion.Aviso.INVALIDO) { return "Registro inválido · avisa al moderador"; }
        if (sesion.aviso() == AlmacenSesion.Aviso.LECTURA) { return "Reintentando leer el registro"; }
        if (sesion.aviso() == AlmacenSesion.Aviso.ESCRITURA) { return "Reintentando guardar · avisa al moderador"; }
        return switch (sesion.panel()) {
            case PREPARAR -> "Esperando la mochila inicial del kit " + sesion.config().kit();
            case FABRICAR_HITO -> "Prepara el primer producto y deja el equipo pendiente";
            case PAUSA_LISTA -> "Punto de pausa guardado · guarda y sal al menú";
            case VERIFICAR_RETORNO -> "Verificando la mochila de retorno";
            case DESVIACION -> "El kit de retorno no coincide · avisa al moderador";
            case JUGAR -> sesion.resultado().map(r -> switch (r.estado()) {
                case COMPLETO -> "Equipo completo en la mochila";
                case BLOQUEADO -> "Sin ruta con estos recursos · avisa al moderador";
                case FACTIBLE -> dinamica() ? r.pista().orElseThrow().accion() : "Consulta los pasos de la guía";
            }).orElse("Comprobando mochila");
        };
    }

    private String hito() {
        var registro = sesion.registro();
        if (registro.mascara() == 3 && registro.ultimo() == -1) { return "Ambas metas presentes"; }
        if (registro.ultimo() < 0) { return "Aún no hay hito"; }
        return "Hito observado: " + sesion.config().escenario().metas().get(registro.ultimo()).texto();
    }

    private static String tecla(KeyBinding control) {
        return control.isUnbound() ? "sin asignar" : control.getBoundKeyLocalizedText().getString();
    }

    boolean controlesDistintos(MinecraftClient cliente) {
        for (var otro : cliente.options.allKeys) {
            if (otro != abrir && !abrir.isUnbound() && abrir.equals(otro)) { return false; }
            if (otro != panel && !panel.isUnbound() && panel.equals(otro)) { return false; }
        }
        return true;
    }

    private String atajos(MinecraftClient cliente) {
        if (!controlesDistintos(cliente)) { return "Atajos en conflicto · revisa Controles"; }
        return "Guía " + tecla(abrir) + " · Panel " + tecla(panel);
    }

    void dibujar(DrawContext dibujo, MinecraftClient cliente) {
        if (!visible || cliente.currentScreen != null || cliente.options.hudHidden) { return; }
        var fuente = cliente.textRenderer;
        int ancho = Math.min(320, cliente.getWindow().getScaledWidth() - 16);
        int disponibles = Math.max(2, Math.min(10, (cliente.getWindow().getScaledHeight() - 50) / 11));
        if (ancho < 60) { return; }
        List<OrderedText> lineas = new ArrayList<>();
        int util = ancho - 16;
        var pie = fuente.wrapLines(Text.literal(atajos(cliente)), util);
        int espacio = disponibles - Math.min(pie.size(), disponibles - 1);
        agregar(lineas, fuente.wrapLines(Text.literal(instruccion()), util), espacio);
        if (sesion.panel() == SesionEstudio.Panel.JUGAR) {
            agregar(lineas, fuente.wrapLines(Text.literal(hito()), util), espacio);
            if (sesion.config().finalidad() == Configuracion.Finalidad.DEMO
                    && sesion.resultado().map(r -> r.estado() == PlanCerrado.Estado.BLOQUEADO).orElse(false)) {
                agregar(lineas, fuente.wrapLines(Text.literal("Operador: /function retomarlab:recuperar_demo"), util), espacio);
            }
        }
        agregar(lineas, fuente.wrapLines(Text.literal(sesion.config().escenario().objetivo()), util), espacio);
        agregar(lineas, pie, disponibles);
        dibujo.fill(8, 8, 8 + ancho, 20 + 11 * lineas.size(), FONDO);
        dibujo.fill(8, 8, 11, 20 + 11 * lineas.size(), 0xFF8FD8C7);
        for (int i = 0; i < lineas.size(); i++) {
            dibujo.drawTextWithShadow(fuente, lineas.get(i), 16, 14 + 11 * i, TEXTO);
        }
    }

    private static void agregar(List<OrderedText> destino, List<OrderedText> origen, int maximo) {
        int disponibles = Math.min(origen.size(), Math.max(0, maximo - destino.size()));
        destino.addAll(origen.subList(0, disponibles));
    }

    void dibujarEnMesa(DrawContext dibujo, Screen pantalla, MinecraftClient cliente) {
        if (!visible || sesion.panel() != SesionEstudio.Panel.JUGAR) { return; }
        var fuente = cliente.textRenderer;
        int margen = (pantalla.height - 166) / 2;
        int ancho = pantalla.width - 16;
        if (margen < 13 || ancho < 40) { return; }
        var lineas = fuente.wrapLines(Text.literal(instruccion()), ancho - 8);
        int cantidad = Math.min(lineas.size(), Math.max(1, (margen - 3) / 10));
        dibujo.fill(6, 0, pantalla.width - 6, cantidad * 10 + 3, FONDO);
        for (int i = 0; i < cantidad; i++) {
            dibujo.drawTextWithShadow(fuente, lineas.get(i), 9, 2 + 10 * i, TEXTO);
        }
    }

    private final class Ficha extends Screen {
        private List<OrderedText> lineas = List.of();
        private int primero;
        private int visibles;
        private int area;

        Ficha() { super(Text.literal("Guía del equipo")); }

        @Override
        protected void init() {
            area = Math.min(340, Math.max(24, width - 24));
            int ancho = Math.min(112, Math.max(24, width / 2));
            int y = Math.max(12, height - 24);
            int x = Math.max(2, (width - ancho) / 2);
            addDrawableChild(ButtonWidget.builder(Text.literal("Volver"), b -> close())
                .dimensions(x, y, ancho, 20).build());
            var escenario = sesion.config().escenario();
            var contenido = new ArrayList<OrderedText>();
            contenido.addAll(textRenderer.wrapLines(Text.literal(escenario.objetivo()), area));
            for (String receta : escenario.fichas()) {
                contenido.addAll(textRenderer.wrapLines(Text.literal(receta), area));
            }
            lineas = List.copyOf(contenido);
            visibles = Math.max(1, (y - 28) / 12);
            desplazar(0);
            if (lineas.size() > visibles && width >= ancho + 72) {
                addDrawableChild(ButtonWidget.builder(Text.literal("↑"), b -> desplazar(-1))
                    .dimensions(x - 31, y, 26, 20).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("↓"), b -> desplazar(1))
                    .dimensions(x + ancho + 5, y, 26, 20).build());
            }
        }

        private void desplazar(int n) {
            primero = Math.max(0, Math.min(Math.max(0, lineas.size() - visibles), primero + n));
        }

        @Override
        public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
            if (vertical == 0) { return super.mouseScrolled(x, y, horizontal, vertical); }
            desplazar(vertical > 0 ? -1 : 1);
            return true;
        }

        @Override
        public boolean keyPressed(int codigo, int scan, int mods) {
            switch (codigo) {
                case GLFW.GLFW_KEY_PAGE_UP -> desplazar(-visibles);
                case GLFW.GLFW_KEY_PAGE_DOWN -> desplazar(visibles);
                default -> { return super.keyPressed(codigo, scan, mods); }
            }
            return true;
        }

        @Override
        public void render(DrawContext dibujo, int x, int y, float delta) {
            super.render(dibujo, x, y, delta);
            dibujo.drawCenteredTextWithShadow(textRenderer,
                textRenderer.trimToWidth(getTitle().getString(), area), width / 2, 6, TEXTO);
            if (lineas.size() > visibles) {
                dibujo.drawCenteredTextWithShadow(textRenderer,
                    textRenderer.trimToWidth("Rueda o Re Pág / Av Pág para leer", area), width / 2, 17, CLARO);
            }
            if (height < 58) { return; }
            int izquierda = (width - area) / 2;
            dibujo.enableScissor(izquierda, 27, izquierda + area, height - 25);
            for (int i = 0; i < visibles && primero + i < lineas.size(); i++) {
                dibujo.drawTextWithShadow(textRenderer, lineas.get(primero + i), izquierda, 29 + i * 12, TEXTO);
            }
            dibujo.disableScissor();
        }
    }
}
