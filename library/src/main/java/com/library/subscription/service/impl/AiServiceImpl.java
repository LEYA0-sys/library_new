package com.library.subscription.service.impl;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.library.subscription.service.AiService;
import okhttp3.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * AI服务实现类 - DeepSeek版本
 */
@Service
public class AiServiceImpl implements AiService {

    private static final Logger log = LoggerFactory.getLogger(AiServiceImpl.class);

    @Value("${ai.deepseek.api-key}")
    private String apiKey;

    @Value("${ai.deepseek.api-url}")
    private String apiUrl;

    @Value("${ai.deepseek.model:deepseek-chat}")
    private String model;

    @Value("${ai.cache.enabled:true}")
    private boolean cacheEnabled;

    @Value("${ai.request.max-tokens:500}")
    private Integer maxTokens;

    @Value("${ai.request.temperature:0.7}")
    private Double temperature;

    @Value("${ai.request.top-p:0.95}")
    private Double topP;

    @Value("${ai.request.timeout:30000}")
    private Integer timeout;

    // 简单的内存缓存
    private final Map<Long, String> descriptionCache = new ConcurrentHashMap<>();

    // OkHttp客户端
    private OkHttpClient client;

    // Gson实例
    private final Gson gson = new Gson();

    // 初始化HTTP客户端
    private OkHttpClient getClient() {
        if (client == null) {
            client = new OkHttpClient.Builder()
                    .connectTimeout(timeout, TimeUnit.MILLISECONDS)
                    .readTimeout(timeout, TimeUnit.MILLISECONDS)
                    .writeTimeout(timeout, TimeUnit.MILLISECONDS)
                    .build();
        }
        return client;
    }

    @Override
    public String generateBookDescription(String bookName, String author) {
        try {
            log.info("开始生成图书简介 - 书名：{}，作者：{}", bookName, author);

            // 检查API Key配置
            if ("YOUR_API_KEY_HERE".equals(apiKey) || apiKey == null || apiKey.trim().isEmpty()) {
                log.warn("AI API Key未配置，返回默认提示");
                return "AI功能未配置，请在application.yml中配置DeepSeek API Key。\n" +
                        "注册地址：https://platform.deepseek.com/";
            }

            // 构建提示词
            String prompt = buildPrompt(bookName, author);

            // 调用DeepSeek API
            String result = callDeepSeekApi(prompt);

            log.info("AI生成成功，内容长度：{}", result.length());
            return result;

        } catch (Exception e) {
            log.error("调用AI生成图书简介失败", e);
            // 返回友好的错误提示
            return "AI生成简介暂时不可用，请稍后重试。错误信息：" + e.getMessage();
        }
    }

    @Override
    public String generateBookDescriptionWithCache(Long bookId, String bookName, String author) {
        // 如果启用缓存且缓存中存在，直接返回
        if (cacheEnabled && descriptionCache.containsKey(bookId)) {
            log.info("从缓存中获取图书简介 - 图书ID：{}", bookId);
            return descriptionCache.get(bookId);
        }

        // 生成新的简介
        String description = generateBookDescription(bookName, author);

        // 保存到缓存
        if (cacheEnabled) {
            descriptionCache.put(bookId, description);
            log.info("图书简介已缓存 - 图书ID：{}", bookId);
        }

        return description;
    }

    /**
     * 调用DeepSeek API
     */
    private String callDeepSeekApi(String prompt) throws Exception {
        // 构建请求JSON
        JsonObject requestBody = new JsonObject();
        requestBody.addProperty("model", model);
        requestBody.addProperty("max_tokens", maxTokens);
        requestBody.addProperty("temperature", temperature);
        requestBody.addProperty("top_p", topP);

        // 添加消息
        JsonObject[] messages = new JsonObject[1];
        JsonObject message = new JsonObject();
        message.addProperty("role", "user");
        message.addProperty("content", prompt);
        messages[0] = message;
        requestBody.add("messages", gson.toJsonTree(messages));

        String jsonBody = gson.toJson(requestBody);
        log.debug("DeepSeek请求体：{}", jsonBody);

        // 构建HTTP请求
        RequestBody body = RequestBody.create(
                jsonBody,
                MediaType.parse("application/json; charset=utf-8"));

        Request request = new Request.Builder()
                .url(apiUrl)
                .addHeader("Authorization", "Bearer " + apiKey)
                .addHeader("Content-Type", "application/json")
                .post(body)
                .build();

        // 发送请求
        try (Response response = getClient().newCall(request).execute()) {
            if (!response.isSuccessful()) {
                String errorBody = response.body() != null ? response.body().string() : "无错误信息";
                log.error("DeepSeek API调用失败，状态码：{}，错误信息：{}", response.code(), errorBody);
                throw new RuntimeException("API调用失败: " + response.code() + " - " + errorBody);
            }

            String responseBody = response.body().string();
            log.debug("DeepSeek响应：{}", responseBody);

            // 解析响应
            JsonObject jsonResponse = gson.fromJson(responseBody, JsonObject.class);

            if (jsonResponse.has("choices") && jsonResponse.getAsJsonArray("choices").size() > 0) {
                JsonObject choice = jsonResponse.getAsJsonArray("choices").get(0).getAsJsonObject();
                JsonObject messageObj = choice.getAsJsonObject("message");
                return messageObj.get("content").getAsString();
            } else {
                throw new RuntimeException("API响应格式错误，未找到生成内容");
            }
        }
    }

    /**
     * 构建提示词
     */
    private String buildPrompt(String bookName, String author) {
        return String.format(
                "请为《%s》这本书生成一段精彩的图书简介。\n" +
                        "作者：%s\n\n" +
                        "要求：\n" +
                        "1. 字数控制在200字左右\n" +
                        "2. 简洁明了，突出主题和特色\n" +
                        "3. 包含图书的主要内容、风格或价值\n" +
                        "4. 语言生动，能够吸引读者阅读\n" +
                        "5. 不要包含价格、出版社等信息\n" +
                        "6. 直接输出简介内容，不要包含其他说明",
                bookName,
                author != null && !author.isEmpty() ? author : "未知");
    }

    /**
     * 清除缓存
     */
    public void clearCache() {
        descriptionCache.clear();
        log.info("AI简介缓存已清空");
    }

    /**
     * 移除指定图书的缓存
     */
    public void removeCacheByBookId(Long bookId) {
        descriptionCache.remove(bookId);
        log.info("已移除图书ID为{}的AI简介缓存", bookId);
    }

    @Override
    public String chat(String prompt) {
        try {
            log.info("AI聊天请求，prompt长度：{}", prompt.length());

            // 检查API Key配置
            if ("YOUR_API_KEY_HERE".equals(apiKey) || apiKey == null || apiKey.trim().isEmpty()) {
                log.warn("AI API Key未配置");
                return "AI功能未配置，请在application.yml中配置DeepSeek API Key。";
            }

            // 调用DeepSeek API
            String result = callDeepSeekApi(prompt);

            log.info("AI聊天成功，回复长度：{}", result.length());
            return result;

        } catch (Exception e) {
            log.error("AI聊天失败", e);
            return "抱歉，AI服务暂时不可用，请稍后重试。错误：" + e.getMessage();
        }
    }
}
