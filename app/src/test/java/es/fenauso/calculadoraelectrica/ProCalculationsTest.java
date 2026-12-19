package es.fenauso.calculadoraelectrica;

import java.util.HashMap;
import java.util.Map;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ProCalculationsTest {
    @Test
    public void calculatesResistanceAndThreePhaseCompensation() {
        assertEquals(300, ProCalculations.equivalent(ProCalculations.list("100;200"), false), 1e-6);
        assertEquals(66.666667, ProCalculations.equivalent(ProCalculations.list("100;200"), true), 1e-6);
        double kvar = ProCalculations.compensation(10, 0.8, 1);
        assertEquals(7.5, kvar, 1e-6);
        double star = ProCalculations.capacitorMicrofarads(kvar, 400, 50, 1);
        double delta = ProCalculations.capacitorMicrofarads(kvar, 400, 50, 2);
        assertEquals(star, 3 * delta, 1e-6);
    }

    @Test
    public void usesDifferentConduitColumnsForBuriedTubes() {
        assertEquals(20, ConduitSizing.tableDiameter(1, 2.5, 3));
        assertEquals(32, ConduitSizing.tableDiameter(3, 2.5, 6));
        assertEquals(40, ConduitSizing.tableDiameter(3, 2.5, 8));
    }

    @Test
    public void sizesCableByVoltageDropAndBatteryByUsableCapacity() {
        assertEquals(6, ProCalculations.minimumSection(230, 50, 16, 3, 0.0225, 2, 2.5), 1e-6);
        assertEquals(12.5, ProCalculations.nominalBatteryKwh(4.5, 2, 0.9, 0.8), 1e-6);
        assertEquals(55.25, ProCalculations.voltageAt(50, -0.3, -10), 1e-6);
    }

    @Test
    public void checksSolarSeriesRangeAndDcAcRatio() {
        Map<String, String> values = values("p=400 voc=50 vmp=40 isc=11 imp=10 cvoc=-0.3 cvmp=-0.4"
                + " cold=-10 hot=70 irr=1000 max=600 start=140 low=160 high=550 imax=25 scmax=30"
                + " inputs=2 mppt=2 ac=5 ns=8 np=1");
        String result = ProModule.SOLAR.calculate(values);
        assertTrue(result.contains("5–10 módulos por string"));
        assertTrue(result.contains("dentro de los límites calculados"));
        assertTrue(result.contains(ProCalculations.show(1.28)));
    }

    @Test
    public void usesChargerPhasesAndSeparatesProtectionChecks() {
        Map<String, String> values = values("supply=1 phase=0 p=3.68 pf=1 l=20 drop=5 site=1 out=0"
                + " metal=0 rdc=1 spd=0 kwh=60 from=20 to=80 eta=0.9");
        String result = ProModule.EV.calculate(values);
        assertTrue(result.contains(ProCalculations.show(16) + " A"));
        assertTrue(result.contains("tipo A con el RDC-DD"));
        assertTrue(result.contains("Tiempo estimado"));
        assertTrue(result.contains("Pendiente: aportar método"));
    }

    @Test
    public void sizesBatteryBranchesForPeakCurrentAsWellAsEnergy() {
        Map<String, String> values = values("daily=4.5 days=2 eta=0.9 dod=0.8 bank=48 v=12 ah=100"
                + " ms=4 mp=8 min=44 peak=5 ids=30 ics=20 charge=2 ec=0.9");
        String result = ProModule.BATTERY.calculate(values);
        assertTrue(result.contains("4 en serie × 5 ramas en paralelo"));
        assertTrue(result.contains("Horas equivalentes"));
    }

    @Test
    public void convertsSmallerUnitsForSingleValuesAndResistanceLists() {
        assertEquals(0.25, ProCalculations.decimal(ProCalculations.fromSmallerUnit("250", false)), 1e-9);
        double[] converted = ProCalculations.list(ProCalculations.fromSmallerUnit("250; 500,5", true));
        assertEquals(0.25, converted[0], 1e-9);
        assertEquals(0.5005, converted[1], 1e-9);
    }

    @Test
    public void calculatesEveryExampleWithTheInitialSelections() {
        for (ProModule module : ProModule.values()) {
            Map<String, String> values = new HashMap<>();
            for (String definition : module.fields) {
                String[] field = definition.split(":", 2);
                String[] defaultValue = field[1].split("=", 2);
                String initial = field[1].contains("|") ? "0" : defaultValue.length == 2 ? defaultValue[1] : "";
                values.put(field[0], ProExamples.value(module, field[0], initial));
            }
            assertTrue(module.name(), !module.calculate(values).isEmpty());
        }
    }

    @Test
    public void sizesParallelAndMixedLayoutsForAnInverterTarget() {
        String result = SolarSizing.configurations(400, 1.2, 1, 2, 1, 8, 3, 1);
        assertTrue(result.contains("# Paralelo por MPPT\nNúmero de paneles: 3"));
        assertTrue(result.contains("# Serie y paralelo por MPPT\nNúmero de paneles: 4"));
    }

    @Test
    public void comparesPvFuseAndSizesAcBreakerFromDeclaredLimits() {
        String result = ProModule.PV_PROTECTION.calculate(values("voc=350 isc=15 parallel=2 feed=0 reverse=12"
                + " fuse=25 fuseselect=32 mindc=22 izdc=28 phase=0 ac=5 iac=22 izac=34 maxac=32"
                + " fault=4 rcd=1 site=0 spd=1"));
        assertTrue(result.contains("necesaria por el criterio de corriente inversa"));
        assertTrue(result.contains("Fusible gPV candidato si procede: 25 A"));
        assertTrue(result.contains("fuera del intervalo calculado"));
        assertTrue(result.contains("Magnetotérmico CA: " + ProCalculations.show(25)));
    }

    @Test
    public void identifiesAllMissingFieldsForSelectedResistanceMode() {
        assertEquals(java.util.Arrays.asList("l", "t"),
                java.util.Arrays.asList(ProModule.RESISTANCE.requiredFields(values("mode=3 s=2.5"))));
        assertEquals(0, ProModule.RESISTANCE.requiredFields(values("mode=0 v=12 i=0.25")).length);
    }

    @Test
    public void identifiesTheStringInputsThatExceedTheirLimits() {
        Map<String, String> inputs = values("p=400 voc=50 vmp=40 isc=11 imp=10 cvoc=-0.3 cvmp=-0.4"
                + " cold=-10 hot=70 irr=1000 max=600 start=140 low=160 high=550 imax=25 scmax=30"
                + " inputs=2 mppt=2 ac=5 ns=12 np=3");
        String result = ProModule.SOLAR.calculate(inputs);
        assertEquals(java.util.Arrays.asList("ns", "np"), new java.util.ArrayList<>(FieldIssues.keys(result)));
    }

    @Test
    public void estimatesInverterAndPanelsWithoutDetailedEquipment() {
        Map<String, String> input = values("design=1 goal=1 dailygen=12 sun=4 pr=0.75 p=400 ratio=1.25");
        assertEquals(0, ProModule.PV_PROJECT.requiredFields(input).length);
        PvProject.Plan plan = PvProject.calculate(new ProModule.Input(input));
        assertTrue(plan.text().contains("Módulos estimados: 10 unidades"));
        assertTrue(plan.text().contains("Potencia nominal de inversor de referencia: " + ProCalculations.show(3.2)));
        assertTrue(plan.details().isEmpty());
    }

    @Test
    public void producesDetailedMaterialsAndSharesCalculatedStrings() {
        Map<String, String> input = new HashMap<>();
        for (String definition : ProModule.PV_PROJECT.fields) {
            String[] field = definition.split(":", 2);
            String[] value = field[1].split("=", 2);
            input.put(field[0], field[1].contains("|") ? "0" : value.length == 2 ? value[1] : "");
        }
        input.put("storage", "1");
        assertEquals(0, ProModule.PV_PROJECT.requiredFields(input).length);
        PvProject.Plan plan = PvProject.calculate(new ProModule.Input(input));
        assertTrue(plan.text().contains("Módulos FV: 13 unidades"));
        assertTrue(plan.text().contains("Lista de protecciones"));
        assertTrue(plan.text().contains("Unidades de batería: 2"));
        assertEquals("13", plan.details().get(ProModule.SOLAR).get("ns"));
        assertEquals(0, ProModule.SOLAR.requiredFields(plan.details().get(ProModule.SOLAR)).length);
        assertEquals(0, ProModule.DC.requiredFields(plan.details().get(ProModule.DC)).length);
        assertEquals(0, ProModule.PV_PROTECTION.requiredFields(plan.details().get(ProModule.PV_PROTECTION)).length);
        assertEquals(0, ProModule.BATTERY.requiredFields(plan.details().get(ProModule.BATTERY)).length);
    }

    @Test
    public void verifiesHousingC2AndReusesConduitTable() {
        String result = ProModule.CIRCUIT.calculate(values("advanced=1 loadunit=0 load=3000 phase=0 v=230"
                + " l=25 use=1 home=1 points=12 install=3 ins=0 loaded=1 pf=1 temp=40 group=1"
                + " tube=2 i2=23.2 fault=3 breaking=6 i2t=25000 rcdIn=40 upstream=32 sensitivity=30"));
        assertTrue(result.contains("C2 / C7"));
        assertTrue(result.contains("PIA candidato: 16 A"));
        assertTrue(result.contains("Sección de fase: " + ProCalculations.show(2.5)));
        assertTrue(result.contains("Iz corregida: " + ProCalculations.show(21)));
        assertTrue(result.contains("Diámetro exterior mínimo del tubo: 20 mm"));
        assertTrue(FieldIssues.keys(result).isEmpty());
    }

    @Test
    public void reportsBasicCircuitAsProvisionalAndDoesNotExtrapolateTable() {
        String result = ProModule.CIRCUIT.calculate(values("loadunit=2 load=16 phase=0 l=25"));
        assertTrue(result.contains("Resultado provisional"));
        assertEquals(0, CircuitTables.column(6, 0, 2));
        assertEquals(0.0, CircuitTables.ampacity(0, 10, 6), 0);
        assertEquals(123.0, CircuitTables.ampacity(6, 10, 6), 0);
    }

    @Test
    public void verifiesSelectedBreakerWithoutChangingInitialCircuitSizing() {
        Map<String, String> fields = values("advanced=1 loadunit=0 load=3000 phase=0 v=230"
                + " l=25 use=1 home=1 points=12 install=3 ins=0 loaded=1 pf=1 temp=40 group=1"
                + " tube=2 i2=40 fault=3 breaking=2 i2t=1000000 rcdIn=40 upstream=32 sensitivity=30");
        String result = ProModule.CIRCUIT.calculate(fields);
        assertTrue(result.contains("PIA candidato: 16 A"));
        assertTrue(result.contains("Sección de fase: " + ProCalculations.show(2.5)));
        assertTrue(FieldIssues.keys(result).containsAll(java.util.Arrays.asList("i2", "breaking", "i2t")));
    }

    @Test
    public void checksMedicalRoomThresholdsIncludingStrictTransferTime() {
        Map<String, String> fields = values("room=1 supply=1 earth=0.2 bond=0.1 isol=1 monitor=1"
                + " outside=1 sensitivity=30 tt=1 touchac=24 reserve=1 lamp=1 transfer=0.5 hours=2"
                + " watts=1200 floor=100 floorproof=1 risk=1 weekly=1");
        String result = ProModule.MEDICAL.calculate(fields);
        assertTrue(FieldIssues.keys(result).contains("transfer"));
        assertTrue(FieldIssues.keys(result).contains("floor"));
        assertTrue(!FieldIssues.keys(result).contains("earth"));
        assertTrue(!FieldIssues.keys(result).contains("hours"));
        fields.put("transfer", "0.499");
        fields.put("floor", "0.8");
        assertTrue(FieldIssues.keys(ProModule.MEDICAL.calculate(fields)).isEmpty());
    }

    private static Map<String, String> values(String assignments) {
        Map<String, String> values = new HashMap<>();
        for (String assignment : assignments.split(" ")) {
            String[] pair = assignment.split("=", 2);
            values.put(pair[0], pair[1]);
        }
        return values;
    }
}
