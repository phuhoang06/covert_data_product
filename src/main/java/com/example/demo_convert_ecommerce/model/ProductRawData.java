package com.example.demo_convert_ecommerce.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductRawData {
    private String title;
    private String price;
    private String originalPrice;
    private List<String> imageUrls;
    private String descriptionHtml;
    private List<String> variants;
    private String sku;
    private String category;
    private String sourceUrl;
}
