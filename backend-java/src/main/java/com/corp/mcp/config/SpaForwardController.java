package com.corp.mcp.config;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Single-port production SPA fallback: forwards Vue Router history paths
 * to /index.html when frontend-vue/dist is bundled in static/.
 */
@Controller
public class SpaForwardController {
    @GetMapping({"/", "/login", "/portal/**", "/console/**"})
    public String forwardSpa(HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
        return "forward:/index.html";
    }
}
