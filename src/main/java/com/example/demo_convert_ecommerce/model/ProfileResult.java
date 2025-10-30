package com.example.demo_convert_ecommerce.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProfileResult {
    private String siteType; // Shopify, WooCommerce, CustomSite
    private String extractionMode; // API, DOM
    private String productListUrl; // endpoint hoặc null
}
