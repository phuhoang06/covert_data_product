package com.example.demo_convert_ecommerce.service;

import com.example.demo_convert_ecommerce.model.ProductRawData;
import com.example.demo_convert_ecommerce.model.ProfileResult;
import com.microsoft.playwright.*;
import com.microsoft.playwright.options.LoadState;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

@Service
public class ProductExtractorService {

    // Chỉ tập trung vào crawl jerseyloco.com bằng Playwright
    public List<ProductRawData> extractProducts(ProfileResult profile, String url) {
        System.out.println("[DEBUG] Bắt đầu extractProducts cho jerseyloco.com với URL: " + url);
        
        // Ưu tiên deep crawl (đảm bảo vào trang chi tiết) - TĂNG LÊN ĐỂ QUÉT TOÀN BỘ
        System.out.println("[DEBUG] Thử deep crawl bằng Playwright.");
        List<ProductRawData> deep = extractDeepWithPlaywright(url, 200, 900); // Tăng maxPages và maxProducts lên rất nhiều
        if (deep != null && !deep.isEmpty()) {
            System.out.println("[DEBUG] Deep crawl thành công với " + deep.size() + " sản phẩm.");
            return deep;
        }

        // Nếu deep không có dữ liệu, quay lại extractWithPlaywright
        System.out.println("[DEBUG] Deep crawl rỗng, thử extractWithPlaywright.");
        List<ProductRawData> results = extractWithPlaywright(url);
        if (results.size() > 0) {
            System.out.println("[DEBUG] Playwright crawler thành công.");
            return results;
        }
        return results; // rỗng
    }


    // CẤU HÌNH SELECTOR THEO DOMAIN (CÓ THỂ ĐỌC TỪ FILE, ở đây hard-code cho demo jerseyloco)
    static class SelectorConfig {
        public String name;
        public String price;
        public String desc;
        public String image;
        public String optionGroup;
        public String optionValue;
        public String sku;
        public String category;
        public String listItem;
        public String productLink;
    }

    private SelectorConfig getConfig(String url) {
        // Cấu hình cho jerseyloco.com
        SelectorConfig cfg = new SelectorConfig();
        cfg.name = "h1.product_title, .product_title";
        cfg.price = ".summary .price bdi, .summary .price .woocommerce-Price-amount";
        cfg.desc = ".woocommerce-product-details__short-description, .description, .entry-summary";
        cfg.image = ".woocommerce-product-gallery__image img, .woocommerce-product-gallery__image a img";
        cfg.optionGroup = ".variations select";
        cfg.optionValue = "option";
        cfg.sku = ".sku, [data-sku]";
        cfg.category = ".category, .product-category, a.cat";
        cfg.listItem = "ul.products li.product, .products li.product, li.product";
        cfg.productLink = "a.woocommerce-LoopProduct-link, a[href*='/product/']";
        return cfg;
    }

