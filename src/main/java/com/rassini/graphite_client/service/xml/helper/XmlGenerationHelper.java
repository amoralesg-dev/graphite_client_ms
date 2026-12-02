package com.rassini.graphite_client.service.xml.helper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.slf4j.Logger;
import org.springframework.stereotype.Service;

import com.rassini.graphite_client.entity.SuppliersRowEntity;
import com.rassini.graphite_client.entity.XmlStatus;
import com.rassini.graphite_client.repository.SuppliersRowRepository;

@Service
public class XmlGenerationHelper {

    public static final long DEFAULT_LEGACY_PHASE_DELAY_MS = 30_000L;

    @FunctionalInterface
    public interface DelayStrategy {
        void sleep(long millis) throws InterruptedException;
    }

    private final SuppliersRowRepository repository;
    private final long legacyPhaseDelayMs;
    private final DelayStrategy delayStrategy;

    @org.springframework.beans.factory.annotation.Autowired
    public XmlGenerationHelper(SuppliersRowRepository repository) {
        this(repository, DEFAULT_LEGACY_PHASE_DELAY_MS, Thread::sleep);
    }

    public XmlGenerationHelper(SuppliersRowRepository repository, long legacyPhaseDelayMs, DelayStrategy delayStrategy) {
        this.repository = repository;
        this.legacyPhaseDelayMs = legacyPhaseDelayMs;
        this.delayStrategy = delayStrategy != null ? delayStrategy : Thread::sleep;
    }

    /**
     * Genera el XML SIEMPRE (sin idempotencia).
     * Útil para pruebas o flujos donde no importa regenerar.
     */
    public void generate(
            SuppliersRowEntity supplier,
            Logger log,
            Runnable xmlGenerationLogic
    ) {
        try {
            xmlGenerationLogic.run();

            supplier.setXmlStatus(XmlStatus.GENERATED);
            repository.save(supplier);

            log.info(
                "XML generado correctamente. Supplier={}, ERP={}, ERP QAD={}",
                supplier.getSupplierCode(),
                supplier.getBusinessUnitCode(),
                supplier.getErpIdQad()
            );

        } catch (Exception ex) {

            supplier.setXmlStatus(XmlStatus.ERROR);
            repository.save(supplier);
            
            log.error(
                "Error generando XML. Supplier={}, ERP={}, ERP QAD={}",
                supplier.getSupplierCode(),
                supplier.getBusinessUnitCode(),
                supplier.getErpIdQad(),
                ex
            );

            throw ex;
        }
    }

    /**
     * Idempotente por existencia de archivo:
     * - Si el archivo ya existe y overwriteIfExists=false, NO se vuelve a generar (GENERATED_PREV).
     * - Si el archivo ya existe y overwriteIfExists=true (reproceso manual), se regenera y reemplaza de forma segura.
     * - Si no existe, se genera y se marca GENERATED.
     */
    public void generateIfFileNotExists(
            SuppliersRowEntity supplier,
            String outputDir,
            String outputFileName,
            Logger log,
            Runnable xmlGenerationLogic
    ) {
        generateIfFileNotExists(supplier, outputDir, outputFileName, false, log, xmlGenerationLogic);
    }

