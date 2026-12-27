package com.joyal.catalog_service.dao.search;

import com.joyal.catalog_service.document.ProductDocument;
import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;

// dao/search
public interface ProductSearchDao extends ElasticsearchRepository<ProductDocument, String> {
}
