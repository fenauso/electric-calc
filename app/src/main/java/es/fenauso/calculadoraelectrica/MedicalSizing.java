package es.fenauso.calculadoraelectrica;

import es.fenauso.calculadoraelectrica.ProModule.Input;
import static es.fenauso.calculadoraelectrica.ProCalculations.show;

final class MedicalSizing {
    private MedicalSizing() {}

    static String calculate(Input x) {
        StringBuilder out = new StringBuilder("# ITC-BT-38 · Revisión de la sala")
                .append("\nTipo de local: ").append(x.option("room") == 0 ? "Quirófano" : "Sala de intervención");
        out.append("\n# Alimentación, puesta a tierra y equipotencialidad");
        check(out, x, "supply", "Suministro trifásico con neutro y PE");
        measure(out, x, "earth", "Impedancia a tierra", "Ω", 0.2, false, false);
        measure(out, x, "bond", "Impedancia equipotencial", "Ω", 0.1, false, false);
        out.append("\n# Transformador, vigilancia y protección diferencial");
        measure(out, x, "isol", "Transformadores de aislamiento", "unidades", 1, true, false);
        check(out, x, "monitor", "Vigilancia del aislamiento y alarma");
        check(out, x, "outside", "Diferencial individual tipo A fuera de los circuitos aislados");
        measure(out, x, "sensitivity", "Sensibilidad diferencial", "mA", 30, false, false);
        if (x.option("tt") == 1) {
            measure(out, x, "touchac", "Tensión límite convencional en TT", "V CA", 24, false, false);
            if (x.has("touchdc")) measure(out, x, "touchdc", "Tensión límite convencional en TT", "V CC", 60, false, false);
        } else if (x.option("tt") == 0) {
            out.append("\n~ Pendiente identificar el esquema de protección y el tipo de corriente aplicable.");
        }
        out.append("\n~ Comprueba la coordinación de sobreintensidades en el transformador y los circuitos aislados, "
                + "la ausencia de diferencial en el primario y secundario del transformador que los alimenta y la documentación de los equipos.");
        out.append("\n# Suministros complementarios");
        check(out, x, "reserve", "Reserva general");
        check(out, x, "lamp", "Lámpara alimentada por transformador de aislamiento");
        measure(out, x, "transfer", "Tiempo de transferencia automática", "s", 0.5, false, true);
        measure(out, x, "hours", "Autonomía del suministro especial", "h", 2, true, false);
        if (x.has("watts")) out.append("\nEnergía útil de referencia para 2 h: ")
                .append(show(x.positive("watts") * 2 / 1000)).append(" kWh");
        out.append("\n~ Ensaya la transferencia y la autonomía con la lámpara y los equipos de asistencia vital.");
        out.append("\n# Suelo, inflamables y mantenimiento");
        if (x.has("floor")) {
            double resistance = x.nonnegative("floor");
            out.append("\nResistencia del suelo: ").append(show(resistance)).append(" MΩ");
            if (resistance >= 100 || (resistance > 1 && x.option("floorproof") == 0)) {
                out.append(FieldIssues.warning("floor floorproof", "Suelo: supera el límite ordinario o falta justificar la excepción."));
            }
        } else pending(out, "floor", "Resistencia del suelo");
        if (x.option("risk") != 1) {
            out.append(FieldIssues.warning("risk", "Pendiente documentar la evaluación de inflamables y, si procede, las zonas G y M conforme a ITC-BT-29."));
        }
        check(out, x, "weekly", "Controles semanales y mediciones mensuales");
        return out.append("\n~ Registra los ensayos previos a la puesta en servicio y las verificaciones periódicas en el libro de mantenimiento. "
                + "Las comprobaciones de esta ficha deben contrastarse con el proyecto, las mediciones y la inspección aplicable.").toString();
    }

    private static void measure(StringBuilder out, Input x, String key, String title, String unit,
                                double boundary, boolean minimum, boolean strict) {
        if (!x.has(key)) {
            pending(out, key, title);
            return;
        }
        double value = key.equals("sensitivity") ? x.positive(key) : x.nonnegative(key);
        if (key.equals("isol") && value != Math.floor(value)) throw FieldIssues.invalid(key, "Introduce una cantidad entera de transformadores.");
        boolean passes = minimum ? value >= boundary : strict ? value < boundary : value <= boundary;
        String condition = (minimum ? "≥ " : strict ? "< " : "≤ ") + show(boundary) + " " + unit;
        String entry = title + ": " + show(value) + " " + unit + " (límite " + condition + ")";
        out.append(passes ? "\n" + entry : FieldIssues.warning(key, entry + ". Fuera de límite."));
    }

    private static void check(StringBuilder out, Input x, String key, String title) {
        int value = x.option(key);
        if (value == 1) out.append("\n").append(title).append(": verificado según declaración.");
        else if (value == 2) out.append(FieldIssues.warning(key, title + ": se declara una deficiencia."));
        else pending(out, key, title);
    }

    private static void pending(StringBuilder out, String key, String title) {
        out.append(FieldIssues.warning(key, title + ": pendiente de verificar."));
    }
}
