package com.rassini.graphite_client.dto;

import com.rassini.graphite_client.entity.SuppliersRowEntity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Proyección de solo lectura del catálogo maestro de proveedores (tabla suppliers).
 * Excluye explícitamente datos bancarios (account_number, beneficiary_bank_name, etc.) y full_json.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupplierCatalogItemDto {

    private Long id;
    private String supplierCode;
    private String erpIdQad;
    private String businessUnitCode;
    private String supplierName;
    private String rfc;
    private String contactName;
    private String contactEmail;
    private String supplierCurrency;
    private String purchaseTypeCode;
    private String supplierTypeCode;

    public static SupplierCatalogItemDto fromEntity(SuppliersRowEntity e) {
        if (e == null) {
            return null;
        }
        return SupplierCatalogItemDto.builder()
                .id(e.getId())
                .supplierCode(e.getSupplierCode())
                .erpIdQad(e.getErpIdQad())
                .businessUnitCode(e.getBusinessUnitCode())
                .supplierName(e.getSupplierName())
                .rfc(e.getRfc())
                .contactName(e.getContactName())
                .contactEmail(e.getContactEmail())
                .supplierCurrency(e.getSupplierCurrency())
                .purchaseTypeCode(e.getPurchaseTypeCode())
                .supplierTypeCode(e.getSupplierTypeCode())
                .build();
    }
}
