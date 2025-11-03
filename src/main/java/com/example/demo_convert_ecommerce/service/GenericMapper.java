package com.example.demo_convert_ecommerce.service;

import com.example.demo_convert_ecommerce.model.ProductDTO;
import com.example.demo_convert_ecommerce.model.ProductRawData;
import org.jsoup.Jsoup;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class GenericMapper {
    public ProductDTO map(ProductRawData raw) {
        double price = 0.0;
        try {
            price = Double.parseDouble(raw.getPrice() != null ? raw.getPrice().replaceAll("[^0-9.]", "") : "0");
        } catch (Exception ignored) {}
        Double original = null;
        try {
            String op = raw.getOriginalPrice();
            if (op != null && !op.isBlank()) {
                original = Double.parseDouble(op.replaceAll("[^0-9.]", ""));
            }
        } catch (Exception ignored) {}
        String descText;
        String rawDesc = raw.getDescriptionHtml() != null ? raw.getDescriptionHtml() : "";
        if (rawDesc.contains("<")) {
            // Bảo toàn xuống dòng theo các block tags phổ biến
            org.jsoup.nodes.Document d = Jsoup.parse(rawDesc);
            descText = String.join("\n", d.select("h1,h2,h3,h4,h5,p,li,br").eachText()).replaceAll("\n{2,}", "\n").trim();
        } else {
            descText = rawDesc.trim();
        }
        List<String> images = new ArrayList<>();
        if (raw.getImageUrls() != null) {
            for (String url : raw.getImageUrls()) {
                String u = url.toLowerCase();
                if (u.endsWith(".jpg") || u.endsWith(".jpeg") || u.endsWith(".png") || u.endsWith(".webp")) {
                    images.add(url);
                }
            }
        }
        return new ProductDTO(
                raw.getTitle(),
                price,
                original,
                descText,
                images,
                raw.getSku(),
                (raw.getCategory() != null && !raw.getCategory().isEmpty()) ? raw.getCategory() : "Other",
                "",
                raw.getVariants(),
                raw.getSourceUrl() != null ? raw.getSourceUrl() : ""
        );
    }
}


