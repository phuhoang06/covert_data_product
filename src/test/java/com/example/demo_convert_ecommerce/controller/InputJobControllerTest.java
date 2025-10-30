package com.example.demo_convert_ecommerce.controller;

import com.example.demo_convert_ecommerce.model.ProductDTO;
import com.example.demo_convert_ecommerce.model.ProductRawData;
import com.example.demo_convert_ecommerce.model.ProfileResult;
import com.example.demo_convert_ecommerce.service.ProductExtractorService;
import com.example.demo_convert_ecommerce.service.ProductNormalizerService;
import com.example.demo_convert_ecommerce.service.SiteProfilerService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Arrays;
import java.util.Collections;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.assertj.core.api.Assertions.assertThat;

@WebMvcTest(InputJobController.class)
public class InputJobControllerTest {
    @Autowired
    private MockMvc mockMvc;
    @MockBean
    private SiteProfilerService siteProfilerService;
    @MockBean
    private ProductExtractorService productExtractorService;
    @MockBean
    private ProductNormalizerService productNormalizerService;

    @Test
    void testConvertProducts_success() throws Exception {
        String url = "https://example.com";
        ProfileResult profile = new ProfileResult("Shopify", "API", url + "/products.json");
        ProductRawData raw = new ProductRawData("TitleA", "199.99", Collections.singletonList("https://img.png"), "<b>desc</b>", Collections.emptyList(), "SKU1", "Cat1", url+"/product/1");
        ProductDTO dto = new ProductDTO("TitleA", 199.99, "desc", Collections.singletonList("https://img.png"), "SKU1", "Cat1");

        Mockito.when(siteProfilerService.profileSite(url)).thenReturn(profile);
        Mockito.when(productExtractorService.extractProducts(profile, url)).thenReturn(Collections.singletonList(raw));
        Mockito.when(productNormalizerService.normalize(raw)).thenReturn(dto);

        MvcResult res = mockMvc.perform(post("/api/convert").param("sourceUrl", url))
                .andExpect(status().isOk()).andReturn();
        String body = res.getResponse().getContentAsString();
        assertThat(body).contains("TitleA").contains("199.99").contains("desc");
    }

    @Test
    void testConvertProducts_invalidUrl() throws Exception {
        mockMvc.perform(post("/api/convert").param("sourceUrl", "foo"))
                .andExpect(status().isBadRequest());
    }
}
