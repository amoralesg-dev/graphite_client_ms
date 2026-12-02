package com.rassini.graphite_client.service.xml;

import com.rassini.graphite_client.dto.GraphiteSupplierDto;
import com.rassini.graphite_client.dto.UpdateInfo;
import com.rassini.graphite_client.entity.SuppliersRowEntity;
import com.rassini.graphite_client.entity.XmlStatus;
import com.rassini.graphite_client.repository.SuppliersRowRepository;
import com.rassini.graphite_client.service.xml.context.CreditorXmlContext;
import com.rassini.graphite_client.service.xml.context.XmlContext;
import com.rassini.graphite_client.service.xml.factory.BreakesXmlFactory;
import com.rassini.graphite_client.service.xml.factory.FrenosXmlFactory;
import com.rassini.graphite_client.service.xml.factory.OcXmlFactory;
import com.rassini.graphite_client.service.xml.factory.Pn99XmlFactory;
import com.rassini.graphite_client.service.xml.factory.PnXmlFactory;
import com.rassini.graphite_client.service.xml.helper.XmlGenerationHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LegacyDualXmlGenerationTest {

    private static final Logger log = LoggerFactory.getLogger(LegacyDualXmlGenerationTest.class);

    @TempDir
    Path tempDir;

    private SuppliersRowEntity buildSupplierRow(String bu, String erpIdQad) {
        SuppliersRowEntity s = new SuppliersRowEntity();
        s.setSupplierCode("SUP-123");
        s.setBusinessUnitCode(bu);
        s.setErpIdQad(erpIdQad);
        s.setSupplierName("PROVEEDOR LEGACY TEST SA");
        s.setCountryCode("MEX");
        return s;
    }

    @Test
    void legacyFactories_generanNomenclaturaConSufijosCyM_yContextInfoPorPlanta() {
        CatalogService catalog = mock(CatalogService.class);
        when(catalog.mapCountry(any(), any(), any())).thenReturn("MX");

        UpdateInfo createInfo = UpdateInfo.create();
        UpdateInfo modifyInfo = UpdateInfo.modify();
        assertEquals("Create", createInfo.getActivityCode());
        assertEquals("false", createInfo.getPartialUpdate());
        assertEquals("SAVE", createInfo.resolveAction());
        assertEquals("_C", createInfo.legacyFileSuffix());

        assertEquals("Modify", modifyInfo.getActivityCode());
        assertEquals("true", modifyInfo.getPartialUpdate());
        assertEquals("Modify", modifyInfo.resolveAction());
        assertEquals("_M", modifyInfo.legacyFileSuffix());

        // 1. OC (0111)
        OcXmlFactory ocFactory = new OcXmlFactory(catalog);
        SuppliersRowEntity ocRow = buildSupplierRow("0111", "123");
        XmlContext ocBusCreate = ocFactory.buildBusrelContext(ocRow, "0111", "16", List.of("MX"), createInfo);
        XmlContext ocBusModify = ocFactory.buildBusrelContext(ocRow, "0111", "16", List.of("MX"), modifyInfo);
        CreditorXmlContext ocCredCreate = ocFactory.buildCreditorContext(ocRow, "0111", "16", List.of("MX"), "30", createInfo);
        CreditorXmlContext ocCredModify = ocFactory.buildCreditorContext(ocRow, "0111", "16", List.of("MX"), "30", modifyInfo);
        assertEquals("busrel_123_0111_C.xml", UpdateInfo.appendSuffixBeforeExtension(ocBusCreate.getOutputFileName(), "_C"));
        assertEquals("busrel_123_0111_M.xml", UpdateInfo.appendSuffixBeforeExtension(ocBusModify.getOutputFileName(), "_M"));
        assertEquals("creditor_123_0111_C.xml", UpdateInfo.appendSuffixBeforeExtension(ocCredCreate.getOutputFileName(), "_C"));
        assertEquals("creditor_123_0111_M.xml", UpdateInfo.appendSuffixBeforeExtension(ocCredModify.getOutputFileName(), "_M"));
        assertEquals("SAVE", ocBusCreate.getContextInfo().getTcAction());
        assertEquals("Modify", ocBusModify.getContextInfo().getTcAction());
        assertEquals("false", ocCredModify.getContextInfo().getTlPartialUpdate());

        // 2. PN (09)
        PnXmlFactory pnFactory = new PnXmlFactory(catalog);
        SuppliersRowEntity pnRow = buildSupplierRow("09", "3432");
        XmlContext pnBusCreate = pnFactory.buildBusrelContext(pnRow, "16", createInfo);
        XmlContext pnBusModify = pnFactory.buildBusrelContext(pnRow, "16", modifyInfo);
        CreditorXmlContext pnCredModify = pnFactory.buildCreditorContext(pnRow, "16", modifyInfo);
        assertEquals("RPIEDRAS_busrel_3432_09_C.xml", UpdateInfo.appendSuffixBeforeExtension(pnBusCreate.getOutputFileName(), "_C"));
        assertEquals("RPIEDRAS_busrel_3432_09_M.xml", UpdateInfo.appendSuffixBeforeExtension(pnBusModify.getOutputFileName(), "_M"));
        assertEquals("RPIEDRAS_creditor_3432_09_M.xml", UpdateInfo.appendSuffixBeforeExtension(pnCredModify.getOutputFileName(), "_M"));
        assertNull(pnBusCreate.getContextInfo().getTcAction());
        assertEquals("Create", pnBusCreate.getContextInfo().getTcActivityCode());
        assertEquals("Modify", pnBusModify.getContextInfo().getTcActivityCode());
        assertEquals("false", pnCredModify.getContextInfo().getTlPartialUpdate());

        // 3. PN99 (99)
        Pn99XmlFactory pn99Factory = new Pn99XmlFactory(catalog);
        SuppliersRowEntity pn99Row = buildSupplierRow("99", "123");
        XmlContext pn99BusCreate = pn99Factory.buildBusrelContext(pn99Row, "16", "MX", createInfo);
        CreditorXmlContext pn99CredModify = pn99Factory.buildCreditorContext(pn99Row, "16", "MX", modifyInfo);
        assertEquals("PN99_busrel_123_99_C.xml", UpdateInfo.appendSuffixBeforeExtension(pn99BusCreate.getOutputFileName(), "_C"));
        assertEquals("PN99_creditor_123_99_M.xml", UpdateInfo.appendSuffixBeforeExtension(pn99CredModify.getOutputFileName(), "_M"));
        assertEquals("false", pn99CredModify.getContextInfo().getTlPartialUpdate());

        // 4. FRENOS (1000)
        FrenosXmlFactory frenosFactory = new FrenosXmlFactory(catalog);
        SuppliersRowEntity frenosRow = buildSupplierRow("1000", "123");
        XmlContext frBusCreate = frenosFactory.buildBusrelContext(frenosRow, "1000", "16", List.of("MX"), createInfo);
        CreditorXmlContext frCredModify = frenosFactory.buildCreditorContext(frenosRow, "1000", "16", List.of("MX"), "30", modifyInfo);
        assertEquals("busrel_123_1000_C.xml", UpdateInfo.appendSuffixBeforeExtension(frBusCreate.getOutputFileName(), "_C"));
        assertEquals("creditor_123_1000_M.xml", UpdateInfo.appendSuffixBeforeExtension(frCredModify.getOutputFileName(), "_M"));
        assertEquals("true", frCredModify.getContextInfo().getTlPartialUpdate());

        // 5. BREAKES (1850)
        BreakesXmlFactory breakesFactory = new BreakesXmlFactory(catalog);
        SuppliersRowEntity breakesRow = buildSupplierRow("1850", "123");
        XmlContext brBusModify = breakesFactory.buildBusrelContext(breakesRow, "1850", "16", List.of("MX"), modifyInfo);
        CreditorXmlContext brCredCreate = breakesFactory.buildCreditorContext(breakesRow, "1850", "16", List.of("MX"), "30", createInfo);
        assertEquals("busrel_123_1850_M.xml", UpdateInfo.appendSuffixBeforeExtension(brBusModify.getOutputFileName(), "_M"));
        assertEquals("creditor_123_1850_C.xml", UpdateInfo.appendSuffixBeforeExtension(brCredCreate.getOutputFileName(), "_C"));
        assertEquals("SAVE", brCredCreate.getContextInfo().getTcAction());
    }

    @Test
    void primeraDescargaLegacy_genera4ArchivosCyM_conEspera30sExactamenteUnaVez() throws Exception {
        SuppliersRowRepository repo = mock(SuppliersRowRepository.class);
        List<String> executionOrder = new ArrayList<>();
        List<Long> delays = new ArrayList<>();
        XmlGenerationHelper helper = new XmlGenerationHelper(repo, XmlGenerationHelper.DEFAULT_LEGACY_PHASE_DELAY_MS, ms -> {
            delays.add(ms);
            executionOrder.add("DELAY_" + ms);
        });
        SuppliersRowEntity supplier = buildSupplierRow("09", "3432");

        List<XmlGenerationHelper.LegacyXmlStep> firstTimeSteps = List.of(
                step("BUSREL_CREATE", "RPIEDRAS_busrel_3432_09_C.xml", "BC", executionOrder),
                step("CREDITOR_CREATE", "RPIEDRAS_creditor_3432_09_C.xml", "CC", executionOrder),
                step("BUSREL_MODIFY", "RPIEDRAS_busrel_3432_09_M.xml", "BM", executionOrder),
                step("CREDITOR_MODIFY", "RPIEDRAS_creditor_3432_09_M.xml", "CM", executionOrder)
        );

        helper.executeLegacyDualGeneration(supplier, tempDir.toString(), false, log, firstTimeSteps);

        assertEquals(List.of("BUSREL_CREATE", "CREDITOR_CREATE", "DELAY_30000", "BUSREL_MODIFY", "CREDITOR_MODIFY"), executionOrder);
        assertEquals(List.of(30_000L), delays);
        assertEquals(XmlStatus.GENERATED, supplier.getXmlStatus());
        assertTrue(Files.exists(tempDir.resolve("RPIEDRAS_busrel_3432_09_C.xml")));
        assertTrue(Files.exists(tempDir.resolve("RPIEDRAS_creditor_3432_09_C.xml")));
        assertTrue(Files.exists(tempDir.resolve("RPIEDRAS_busrel_3432_09_M.xml")));
        assertTrue(Files.exists(tempDir.resolve("RPIEDRAS_creditor_3432_09_M.xml")));
        assertFalse(Files.exists(tempDir.resolve("CREATE")));
        assertFalse(Files.exists(tempDir.resolve("MODIFY")));
    }

    @Test
    void legacyPreviamenteProcesado_yReprocesoManual_generaSoloModify_sinC_ySinDelay() throws Exception {
        SuppliersRowRepository repo = mock(SuppliersRowRepository.class);
        List<String> executionOrder = new ArrayList<>();
        List<Long> delays = new ArrayList<>();
        XmlGenerationHelper helper = new XmlGenerationHelper(repo, XmlGenerationHelper.DEFAULT_LEGACY_PHASE_DELAY_MS, ms -> {
            delays.add(ms);
            executionOrder.add("DELAY_" + ms);
        });
        SuppliersRowEntity supplier = buildSupplierRow("09", "3432");

        // Caso A: legacy ya procesado (solo recibe pasos MODIFY, sin _C)
        List<XmlGenerationHelper.LegacyXmlStep> modifyOnlySteps = List.of(
                step("BUSREL_MODIFY", "RPIEDRAS_busrel_3432_09_M.xml", "BM-v1", executionOrder),
                step("CREDITOR_MODIFY", "RPIEDRAS_creditor_3432_09_M.xml", "CM-v1", executionOrder)
        );
        helper.executeLegacyDualGeneration(supplier, tempDir.toString(), false, log, modifyOnlySteps);
        assertEquals(List.of("BUSREL_MODIFY", "CREDITOR_MODIFY"), executionOrder);
        assertTrue(delays.isEmpty(), "Legacy previamente procesado NO debe ejecutar espera de 30s");
        assertTrue(Files.exists(tempDir.resolve("RPIEDRAS_busrel_3432_09_M.xml")));
        assertTrue(Files.exists(tempDir.resolve("RPIEDRAS_creditor_3432_09_M.xml")));
        assertFalse(Files.exists(tempDir.resolve("RPIEDRAS_busrel_3432_09_C.xml")));
        assertFalse(Files.exists(tempDir.resolve("RPIEDRAS_creditor_3432_09_C.xml")));
        assertEquals(XmlStatus.GENERATED, supplier.getXmlStatus());

        // Caso B: reproceso manual (overwriteIfExists=true) de legacy ya procesado -> solo _M y sin delay
        executionOrder.clear();
        List<XmlGenerationHelper.LegacyXmlStep> reprocessSteps = List.of(
                step("BUSREL_MODIFY", "RPIEDRAS_busrel_3432_09_M.xml", "BM-v2", executionOrder),
                step("CREDITOR_MODIFY", "RPIEDRAS_creditor_3432_09_M.xml", "CM-v2", executionOrder)
        );
        helper.executeLegacyDualGeneration(supplier, tempDir.toString(), true, log, reprocessSteps);
        assertEquals(List.of("BUSREL_MODIFY", "CREDITOR_MODIFY"), executionOrder);
        assertTrue(delays.isEmpty(), "Reproceso manual de legacy existente NO debe ejecutar espera de 30s");
        assertEquals("BM-v2", Files.readString(tempDir.resolve("RPIEDRAS_busrel_3432_09_M.xml")));
        assertEquals("CM-v2", Files.readString(tempDir.resolve("RPIEDRAS_creditor_3432_09_M.xml")));
        assertFalse(Files.exists(tempDir.resolve("RPIEDRAS_busrel_3432_09_C.xml")));
        assertEquals(XmlStatus.GENERATED, supplier.getXmlStatus());
    }

    @Test
    void legacyFalloEnCreate_noEjecutaEsperaNiModify_yMarcaError() {
        SuppliersRowRepository repo = mock(SuppliersRowRepository.class);
        List<Long> delays = new ArrayList<>();
        XmlGenerationHelper helper = new XmlGenerationHelper(repo, XmlGenerationHelper.DEFAULT_LEGACY_PHASE_DELAY_MS, delays::add);
        SuppliersRowEntity supplier = buildSupplierRow("1000", "998");
        List<String> executed = new ArrayList<>();

        RuntimeException ex = assertThrows(RuntimeException.class, () ->
                helper.executeLegacyDualGeneration(supplier, tempDir.toString(), false, log, List.of(
                        step("BUSREL_CREATE", "busrel_998_1000_C.xml", "OK", executed),
                        new XmlGenerationHelper.LegacyXmlStep("CREDITOR_CREATE", "creditor_998_1000_C.xml", () -> {
                            throw new IllegalStateException("Fallo simulado en CREDITOR_CREATE");
                        }),
                        step("BUSREL_MODIFY", "busrel_998_1000_M.xml", "NO-DEBE-CORRER", executed),
                        step("CREDITOR_MODIFY", "creditor_998_1000_M.xml", "NO-DEBE-CORRER", executed)
                ))
        );
        assertTrue(ex.getMessage().contains("CREDITOR_CREATE"));
        assertTrue(delays.isEmpty());
        assertEquals(List.of("BUSREL_CREATE"), executed);
        assertEquals(XmlStatus.ERROR, supplier.getXmlStatus());
    }

    @Test
    void legacyInterrupcionDuranteEspera_restauraInterrupted_noEjecutaModify_yMarcaError() {
        SuppliersRowRepository repo = mock(SuppliersRowRepository.class);
        XmlGenerationHelper helper = new XmlGenerationHelper(repo, XmlGenerationHelper.DEFAULT_LEGACY_PHASE_DELAY_MS, ms -> {
            throw new InterruptedException("Interrupcion simulada");
        });
        SuppliersRowEntity supplier = buildSupplierRow("1000", "997");
        List<String> executed = new ArrayList<>();

        try {
            RuntimeException ex = assertThrows(RuntimeException.class, () ->
                    helper.executeLegacyDualGeneration(supplier, tempDir.toString(), false, log, List.of(
                            step("BUSREL_CREATE", "busrel_997_1000_C.xml", "OK", executed),
                            step("CREDITOR_CREATE", "creditor_997_1000_C.xml", "OK", executed),
                            step("BUSREL_MODIFY", "busrel_997_1000_M.xml", "NO-DEBE-CORRER", executed),
                            step("CREDITOR_MODIFY", "creditor_997_1000_M.xml", "NO-DEBE-CORRER", executed)
                    ))
            );
            assertTrue(ex.getMessage().contains("interrumpida"));
            assertTrue(Thread.currentThread().isInterrupted());
            assertEquals(List.of("BUSREL_CREATE", "CREDITOR_CREATE"), executed);
            assertEquals(XmlStatus.ERROR, supplier.getXmlStatus());
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void legacyFalloEnModifyTrasCreateInicial_marcaError_yReintentoCompletaSinSobrescribirCreate() throws Exception {
        SuppliersRowRepository repo = mock(SuppliersRowRepository.class);
        XmlGenerationHelper helper = new XmlGenerationHelper(repo, XmlGenerationHelper.DEFAULT_LEGACY_PHASE_DELAY_MS, ms -> {});
        SuppliersRowEntity supplier = buildSupplierRow("1000", "999");
        List<String> executed = new ArrayList<>();

        // 1. Primera ejecucion: CREATE OK, pero falla BUSREL_MODIFY -> queda en XmlStatus.ERROR (no se considera ya procesado)
        RuntimeException ex = assertThrows(RuntimeException.class, () ->
                helper.executeLegacyDualGeneration(supplier, tempDir.toString(), false, log, List.of(
                        step("BUSREL_CREATE", "busrel_999_1000_C.xml", "ORIG-BC", executed),
                        step("CREDITOR_CREATE", "creditor_999_1000_C.xml", "ORIG-CC", executed),
                        new XmlGenerationHelper.LegacyXmlStep("BUSREL_MODIFY", "busrel_999_1000_M.xml", () -> {
                            throw new IllegalStateException("Fallo simulado en BUSREL_MODIFY");
                        }),
                        step("CREDITOR_MODIFY", "creditor_999_1000_M.xml", "ORIG-CM", executed)
                ))
        );
        assertTrue(ex.getMessage().contains("BUSREL_MODIFY"));
        assertEquals(XmlStatus.ERROR, supplier.getXmlStatus());
        assertTrue(Files.exists(tempDir.resolve("busrel_999_1000_C.xml")));
        assertTrue(Files.exists(tempDir.resolve("creditor_999_1000_C.xml")));

        // 2. Reintento con overwriteIfExists=false: conserva _C existentes, genera _M faltante y cierra en GENERATED
        executed.clear();
        helper.executeLegacyDualGeneration(supplier, tempDir.toString(), false, log, List.of(
                step("BUSREL_CREATE", "busrel_999_1000_C.xml", "NEW-BC", executed),
                step("CREDITOR_CREATE", "creditor_999_1000_C.xml", "NEW-CC", executed),
                step("BUSREL_MODIFY", "busrel_999_1000_M.xml", "RETRY-BM", executed),
                step("CREDITOR_MODIFY", "creditor_999_1000_M.xml", "RETRY-CM", executed)
        ));
        assertEquals(List.of("BUSREL_MODIFY"), executed);
        assertEquals("ORIG-BC", Files.readString(tempDir.resolve("busrel_999_1000_C.xml")));
        assertEquals("RETRY-BM", Files.readString(tempDir.resolve("busrel_999_1000_M.xml")));
        assertEquals(XmlStatus.GENERATED, supplier.getXmlStatus());
    }

    @Test
    void noLegacy_noEjecutaEsperaYConservaNomenclaturaSinSufijos() throws Exception {
        GraphiteSupplierDto nonLegacy = new GraphiteSupplierDto();
        nonLegacy.setSupplierIsLegacy("N");
        assertFalse(nonLegacy.isLegacy());

        SuppliersRowRepository repo = mock(SuppliersRowRepository.class);
        List<Long> delays = new ArrayList<>();
        XmlGenerationHelper helper = new XmlGenerationHelper(repo, XmlGenerationHelper.DEFAULT_LEGACY_PHASE_DELAY_MS, delays::add);
        SuppliersRowEntity supplier = buildSupplierRow("1000", "111");

        helper.generateIfFileNotExists(supplier, tempDir.toString(), "busrel_111_1000.xml", log, () -> {
            try {
                Files.writeString(tempDir.resolve("busrel_111_1000.xml"), "NON-LEGACY");
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        assertTrue(delays.isEmpty());
        assertTrue(Files.exists(tempDir.resolve("busrel_111_1000.xml")));
    }

    private XmlGenerationHelper.LegacyXmlStep step(String mode, String fileName, String content, List<String> order) {
        return new XmlGenerationHelper.LegacyXmlStep(mode, fileName, () -> {
            order.add(mode);
            try {
                Files.writeString(tempDir.resolve(fileName), content);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
    }
}
