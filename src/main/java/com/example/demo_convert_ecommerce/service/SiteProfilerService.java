package com.example.demo_convert_ecommerce.service;

import com.example.demo_convert_ecommerce.model.ProfileResult;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

@Service
public class SiteProfilerService {
    private final WebClient webClient = WebClient.create();

    public ProfileResult profileSite(String url) {
        try {
            // Tải về HTML trang chủ
            String html = webClient.get()
                    .uri(url)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();
            Document doc = Jsoup.parse(html);
            // Kiểm tra meta generator
            Element metaGen = doc.selectFirst("meta[name=generator]");
            String gen = metaGen != null ? metaGen.attr("content").toLowerCase() : "";
            if (gen.contains("woocommerce")) {
                return new ProfileResult("WooCommerce", "API", url + "/wp-json/wc/v3/products");
            }
            if (gen.contains("shopify")) {
                return new ProfileResult("Shopify", "API", url + "/products.json");
            }
            // Kiểm tra URL các dạng phổ biến
            if (url.contains("/collections/")) {
                return new ProfileResult("Shopify", "API", url.replaceAll("/collections/.+", "/products.json"));
            }
            if (url.contains("/wp-json/")) {
                return new ProfileResult("WooCommerce", "API", url + "/products");
            }
            // Không nhận diện được, trả về custom
            return new ProfileResult("CustomSite", "DOM", url);
        } catch (Exception e) {
            return new ProfileResult("CustomSite", "DOM", url);
        }
    }
}
