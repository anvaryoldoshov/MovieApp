package com.example.movieapp.controller;

import com.example.movieapp.entities.Series;
import com.example.movieapp.entities.SubscriptionPlan;
import com.example.movieapp.repository.SeriesRepo;
import com.example.movieapp.repository.SubscriptionPlanRepo;
import com.example.movieapp.service.SeriesService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Deep link: https://tarixiykinolar.uz/s/{seriesId} va /p/{planId}.
 * Ilova o'rnatilgan bo'lsa Android havolani to'g'ridan-to'g'ri ilovada ochadi (App Links,
 * /.well-known/assetlinks.json orqali tasdiqlanadi). O'rnatilmagan bo'lsa shu sahifa ochiladi:
 * Telegram uchun rasm/sarlavha (Open Graph) va "Ilovada ochish" / Play Market tugmalari.
 */
@RestController
@RequiredArgsConstructor
public class DeepLinkController {

    private final SeriesRepo seriesRepo;
    private final SubscriptionPlanRepo subscriptionPlanRepo;

    @Value("${app.android.package:com.nuriddin.tarixiy_filmlar}")
    private String androidPackage;

    /** Vergul bilan: Play "App signing key" (Play'dan o'rnatilganlar) va upload kaliti (test APK'lar) SHA-256. */
    @Value("${app.android.sha256-fingerprints:2F:49:5B:E4:0E:A3:D4:91:97:0E:C2:FE:F2:E8:F4:39:29:50:15:03:A2:9F:96:DA:72:F6:53:55:51:3B:FD:B7,FC:5A:62:B7:C8:8C:71:26:71:07:A6:5A:62:AA:35:55:61:81:CB:B7:23:1D:24:8E:E2:13:0B:61:D7:05:4D:FF}")
    private String fingerprints;

    @Value("${app.base-url:https://api.tarixiykinolar.uz}")
    private String apiBaseUrl;

    @Value("${app.share-host:tarixiykinolar.uz}")
    private String shareHost;

    @GetMapping(value = "/.well-known/assetlinks.json", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<Map<String, Object>>> assetLinks() {
        List<String> sha = Arrays.stream(fingerprints.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        Map<String, Object> entry = Map.of(
                "relation", List.of("delegate_permission/common.handle_all_urls"),
                "target", Map.of(
                        "namespace", "android_app",
                        "package_name", androidPackage,
                        "sha256_cert_fingerprints", sha
                )
        );
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic())
                .body(List.of(entry));
    }

    @GetMapping(value = "/s/{id}", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> series(@PathVariable Long id) {
        Series s = seriesRepo.findById(id)
                .filter(x -> SeriesService.VISIBLE_STATUSES.contains(x.getStatus()))
                .orElse(null);
        String title = s != null && s.getTitle() != null ? s.getTitle() : "Tarixiy Kinolar";
        String image = s != null ? absoluteImage(s.getImagePath()) : apiBaseUrl + "/logo.png";
        return page(title, "Tarixiy Kinolar ilovasida tomosha qiling", image, "/s/" + id);
    }

    @GetMapping(value = "/p/{id}", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> plan(@PathVariable Long id) {
        SubscriptionPlan p = subscriptionPlanRepo.findById(id).filter(SubscriptionPlan::isActive).orElse(null);
        String title = p != null ? p.getName() : "Tarixiy Kinolar";
        String desc = p != null && p.getDescription() != null && !p.getDescription().isBlank()
                ? p.getDescription()
                : "Premium tarif — Tarixiy Kinolar ilovasida";
        return page(title, desc, apiBaseUrl + "/logo.png", "/p/" + id);
    }

    private String absoluteImage(String path) {
        if (path == null || path.isBlank()) return apiBaseUrl + "/logo.png";
        if (path.startsWith("http")) return path;
        return apiBaseUrl + (path.startsWith("/") ? path : "/" + path);
    }

    private ResponseEntity<String> page(String title, String description, String image, String path) {
        String playUrl = "https://play.google.com/store/apps/details?id=" + androidPackage;
        String intentUrl = "intent://" + shareHost + path + "#Intent;scheme=https;package=" + androidPackage
                + ";S.browser_fallback_url=" + URLEncoder.encode(playUrl, StandardCharsets.UTF_8) + ";end";
        String t = HtmlUtils.htmlEscape(title);
        String d = HtmlUtils.htmlEscape(description);
        String img = HtmlUtils.htmlEscape(image);
        String url = HtmlUtils.htmlEscape("https://" + shareHost + path);
        String html = """
                <!doctype html>
                <html lang="uz">
                <head>
                <meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <title>%1$s — Tarixiy Kinolar</title>
                <meta name="description" content="%2$s">
                <meta property="og:type" content="video.tv_show">
                <meta property="og:site_name" content="Tarixiy Kinolar">
                <meta property="og:title" content="%1$s">
                <meta property="og:description" content="%2$s">
                <meta property="og:image" content="%3$s">
                <meta property="og:url" content="%4$s">
                <meta name="twitter:card" content="summary_large_image">
                <style>
                  body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;
                       background:#0B0D0E;color:#fff;font-family:system-ui,-apple-system,Segoe UI,Roboto,sans-serif}
                  .card{max-width:360px;width:100%%;padding:28px 22px;text-align:center}
                  img{width:180px;max-height:260px;object-fit:cover;border-radius:14px;box-shadow:0 10px 40px rgba(0,0,0,.6)}
                  h1{font-size:20px;margin:18px 0 6px;color:#D4AF37}
                  p{color:#9CA3AF;font-size:14px;margin:0 0 22px;line-height:1.45}
                  a.btn{display:block;padding:14px;border-radius:12px;text-decoration:none;font-weight:700;margin-top:10px}
                  .open{background:#00875A;color:#fff}
                  .store{border:1px solid #272A30;color:#fff}
                </style>
                </head>
                <body>
                <div class="card">
                  <img src="%3$s" alt="">
                  <h1>%1$s</h1>
                  <p>%2$s</p>
                  <a class="btn open" href="%5$s">Ilovada ochish</a>
                  <a class="btn store" href="%6$s">Google Play'dan yuklab olish</a>
                </div>
                </body>
                </html>
                """.formatted(t, d, img, url, HtmlUtils.htmlEscape(intentUrl), HtmlUtils.htmlEscape(playUrl));
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(10)).cachePublic())
                .contentType(MediaType.TEXT_HTML)
                .body(html);
    }
}
