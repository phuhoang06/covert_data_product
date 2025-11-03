package com.example.demo_convert_ecommerce.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ValidatedProduct {
    private ProductDTO product;
    private List<ValidationIssue> issues;
}


