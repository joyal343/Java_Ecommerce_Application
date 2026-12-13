package com.joyal.catalog_service.model;

import java.math.BigDecimal;
import java.util.UUID;

public record CartLine(UUID itemId, long quantity, BigDecimal price) {
    public BigDecimal lineTotal() {
        return price.multiply(BigDecimal.valueOf(quantity));
    }
}
