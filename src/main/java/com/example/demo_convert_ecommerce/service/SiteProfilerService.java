package com.example.demo_convert_ecommerce.service;

import com.example.demo_convert_ecommerce.model.ProfileResult;
import org.springframework.stereotype.Service;

@Service
public class SiteProfilerService {
    public ProfileResult profileSite(String url) {
        // Chỉ tập trung vào jerseyloco.com - trả về profile cố định
        if (url != null && url.contains("jerseyloco.com")) {
            return new ProfileResult("JerseyLoco", "DOM", url);
        }
        // Fallback nếu không phải jerseyloco.com
        return new ProfileResult("JerseyLoco", "DOM", url);
    }
}
