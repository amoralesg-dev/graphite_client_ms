package com.rassini.graphite_client.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.rassini.graphite_client.entity.SuppliersRowEntity;

// Para suppliers
@Repository
public interface SuppliersRowRepository
        extends JpaRepository<SuppliersRowEntity, Long> {


        
        
        @Query("SELECT s " +
           "FROM SuppliersRowEntity s " +
           "WHERE s.id IN (" +
           "   SELECT MIN(sr.id) " +
           "   FROM SuppliersRowEntity sr " +
           "   WHERE sr.supplierCodeDisIntegrity = :supplierCode " +
           "   GROUP BY sr.accountNumber" +
           ")")
        List<SuppliersRowEntity> findDistinctAccountsBySupplierCode(@Param("supplierCode") String supplierCode);

        @Query("SELECT s " +
           "FROM SuppliersRowEntity s " +
           "WHERE s.id IN (" +
           "   SELECT MIN(CASE WHEN sr.xmlStatus != com.rassini.graphite_client.entity.XmlStatus.ERROR THEN sr.id ELSE 2147483647L END) " +
           "   FROM SuppliersRowEntity sr " +
           "   WHERE sr.supplierCode = :supplierCode " +
           "   GROUP BY sr.accountNumber" +
           ")")
        List<SuppliersRowEntity> findDistinctAccountsBySupplierCodeExact(@Param("supplierCode") String supplierCode);

        List<SuppliersRowEntity> findBySupplierCodeOrderByBusinessUnitCodeAsc(String supplierCode);

        @Query("SELECT s " +
           "FROM SuppliersRowEntity s " +
           "WHERE s.id IN (" +
           "   SELECT MIN(CASE WHEN sr.xmlStatus != com.rassini.graphite_client.entity.XmlStatus.ERROR THEN sr.id ELSE 2147483647L END) " +
           "   FROM SuppliersRowEntity sr " +
           "   WHERE sr.erpIdQad = :erpIdQad " +
           "   GROUP BY sr.accountNumber" +
           ")")
        List<SuppliersRowEntity> findDistinctAccountsByErpIdQad(@Param("erpIdQad") String erpIdQad);


        Optional<SuppliersRowEntity> findBySupplierCodeAndBusinessUnitCode(
                String supplierCode,
                String businessUnitCode
        );

        Optional<SuppliersRowEntity> findFirstBySupplierCodeAndBusinessUnitCodeOrderByIdAsc(
                String supplierCode,
                String businessUnitCode
        );

        boolean existsBySupplierCodeAndBusinessUnitCodeAndXmlStatusIn(
                String supplierCode,
                String businessUnitCode,
                java.util.Collection<com.rassini.graphite_client.entity.XmlStatus> statuses
        );

        List<SuppliersRowEntity> findAllBySupplierCodeAndBusinessUnitCode(
                String supplierCode,
                String businessUnitCode
        );

        List<SuppliersRowEntity> findAllByErpIdQadAndBusinessUnitCode(
                String erpIdQad,
                String businessUnitCode
        );

        Optional<SuppliersRowEntity> findBySupplierCodeAndBusinessUnitCodeAndAccountNumber(
               String supplierCode,
               String businessUnitCode,
               String accountNumber
         );

        Optional<SuppliersRowEntity> findByErpIdQadAndBusinessUnitCodeAndAccountNumber(
               String erpIdQad,
               String businessUnitCode,
               String accountNumber
        );



        int countByErpIdQadAndAccountNumber(String erpIdQad, String accountNumber);

        int countBySupplierCodeAndAccountNumber(String supplierCode, String accountNumber);


       int countByErpIdQad(String erpIdQad);

       List<SuppliersRowEntity> findAllByOrderBySupplierCodeAscIdAsc();

       List<SuppliersRowEntity> findAllByOrderByErpIdQadAscIdAsc();

       @Query("""
       SELECT s
       FROM SuppliersRowEntity s
       WHERE s.supplierCodeDisIntegrity IS NOT NULL
         AND TRIM(s.supplierCodeDisIntegrity) <> ''
       ORDER BY s.erpIdQad,
                s.supplierCodeDisIntegrity,
                s.id
       """)
      List<SuppliersRowEntity> findAllForIntegrityMigration();


      Optional<SuppliersRowEntity> findFirstBySupplierCodeAndAccountNumber(
               String supplierCode,
               String accountNumber);

      Optional<SuppliersRowEntity> findFirstByErpIdQadAndAccountNumber(
               String erpIdQad,
               String accountNumber);

      @Query("""
         select count(distinct s.accountNumber)
         from SuppliersRowEntity s
         where s.supplierCode = :supplierCode
      """)
      long countDistinctAccountsBySupplierCode(
            @Param("supplierCode") String supplierCode);

      @Query("""
         select count(distinct s.accountNumber)
         from SuppliersRowEntity s
         where s.erpIdQad = :erpIdQad
      """)
      long countDistinctAccountsByErpIdQad(
            @Param("erpIdQad") String erpIdQad);

      List<SuppliersRowEntity> findByErpIdQadIn(List<String> erpIds);

      @Query("""
         SELECT s
         FROM SuppliersRowEntity s
         WHERE (:supplierCode IS NULL OR LOWER(COALESCE(s.supplierCode, '')) LIKE CONCAT('%', :supplierCode, '%')
                OR LOWER(COALESCE(s.erpIdQad, '')) LIKE CONCAT('%', :supplierCode, '%'))
           AND (:supplierName IS NULL OR LOWER(COALESCE(s.supplierName, '')) LIKE CONCAT('%', :supplierName, '%'))
           AND (:rfc IS NULL OR LOWER(COALESCE(s.rfc, '')) LIKE CONCAT('%', :rfc, '%'))
           AND (:businessUnitCode IS NULL OR LOWER(COALESCE(s.businessUnitCode, '')) = :businessUnitCode)
           AND (:q IS NULL OR LOWER(COALESCE(s.supplierCode, '')) LIKE CONCAT('%', :q, '%')
                OR LOWER(COALESCE(s.erpIdQad, '')) LIKE CONCAT('%', :q, '%')
                OR LOWER(COALESCE(s.supplierName, '')) LIKE CONCAT('%', :q, '%')
                OR LOWER(COALESCE(s.rfc, '')) LIKE CONCAT('%', :q, '%'))
      """)
      org.springframework.data.domain.Page<SuppliersRowEntity> searchCatalog(
            @Param("supplierCode") String supplierCode,
            @Param("supplierName") String supplierName,
            @Param("rfc") String rfc,
            @Param("businessUnitCode") String businessUnitCode,
            @Param("q") String q,
            org.springframework.data.domain.Pageable pageable);

}
