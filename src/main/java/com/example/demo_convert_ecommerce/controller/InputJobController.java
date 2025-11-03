package com.example.demo_convert_ecommerce.controller;

import com.example.demo_convert_ecommerce.model.ProductDTO;
import com.example.demo_convert_ecommerce.model.ProductRawData;
import com.example.demo_convert_ecommerce.model.ProfileResult;
import com.example.demo_convert_ecommerce.model.ValidatedProduct;
import com.example.demo_convert_ecommerce.service.ProductExtractorService;
import com.example.demo_convert_ecommerce.service.ProductNormalizerService;
import com.example.demo_convert_ecommerce.service.ProductValidatorService;
import com.example.demo_convert_ecommerce.service.SiteProfilerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/convert")
public class InputJobController {
    @Autowired
    private SiteProfilerService profilerService;
    @Autowired
    private ProductExtractorService extractorService;
    @Autowired
    private ProductNormalizerService normalizerService;
    @Autowired
    private ProductValidatorService validatorService;

    @PostMapping
    public ResponseEntity<?> convertProducts(@RequestParam String sourceUrl) {
        if (!sourceUrl.startsWith("http")) {
            return ResponseEntity.badRequest().body("Invalid URL");
        }
        // Kiểm tra URL phải là jerseyloco.com
        if (!sourceUrl.contains("jerseyloco.com")) {
            return ResponseEntity.badRequest().body("Chỉ hỗ trợ jerseyloco.com");
        }
        
        ProfileResult profile = profilerService.profileSite(sourceUrl);
        List<ProductRawData> rawProducts = extractorService.extractProducts(profile, sourceUrl);
        List<ValidatedProduct> out = new ArrayList<>();
        for (ProductRawData raw : rawProducts) {
            ProductDTO dto = normalizerService.normalize(raw);
            out.add(new ValidatedProduct(dto, validatorService.validate(dto)));
        }
        return ResponseEntity.ok(out);
    }
}
