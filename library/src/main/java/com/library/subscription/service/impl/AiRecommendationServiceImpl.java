package com.library.subscription.service.impl;

import com.library.subscription.entity.Book;
import com.library.subscription.mapper.BorrowMapper;
import com.library.subscription.mapper.UserMapper;
import com.library.subscription.entity.Borrow;
import com.library.subscription.entity.User;
import com.library.subscription.service.AiRecommendationService;
import com.library.subscription.service.ExternalBookService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * 一个简单的基于用户借阅与评论关键词提取的推荐导入实现。
 * 注意：这是可扩展的骨架，生产可以替换为真正的 AI 接口（DeepSeek/OpenAI 等）。
 */
@Service
public class AiRecommendationServiceImpl implements AiRecommendationService {
    private static final Logger logger = LoggerFactory.getLogger(AiRecommendationServiceImpl.class);

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private BorrowMapper borrowMapper;

    @Autowired
    private ExternalBookService externalBookService;

    @Value("${ai.deepseek.api-key:}")
    private String deepseekApiKey;

    @Value("${ai.deepseek.api-url:https://api.deepseek.com/v1/chat/completions}")
    private String deepseekApiUrl;

    @Value("${ai.deepseek.model:deepseek-chat}")
    private String deepseekModel;

    @Value("${ai.request.timeout:30000}")
    private int deepseekTimeout;

    @Value("${ai.request.max-tokens:300}")
    private int deepseekMaxTokens;

    @Value("${ai.request.temperature:0.7}")
    private double deepseekTemperature;

    private final ObjectMapper mapper = new ObjectMapper();

    private static final Set<String> STOPWORDS = Set.of(
            "的","了","和","是","在","与","及","我","你","他","她","它","我们","一本","这本","一个"
    );

    @Async
    @Override
    public CompletableFuture<Void> analyzeAndImportForUserAsync(Long userId) {
        try {
            // 简单示例：统计用户借阅书名/书籍标题中出现的词频，取 top3 作为查询关键词
            List<Borrow> borrows = borrowMapper.getUserBorrowList(userId, null);
            Map<String, Integer> freq = new HashMap<>();
            for (Borrow b : borrows) {
                addTokens(b.getBookName(), freq);
            }

            // fallback: if no history, skip
            if (freq.isEmpty()) {
                logger.debug("No borrow history for user {} -> skip ai recommendation", userId);
                return CompletableFuture.completedFuture(null);
            }

            List<String> keywords = freq.entrySet().stream()
                    .sorted((a, b) -> b.getValue() - a.getValue())
                    .limit(5)
                    .map(Map.Entry::getKey)
                    .collect(Collectors.toList());

            // 如果配置了 DeepSeek Key，则调用 DeepSeek 获取结构化推荐；否则按关键词直接导入
            List<Map<String, String>> recs = null;
            if (deepseekApiKey != null && !deepseekApiKey.isBlank()) {
                try {
                    recs = queryDeepSeekRecommendations(keywords);
                } catch (Exception e) {
                    logger.warn("DeepSeek recommendation failed, falling back to keyword import: {}", e.getMessage());
                }
            }

            if (recs != null && !recs.isEmpty()) {
                for (Map<String, String> r : recs) {
                    String title = r.getOrDefault("title", r.getOrDefault("name", null));
                    if (title == null || title.isBlank()) continue;
                    try {
                        Book book = externalBookService.fetchAndImportByKeyword(title);
                        if (book != null) logger.info("Imported recommendation for user {} via AI: {}", userId, book.getBookName());
                        Thread.sleep(200);
                    } catch (Exception e) {
                        logger.warn("AI import failed for {}: {}", title, e.getMessage());
                    }
                }
            } else {
                for (String kw : keywords) {
                    try {
                        Book book = externalBookService.fetchAndImportByKeyword(kw);
                        if (book != null) logger.info("Imported recommendation for user {} via keyword: {}", userId, book.getBookName());
                        Thread.sleep(200); // 小间隔，避免请求过快
                    } catch (Exception e) {
                        logger.warn("recommend import failed for {}: {}", kw, e.getMessage());
                    }
                }
            }

            return CompletableFuture.completedFuture(null);
        } catch (Exception e) {
            logger.error("analyzeAndImportForUserAsync error", e);
            return CompletableFuture.completedFuture(null);
        }
    }

    @Async
    @Override
    public CompletableFuture<Void> analyzeAndImportForAllUsersAsync() {
        try {
            List<User> users = userMapper.selectList(null);
            for (User u : users) {
                if (u == null || u.getId() == null) continue;
                analyzeAndImportForUserAsync(u.getId());
            }
        } catch (Exception e) {
            logger.error("analyzeAndImportForAllUsersAsync error", e);
        }
        return CompletableFuture.completedFuture(null);
    }

