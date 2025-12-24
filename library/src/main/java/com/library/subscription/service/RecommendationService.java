package com.library.subscription.service;

import java.util.List;

public interface RecommendationService {
    /**
     * 返回给定用户的推荐书籍ID列表（已排序）
     */
    List<Long> getRecommendationsForUser(Long userId, String context, int limit);
}