    public List<ProductRawData> extractWithPlaywright(String url) {
        Set<String> links = new LinkedHashSet<>();
        List<ProductRawData> productList = new ArrayList<>();
        SelectorConfig cfg = getConfig(url);
        try (Playwright playwright = Playwright.create()) {
            Browser browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true));
            BrowserContext context = browser.newContext();
            Page page = context.newPage();
            page.navigate(url);
            page.waitForLoadState(LoadState.DOMCONTENTLOADED);
            // Click Load More
            for(int i=0; i<20; i++) {
                ElementHandle loadMoreBtn = page.querySelector(".ast-shop-load-more.active:not(.no-more)");
                if (loadMoreBtn == null) break;
                if (loadMoreBtn.isVisible()) {
                    loadMoreBtn.scrollIntoViewIfNeeded();
                    loadMoreBtn.click();
                    page.waitForTimeout(3000);
                } else break;
            }
            // Tìm tất cả item sản phẩm
            List<ElementHandle> productItems = page.querySelectorAll(cfg.listItem);
            for (ElementHandle li : productItems) {
                try {
                    ElementHandle link = li.querySelector(cfg.productLink);
                    if (link != null) {
                        String href = link.getAttribute("href");
                        if (href != null && href.contains("/product/")) links.add(href);
                    }
                } catch (Exception e) { }
            }
            System.out.println("[DEBUG] Tổng số link sản phẩm detail: " + links.size());
            // Lấy từng trường ở product detail
            for(String detailUrl: links){
                try{
                    page.navigate(detailUrl);
                    page.waitForLoadState(LoadState.DOMCONTENTLOADED);
                    String name = "", price = "", originalPrice = "", desc = "", sku = "", cat = "";
                    List<String> imgs = new ArrayList<>();
                    List<String> variants = new ArrayList<>();
                    // Tên
                    ElementHandle nameEl = page.querySelector(cfg.name);
                    if(nameEl != null) name = nameEl.innerText();
                    // Giá
                    ElementHandle saleBdi = page.querySelector(".summary .price ins .woocommerce-Price-amount bdi");
                    ElementHandle regBdi  = page.querySelector(".summary .price del .woocommerce-Price-amount bdi");
                    if (saleBdi != null) price = saleBdi.innerText();
                    if (regBdi != null) originalPrice = regBdi.innerText();
                    // Description
                    ElementHandle descEl = page.querySelector(cfg.desc);
                    if(descEl!=null) desc=descEl.innerText();
                    // Ảnh (chỉ lấy ảnh gallery lớn)
                    for (ElementHandle img : page.querySelectorAll(cfg.image)) {
                        String imgUrl = img.getAttribute("src");
                        if (imgUrl != null && imgUrl.length() > 10 && !imgs.contains(imgUrl)) imgs.add(imgUrl);
                    }
                    // Option/variants
                    List<ElementHandle> optionGroups = page.querySelectorAll(cfg.optionGroup);
                    for (ElementHandle grp : optionGroups) {
                        for (ElementHandle opt : grp.querySelectorAll(cfg.optionValue)) {
                            String txt = opt.innerText();
                            if (txt!=null && !txt.trim().equals("") && !txt.trim().equals("Choose an option")) variants.add(txt);
                        }
                    }
                    // SKU
                    ElementHandle skuEl = page.querySelector(cfg.sku);
                    if (skuEl!=null) sku = skuEl.innerText();
                    // Category
                    ElementHandle catEl = page.querySelector(cfg.category);
                    if (catEl!=null) cat=catEl.innerText();
                    System.out.println("[EXTRACTED] " + detailUrl + " => name='"+name+"', price='"+price+"', desc-len='"+(desc!=null?desc.length():0)+"', imgs="+imgs.size()+", opt="+variants.size());
                    productList.add(new ProductRawData(name, price, originalPrice, imgs, desc, variants, sku, cat, detailUrl));
                    // Nếu lấy vẫn thiếu trường, log content ra file để refine thủ công/AI
                    if(name.isEmpty()||price.isEmpty()||imgs.isEmpty()){
                        java.nio.file.Files.write(java.nio.file.Paths.get("fail_detail_page.html"), page.content().getBytes());
                        System.out.println("[WARN] Thiếu trường, check fail_detail_page.html để refine selector!");
                    }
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

    // Deep crawl: khám phá trang danh mục/collection từ trang gốc, gom link card, vào trang chi tiết
    private List<ProductRawData> extractDeepWithPlaywright(String startUrl, int maxPages, int maxProducts) {
        List<ProductRawData> productList = new ArrayList<>();
        Set<String> visitedPages = new LinkedHashSet<>();
        Set<String> visitedDetails = new LinkedHashSet<>();
        Queue<String> toVisit = new ArrayDeque<>();
        toVisit.add(startUrl);

        SelectorConfig cfg = getConfig(startUrl);
        String originHost = getHost(startUrl);

        try (Playwright playwright = Playwright.create()) {
            Browser browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true));
            BrowserContext context = browser.newContext();
            Page page = context.newPage();

            while (!toVisit.isEmpty() && visitedPages.size() < maxPages && visitedDetails.size() < maxProducts) {
                String url = toVisit.poll();
                if (url == null || visitedPages.contains(url) || !sameHost(originHost, url)) continue;
                visitedPages.add(url);
                System.out.println("[COLLECTION] Bắt đầu quét collection: " + url + " (trang " + visitedPages.size() + "/" + maxPages + ")");
                try {
                    page.navigate(url);
                    page.waitForLoadState(LoadState.DOMCONTENTLOADED);
                    // Scroll tối thiểu để kích hoạt lazy-load
                    page.mouse().wheel(0, 3000); // Chỉ scroll 1 lần xuống sâu để kích hoạt tất cả lazy-load
                    page.waitForTimeout(200);

                    // Click "Load more" nếu có - TỐI ƯU: Click nhanh và ít chờ
                    for (int i = 0; i < 200; i++) { // Tăng từ 100 lên 150 lần để load hết
                        ElementHandle loadMoreBtn = null;
                        // Thử nhiều selector khác nhau cho nút Load More
                        String[] loadMoreSelectors = {
                            ".ast-shop-load-more.active:not(.no-more)",
                            "button:has-text('Load More')",
                            ".load-more",
                            "[class*='load-more']",
                            "button[class*='load']",
                            ".ast-load-more-btn",
                            "a:has-text('Load More')",
                            ".btn-load-more",
                            // Thêm mới:
                            ".loadmore-btn",
                            ".load-more-products",
                            ".infinite-scroll-load-more",
                            "button[data-load-more]",
                            ".pagination-load-more"
                        };
                        for (String selector : loadMoreSelectors) {
                            try {
                                loadMoreBtn = page.querySelector(selector);
                                if (loadMoreBtn != null && loadMoreBtn.isVisible()) {
                                    break;
                                }
                            } catch (Exception ignored) {}
                        }
                        if (loadMoreBtn == null || !loadMoreBtn.isVisible()) {
                            break;
                        }
                        try {
                            loadMoreBtn.scrollIntoViewIfNeeded();
                            loadMoreBtn.click();
                            page.waitForTimeout(300); // Giảm xuống 300ms để nhanh hơn
                            
                            // Thêm scroll sau mỗi 10 lần click để kích hoạt lazy load
                            if (i % 10 == 0) {
                                page.mouse().wheel(0, 5000); // Tăng từ 3000 lên 5000
                                page.waitForTimeout(300); // Tăng wait một chút
                            }
                        } catch (Exception e) {
                            break;
                        }
                    }

                    // Gom các link card → detail - Hợp nhất nhiều cách để lấy hết URLs
                    Set<String> foundUrls = new HashSet<>();
                    
                    // Cách 1: Qua listItem + productLink
                    List<ElementHandle> productItems = page.querySelectorAll(cfg.listItem);
                    for (ElementHandle li : productItems) {
                        try {
                            ElementHandle link = li.querySelector(cfg.productLink);
                            if (link != null) {
                                String href = link.getAttribute("href");
                                if (href != null && href.contains("/product/")) {
                                    String normalized = normalizeUrl(href);
                                    foundUrls.add(normalized);
                                }
                            }
                        } catch (Exception ignored) {}
                    }
                    
                    // Cách 2: Trực tiếp tìm tất cả links /product/ trong trang
                    List<ElementHandle> allProductLinks = page.querySelectorAll("a[href*='/product/']");
                    for (ElementHandle a : allProductLinks) {
                        try {
                            String href = a.getAttribute("href");
                            if (href != null && href.contains("/product/")) {
                                String normalized = normalizeUrl(href);
                                foundUrls.add(normalized);
                            }
                        } catch (Exception ignored) {}
                    }
                    
                    // Thêm tất cả vào visitedDetails
                    int added = 0;
                    for (String foundUrl : foundUrls) {
                        if (visitedDetails.add(foundUrl)) {
                            added++;
                            if (visitedDetails.size() >= maxProducts) break;
                        }
                    }
                    
                    if (added > 0) {
                        System.out.println("[COLLECTION] " + url + " → " + added + " products mới");
                    }
                    if (visitedDetails.size() >= maxProducts) break;

                    // TỐI ƯU: Chỉ khám phá collections khi cần (đã đủ products thì skip menu scan)
                    if (visitedPages.size() <= 20 && toVisit.size() < 150) {
                        // Click dropdown nhanh
                        List<ElementHandle> dropdownToggles = page.querySelectorAll(".uael-menu-toggle, .sub-arrow");
                        for (ElementHandle toggle : dropdownToggles) {
                            try {
                                if (toggle.isVisible()) {
                                    toggle.click();
                                    page.waitForTimeout(30); // Giảm xuống 30ms
                                }
                            } catch (Exception ignored) {}
                        }
                        
                        // Tìm collection links từ menu
                        List<ElementHandle> menuLinks = page.querySelectorAll("nav a[href], header a[href], .uael-submenu a[href]");
                        String[] keywords = {"product-category", "shop", "collection", "league", "premier", "ligue", "serie", 
                                           "bundesliga", "liga-mx", "mls", "retro", "women", "kids", "sale", "limited", 
                                           "international", "champions", "long-sleeve", "pre-match"};
                        for (ElementHandle a : menuLinks) {
                            try {
                                String href = a.getAttribute("href");
                                if (href == null || !sameHost(originHost, href)) continue;
                                String lower = href.toLowerCase();
                                boolean isCollection = java.util.Arrays.stream(keywords).anyMatch(lower::contains);
                                if (isCollection && !visitedPages.contains(href) && !toVisit.contains(href)) {
                                    toVisit.add(href);
                                    if (toVisit.size() >= 200) break;
                                }
                            } catch (Exception ignored) {}
                        }
                    }
                } catch (Exception e) {
                    System.out.println("[WARN] Không thể xử lý trang: " + url + ", err=" + e.getMessage());
                }
            }

            // Sau khi gom xong tất cả URLs, crawl song song
            System.out.println("[DEBUG] Đã gom được " + visitedDetails.size() + " URLs sản phẩm. Bắt đầu crawl song song...");
            List<String> detailUrls = new ArrayList<>(visitedDetails);
            List<ProductRawData> parallelResults = scrapeDetailPagesParallel(browser, detailUrls, cfg, maxProducts);
            productList.addAll(parallelResults);

            browser.close();
        } catch (Exception e) {
            System.out.println("[ERROR] Deep Playwright crawl fail: " + e.getMessage());
        }
        System.out.println("[DEBUG] Deep crawl trả về tổng cộng: " + productList.size() + " sản phẩm, duyệt " + visitedPages.size() + " trang.");
        return productList;
    }

