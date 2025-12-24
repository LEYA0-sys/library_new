package com.library.subscription.controller;

import com.library.subscription.common.R;
import com.library.subscription.entity.Book;
import com.library.subscription.service.RecommendationService;
import com.library.subscription.mapper.BookMapper;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

@Api(tags = "推荐")
@RestController
@RequestMapping("/recommendations")
public class RecommendationController {

    @Autowired
    private RecommendationService recommendationService;

    @Autowired
    private BookMapper bookMapper;

    @ApiOperation("获取用户推荐")
    @GetMapping("/{userId}")
    public R<List<Book>> getRecommendations(@PathVariable Long userId,
                                            @RequestParam(required = false, defaultValue = "home") String context,
                                            @RequestParam(required = false, defaultValue = "10") Integer limit) {
        try {
            List<Long> ids = recommendationService.getRecommendationsForUser(userId, context, limit);
            if (ids == null || ids.isEmpty()) {
                return R.success(new ArrayList<>());
            }
            // Fetch books in batch and then reorder to match ids order
            List<Book> books = bookMapper.selectBatchIds(ids);
            // Map id -> Book
            java.util.Map<Long, Book> map = new java.util.HashMap<>();
            for (Book b : books) {
                map.put(b.getId(), b);
            }
            List<Book> ordered = new ArrayList<>();
            for (Long id : ids) {
                if (map.containsKey(id)) ordered.add(map.get(id));
            }
            return R.success(ordered);
        } catch (Exception e) {
            e.printStackTrace();
            return R.error("获取推荐失败: " + e.getMessage());
        }
    }
}
