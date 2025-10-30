package com.example.demo_convert_ecommerce.service;

import com.example.demo_convert_ecommerce.model.ProductDTO;
import com.example.demo_convert_ecommerce.model.ProductRawData;
import org.jsoup.Jsoup;
import org.springframework.stereotype.Service;
import java.util.ArrayList;
import java.util.List;

@Service
public class ProductNormalizerService {
    public ProductDTO normalize(ProductRawData raw) {
        // Chuẩn hóa giá (loại bỏ ký tự, chuyển về double)
        double price = 0.0;
        try {
            price = Double.parseDouble(raw.getPrice().replaceAll("[^0-9.]", ""));
        } catch (Exception ignored) {}
        // Chuẩn hóa mô tả: loại bỏ HTML dư thừa
        String descText = Jsoup.parse(raw.getDescriptionHtml() != null ? raw.getDescriptionHtml() : "").text();
        // Lọc ảnh .jpg, .png
        List<String> images = new ArrayList<>();
        if (raw.getImageUrls() != null) {
            for (String url : raw.getImageUrls()) {
                if (url.endsWith(".jpg") || url.endsWith(".png")) {
                    images.add(url);
                }
            }
        }
        // Mapping field sang ProductDTO
        return new ProductDTO(
                raw.getTitle(),
                price,
                descText,
                images,
                raw.getSku(),
                (raw.getCategory() != null && !raw.getCategory().isEmpty()) ? raw.getCategory() : "Other"
        );
    }
}
