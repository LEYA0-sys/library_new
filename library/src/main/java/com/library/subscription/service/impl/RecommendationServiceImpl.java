package com.library.subscription.service.impl;

import com.library.subscription.entity.RecommendationCache;
import com.library.subscription.mapper.RecommendationCacheMapper;
import com.library.subscription.service.RecommendationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class RecommendationServiceImpl implements RecommendationService {

    @Autowired
    private RecommendationCacheMapper recommendationCacheMapper;

    @Override
    public List<Long> getRecommendationsForUser(Long userId, String context, int limit) {
        if (context == null) context = "home";
        try {
            // Use QueryWrapper to fetch the exact cache row
            com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<RecommendationCache> wrapper =
                    new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<>();
            wrapper.eq("user_id", userId).eq("context", context).last("LIMIT 1");
            RecommendationCache rc = recommendationCacheMapper.selectOne(wrapper);
            if (rc == null) return new ArrayList<>();
            String s = rc.getBookIds();
            if (s == null || s.trim().isEmpty()) return new ArrayList<>();
            String[] parts = s.split(",");
            List<Long> ids = new ArrayList<>();
            for (int i = 0; i < parts.length && ids.size() < limit; i++) {
                try {
                    ids.add(Long.valueOf(parts[i].trim()));
                } catch (Exception ignore) {
                }
            }
            return ids;
        } catch (Exception e) {
            e.printStackTrace();
        }
        return new ArrayList<>();
    }
}
