package com.joyal.catalog_service.service;

import com.joyal.catalog_service.dao.search.ProductSearchDao;
import com.joyal.catalog_service.document.ProductDocument;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service                    // Marks this as a service class, so Spring creates and manages it.
@RequiredArgsConstructor    // Lombok writes a constructor for the 'final' fields, so Spring can inject them.
public class ProductSearchService {

    // Spring's general-purpose tool for Elasticsearch. We use it for custom queries.
    private final ElasticsearchOperations operations;

    // Repository with ready-made methods such as findById and saveAll.
    private final ProductSearchDao searchDao;

    // ---------- Fetch one product ----------

    // Returns Optional because the product may not exist.
    public Optional<ProductDocument> findById(UUID id) {
        // id.toString() -> the document's id is stored as a String.
        // .filter(...)  -> this is Java's Optional filter, not an Elasticsearch one.
        //                  An inactive product becomes "empty", and the controller returns 404.
        return searchDao.findById(id.toString()).filter(ProductDocument::isActive);
    }

    // ---------- Search many products ----------

    // q        -> words the user typed, e.g. "iphon"
    // category -> optional exact category
    // brand    -> optional exact brand
    // page     -> page number, starting at 0
    // size     -> results per page
    public SearchResult search(String q, String category, String brand, int page, int size) {

        // NativeQuery lets us write a query using Elasticsearch's own features.
        NativeQuery query = NativeQuery.builder()

                // 'bool' combines several conditions.
                // 'root' and 'b' are builder objects that we add settings to.
                .withQuery(root -> root.bool(b -> {

                    // Always apply: only active products.
                    // filter = yes/no check, does not change the ranking.
                    // term   = exact match.
                    b.filter(f -> f.term(t -> t.field("active").value(true)));

                    // hasText is false for null, "" and "   ".
                    // So this filter is added only if a category was really given.
                    if (StringUtils.hasText(category)) {
                        b.filter(f -> f.term(t -> t.field("category.keyword")  // the whole, unsplit value
                                .value(category).caseInsensitive(true)));      // "Mobiles" = "mobiles"
                    }

                    // Same idea for brand. Multiple filters must ALL match (AND).
                    if (StringUtils.hasText(brand)) {
                        b.filter(f -> f.term(t -> t.field("brand.keyword")
                                .value(brand).caseInsensitive(true)));
                    }

                    // Text search, only if the user typed something.
                    if (StringUtils.hasText(q)) {
                        // must       = has to match, AND affects the ranking score.
                        // multiMatch = search the same words in several fields.
                        b.must(m -> m.multiMatch(mm -> mm
                                .query(q)
                                // ^3 and ^2 are boosts: a name match counts most, then brand.
                                .fields("name^3", "brand^2", "category", "description")
                                // Allow small typos. Very short words must match exactly.
                                .fuzziness("AUTO")));
                    }

                    // Hand the finished bool query back to the builder.
                    return b;
                }))

                // Pagination: which page, and how many results.
                .withPageable(PageRequest.of(page, size))

                // Create the final query object. Nothing has been sent yet.
                .build();

        // Now the request goes to Elasticsearch.
        // ProductDocument.class tells Spring which index to search and what type to return.
        SearchHits<ProductDocument> hits = operations.search(query, ProductDocument.class);

        // Each "hit" wraps a product along with extras such as its score.
        // getContent() keeps just the product.
        List<ProductDocument> items = hits.stream().map(SearchHit::getContent).toList();

        // Return this page of products, the total match count, and the paging details.
        return new SearchResult(items, hits.getTotalHits(), page, size);
    }

    // A record is a short way to write a read-only data class.
    // Java generates the constructor and getter-style methods.
    public record SearchResult(List<ProductDocument> items, long total, int page, int size) {
    }
}
