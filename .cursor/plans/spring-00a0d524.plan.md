<!-- 00a0d524-10aa-47f3-ad88-78420530ee9c d88a6a08-7ca4-4a96-a881-da135b047970 -->
# Flow triển khai Demo Product Data Convert cho BurgerShop chuẩn

## Mục tiêu

Tạo API Spring Boot nhận URL, tự động nhận diện site type, crawl list sản phẩm và chuẩn hóa trả về ProductDTO.

## Thành phần chính:

1. InputJobController (API POST nhận URL)
2. SiteProfilerService (nhận diện loại site, mode crawl)
3. ProductExtractorService (crawl/scrape sản phẩm)
4. ProductNormalizerService (chuẩn hóa dữ liệu về ProductDTO chuẩn BurgerShop)
5. Model/DTO cho các tầng trên

## File dự kiến sẽ tạo

- controller/InputJobController.java
- service/SiteProfilerService.java
- service/ProductExtractorService.java
- service/ProductNormalizerService.java
- model/{ProfileResult.java, ProductRawData.java, ProductDTO.java, JobInfo.java}
- Cấu hình WebClient, Playwright (nếu cần)

Tất cả xử lý kỹ thuật backend, không liên quan UI, queue hay approval.

### To-dos

- [ ] Tạo InputJobController nhận endpoint POST, validate URL, forward flow.
- [ ] Tạo SiteProfilerService phân tích URL/meta/HTML để xác định loại site, mode crawl, endpoint.
- [ ] Tạo ProductExtractorService crawl theo API hoặc DOM qua Playwright.
- [ ] Tạo ProductNormalizerService mapping dữ liệu về ProductDTO chuẩn.
- [ ] Định nghĩa class model: JobInfo, ProfileResult, ProductRawData, ProductDTO.
- [ ] Kết nối Service và Controller thành quy trình tổng.
- [ ] Cài đặt WebClient/Playwright, cấu hình trong Spring Boot.
- [ ] Viết test đảm bảo tất cả flow hoạt động đúng.