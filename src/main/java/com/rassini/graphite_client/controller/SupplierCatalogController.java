package com.rassini.graphite_client.controller;

import com.rassini.graphite_client.dto.SupplierCatalogItemDto;
import com.rassini.graphite_client.entity.SuppliersRowEntity;
import com.rassini.graphite_client.repository.SuppliersRowRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * API REST de solo lectura sobre la tabla maestra suppliers (sincronizada desde Graphite).
 * No ejecuta llamadas a Graphite ni operaciones de escritura.
 */
@RestController
@RequestMapping("/api/v1/suppliers")
@RequiredArgsConstructor
public class SupplierCatalogController {

    private final SuppliersRowRepository suppliersRowRepository;

    @GetMapping
    public ResponseEntity<Map<String, Object>> searchSuppliers(
            @RequestParam(required = false) String supplierCode,
            @RequestParam(required = false) String supplierName,
            @RequestParam(required = false) String rfc,
            @RequestParam(required = false) String businessUnitCode,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        if (page < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El parámetro 'page' debe ser >= 0");
        }
        int safeSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(page, safeSize, Sort.by("supplierName").ascending().and(Sort.by("id").ascending()));

        Page<SuppliersRowEntity> result = suppliersRowRepository.searchCatalog(
                normalize(supplierCode),
                normalize(supplierName),
                normalize(rfc),
                normalize(businessUnitCode),
                normalize(q),
                pageable);

        List<SupplierCatalogItemDto> content = result.getContent().stream()
                .map(SupplierCatalogItemDto::fromEntity)
                .toList();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("content", content);
        body.put("page", result.getNumber());
        body.put("size", result.getSize());
        body.put("totalElements", result.getTotalElements());
        body.put("totalPages", result.getTotalPages());
        return ResponseEntity.ok(body);
    }

    @GetMapping("/{id}")
    public ResponseEntity<SupplierCatalogItemDto> getSupplierById(@PathVariable Long id) {
        SuppliersRowEntity entity = suppliersRowRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Proveedor no encontrado: " + id));
        return ResponseEntity.ok(SupplierCatalogItemDto.fromEntity(entity));
    }

    private String normalize(String val) {
        if (val == null || val.isBlank()) {
            return null;
        }
        return val.trim().toLowerCase();
    }
}
