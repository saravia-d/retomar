package pe.pucp.retomar.client;

import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.CraftingScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.text.Text;
import net.minecraft.util.WorldSavePath;
import org.lwjgl.glfw.GLFW;
import pe.pucp.retomar.core.ArchivoEstado;
import pe.pucp.retomar.estudio.Configuracion;
import pe.pucp.retomar.core.Estado;
import pe.pucp.retomar.core.Ruta;
import pe.pucp.retomar.core.Ruta.Recurso;

public final class ModRetomar implements ClientModInitializer {
    private static final String CATEGORIA = "category.retomar.guia";
    private static final int TEXTO = 0xFFFFFFFF;
    private static final int CLARO = 0xFFE4EBEF;
    private static final int FONDO = 0xE90C1921;
    private static final int BORDE = 0xFF79BDA5;

    private KeyBinding abrir;
    private KeyBinding cambiarPanel;
    private Path archivo;
    private Path mundoActual;
    private UUID jugadorActual;
    private Estado estado = Estado.inicial();
    private String aviso;
    private ModoEstudio estudio;
    private boolean configuracionInvalida;

    @Override
    public void onInitializeClient() {
        abrir = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.retomar.abrir", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, CATEGORIA));
        cambiarPanel = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.retomar.panel", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_F8, CATEGORIA));
        ClientTickEvents.END_CLIENT_TICK.register(this::actualizar);
        HudRenderCallback.EVENT.register((contexto, tick) -> dibujarPanel(contexto));
        ScreenEvents.AFTER_INIT.register((cliente, pantalla, ancho, alto) -> {
            if (!(pantalla instanceof CraftingScreen) && !(pantalla instanceof InventoryScreen)) { return; }
            ScreenEvents.afterRender(pantalla).register((s, dibujo, x, y, delta) -> {
                if (estudio != null) { estudio.dibujarEnMesa(dibujo, s, cliente); }
            });
            ScreenKeyboardEvents.afterKeyPress(pantalla).register((s, key, scan, modifiers) -> {
                if (estudio != null && estudio.controlesDistintos(cliente)
                        && cambiarPanel.matchesKey(key, scan)) { estudio.alternarPanel(); }
            });
        });
    }

    private void actualizar(MinecraftClient cliente) {
        if (cliente.player == null || cliente.getServer() == null) {
            archivo = null;
            mundoActual = null;
            jugadorActual = null;
            aviso = null;
            estudio = null;
            configuracionInvalida = false;
            estado = Estado.inicial();
            return;
        }
        Path mundo = cliente.getServer().getSavePath(WorldSavePath.ROOT);
        UUID jugador = cliente.player.getUuid();
        if (!mundo.equals(mundoActual) || !jugador.equals(jugadorActual)) {
            mundoActual = mundo;
            jugadorActual = jugador;
            Path carpeta = FabricLoader.getInstance().getConfigDir().resolve("retomar");
            archivo = ArchivoEstado.paraMundo(carpeta, mundo, jugador.toString());
            estudio = null;
            configuracionInvalida = false;
            try {
                var configuracion = Configuracion.leer(mundo);
                if (configuracion.isPresent()) {
                    var config = configuracion.get();
                    estudio = new ModoEstudio(config, config.archivoSesion(mundo, cliente.player.getUuid()),
                        abrir, cambiarPanel);
                } else {
                    cargar();
                }
            } catch (IOException e) {
                configuracionInvalida = true;
                cliente.player.sendMessage(Text.literal("Retomar: el escenario de laboratorio necesita revisión."), false);
            }
        }
        if (estudio != null || configuracionInvalida) {
            boolean abrirGuia = consumir(abrir);
            boolean alternar = consumir(cambiarPanel);
            if (estudio != null) { estudio.actualizar(cliente, abrirGuia, alternar); }
            return;
        }
        while (abrir.wasPressed()) {
            if (cliente.currentScreen == null) {
                cliente.setScreen(new Guia());
            }
        }
        while (cambiarPanel.wasPressed()) {
            actualizarEstado(estado.alternarPanel());
        }
        if (aviso == null && cliente.currentScreen == null) {
            var siguiente = estado.siguiente();
            if (siguiente.isPresent()) {
                Ruta.Paso paso = siguiente.get();
                int cantidad = contar(cliente.player, paso.recurso(), paso.cantidad());
                if (cantidad >= paso.cantidad()) {
                    actualizarEstado(estado.observar(recurso -> cantidad));
                }
            }
        }
    }

    private static boolean consumir(KeyBinding tecla) {
        boolean pulsada = false;
        while (tecla.wasPressed()) { pulsada = true; }
        return pulsada;
    }

    private void cargar() {
        try {
            estado = ArchivoEstado.leer(archivo);
            aviso = null;
        } catch (IOException e) {
            estado = Estado.inicial();
            aviso = "El progreso guardado necesita revisión.";
        }
    }

    private void actualizarEstado(Estado propuesto) {
        if (aviso != null || archivo == null || propuesto.equals(estado)) {
            return;
        }
        try {
            ArchivoEstado.guardar(archivo, propuesto);
            estado = propuesto;
        } catch (IOException e) {
            aviso = "No se pudo guardar. Reabre el mundo para reintentar.";
        }
    }