    private void addTokens(Object textObj, Map<String, Integer> freq) {
        if (textObj == null) return;
        String text = String.valueOf(textObj).replaceAll("[\\p{Punct}\\s]+", " ").trim();
        if (text.isBlank()) return;
        String[] tokens = text.split(" ");
        for (String t : tokens) {
            if (t.length() <= 1) continue;
            if (STOPWORDS.contains(t)) continue;
            freq.put(t, freq.getOrDefault(t, 0) + 1);
        }
    }

    /**
     * 使用 DeepSeek API 生成结构化的书目推荐。
     * 返回的每个 Map 应包含 `title` 和可选的 `author` 字段。
     */
    private List<Map<String, String>> queryDeepSeekRecommendations(List<String> keywords) throws Exception {
        if (keywords == null || keywords.isEmpty()) return Collections.emptyList();

        String prompt = String.format("请基于以下关键词推荐最多5本中文图书（按用户兴趣排序）：%s。\n只返回一个 JSON 数组，每项包含 title 和 author 字段，例如：[{\"title\":\"...\",\"author\":\"...\"}]，不要输出其它文字。", String.join(", ", keywords));

        // 构建请求体（兼容 OpenAI ChatCompletions 格式）
        Map<String, Object> body = new HashMap<>();
        body.put("model", deepseekModel == null ? "deepseek-chat" : deepseekModel);
        List<Map<String, String>> messages = new ArrayList<>();
        Map<String, String> m = new HashMap<>();
        m.put("role", "user");
        m.put("content", prompt);
        messages.add(m);
        body.put("messages", messages);
        body.put("max_tokens", deepseekMaxTokens);
        body.put("temperature", deepseekTemperature);

        String reqJson = mapper.writeValueAsString(body);

        URL url = new URL(deepseekApiUrl);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(deepseekTimeout);
        conn.setReadTimeout(deepseekTimeout);
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
        if (deepseekApiKey != null && !deepseekApiKey.isBlank()) {
            conn.setRequestProperty("Authorization", "Bearer " + deepseekApiKey);
        }

        try (OutputStream os = conn.getOutputStream()) {
            os.write(reqJson.getBytes(StandardCharsets.UTF_8));
            os.flush();
        }

        int code = conn.getResponseCode();
        InputStream is = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
        String resp = new String(is.readAllBytes(), StandardCharsets.UTF_8);

        // 解析返回内容，优先使用 choices[0].message.content 或 choices[0].text
        try {
            JsonNode root = mapper.readTree(resp);
            JsonNode content = null;
            if (root.has("choices") && root.get("choices").isArray() && root.get("choices").size() > 0) {
                JsonNode c0 = root.get("choices").get(0);
                if (c0.has("message") && c0.get("message").has("content")) {
                    content = c0.get("message").get("content");
                } else if (c0.has("text")) {
                    content = c0.get("text");
                }
            }

            if (content == null) {
                // 无法解析，返回空
                logger.debug("DeepSeek response unrecognized: {}", resp);
                return Collections.emptyList();
            }

            String text = content.isTextual() ? content.asText() : content.toString();

            // 尝试直接解析为 JSON 数组
            try {
                JsonNode arr = mapper.readTree(text);
                if (arr.isArray()) {
                    List<Map<String, String>> out = new ArrayList<>();
                    for (JsonNode it : arr) {
                        Map<String, String> mapp = new HashMap<>();
                        if (it.has("title")) mapp.put("title", it.get("title").asText(null));
                        if (it.has("author")) mapp.put("author", it.get("author").asText(null));
                        out.add(mapp);
                    }
                    return out;
                }
            } catch (Exception ignore) {
                // 继续到下方的容错解析
            }

            // 容错解析：尝试按行提取 "标题 - 作者" 的格式
            List<Map<String, String>> fallback = new ArrayList<>();
            String[] lines = text.split("\\r?\\n");
            for (String line : lines) {
                String s = line.trim();
                if (s.isBlank()) continue;
                String title = s;
                String author = null;
                if (s.contains(" - ")) {
                    String[] parts = s.split(" - ", 2);
                    title = parts[0].trim();
                    author = parts[1].trim();
                }
                Map<String, String> map = new HashMap<>();
                map.put("title", title);
                if (author != null) map.put("author", author);
                fallback.add(map);
            }
            return fallback;
        } catch (Exception e) {
            logger.warn("Failed to parse DeepSeek response: {}", e.getMessage());
            return Collections.emptyList();
        } finally {
            conn.disconnect();
        }
    }
}
