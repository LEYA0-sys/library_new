package com.library.subscription.controller;

import com.library.subscription.common.R;
import com.library.subscription.entity.dto.ChatMessage;
import com.library.subscription.entity.dto.ChatRequest;
import com.library.subscription.entity.dto.ChatResponse;
import com.library.subscription.service.AiAssistantService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.List;

/**
 * AI助手控制器
 */
@Api(tags = "AI助手")
@RestController
@RequestMapping("/ai-assistant")
public class AiAssistantController {

    @Autowired
    private AiAssistantService aiAssistantService;

    @ApiOperation("发送消息")
    @PostMapping("/chat")
    public R<ChatResponse> chat(@RequestBody ChatRequest request, HttpServletRequest httpRequest) {
        // 从请求头或session获取用户ID（这里简化处理，实际应该从认证信息中获取）
        Long userId = getUserId(httpRequest);

        ChatResponse response = aiAssistantService.chat(userId, request);
        return R.success(response);
    }

    @ApiOperation("获取会话历史")
    @GetMapping("/history/{sessionId}")
    public R<List<ChatMessage>> getHistory(@PathVariable String sessionId, HttpServletRequest httpRequest) {
        Long userId = getUserId(httpRequest);

        List<ChatMessage> history = aiAssistantService.getHistory(userId, sessionId);
        return R.success(history);
    }

    @ApiOperation("创建新会话")
    @PostMapping("/session/new")
    public R<String> createNewSession(HttpServletRequest httpRequest) {
        Long userId = getUserId(httpRequest);

        String sessionId = aiAssistantService.createNewSession(userId);
        return R.success(sessionId);
    }

    @ApiOperation("清除会话")
    @DeleteMapping("/session/{sessionId}")
    public R<Void> clearSession(@PathVariable String sessionId, HttpServletRequest httpRequest) {
        Long userId = getUserId(httpRequest);

        aiAssistantService.clearSession(userId, sessionId);
        return R.success();
    }

    /**
     * 获取当前用户ID（简化实现）
     * 实际项目中应该从JWT token或Session中获取
     */
    private Long getUserId(HttpServletRequest request) {
        // 从请求头获取用户ID
        String userIdStr = request.getHeader("User-Id");
        if (userIdStr != null && !userIdStr.isEmpty()) {
            try {
                return Long.parseLong(userIdStr);
            } catch (NumberFormatException e) {
                // 忽略
            }
        }

        // 从session获取（如果有登录系统）
        Object userIdObj = request.getSession().getAttribute("userId");
        if (userIdObj != null) {
            return Long.parseLong(userIdObj.toString());
        }

        // 默认返回1（测试用）
        return 1L;
    }
}

