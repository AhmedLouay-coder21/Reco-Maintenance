package com.Reco.backend.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Serves the single-page app's entry point for browser deep links.
 *
 * Without these mappings, /about, /products, /product, /payment, /dashboard
 * and /login have no handler. WebConfig then dispatches them to the 404 error
 * page, which renders index.html but keeps HTTP status 404. The browser shows
 * the right view, but crawlers and uptime probes see a broken URL.
 *
 * These GET mappings match first and forward to /index.html with status 200;
 * the browser router then draws the requested page. Every backend route stays
 * under /api/v1 and is unaffected.
 */
@Controller
public class SpaForwardController {

    @GetMapping({
        "/about",
        "/products",
        "/product",
        "/payment",
        "/dashboard",
        "/login"
    })
    public String spaEntryPoint() {
        return "forward:/index.html";
    }
}
