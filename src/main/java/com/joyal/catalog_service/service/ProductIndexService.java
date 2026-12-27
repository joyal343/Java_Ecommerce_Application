package com.joyal.catalog_service.service;

import com.joyal.catalog_service.dao.ProductDao;
import com.joyal.catalog_service.dao.search.ProductSearchDao;
import com.joyal.catalog_service.document.ProductDocument;
import com.joyal.catalog_service.model.Product;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;



@Service                    // Marks this as a service class. Spring creates one object (a "bean") of it.
@RequiredArgsConstructor    // Lombok writes a constructor for all 'final' fields, and Spring uses it
// to pass in the two DAOs (this is "constructor injection").
public class ProductIndexService {   // "Indexing" means saving data into Elasticsearch.

    // Reads products from your database (JPA).
    private final ProductDao productDao;

    // Writes product documents to Elasticsearch.
    private final ProductSearchDao searchDao;

    // Copies all products from the database to Elasticsearch,
    // and returns how many were copied.
    public long reindexAll() {

        // Running total of products copied so far.
        long count = 0;

        // Describes which chunk of rows we want:
        //   0             -> the first page (page numbers start at 0)
        //   500           -> up to 500 rows per page
        //   Sort.by("id") -> a fixed order, so pages don't overlap randomly
        // We use chunks because loading lakhs of rows at once could run out of memory.
        Pageable pageable = PageRequest.of(0, 500, Sort.by("id"));

        // Will hold the current chunk. It is declared outside the loop
        // because the 'while' condition at the bottom also needs it.
        Page<Product> page;

        // 'do-while' runs the body first and checks the condition afterwards,
        // since we must fetch one page before we know if there are more.
        do {
            // Fetch the current page from the database.
            // A Page holds the rows plus details such as "is there a next page?"
            page = productDao.findAll(pageable);

            // Skip saving if the page is empty (for example, the table has no rows).
            if (page.hasContent()) {

                // Read this line from the inside out:
                //   ProductDocument::from -> the method that turns a Product into a ProductDocument
                //   page.map(...)         -> applies it to every product in the page
                //   .getContent()         -> takes out the plain List of documents
                //   searchDao.saveAll()   -> sends the whole list to Elasticsearch as a batch
                // A document with an existing id is overwritten, not duplicated.
                searchDao.saveAll(page.map(ProductDocument::from).getContent());

                // Add the number of rows in this page to the total.
                count += page.getNumberOfElements();
            }

            // Move to the next page: page 0 -> page 1 -> page 2 ...
            pageable = page.nextPageable();

            // Repeat while the database says another page exists.
        } while (page.hasNext());

        // Total number of products sent to Elasticsearch.
        return count;
    }
}