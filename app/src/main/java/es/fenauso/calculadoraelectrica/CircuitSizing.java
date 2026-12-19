package es.fenauso.calculadoraelectrica;

import java.util.HashMap;
import java.util.Map;
import es.fenauso.calculadoraelectrica.ProModule.Input;
import static es.fenauso.calculadoraelectrica.ProCalculations.show;

final class CircuitSizing {
    private CircuitSizing() {}

    static String calculate(Input x) {
        boolean advanced = "1".equals(x.text("advanced"));
        boolean three = x.option("phase") == 1;
        double voltage = x.has("v") ? x.positive("v") : (three ? 400 : 230);
        double length = x.nonnegative("l");
        double pf = advanced && x.has("pf") ? x.fraction("pf", "Factor de potencia") : 1;
        int loadUnit = x.option("loadunit");
        double load = x.positive("load");
        double ib = loadUnit == 2 ? load : load * (loadUnit == 1 ? 1000 : 1)
                / (voltage * pf * (three ? Math.sqrt(3) : 1));
        int use = advanced ? x.option("use") : 0;
        CircuitTables.Home home = use == 1 ? CircuitTables.HOME[x.option("home")] : null;
        if (home != null && home.breaker() == 0) {
            return "# " + home.type() + FieldIssues.warning("home",
                    "Usa la pestaña Recarga VE para dimensionar el circuito con los requisitos de la ITC-BT-52.");
        }
        if (home != null && (three || Math.abs(voltage - 230) > 0.001)) {
            throw FieldIssues.invalid("use home phase v", "La tabla de vivienda implementada corresponde a circuitos monofásicos a 230 V.");
        }

        int in = home == null ? breaker(ib) : home.breaker();
        StringBuilder out = new StringBuilder("# Circuito")
                .append("\nTipo: ").append(home != null ? home.type()
                        : use == 2 ? "Alumbrado fuera de vivienda · ITC-BT-19"
                        : use == 3 ? "Otros usos fuera de vivienda · ITC-BT-19" : "Uso por definir");
        out.append("\nTensión de cálculo: ").append(show(voltage)).append(" V");
        out.append("\nIntensidad de diseño Ib: ").append(show(ib)).append(" A");
        if (in == 0 || ib > in) {
            return out.append(FieldIssues.warning(home == null ? "load" : "load home",
                    home == null ? "No hay calibre comercial suficiente en el catálogo."
                    : "La carga supera el PIA de " + in + " A de la fila. Revisa la carga o divide los circuitos.")).toString();
        }

        double prescribed = use == 2 ? 3 : 5;
        if (use == 0 || home != null) prescribed = 3;
        double limit = advanced && x.has("drop") ? x.positive("drop") : prescribed;
        if (limit > prescribed) throw FieldIssues.invalid("drop", "El presupuesto supera el límite del uso seleccionado.");
        int method = advanced && x.option("install") > 0 ? x.option("install") - 1 : 2;
        int insulation = advanced ? x.option("ins") : 0;
        int loaded = advanced && x.option("loaded") > 0 ? x.option("loaded") + 1 : three ? 3 : 2;
        if ((three && loaded != 3) || (!three && loaded != 2)) {
            throw FieldIssues.invalid("phase loaded", "Elige dos conductores cargados en monofásica o tres en trifásica equilibrada.");
        }
        int column = CircuitTables.column(method, insulation, loaded);
        if (column == 0) return out.append(FieldIssues.warning("install ins loaded",
                "La combinación no dispone de columna en la tabla de cobre al aire.")).toString();

        double ft = advanced && x.has("ft") ? x.positive("ft") : 1;
        double fg = advanced && x.has("fg") ? x.fraction("fg", "Factor de agrupamiento") : 1;
        double ambient = advanced && x.has("temp") ? x.number("temp") : 40;
        int grouped = advanced && x.has("group") ? x.integer("group") : 1;
        if (ambient >= (insulation == 0 ? 70 : 90)) throw FieldIssues.invalid("temp ins", "La temperatura ambiente alcanza el límite del aislamiento.");
        if (ambient > 40 && ft >= 1 && advanced && x.has("ft"))
            throw FieldIssues.invalid("temp ft", "Por encima de 40 °C se necesita un factor térmico reductor.");
        if (grouped > 1 && fg >= 1 && advanced && x.has("fg"))
            out.append("\n~ Confirma con la tabla aplicable que el montaje permite un factor de agrupamiento de 1.");
        double i2 = advanced ? x.optionalPositive("i2") : 0;
        double izRequired = in;

        double rho = insulation == 0 ? 0.02083 : 0.02273;
        double currentDrop = home == null ? ib : in;
        double factor = three ? Math.sqrt(3) : 2;
        double reactance = advanced && x.has("reactance") ? x.nonnegative("reactance") / 1000 : 0;
        double reactivePart = reactance * Math.sqrt(Math.max(0, 1 - pf * pf));
        double chosen = 0, iz = 0, pct = 0;
        double minimum = home == null ? 0 : home.section();
        double i2t = advanced ? x.optionalPositive("i2t") : 0;
        double k = insulation == 0 ? 115 : 143;
        for (int row = 0; row < CircuitTables.SECTIONS.length; row++) {
            double section = CircuitTables.SECTIONS[row];
            double corrected = CircuitTables.ampacity(row, column, method) * ft * fg;
            double drop = 100 * factor * currentDrop * length * (rho * pf / section + reactivePart) / voltage;
            if (section >= minimum && corrected >= izRequired && drop <= limit) {
                chosen = section;
                iz = corrected;
                pct = drop;
                break;
            }
        }
        if (chosen == 0) return out.append(FieldIssues.warning("load l drop install ft fg i2t",
                "Ninguna sección tabulada cumple conjuntamente intensidad, caída y energía indicada.")).toString();

        out.append("\n# Sección y protección")
                .append("\nPIA candidato: ").append(in).append(" A de corte omnipolar")
                .append("\nSección de fase: ").append(show(chosen)).append(" mm² de cobre")
                .append("\nSección PE en la misma canalización y del mismo metal: ").append(show(CircuitTables.pe(chosen))).append(" mm²")
                .append("\nIz corregida: ").append(show(iz)).append(" A")
                .append("\nCaída de tensión calculada: ").append(show(pct)).append(" %")
                .append("\nCaída máxima asignada al tramo: ").append(show(limit)).append(" %")
                .append("\nColumna usada de ITC-BT-19, tabla 1: ").append(column);
        if (home != null) {
            out.append("\nDiámetro exterior de referencia ITC-BT-25: ").append(home.tube()).append(" mm");
            out.append("\n~ La caída de vivienda se calcula a la corriente nominal del PIA.");
            if (home.points() > 0 && x.has("points") && x.integer("points") > home.points())
                out.append(FieldIssues.warning("points", "El número de tomas supera el máximo de esa fila. Prevé circuitos adicionales."));
            if (home.points() > 0 && !x.has("points")) out.append(FieldIssues.warning("points", "Falta el número de puntos para comprobar el tipo de circuito."));
        }
        if (!advanced || use == 0 || x.option("install") == 0 || x.option("loaded") == 0 || !x.has("temp")
                || !x.has("group") || (ambient != 40 && !x.has("ft")) || (grouped > 1 && !x.has("fg"))
                || (loadUnit != 2 && !x.has("pf"))) {
            out.append(FieldIssues.warning("", "Resultado provisional. Confirma los datos de instalación y los factores pendientes.")
                    + "\n~ Si faltan datos, se usa B, PVC, 40 °C, un circuito, factores 1 y cos φ 1 según corresponda.");
        }
        if (pf < 1 && !x.has("reactance")) out.append(FieldIssues.warning("reactance", "Caída estimada sin reactancia. Aporta la reactancia si es significativa."));
        if (!x.has("v")) out.append("\n~ Tensión nominal adoptada según las fases.");
        if (!advanced) return out.append("\n~ Abre Datos de instalación para verificar diferencial, cortocircuito y tubo.").toString();

        out.append("\n# Comprobaciones de protección");
        if (i2 > 0 && i2 < in) out.append(FieldIssues.warning("i2", "I₂ declarada es inferior al calibre del PIA propuesto."));
        else if (i2 > 1.45 * iz) out.append(FieldIssues.warning("i2", "El PIA declarado no cumple I₂ ≤ 1,45 × Iz para la sección propuesta."));
        else if (i2 > 0) out.append("\nSobrecarga: I₂ ≤ 1,45 × Iz con el valor declarado.");
        else out.append(FieldIssues.warning("i2", "Pendiente comprobar I₂ ≤ 1,45 × Iz con la ficha del PIA."));
        double fault = x.optionalPositive("fault"), breaking = x.optionalPositive("breaking");
        if (fault > 0) out.append("\nPoder de corte mínimo requerido: ").append(show(fault)).append(" kA.");
        if (fault == 0 || breaking == 0) out.append(FieldIssues.warning("", "Pendiente comparar el poder de corte del PIA."));
        else if (breaking < fault) out.append(FieldIssues.warning("breaking", "Poder de corte inferior al cortocircuito máximo previsto."));
        else out.append("\nPoder de corte: suficiente para la corriente máxima declarada.");
        double cableEnergy = Math.pow(k * chosen, 2);
        out.append("\nEnergía pasante máxima admisible del cable: ").append(show(cableEnergy)).append(" A²s");
        if (i2t > cableEnergy) out.append(FieldIssues.warning("i2t", "La energía pasante del PIA supera k²S² para la sección propuesta."));
        else if (i2t > 0) out.append("\nEnergía pasante del PIA: dentro del límite del cable.");
        else out.append(FieldIssues.warning("i2t", "Pendiente comprobar I²t ≤ k²S² con la energía pasante del PIA."));
        out.append("\n~ Verifica el tiempo de desconexión a la corriente mínima de defecto y la curva del PIA.");
        double rcd = x.optionalPositive("rcdIn"), upstream = x.optionalPositive("upstream");
        double sensitivity = x.optionalPositive("sensitivity");
        if (rcd == 0 || upstream == 0) out.append(FieldIssues.warning("", "Pendiente comprobar la protección contra sobrecarga del diferencial existente."));
        else if (upstream > rcd) out.append(FieldIssues.warning("upstream rcdIn", "La protección aguas arriba supera la corriente asignada del diferencial. Verifica la coordinación del fabricante."));
        else out.append("\nDiferencial: la protección aguas arriba declarada no supera su intensidad asignada.");
        if (home != null && (sensitivity == 0 || sensitivity > 30)) {
            out.append(FieldIssues.warning("sensitivity", "Vivienda: verifica sensibilidad diferencial de hasta 30 mA."));
        }
        out.append("\n~ Confirma el tipo de diferencial, la protección de respaldo y el conjunto de circuitos que alimenta.");
        appendTube(out, x, chosen, home, method, three);
        return out.toString();
    }