    public void generateIfFileNotExists(
            SuppliersRowEntity supplier,
            String outputDir,
            String outputFileName,
            boolean overwriteIfExists,
            Logger log,
            Runnable xmlGenerationLogic
    ) {
        try {
            Path targetDir = Paths.get(outputDir);
            Path filePath = targetDir.resolve(outputFileName);

            boolean fileExists = Files.exists(filePath);
            Path existingLegacyPath = null;

            if (!fileExists) {
                // Compatibilidad histórica: verificar si existe el nombre legacy duplicado equivalente
                String legacyDuplicateFileName = deriveLegacyDuplicateFileName(outputFileName, supplier.getBusinessUnitCode());
                if (legacyDuplicateFileName != null) {
                    Path legacyFilePath = targetDir.resolve(legacyDuplicateFileName);
                    if (Files.exists(legacyFilePath)) {
                        existingLegacyPath = legacyFilePath;
                    }
                }
            }

            boolean alreadyExists = fileExists || (existingLegacyPath != null);

            if (alreadyExists && !overwriteIfExists) {
                Path existing = fileExists ? filePath : existingLegacyPath;
                log.info(
                    "[XML-SKIP] mode=AUTOMATIC file={} Supplier={}, ERP={}, ERP QAD={}. Se respeta idempotencia y se omite generación.",
                    existing.toAbsolutePath(),
                    supplier.getSupplierCode(),
                    supplier.getBusinessUnitCode(),
                    supplier.getErpIdQad()
                );
                supplier.setXmlStatus(XmlStatus.GENERATED_PREV);
                repository.save(supplier);
                return;
            }

            if (alreadyExists && overwriteIfExists) {
                Path existingTarget = fileExists ? filePath : existingLegacyPath;
                log.info(
                    "[XML-OVERWRITE] mode=MANUAL_REPROCESS file={} Supplier={}, ERP={}, ERP QAD={}. Iniciando reemplazo seguro.",
                    existingTarget.toAbsolutePath(),
                    supplier.getSupplierCode(),
                    supplier.getBusinessUnitCode(),
                    supplier.getErpIdQad()
                );

                Path tempBackupPath = null;
                try {
                    Files.createDirectories(targetDir);
                    tempBackupPath = targetDir.resolve(outputFileName + ".tmp_bak_" + java.util.UUID.randomUUID());
                    java.nio.file.Files.move(existingTarget, tempBackupPath, java.nio.file.StandardCopyOption.REPLACE_EXISTING);

                    // Ejecutar la generación del nuevo XML en el destino normal
                    xmlGenerationLogic.run();

                    // Si la generación terminó con éxito, eliminar el respaldo temporal
                    try {
                        Files.deleteIfExists(tempBackupPath);
                    } catch (Exception exDel) {
                        log.warn("[XML-OVERWRITE] No se pudo eliminar el backup temporal {}", tempBackupPath, exDel);
                    }

                    supplier.setXmlStatus(XmlStatus.GENERATED);
                    repository.save(supplier);

                    log.info(
                        "[XML-OVERWRITE-SUCCESS] mode=MANUAL_REPROCESS file={} Supplier={}, ERP={}, ERP QAD={}. Reemplazo completado exitosamente.",
                        filePath.toAbsolutePath(),
                        supplier.getSupplierCode(),
                        supplier.getBusinessUnitCode(),
                        supplier.getErpIdQad()
                    );
                    return;

                } catch (Exception ex) {
                    // Falló la generación: restaurar archivo anterior intacto
                    log.error(
                        "[XML-OVERWRITE-FAILED] mode=MANUAL_REPROCESS file={} Supplier={}, ERP={}, ERP QAD={} previousFilePreserved=true: {}",
                        filePath.toAbsolutePath(),
                        supplier.getSupplierCode(),
                        supplier.getBusinessUnitCode(),
                        supplier.getErpIdQad(),
                        ex.getMessage(),
                        ex
                    );

                    if (tempBackupPath != null && Files.exists(tempBackupPath)) {
                        try {
                            try {
                                java.nio.file.Files.move(tempBackupPath, existingTarget, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
                            } catch (java.io.IOException atomicEx) {
                                java.nio.file.Files.move(tempBackupPath, existingTarget, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                            }
                        } catch (Exception restoreEx) {
                            log.error("[XML-OVERWRITE-RESTORE-ERROR] Error restaurando archivo original desde {}", tempBackupPath, restoreEx);
                        }
                    }

                    supplier.setXmlStatus(XmlStatus.ERROR);
                    repository.save(supplier);
                    throw ex;
                }
            }

            // Caso normal: archivo no existe aún
            xmlGenerationLogic.run();

            supplier.setXmlStatus(XmlStatus.GENERATED);
            repository.save(supplier);

            log.info(
                "XML generado correctamente. file={} Supplier={}, ERP={}, ERP QAD={}",
                filePath.toAbsolutePath(),
                supplier.getSupplierCode(),
                supplier.getBusinessUnitCode(),
                supplier.getErpIdQad()
            );

        } catch (Exception ex) {
            supplier.setXmlStatus(XmlStatus.ERROR);
            repository.save(supplier);

            log.error(
                "Error generando XML. Supplier={}, ERP={}, ERP QAD={}",
                supplier.getSupplierCode(),
                supplier.getBusinessUnitCode(),
                supplier.getErpIdQad(),
                ex
            );

            if (ex instanceof RuntimeException re) {
                throw re;
            }
            throw new RuntimeException("Error generando XML: " + ex.getMessage(), ex);
        }
    }

    public record LegacyXmlStep(String modeLabel, String outputFileName, Runnable xmlGenerationLogic) {}

    /**
     * Ejecuta la generación dual (CREATE + MODIFY) para un proveedor legacy como una sola operación lógica:
     * 1) Fase CREATE (Busrel CREATE, Creditor CREATE)
     * 2) Espera única de 30 segundos (30,000 ms) antes de iniciar MODIFY (ventana de separación para ingesta externa)
     * 3) Fase MODIFY (Busrel MODIFY, Creditor MODIFY)
     * - Si falla cualquier CREATE, no espera ni ejecuta MODIFY y marca ERROR.
     * - Si se interrumpe la espera, restaura Thread.currentThread().interrupt(), no ejecuta MODIFY y marca ERROR.
     */
    public void executeLegacyDualGeneration(
            SuppliersRowEntity supplier,
            String outputDir,
            boolean overwriteIfExists,
            Logger log,
            java.util.List<LegacyXmlStep> steps
    ) {
        Path targetDir = Paths.get(outputDir);
        int[] counters = new int[2]; // [0]=generatedCount, [1]=skippedCount
        java.util.List<String> failures = new java.util.ArrayList<>();
        Throwable[] firstError = new Throwable[1];

        java.util.List<LegacyXmlStep> createSteps = new java.util.ArrayList<>();
        java.util.List<LegacyXmlStep> modifySteps = new java.util.ArrayList<>();
        for (LegacyXmlStep step : steps) {
            if (step.modeLabel() != null && step.modeLabel().endsWith("_CREATE")) {
                createSteps.add(step);
            } else {
                modifySteps.add(step);
            }
        }

        // 1. Fase CREATE
        for (LegacyXmlStep step : createSteps) {
            executeSingleLegacyStep(supplier, targetDir, overwriteIfExists, log, step, counters, failures, firstError);
        }

        if (!failures.isEmpty()) {
            supplier.setXmlStatus(XmlStatus.ERROR);
            repository.save(supplier);
            log.error(
                "[XML-LEGACY-ABORT] Fase CREATE falló para Supplier={}, ERP={}. Se omite espera de {} ms y fase MODIFY.",
                supplier.getSupplierCode(),
                supplier.getBusinessUnitCode(),
                legacyPhaseDelayMs
            );
            throw new RuntimeException("Error en generación dual legacy [" + String.join("; ", failures) + "]", firstError[0]);
        }

        // 2. Espera única entre CREATE y MODIFY (30,000 ms en producción),
        // exclusivamente cuando se acaba de completar una fase CREATE antes de MODIFY.
        if (!createSteps.isEmpty() && !modifySteps.isEmpty() && legacyPhaseDelayMs > 0) {
            log.info(
                "[XML-LEGACY-CREATE-DONE] Fase CREATE completada para Supplier={}, ERP={}. Iniciando espera de {} ms antes de fase MODIFY.",
                supplier.getSupplierCode(),
                supplier.getBusinessUnitCode(),
                legacyPhaseDelayMs
            );
            try {
                delayStrategy.sleep(legacyPhaseDelayMs);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                supplier.setXmlStatus(XmlStatus.ERROR);
                repository.save(supplier);
                log.error(
                    "[XML-LEGACY-INTERRUPTED] Generación legacy interrumpida durante la espera de {} ms entre CREATE y MODIFY. Supplier={}, ERP={}, ERP QAD={}. Se omite fase MODIFY.",
                    legacyPhaseDelayMs,
                    supplier.getSupplierCode(),
                    supplier.getBusinessUnitCode(),
                    supplier.getErpIdQad(),
                    ie
                );
                throw new RuntimeException("Generación legacy interrumpida durante la espera entre CREATE y MODIFY", ie);
            }
        }

        // 3. Fase MODIFY
        for (LegacyXmlStep step : modifySteps) {
            executeSingleLegacyStep(supplier, targetDir, overwriteIfExists, log, step, counters, failures, firstError);
        }

        if (!failures.isEmpty()) {
            supplier.setXmlStatus(XmlStatus.ERROR);
            repository.save(supplier);
            throw new RuntimeException("Error en generación dual legacy [" + String.join("; ", failures) + "]", firstError[0]);
        }

        if (counters[0] > 0) {
            supplier.setXmlStatus(XmlStatus.GENERATED);
        } else if (counters[1] > 0) {
            supplier.setXmlStatus(XmlStatus.GENERATED_PREV);
        }
        repository.save(supplier);
    }

    private void executeSingleLegacyStep(
            SuppliersRowEntity supplier,
            Path targetDir,
            boolean overwriteIfExists,
            Logger log,
            LegacyXmlStep step,
            int[] counters,
            java.util.List<String> failures,
            Throwable[] firstError
    ) {
        Path filePath = targetDir.resolve(step.outputFileName());
        try {
            boolean exists = Files.exists(filePath);
            if (exists && !overwriteIfExists) {
                counters[1]++;
                log.info(
                    "[XML-LEGACY-SKIP] mode={} file={} Supplier={}, ERP={}, ERP QAD={}. Se respeta idempotencia.",
                    step.modeLabel(),
                    filePath.toAbsolutePath(),
                    supplier.getSupplierCode(),
                    supplier.getBusinessUnitCode(),
                    supplier.getErpIdQad()
                );
                return;
            }

            if (exists) {
                log.info(
                    "[XML-LEGACY-OVERWRITE] mode={} file={} Supplier={}, ERP={}, ERP QAD={}. Reemplazo seguro.",
                    step.modeLabel(),
                    filePath.toAbsolutePath(),
                    supplier.getSupplierCode(),
                    supplier.getBusinessUnitCode(),
                    supplier.getErpIdQad()
                );
                Files.createDirectories(targetDir);
                Path tempBackupPath = targetDir.resolve(step.outputFileName() + ".tmp_bak_" + java.util.UUID.randomUUID());
                Files.move(filePath, tempBackupPath, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                try {
                    step.xmlGenerationLogic().run();
                    Files.deleteIfExists(tempBackupPath);
                    counters[0]++;
                } catch (Exception genEx) {
                    if (Files.exists(tempBackupPath)) {
                        try {
                            Files.move(tempBackupPath, filePath, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        } catch (Exception restoreEx) {
                            log.error("[XML-LEGACY-RESTORE-ERROR] mode={} file={}", step.modeLabel(), filePath.toAbsolutePath(), restoreEx);
                        }
                    }
                    throw genEx;
                }
            } else {
                Files.createDirectories(targetDir);
                step.xmlGenerationLogic().run();
                counters[0]++;
                log.info(
                    "[XML-LEGACY-OK] mode={} file={} Supplier={}, ERP={}, ERP QAD={}.",
                    step.modeLabel(),
                    filePath.toAbsolutePath(),
                    supplier.getSupplierCode(),
                    supplier.getBusinessUnitCode(),
                    supplier.getErpIdQad()
                );
            }
        } catch (Exception ex) {
            if (firstError[0] == null) {
                firstError[0] = ex;
            }
            String failureDetail = step.modeLabel() + " (" + step.outputFileName() + "): " + ex.getMessage();
            failures.add(failureDetail);
            log.error(
                "[XML-LEGACY-ERROR] mode={} file={} Supplier={}, ERP={}, ERP QAD={}. Error generando XML legacy.",
                step.modeLabel(),
                filePath.toAbsolutePath(),
                supplier.getSupplierCode(),
                supplier.getBusinessUnitCode(),
                supplier.getErpIdQad(),
                ex
            );
        }
    }

    private String deriveLegacyDuplicateFileName(String fileName, String bu) {
        if (fileName == null || bu == null || bu.isBlank()) return null;
        String suffix = "_" + bu + ".xml";
        if (fileName.endsWith(suffix)) {
            String base = fileName.substring(0, fileName.length() - 4); // quita .xml
            return base + "_" + bu + ".xml";
        }
        return null;
    }
}