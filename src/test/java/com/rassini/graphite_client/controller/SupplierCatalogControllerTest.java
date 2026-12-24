package com.rassini.graphite_client.controller;

import com.rassini.graphite_client.config.InternalApiSecurityFilter;
import com.rassini.graphite_client.entity.SuppliersRowEntity;
import com.rassini.graphite_client.repository.SuppliersRowRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.internal-api.key=TEST_S2S_KEY_2026",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class SupplierCatalogControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SuppliersRowRepository suppliersRowRepository;

    private SuppliersRowEntity savedSupplier;

    @BeforeEach
    void setUp() {
        SuppliersRowEntity s = new SuppliersRowEntity();
        s.setErpIdQad("QAD-1001");
        s.setBusinessUnitCode("PN");
        s.setSupplierCode("SUP-1001");
        s.setSupplierName("ACERO INDUSTRIAL DEL NORTE SA DE CV");
        s.setRfc("AIN990101ABC");
        s.setContactName("Juan Perez");
        s.setContactEmail("ventas@acero.mx");
        s.setSupplierCurrency("MXN");
        s.setAccountNumber("012345678901234567");
        s.setBeneficiaryBankName("BANCO SECRETO");
        savedSupplier = suppliersRowRepository.save(s);
    }

    @Test
    void rechazaSinApiKeyCon401() throws Exception {
        mockMvc.perform(get("/api/v1/suppliers"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void buscaProveedoresConPaginacionYExcluyeDatosBancarios() throws Exception {
        mockMvc.perform(get("/api/v1/suppliers")
                        .header(InternalApiSecurityFilter.API_KEY_HEADER, "TEST_S2S_KEY_2026")
                        .header(InternalApiSecurityFilter.CORRELATION_HEADER, "corr-test-001")
                        .param("q", "ACERO")
                        .param("businessUnitCode", "PN")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(header().string(InternalApiSecurityFilter.CORRELATION_HEADER, "corr-test-001"))
                .andExpect(jsonPath("$.totalElements", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.content[0].supplierCode").value("SUP-1001"))
                .andExpect(jsonPath("$.content[0].erpIdQad").value("QAD-1001"))
                .andExpect(jsonPath("$.content[0].businessUnitCode").value("PN"))
                .andExpect(jsonPath("$.content[0].rfc").value("AIN990101ABC"))
                .andExpect(jsonPath("$.content[0].accountNumber").doesNotExist())
                .andExpect(jsonPath("$.content[0].beneficiaryBankName").doesNotExist())
                .andExpect(jsonPath("$.content[0].fullJson").doesNotExist());
    }

    @Test
    void consultaIndividualPorIdY404SiNoExiste() throws Exception {
        mockMvc.perform(get("/api/v1/suppliers/" + savedSupplier.getId())
                        .header(InternalApiSecurityFilter.API_KEY_HEADER, "TEST_S2S_KEY_2026"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(savedSupplier.getId()))
                .andExpect(jsonPath("$.supplierCode").value("SUP-1001"));

        mockMvc.perform(get("/api/v1/suppliers/9999999")
                        .header(InternalApiSecurityFilter.API_KEY_HEADER, "TEST_S2S_KEY_2026"))
                .andExpect(status().isNotFound());
    }
}
