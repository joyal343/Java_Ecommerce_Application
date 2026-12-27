package com.joyal.catalog_service.document;

import com.joyal.catalog_service.model.Product;
import jakarta.persistence.Id;
import lombok.Data;
import org.springframework.data.elasticsearch.annotations.*;

import java.math.BigDecimal;

@Data
@Document(indexName = "products")
public class ProductDocument {

    @Id
    private String id;

    @Field(type = FieldType.Text)
    private String name;

    @Field(type = FieldType.Text)
    private String description;

    @MultiField(mainField = @Field(type = FieldType.Text),
            otherFields = @InnerField(suffix = "keyword", type = FieldType.Keyword))
    private String category;

    @MultiField(mainField = @Field(type = FieldType.Text),
            otherFields = @InnerField(suffix = "keyword", type = FieldType.Keyword))
    private String brand;

    @Field(type = FieldType.Scaled_Float, scalingFactor = 10000)
    private BigDecimal price;

    @Field(type = FieldType.Boolean)
    private boolean active;

    public static ProductDocument from(Product p) {
        ProductDocument d = new ProductDocument();
        d.setId(p.getId().toString());
        d.setName(p.getName());
        d.setDescription(p.getDescription());
        d.setCategory(p.getCategory());
        d.setBrand(p.getBrand());
        d.setPrice(p.getPrice());
        d.setActive(p.isActive());
        return d;
    }
}
