package com.library.subscription.task;

import com.library.subscription.service.AiRecommendationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 定时触发 AI 推荐导入的任务。默认每 6 小时运行一次。
 */
@Component
public class AiRecommendationTask {
    private static final Logger logger = LoggerFactory.getLogger(AiRecommendationTask.class);

    @Autowired
    private AiRecommendationService aiRecommendationService;

    @Scheduled(cron = "0 0 0/6 * * ?")
    public void runPeriodicRecommendations() {
        logger.info("Starting scheduled AI recommendation run");
        try {
            aiRecommendationService.analyzeAndImportForAllUsersAsync();
        } catch (Exception e) {
            logger.error("AI recommendation scheduled run failed", e);
        }
    }
}
