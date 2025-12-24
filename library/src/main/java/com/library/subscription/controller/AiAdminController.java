package com.library.subscription.controller;

import com.library.subscription.service.AiRecommendationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/admin/ai")
public class AiAdminController {

    @Autowired
    private AiRecommendationService aiRecommendationService;

    /**
     * 管理员触发：异步分析并为所有用户导入推荐书目。
     */
    @PostMapping("/recommend/run")
    public ResponseEntity<?> runOnce() {
        try {
            aiRecommendationService.analyzeAndImportForAllUsersAsync();
            return ResponseEntity.accepted().body(Map.of("status", "started"));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }
}
