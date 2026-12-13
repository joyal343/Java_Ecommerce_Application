package com.joyal.catalog_service.dao;

import com.joyal.catalog_service.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface ProductDao extends JpaRepository<Product, UUID> {
    @Query(value = """
        SELECT * FROM product p
        WHERE (:category IS NULL OR LOWER(p.category) = LOWER(:category))
        AND (:brand IS NULL OR LOWER(p.brand) = LOWER(:brand))
        AND (:minprice IS NULL OR p.price >= :minprice)
        AND (:maxprice IS NULL OR p.price <= :maxprice)
        """,
            nativeQuery = true)
    List<Product> filterProducts(
            @Param("category") String category,
            @Param("brand") String brand,
            @Param("minprice") BigDecimal minprice,
            @Param("maxprice") BigDecimal maxprice
    );

    @Query("SELECT p.price FROM Product p WHERE p.id = :id")
    BigDecimal findPriceById(@Param("id") UUID id);
}
