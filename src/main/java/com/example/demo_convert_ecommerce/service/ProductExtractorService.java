package com.example.demo_convert_ecommerce.service;

import com.example.demo_convert_ecommerce.model.ProductRawData;
import com.example.demo_convert_ecommerce.model.ProfileResult;
import com.microsoft.playwright.*;
import com.microsoft.playwright.options.LoadState;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.ExchangeStrategies;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ProductExtractorService {
    private final WebClient webClient = WebClient.builder()
            .exchangeStrategies(ExchangeStrategies.builder()
                .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(5 * 1024 * 1024)) // 5MB
                .build())
            .clientConnector(new ReactorClientHttpConnector(HttpClient.create()))
            .build();

    /**
     * Crawl product list thông minh, nếu trang là JS hoặc lazy thì tự dùng Playwright headless chrome
     */
    public List<ProductRawData> extractProducts(ProfileResult profile, String url) {
        System.out.println("[DEBUG] Bắt đầu extractProducts với URL: " + url);
        // Thử crawl classic như trước, nếu không lấy được sẽ gọi Playwright
        List<ProductRawData> results = extractClassic(profile, url);
        if(results.size() > 0) {
            System.out.println("[DEBUG] Classic crawler thành công." );
            return results;
        } else {
            System.out.println("[DEBUG] Fallback sang Playwright headless browser để xử lý site phức tạp/lazyload/JS.");
            return extractWithPlaywright(url);
        }
    }

    // Hàm classic API/DOM cũ
    private List<ProductRawData> extractClassic(ProfileResult profile, String url) {
        try {
            if (profile.getExtractionMode().equals("API")) {
                System.out.println("[DEBUG] Đang chạy chế độ API, endpoint: " + profile.getProductListUrl());
                List<ProductRawData> result = new ArrayList<>();
                return result;
            }
            System.out.println("[DEBUG] Đang chạy chế độ DOM, tải HTML thực");
            String html = webClient.get().uri(url).retrieve().bodyToMono(String.class).block();
            if (html == null) {
                System.out.println("[ERROR] HTML lấy về null. Có thể trang bị chặn bot hoặc dead link");
                return Collections.emptyList();
            }
            Document doc = Jsoup.parse(html);
            String selector = ".product, .product-card, .productItem, .products, .pro-item, .product-listing .item, .product-block, .product-grid-item, .product-item, .product-wrapper, .card-product, .product-tile, .product-small, .woocommerce-LoopProduct-link, li.product, .grid__item, ul.products > li";
            Elements els = doc.select(selector);
            List<ProductRawData> list = new ArrayList<>();
            for (Element el : els) {
                String name = "";
                Element nameEl = el.selectFirst(".woocommerce-loop-product__title, .product-title, .title, .product-name, .name, h2, h3, [class*=title i], [class*=name i]");
                if (nameEl != null && nameEl.text().trim().length() > 1) name = nameEl.text();
                String price = "";
                Element priceEl = el.selectFirst(".price, .product-price, .amount, .money, .compare-at-price, span[class*=price i], [class*=amount i], [data-price], span, p, div");
                if (priceEl != null && priceEl.text().matches(".*\\d+.*")) {
                    price = priceEl.text();
                }
                if (price.isEmpty()) {
                    Pattern p = Pattern.compile("[\\d,.]+", Pattern.UNICODE_CHARACTER_CLASS);
                    Matcher matcher = p.matcher(el.text());
                    if (matcher.find()) price = matcher.group();
                }
                List<String> imgs = new ArrayList<>();
                for (Element img : el.select("img")) {
                    String imgUrl = img.hasAttr("abs:src") ? img.attr("abs:src") : img.attr("src");
                    if (imgUrl != null && imgUrl.length() > 10) imgs.add(imgUrl);
                }
                String desc = "";
                Element descEl = el.selectFirst(".desc, .description, .product-description, [class*=desc i], [class*=content i], [class*=summary i]");
                if (descEl != null) desc = descEl.text();
                String sku = "";
                Element skuEl = el.selectFirst(".sku, [data-sku], [id*=sku i], [class*=sku i]");
                if (skuEl != null) sku = skuEl.text();
                String cat = "";
                Element catEl = el.selectFirst(".category, .product-category, a.cat, [class*=cat i]");
                if (catEl != null) cat = catEl.text();
                List<String> variants = new ArrayList<>();
                for (Element opt : el.select("option")) {
                    if (opt.text() != null && !opt.text().trim().equals("")) variants.add(opt.text().trim());
                }
                list.add(new ProductRawData(name, price, imgs, desc, variants, sku, cat, url));
            }
            return list;
        } catch (Exception e) {
            System.out.println("[ERROR] Classic crawl bị lỗi: " + e.getMessage());
            return Collections.emptyList();
        }
    }

    // Playwright headless Chromium crawl JS/lazyload
    private List<ProductRawData> extractWithPlaywright(String url) {
        Set<String> links = new LinkedHashSet<>();
        List<ProductRawData> productList = new ArrayList<>();
        try (Playwright playwright = Playwright.create()) {
            Browser browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true));
            BrowserContext context = browser.newContext();
            Page page = context.newPage();
            page.navigate(url);
            page.waitForLoadState(LoadState.DOMCONTENTLOADED);

            // 1. Click load more (nhiều lần nếu có)
            for(int i=0; i<20; i++) {
                ElementHandle loadMoreBtn = page.querySelector(".ast-shop-load-more.active:not(.no-more)");
                if (loadMoreBtn == null) break;
                if (loadMoreBtn.isVisible()) {
                    loadMoreBtn.scrollIntoViewIfNeeded();
                    loadMoreBtn.click();
                    page.waitForTimeout(3000);
                } else break;
            }

            // 2. Tìm ul sản phẩm
            ElementHandle productListUl = page.querySelector("ul.products.elementor-grid.columns-4");
            if (productListUl == null) productListUl = page.querySelector("ul.products");
            if (productListUl != null) {
                List<ElementHandle> productItems = productListUl.querySelectorAll("li");
                for (ElementHandle li : productItems) {
                    try {
                        ElementHandle link = li.querySelector("div.astra-shop-thumbnail-wrap a");
                        if (link != null) {
                            String href = link.getAttribute("href");
                            if (href != null && href.contains("/product/")) links.add(href);
                        }
                    } catch (Exception e) { /* Bỏ qua 1 lỗi sản phẩm */ }
                }
            }
            System.out.println("[DEBUG] Tổng số link sản phẩm detail: " + links.size());

            // 3. Vào từng trang chi tiết lấy field
            for(String detailUrl: links){
                try{
                    page.navigate(detailUrl);
                    page.waitForLoadState(LoadState.DOMCONTENTLOADED);
                    // Lấy trường chính xác tương ứng selector demo
                    String name = "", price = "", desc = "", sku = "", cat = "";
                    List<String> imgs = new ArrayList<>();
                    List<String> variants = new ArrayList<>();
                    ElementHandle nameEl = page.querySelector("h1.product_title, .product_title, .product-title, h1, h2");
                    if(nameEl != null) name = nameEl.innerText();
                    // Price: ưu tiên price, bdi, rồi tới span/card
                    ElementHandle priceEl = page.querySelector(".price, bdi, .woocommerce-Price-amount, span.price, .amount, .money");
                    if(priceEl != null) price = priceEl.innerText();
                    // Desc
                    ElementHandle descEl = page.querySelector(".product-short-description, .description, .entry-summary, .woocommerce-product-details__short-description");
                    if(descEl != null) desc = descEl.innerText();
                    // Images
                    for (ElementHandle img : page.querySelectorAll("img")) {
                        String imgUrl = img.getAttribute("src");
                        if (imgUrl != null && imgUrl.length() > 10) imgs.add(imgUrl);
                    }
                    // Option/variants
                    for (ElementHandle opt : page.querySelectorAll("select option")) {
                        String txt = opt.innerText();
                        if (txt!=null && !txt.trim().equals("")) variants.add(txt);
                    }
                    // SKU
                    ElementHandle skuEl = page.querySelector(".sku, [data-sku]");
                    if (skuEl!=null) sku = skuEl.innerText();
                    // Category
                    ElementHandle catEl = page.querySelector(".category, .product-category, a.cat");
                    if (catEl!=null) cat=catEl.innerText();
                    System.out.println("[DEBUG] PRODUCT: link="+detailUrl+", name='"+name+"', price='"+price+"', desc-len="+(desc!=null?desc.length():0)+", imgs="+imgs.size()+", opt="+variants.size());
                    productList.add(new ProductRawData(name, price, imgs, desc, variants, sku, cat, detailUrl));
                }catch(Exception e){
                    System.out.println("[ERROR] Crawl detail: "+detailUrl+": "+e.getMessage());
                }
            }
            browser.close();
        }catch(Exception e){
            System.out.println("[ERROR] Playwright crawl fail: " + e.getMessage());
        }
        System.out.println("[DEBUG] Tổng product chi tiết trả về: " + productList.size());
        return productList;
    }
}
