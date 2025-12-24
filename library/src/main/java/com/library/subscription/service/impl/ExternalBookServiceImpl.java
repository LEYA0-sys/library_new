package com.library.subscription.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.library.subscription.entity.Book;
import com.library.subscription.mapper.BookMapper;
import com.library.subscription.service.ExternalBookService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.util.StringUtils;

import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.CompletableFuture;

/**
 * 一个非常轻量的 ExternalBookService 实现，优先使用 Open Library API 实时抓取书目并导入。
 * 注意：此实现偏向易用性和兼容性，适合快速集成。生产可考虑更严格的错误与并发控制。
 */
@Service
public class ExternalBookServiceImpl implements ExternalBookService {

    private static final Logger logger = LoggerFactory.getLogger(ExternalBookServiceImpl.class);

    @Autowired
    private BookMapper bookMapper;

    private static final String OPENLIB_SEARCH = "https://openlibrary.org/search.json?q=";
    private static final String COVER_BY_OLID = "https://covers.openlibrary.org/b/olid/%s-M.jpg";
    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final ObjectMapper mapper = new ObjectMapper();

    @Value("${upload.path}")
    private String uploadPath;

    private static final int DOWNLOAD_RETRIES = 2;
    private static final int CONNECT_TIMEOUT_MS = 5000;
    private static final int READ_TIMEOUT_MS = 5000;

