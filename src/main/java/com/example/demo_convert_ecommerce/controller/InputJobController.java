package com.example.demo_convert_ecommerce.controller;

import com.example.demo_convert_ecommerce.model.ProductDTO;
import com.example.demo_convert_ecommerce.model.ProductRawData;
import com.example.demo_convert_ecommerce.model.ProfileResult;
import com.example.demo_convert_ecommerce.service.ProductExtractorService;
import com.example.demo_convert_ecommerce.service.ProductNormalizerService;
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

    @PostMapping
    public ResponseEntity<?> convertProducts(@RequestParam String sourceUrl) {
        if (!sourceUrl.startsWith("http")) {
            return ResponseEntity.badRequest().body("Invalid URL");
        }
        ProfileResult profile = profilerService.profileSite(sourceUrl);
        List<ProductRawData> rawProducts = extractorService.extractProducts(profile, sourceUrl);
        List<ProductDTO> normalized = new ArrayList<>();
        for (ProductRawData raw : rawProducts) {
            normalized.add(normalizerService.normalize(raw));
        }
        return ResponseEntity.ok(normalized);
    }
}
