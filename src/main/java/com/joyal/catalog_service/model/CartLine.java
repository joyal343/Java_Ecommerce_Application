package com.joyal.catalog_service.model;

import java.util.UUID;

public record CartLine(UUID itemId, long quantity, double price) {
    public double lineTotal() {
        return price * quantity;
    }
}