    @Override
    public Book fetchAndImportByKeyword(String keyword) {
        try {
            String q = java.net.URLEncoder.encode(keyword, "UTF-8");
            String url = OPENLIB_SEARCH + q + "&limit=1";
            // call Open Library
            String json = httpGet(url);
            if (json == null || json.isEmpty()) return null;

            JsonNode root = mapper.readTree(json);
            JsonNode docs = root.path("docs");
            if (!docs.isArray() || docs.size() == 0) return null;
            JsonNode doc = docs.get(0);

            String title = doc.path("title").asText(null);
            String author = null;
            if (doc.has("author_name") && doc.get("author_name").isArray() && doc.get("author_name").size() > 0) {
                author = doc.get("author_name").get(0).asText(null);
            }
            String[] isbnCandidates = null;
            if (doc.has("isbn") && doc.get("isbn").isArray()) {
                isbnCandidates = mapper.convertValue(doc.get("isbn"), String[].class);
            }
            String coverEdition = doc.path("cover_edition_key").asText(null);
            String[] editionKeys = null;
            if (doc.has("edition_key") && doc.get("edition_key").isArray()) {
                editionKeys = mapper.convertValue(doc.get("edition_key"), String[].class);
            }

            if (!StringUtils.hasText(title)) return null;
            if (!StringUtils.hasText(author)) author = "未知";

            Book book = new Book();
            book.setBookName(title);
            book.setAuthor(author);
            if (isbnCandidates != null && isbnCandidates.length > 0) {
                book.setBookCode("ISBN:" + isbnCandidates[0]);
            } else if (StringUtils.hasText(coverEdition)) {
                book.setBookCode("OL:" + coverEdition);
            } else if (editionKeys != null && editionKeys.length > 0) {
                book.setBookCode("OL:" + editionKeys[0]);
            } else {
                book.setBookCode("OL:" + System.currentTimeMillis());
            }

            String now = LocalDateTime.now().format(DTF);
            book.setCreateTime(now);
            book.setUpdateTime(now);
            book.setStatus("available");
            book.setBorrowCount(0);

            // 插入之前去重
            QueryWrapper<Book> qw = new QueryWrapper<>();
            qw.eq("book_name", title).eq("author", author).last("LIMIT 1");
            Book exist = bookMapper.selectOne(qw);
            if (exist != null) return exist;

            // cover 下载优先级
            String olid = coverEdition != null ? coverEdition : (editionKeys != null && editionKeys.length > 0 ? editionKeys[0] : null);
            String coverUrl = null;
            if (olid != null) coverUrl = String.format(COVER_BY_OLID, olid);

            if (coverUrl != null) {
                try {
                    String filename = saveCoverFromUrl(coverUrl);
                    if (filename != null) {
                        book.setCover("/api/upload/files/" + filename);
                    }
                } catch (Exception ignore) {
                }
            }

            bookMapper.insert(book);
            return book;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    private String httpGet(String urlStr) throws Exception {
        int attempts = 0;
        while (attempts < 3) {
            attempts++;
            HttpURLConnection conn = null;
            try {
                URL url = new URL(urlStr);
                conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
                conn.setReadTimeout(READ_TIMEOUT_MS);
                conn.setRequestMethod("GET");
                int code = conn.getResponseCode();
                if (code >= 200 && code < 300) {
                    try (InputStream in = conn.getInputStream()) {
                        return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                    }
                } else {
                    logger.warn("httpGet returned status {} for {} (attempt {})", code, urlStr, attempts);
                }
            } catch (Exception ex) {
                logger.warn("httpGet attempt {} failed for {}: {}", attempts, urlStr, ex.getMessage());
                if (attempts >= 3) throw ex; // rethrow on final attempt so callers can observe
            } finally {
                try { if (conn != null) conn.disconnect(); } catch (Exception ignore) {}
            }
            try { Thread.sleep(100L * attempts); } catch (InterruptedException ignore) {}
        }
        return null;
    }

    private String extractFirst(String json, String marker) {
        try {
            int idx = json.indexOf(marker);
            if (idx < 0) return null;
            int start = idx + marker.length();
            // find end quote or bracket
            int end = json.indexOf(marker.endsWith("[") ? ']' : '"', start);
            if (end < 0) {
                // try simpler parse: take until next comma
                end = json.indexOf(',', start);
                if (end < 0) end = Math.min(json.length(), start + 100);
            }
            String sub = json.substring(start, end).replaceAll("[\\\"\]]", "").trim();
            // if it's an array entry like ["Name"], try to extract first quoted string
            if (sub.startsWith("\"")) {
                int s = sub.indexOf('"') + 1;
                int e = sub.indexOf('"', s);
                if (e > s) return sub.substring(s, e);
            }
            return sub.replaceAll("\\\\/", "/");
        } catch (Exception e) {
            return null;
        }
    }

    private String saveCoverFromUrl(String coverUrl) {
        return downloadAndCacheCover(coverUrl);
    }

    /**
     * 下载远程图片并缓存到 uploadPath，使用 URL 的 SHA-1 摘要作为文件名（保留扩展名）。
     * 如果缓存已存在则直接返回缓存文件名。
     */
    public String downloadAndCacheCover(String coverUrl) {
        if (coverUrl == null || coverUrl.isBlank()) return null;
        try {
            String ext = "jpg";
            String lower = coverUrl.toLowerCase();
            if (lower.contains(".png")) ext = "png";
            else if (lower.contains(".webp")) ext = "webp";
            else if (lower.contains(".gif")) ext = "gif";

            // compute SHA-1 of URL for stable filename
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-1");
            byte[] digest = md.digest(coverUrl.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b));
            String name = "cover_" + sb.toString() + "." + ext;

            String userDir = System.getProperty("user.dir");
            Path base = Paths.get(uploadPath);
            Path resolvedBase = base.isAbsolute() ? base : Paths.get(userDir).resolve(base);
            File baseDir = resolvedBase.toFile();
            if (!baseDir.exists()) baseDir.mkdirs();

            Path out = resolvedBase.resolve(name);
            if (Files.exists(out) && Files.isRegularFile(out)) {
                return name; // already cached
            }

            int attempts = 0;
            while (attempts <= DOWNLOAD_RETRIES) {
                attempts++;
                HttpURLConnection conn = null;
                try {
                    URL url = new URL(coverUrl);
                    conn = (HttpURLConnection) url.openConnection();
                    conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
                    conn.setReadTimeout(READ_TIMEOUT_MS);
                    conn.setRequestMethod("GET");
                    int code = conn.getResponseCode();
                    if (code >= 200 && code < 300) {
                        String contentType = conn.getContentType();
                        if (contentType != null) {
                            String ct = contentType.toLowerCase();
                            if (ct.contains("png")) ext = "png";
                            else if (ct.contains("webp")) ext = "webp";
                            else if (ct.contains("gif")) ext = "gif";
                            else if (ct.contains("jpeg") || ct.contains("jpg")) ext = "jpg";
                        }
                        // if ext changed after contentType, adjust filename
                        if (!out.toString().endsWith("." + ext)) {
                            name = "cover_" + sb.toString() + "." + ext;
                            out = resolvedBase.resolve(name);
                        }

                        try (InputStream in = conn.getInputStream()) {
                            Files.copy(in, out, StandardCopyOption.REPLACE_EXISTING);
                        }
                        return name;
                    } else {
                        // non-success, retry
                        logger.warn("Download returned {} for {} (attempt {})", code, coverUrl, attempts);
                    }
                } catch (Exception ex) {
                    logger.warn("Download attempt {} failed for {}", attempts, coverUrl, ex);
                } finally {
                    try { if (conn != null) conn.disconnect(); } catch (Exception ignore) {}
                }
                // brief backoff
                try { Thread.sleep(200L * attempts); } catch (InterruptedException ignore) {}
            }
        } catch (Exception e) {
            logger.warn("downloadAndCacheCover failed for {}: {}", coverUrl, e.getMessage());
        }
        return null;
    }

    @Async
    @Override
    public CompletableFuture<Book> fetchAndImportByKeywordAsync(String keyword) {
        Book b = fetchAndImportByKeyword(keyword);
        return CompletableFuture.completedFuture(b);
    }

}