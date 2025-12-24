package com.library.subscription.service;

import java.util.concurrent.CompletableFuture;

public interface AiRecommendationService {
    /**
     * 为指定用户分析偏好并导入若干推荐书目（异步）。
     */
    CompletableFuture<Void> analyzeAndImportForUserAsync(Long userId);

    /**
     * 为所有用户分析并导入推荐书目（异步）。
     */
    CompletableFuture<Void> analyzeAndImportForAllUsersAsync();
}