    private static int contar(ClientPlayerEntity jugador, Recurso recurso, int minimo) {
        int cantidad = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack pila = jugador.getInventory().getStack(i);
            if (pila.isEmpty() || clasificar(pila) != recurso) { continue; }
            cantidad += pila.getCount();
            if (cantidad >= minimo) { break; }
        }
        return cantidad;
    }

    private static Recurso clasificar(ItemStack pila) {
        if (pila.isIn(ItemTags.LOGS)) { return Recurso.TRONCOS; }
        if (pila.isIn(ItemTags.PLANKS)) { return Recurso.TABLONES; }
        if (pila.isOf(Items.CRAFTING_TABLE)) { return Recurso.MESA; }
        if (pila.isOf(Items.STICK)) { return Recurso.PALOS; }
        if (pila.isOf(Items.WOODEN_PICKAXE)) { return Recurso.PICO; }
        if (pila.isOf(Items.TORCH)) { return Recurso.ANTORCHAS; }
        return null;
    }

    private String resumen() {
        if (estado.ruta() == null) { return "Elige una tarea"; }
        int completados = estado.progreso(estado.ruta());
        return estado.ruta().nombre() + "   " + completados + "/" + estado.ruta().pasos().size();
    }

    private void dibujarPanel(DrawContext dibujo) {
        MinecraftClient cliente = MinecraftClient.getInstance();
        if (estudio != null) {
            estudio.dibujar(dibujo, cliente);
            return;
        }
        if (configuracionInvalida || archivo == null || !estado.panel() || cliente.currentScreen != null
                || cliente.options.hudHidden || (estado.ruta() == null && aviso == null)) {
            return;
        }
        int ancho = Math.min(242, cliente.getWindow().getScaledWidth() - 24);
        if (ancho < 110) { return; }
        Ruta ruta = estado.ruta();
        int actual = ruta == null ? 0 : estado.progreso(ruta);
        boolean mostrarHito = actual > 0 && aviso == null;
        int alto = mostrarHito ? 65 : 51;
        dibujo.fill(10, 10, 10 + ancho, alto, FONDO);
        dibujo.fill(10, 10, 13, alto, BORDE);
        var lapiz = cliente.textRenderer;
        dibujo.drawTextWithShadow(lapiz, lapiz.trimToWidth(resumen(), ancho - 20), 20, 18, TEXTO);
        String accion = aviso == null
            ? estado.siguiente().map(Ruta.Paso::accion).orElse("Tarea completada")
            : aviso;
        dibujo.drawTextWithShadow(lapiz, lapiz.trimToWidth(accion, ancho - 20), 20, 33, TEXTO);
        if (mostrarHito) {
            String hito = "Último hito: " + ruta.pasos().get(actual - 1).recurso().etiqueta();
            dibujo.drawTextWithShadow(lapiz, lapiz.trimToWidth(hito, ancho - 20), 20, 47, CLARO);
        }
    }

    private final class Guia extends Screen {
        Guia() { super(Text.literal("Guía Retomar")); }

        @Override
        protected void init() {
            int ancho = Math.min(203, width - 28);
            int x = (width - ancho) / 2;
            int y = Math.min(115, height - 102);
            boton(x, y, ancho, Ruta.HERRAMIENTAS.nombre(),
                () -> actualizarEstado(estado.elegir(Ruta.HERRAMIENTAS)));
            boton(x, y + 23, ancho, Ruta.LUZ.nombre(),
                () -> actualizarEstado(estado.elegir(Ruta.LUZ)));
            boton(x, y + 46, ancho, "Mostrar u ocultar el panel",
                () -> actualizarEstado(estado.alternarPanel()));
            boton(x, y + 69, ancho, "Volver al mundo", this::close);
        }

        private void boton(int x, int y, int ancho, String nombre, Runnable accion) {
            addDrawableChild(ButtonWidget.builder(Text.literal(nombre), b -> accion.run())
                .dimensions(x, y, ancho, 20).build());
        }

        @Override
        public void render(DrawContext dibujo, int mx, int my, float delta) {
            renderBackground(dibujo, mx, my, delta);
            super.render(dibujo, mx, my, delta);
            int x = width / 2;
            int maximo = Math.max(80, width - 20);
            int y = Math.min(115, height - 102);
            dibujo.drawCenteredTextWithShadow(textRenderer, getTitle(), x, Math.max(4, y - 86), TEXTO);
            dibujo.drawCenteredTextWithShadow(textRenderer,
                textRenderer.trimToWidth(resumen(), maximo), x, Math.max(14, y - 67), TEXTO);
            int altoPaso = Math.max(24, y - 52);
            if (aviso != null) {
                dibujo.drawCenteredTextWithShadow(textRenderer,
                    textRenderer.trimToWidth(aviso, maximo), x, altoPaso, CLARO);
            } else if (estado.siguiente().isPresent()) {
                Ruta.Paso paso = estado.siguiente().orElseThrow();
                dibujo.drawCenteredTextWithShadow(textRenderer,
                    textRenderer.trimToWidth(paso.accion(), maximo), x, altoPaso, TEXTO);
                int base = altoPaso + 13;
                for (var linea : textRenderer.wrapLines(Text.literal(paso.ayuda()), maximo)) {
                    if (base + 9 >= y) { break; }
                    int left = x - textRenderer.getWidth(linea) / 2;
                    dibujo.drawTextWithShadow(textRenderer, linea, left, base, CLARO);
                    base += 10;
                }
            } else {
                String mensaje = estado.ruta() == null ? "Selecciona una de las dos tareas." : "Tarea completada";
                dibujo.drawCenteredTextWithShadow(textRenderer, mensaje, x, altoPaso, CLARO);
            }
        }
    }
}
