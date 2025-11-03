package com.example.demo_convert_ecommerce.service;

import com.example.demo_convert_ecommerce.model.ProductDTO;
import com.example.demo_convert_ecommerce.model.ValidationIssue;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class ProductValidatorService {
    public List<ValidationIssue> validate(ProductDTO dto) {
        List<ValidationIssue> issues = new ArrayList<>();
        if (dto.getName() == null || dto.getName().trim().length() < 2) {
            issues.add(new ValidationIssue("TITLE_SHORT", "Tiêu đề quá ngắn"));
        }
        if (dto.getPrice() <= 0.0) {
            issues.add(new ValidationIssue("PRICE_ZERO", "Giá bằng 0 hoặc thiếu"));
        }
        if (dto.getImages() == null || dto.getImages().isEmpty()) {
            issues.add(new ValidationIssue("NO_IMAGE", "Thiếu ảnh sản phẩm"));
        }
        if (dto.getDescription() == null || dto.getDescription().trim().length() < 10) {
            issues.add(new ValidationIssue("DESC_SHORT", "Mô tả quá ngắn"));
        }
        if (dto.getCurrency() == null || dto.getCurrency().isBlank()) {
            // Auto-fix: gán mặc định USD
            dto.setCurrency("USD");
            issues.add(new ValidationIssue("CURRENCY_DEFAULTED", "Thiếu currency, gán mặc định USD"));
        }
        return issues;
    }
}


