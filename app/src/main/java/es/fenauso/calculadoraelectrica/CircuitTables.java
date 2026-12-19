package es.fenauso.calculadoraelectrica;

import java.util.Locale;

final class CircuitTables {
    // ITC-BT-19, tabla 1, cobre al aire a 40 °C. 0 indica celda no tabulada.
    static final double[] SECTIONS = {1.5,2.5,4,6,10,16,25,35,50,70,95,120,150,185,240,300};
    private static final double[][] AMPACITY = {
        {11,11.5,13,13.5,15,16,0,18,21,24,0},
        {15,16,17.5,18.5,21,22,0,25,29,33,0},
        {20,21,23,24,27,30,0,34,38,45,0},
        {25,27,30,32,36,37,0,44,49,57,0},
        {34,37,40,44,50,52,0,60,68,76,0},
        {45,49,54,59,66,70,0,80,91,105,0},
        {59,64,70,77,84,88,96,106,116,123,166},
        {0,77,86,96,104,110,119,131,144,154,206},
        {0,94,103,117,125,133,145,159,175,188,250},
        {0,0,0,149,160,171,188,202,224,244,321},
        {0,0,0,180,194,207,230,245,271,296,391},
        {0,0,0,208,225,240,267,284,314,348,455},
        {0,0,0,236,260,278,310,338,363,404,525},
        {0,0,0,268,297,317,354,386,415,464,601},
        {0,0,0,315,350,374,419,455,490,552,711},
        {0,0,0,360,404,423,484,524,565,640,821}
    };
    // Columnas BOE en orden 2 PVC, 3 PVC, 2 XLPE/EPR, 3 XLPE/EPR.
    private static final int[][] COLUMNS = {
        {3,2,6,5}, {2,1,5,4}, {5,4,9,8}, {4,3,8,6},
        {6,5,9,8}, {8,6,10,9}, {0,7,0,10}, {0,9,0,11}
    };
    private static final String[] METHODS = {"A", "A2", "B", "B2", "C", "E", "F", "G"};

    // ITC-BT-25, tabla 1. Los circuitos adicionales conservan el tipo de la fila de origen.
    record Home(String type, int breaker, double section, int tube, int points) {}
    static final Home[] HOME = {
        new Home("C1 / C6 · Iluminación",10,1.5,16,30),
        new Home("C2 / C7 · Tomas generales y frigorífico",16,2.5,20,20),
        new Home("C3 / C12 · Cocina y horno",25,6,25,2),
        new Home("C4 / C12 · Lavadora, lavavajillas y termo",20,4,20,3),
        new Home("C5 / C12 · Tomas auxiliares de baño y cocina",16,2.5,20,6),
        new Home("C8 · Calefacción",25,6,25,0),
        new Home("C9 · Aire acondicionado",25,6,25,0),
        new Home("C10 · Secadora",16,2.5,20,1),
        new Home("C11 · Automatización",10,1.5,16,0),
        new Home("C13 · Recarga VE (ITC-BT-52)",0,2.5,20,3)
    };

    private CircuitTables() {}

    static int column(int method, int insulation, int loaded) {
        return COLUMNS[method][insulation * 2 + loaded - 2];
    }

    static double ampacity(int row, int column, int method) {
        if (column == 0 || ((method == 7 || (method == 6 && column == 10)) && SECTIONS[row] < 25)) return 0;
        return AMPACITY[row][column - 1];
    }

    static String ampacityTable() {
        StringBuilder text = new StringBuilder("ITC-BT-19 · Tabla 1 · Cobre al aire, 40 °C\n\n"
                + "Método: columnas para 2 PVC / 3 PVC / 2 XLPE-EPR / 3 XLPE-EPR\n");
        for (int i = 0; i < METHODS.length; i++) {
            text.append(String.format(Locale.getDefault(), "%-4s", METHODS[i]));
            for (int column : COLUMNS[i]) text.append(String.format(Locale.getDefault(), "%6s", column == 0 ? "—" : column));
            text.append('\n');
        }
        text.append("\n").append(String.format(Locale.getDefault(), "%7s", "mm²"));
        for (int col = 1; col <= 11; col++) text.append(String.format(Locale.getDefault(), "%6d", col));
        text.append('\n');
        for (int row = 0; row < SECTIONS.length; row++) {
            text.append(String.format(Locale.getDefault(), "%7s", number(SECTIONS[row])));
            for (double current : AMPACITY[row])
                text.append(String.format(Locale.getDefault(), "%6s", current == 0 ? "—" : number(current)));
            text.append('\n');
        }
        return text.append("\nF con XLPE/EPR y G con PVC: desde 25 mm². "
                + "Las celdas vacías no se extrapolan.\n\nITC-BT-19 · Tabla 2, PE del mismo metal en la canalización: "
                + "S hasta 16 mm² → S; de más de 16 hasta 35 mm² → 16 mm²; por encima de 35 mm² → S/2.").toString();
    }

    static String homeTable() {
        StringBuilder text = new StringBuilder("ITC-BT-25 · Tabla 1 · Circuitos de vivienda\n\n");
        text.append(String.format(Locale.getDefault(), "%-47s %8s %10s %10s %8s%n",
                "Circuito", "PIA (A)", "S (mm²)", "Tubo (mm)", "Puntos"));
        for (Home row : HOME) {
            text.append(String.format(Locale.getDefault(), "%-47s %8s %10s %10d %8s%n",
                    row.type(), row.breaker() == 0 ? "BT-52" : row.breaker(), number(row.section()),
                    row.tube(), row.points() == 0 ? "—" : row.points()));
        }
        return text.append("\nC4 se evalúa como circuito común. Consulta las notas de la tabla para variantes.").toString();
    }

    static double pe(double phase) {
        double needed = phase <= 16 ? phase : phase <= 35 ? 16 : phase / 2;
        for (double section : SECTIONS) if (section >= needed) return section;
        throw new IllegalArgumentException("La sección de PE queda fuera de tabla.");
    }

    private static String number(double value) {
        return value % 1 == 0 ? Integer.toString((int) value) : String.format(Locale.getDefault(), "%.1f", value);
    }
}
