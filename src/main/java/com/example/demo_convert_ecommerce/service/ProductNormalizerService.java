package com.example.demo_convert_ecommerce.service;

import com.example.demo_convert_ecommerce.model.ProductDTO;
import com.example.demo_convert_ecommerce.model.ProductRawData;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class ProductNormalizerService {
    @Autowired
    private GenericMapper mapper;

    public ProductDTO normalize(ProductRawData raw) {
        return mapper.map(raw);
    }

    public ProductDTO normalize(String siteType, ProductRawData raw) {
        // Chỉ dùng GenericMapper cho jerseyloco.com
        return mapper.map(raw);
    }
}
