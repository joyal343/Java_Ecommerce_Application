package com.joyal.catalog_service.controller;

import com.joyal.catalog_service.document.ProductDocument;
import com.joyal.catalog_service.service.ProductIndexService;
import com.joyal.catalog_service.service.ProductSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class ProductSearchController {

    private final ProductSearchService searchService;
    private final ProductIndexService indexService;

    @GetMapping("/api/products/search")
    public ProductSearchService.SearchResult search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String brand,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return searchService.search(q, category, brand,
                Math.max(page, 0), Math.clamp(size, 1, 50));
    }

    @GetMapping("/api/products/{id}")
    public ResponseEntity<ProductDocument> get(@PathVariable UUID id) {
        return ResponseEntity.of(searchService.findById(id));
    }

    // Protect this endpoint before deploying
    @PostMapping("/admin/products/reindex")
    public String reindex() {
        return "Indexed " + indexService.reindexAll() + " products";
    }
}