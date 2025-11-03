package com.example.demo_convert_ecommerce.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductDTO {
    private String name;
    private double price;
    private Double originalPrice;
    private String description;
    private List<String> images;
    private String sku;
    private String category;
    private String currency;
    private List<String> variants;
    private String uri; // URL của sản phẩm
}
