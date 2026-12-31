package pe.pucp.retomar.core;

import java.util.List;

public enum Ruta {
    HERRAMIENTAS("Preparar un pico", List.of(
        new Paso(Recurso.TRONCOS, 3, "Reúne tres troncos",
                 "Rompe tres troncos de un árbol y recógelos."),
        new Paso(Recurso.TABLONES, 9, "Consigue nueve tablones",
                 "Convierte los troncos en tablones en el inventario."),
        new Paso(Recurso.MESA, 1, "Fabrica una mesa",
                 "Combina cuatro tablones y recoge la mesa de trabajo."),
        new Paso(Recurso.PALOS, 4, "Fabrica cuatro palos",
                 "Coloca dos tablones en vertical y recoge los palos."),
        new Paso(Recurso.PICO, 1, "Fabrica un pico de madera",
                 "Usa la mesa, tres tablones y dos palos."))),
    LUZ("Preparar antorchas", List.of(
        new Paso(Recurso.TRONCOS, 1, "Reúne un tronco",
                 "Rompe un tronco de un árbol y recógelo."),
        new Paso(Recurso.TABLONES, 4, "Consigue cuatro tablones",
                 "Convierte el tronco en tablones en el inventario."),
        new Paso(Recurso.PALOS, 4, "Fabrica cuatro palos",
                 "Coloca dos tablones en vertical y recoge los palos."),
        new Paso(Recurso.ANTORCHAS, 4, "Fabrica cuatro antorchas",
                 "Coloca carbón o carbón vegetal sobre un palo.")));

    public enum Recurso {
        TRONCOS("Troncos"), TABLONES("Tablones"), MESA("Mesa de trabajo"),
        PALOS("Palos"), PICO("Pico de madera"), ANTORCHAS("Antorchas");

        private final String etiqueta;
        Recurso(String etiqueta) { this.etiqueta = etiqueta; }
        public String etiqueta() { return etiqueta; }
    }

    public record Paso(Recurso recurso, int cantidad, String accion, String ayuda) {}

    private final String nombre;
    private final List<Paso> pasos;

    Ruta(String nombre, List<Paso> pasos) {
        this.nombre = nombre;
        this.pasos = pasos;
    }

    public String nombre() { return nombre; }
    public List<Paso> pasos() { return pasos; }
}