    private static int breaker(double current) {
        for (double size : ElectricalCalculator.BREAKERS) if (size >= current) return (int) size;
        return 0;
    }

    private static void appendTube(StringBuilder out, Input x, double section, CircuitTables.Home home, int method, boolean three) {
        int tube = x.option("tube");
        if (tube == 0) return;
        out.append("\n# Tubo · ITC-BT-21");
        if (x.has("diameters")) {
            Map<String, String> values = new HashMap<>();
            values.put("mode", Integer.toString(tube - 1));
            values.put("rule", "0");
            values.put("list", x.text("diameters"));
            out.append("\n").append(ConduitSizing.calculate(new Input(values)));
            if (home != null) out.append("\nDiámetro exterior de referencia ITC-BT-25: ").append(home.tube()).append(" mm.");
            return;
        }
        if ((method != 0 && method != 2) || tube > 2 || (method == 0 && tube != 2)) {
            out.append(FieldIssues.warning("tube", "Verifica el método de montaje y usa Canalizaciones y tubos con la composición real."));
            return;
        }
        if (x.has("group") && x.integer("group") > 1) {
            out.append(FieldIssues.warning("group diameters", "Para varios circuitos introduce la ocupación real o consulta la tabla con todos los conductores."));
            return;
        }
        int count = three ? (x.option("neutral") == 1 ? 5 : 4) : 3;
        if (CircuitTables.pe(section) != section) {
            out.append(FieldIssues.warning("diameters", "Las secciones de fase y PE difieren. Introduce los diámetros exteriores reales o usa Canalizaciones y tubos."));
            return;
        }
        try {
            int diameter = ConduitSizing.tableDiameter(tube - 1, section, count);
            out.append("\nConductores incluidos: ").append(count)
                    .append("\nDiámetro exterior mínimo del tubo: ").append(home == null ? diameter : Math.max(diameter, home.tube())).append(" mm");
        } catch (IllegalArgumentException ex) {
            out.append(FieldIssues.warning("tube diameters", "La combinación queda fuera de las tablas implementadas. Consulta Canalizaciones y tubos."));
        }
    }
}
