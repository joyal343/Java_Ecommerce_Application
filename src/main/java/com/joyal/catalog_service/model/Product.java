package com.joyal.catalog_service.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.Data;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Data
@Entity
public class Product {

    @Id
    private UUID id;

    private String name;

    private String description;

    private String category;

    private String brand;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal price;

    private boolean isActive;

    private OffsetDateTime createdAt;

    private OffsetDateTime updatedAt;
}