    private boolean sameHost(String originHost, String otherUrl) {
        try {
            return originHost != null && originHost.equalsIgnoreCase(getHost(otherUrl));
        } catch (Exception e) {
            return false;
        }
    }

    private String getHost(String url) {
        try {
            java.net.URI u = java.net.URI.create(url);
            return u.getHost();
        } catch (Exception e) {
            return null;
        }
    }

    // Crawl song song nhiều product detail pages - SỬA: Mỗi thread tạo Playwright + Browser riêng (THREAD-SAFE hoàn toàn)
    private List<ProductRawData> scrapeDetailPagesParallel(Browser browser, List<String> detailUrls, SelectorConfig cfg, int maxProducts) {
        List<ProductRawData> allResults = Collections.synchronizedList(new ArrayList<>());
        // Tăng số thread lên để tận dụng CPU mạnh - có thể điều chỉnh tùy máy
        int maxConcurrent = 20; // Tăng lên 20 threads để crawl CỰC NHANH với máy mạnh
        
        ExecutorService executor = Executors.newFixedThreadPool(maxConcurrent);
        AtomicInteger completed = new AtomicInteger(0);
        Semaphore semaphore = new Semaphore(maxConcurrent);
        
        List<CompletableFuture<Void>> futures = detailUrls.stream()
            .limit(maxProducts)
            .map(url -> CompletableFuture.runAsync(() -> {
                Playwright playwright = null;
                Browser threadBrowser = null;
                BrowserContext context = null;
                Page page = null;
                try {
                    semaphore.acquire(); // Giới hạn số concurrent
                    // CRITICAL: Mỗi thread phải tạo Playwright + Browser + Context riêng (Playwright Java không thread-safe)
                    playwright = Playwright.create();
                    threadBrowser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true));
                    context = threadBrowser.newContext();
                    page = context.newPage();
                    try {
                        List<ProductRawData> result = scrapeDetailPage(page, url, cfg);
                        if (result != null && !result.isEmpty()) {
                            allResults.addAll(result);
                        }
                        int done = completed.incrementAndGet();
                        if (done % 20 == 0 || done == detailUrls.size()) {
                            System.out.println("[PARALLEL] Đã crawl " + done + "/" + detailUrls.size() + " sản phẩm (thành công: " + allResults.size() + ")");
                        }
                    } finally {
                        // Đóng page, context, browser và playwright theo thứ tự ngược
                        if (page != null) {
                            try {
                                page.close();
                            } catch (Exception ignored) {}
                        }
                        if (context != null) {
                            try {
                                context.close();
                            } catch (Exception ignored) {}
                        }
                        if (threadBrowser != null) {
                            try {
                                threadBrowser.close();
                            } catch (Exception ignored) {}
                        }
                        if (playwright != null) {
                            try {
                                playwright.close();
                            } catch (Exception ignored) {}
                        }
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (Exception e) {
                    System.out.println("[ERROR] Parallel crawl fail cho: " + url + ", err=" + e.getClass().getSimpleName() + ": " + e.getMessage());
                } finally {
                    semaphore.release();
                }
            }, executor))
            .collect(Collectors.toList());
        
        // Đợi tất cả hoàn thành
        try {
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
        } finally {
            executor.shutdown();
            try {
                executor.awaitTermination(30, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        
        System.out.println("[PARALLEL] Hoàn thành crawl song song: " + allResults.size() + " sản phẩm từ " + detailUrls.size() + " URLs");
        return allResults;
    }

    private List<ProductRawData> scrapeDetailPage(Page page, String detailUrl, SelectorConfig cfg) {
        List<ProductRawData> out = new ArrayList<>();
        try {
            // Set timeout ngắn hơn để tránh block quá lâu - tối ưu cho nhiều threads
            page.setDefaultNavigationTimeout(8000); // Giảm xuống 8 giây
            page.setDefaultTimeout(5000); // Giảm xuống 5 giây cho các operations
            
            page.navigate(detailUrl);
            // Dùng DOMCONTENTLOADED thay vì NETWORKIDLE để nhanh hơn
            page.waitForLoadState(LoadState.DOMCONTENTLOADED);
            // Không wait thêm, nhanh hơn
            String name = "", price = "", originalPrice = "", desc = "", sku = "", cat = "";
            List<String> imgs = new ArrayList<>();
            List<String> variants = new ArrayList<>();

            // Name
            ElementHandle nameEl = page.querySelector(cfg.name);
            if (nameEl != null) name = nameEl.innerText();
            // Price: ưu tiên ins (giá giảm), sau đó amount thường; loại del
            String priceText = safeText(page.querySelector(".summary .price ins .woocommerce-Price-amount bdi"));
            String originalText = safeText(page.querySelector(".summary .price del .woocommerce-Price-amount bdi"));
            if (priceText == null || priceText.isBlank()) priceText = safeText(page.querySelector(".summary .price .woocommerce-Price-amount bdi"));
            // loại bỏ ký tự tiền tệ không cần thiết giữ nguyên để Normalizer xử lý
            if (priceText != null) price = priceText.trim();
            if (originalText != null) originalPrice = originalText.trim();
            // Description: ưu tiên text có xuống dòng từ tab mô tả chi tiết
            String descText = safeText(page.querySelector("#tab-description, .woocommerce-Tabs-panel--description"));
            if (descText == null || descText.isBlank()) descText = safeText(page.querySelector(cfg.desc));
            if (descText != null) desc = descText.trim();
            // Images: lấy link full-size từ thẻ a
            for (ElementHandle a : page.querySelectorAll(".woocommerce-product-gallery__image a[href]")) {
                String href = a.getAttribute("href");
                String full = normalizeImageUrl(href);
                if (full != null && full.length() > 10 && !imgs.contains(full)) imgs.add(full);
            }
            // Fallback: lấy từ img src nếu không có a
            if (imgs.isEmpty()) {
                for (ElementHandle img : page.querySelectorAll(cfg.image)) {
                    String u = normalizeImageUrl(img.getAttribute("src"));
                    if (u != null && u.length() > 10 && !imgs.contains(u)) imgs.add(u);
                }
            }
            List<ElementHandle> optionGroups = page.querySelectorAll(cfg.optionGroup);
            for (ElementHandle grp : optionGroups) {
                for (ElementHandle opt : grp.querySelectorAll(cfg.optionValue)) {
                    String txt = opt.innerText();
                    if (txt != null && !txt.trim().equals("") && !txt.trim().equals("Choose an option")) variants.add(txt);
                }
            }
            // Woo attribute swatches: lấy từ ul.variable-items-wrapper
            for (ElementHandle li : page.querySelectorAll("ul.variable-items-wrapper li[data-value]")) {
                try {
                    String val = li.getAttribute("data-value");
                    String txt = li.innerText();
                    String v = (val != null && !val.isBlank()) ? val : txt;
                    if (v != null) {
                        v = v.trim();
                        if (!v.isEmpty() && !v.equalsIgnoreCase("choose an option") && !variants.contains(v)) {
                            variants.add(v);
                        }
                    }
                } catch (Exception ignored) {}
            }
            // SKU & Category
            ElementHandle skuEl = page.querySelector(cfg.sku);
            if (skuEl != null) sku = skuEl.innerText();
            ElementHandle catEl = page.querySelector(".posted_in a, .product_meta .posted_in a, " + cfg.category);
            if (catEl != null) cat = catEl.innerText();

            out.add(new ProductRawData(name, price, originalPrice, imgs, desc, variants, sku, cat, detailUrl));
        } catch (Exception e) {
            System.out.println("[ERROR] Crawl detail: " + detailUrl + ": " + e.getMessage());
        }
        return out;
    }

    private String normalizeImageUrl(String url) {
        if (url == null) return null;
        // Loại hậu tố kích thước phổ biến của WP (-600x600, -768x768, v.v.)
        return url.replaceAll("-\\d+x\\d+(?=\\.(jpg|jpeg|png|webp)$)", "");
    }
    
    private String normalizeUrl(String url) {
        if (url == null) return null;
        // Loại bỏ query parameters và fragment để tránh duplicate
        return url.split("\\?")[0].split("#")[0].trim();
    }

    private String safeText(ElementHandle el) {
        try { return el != null ? el.innerText() : null; } catch (Exception e) { return null; }
    }
}
