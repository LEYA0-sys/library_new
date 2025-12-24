package com.library.subscription.service;

import com.library.subscription.entity.dto.ChatMessage;
import com.library.subscription.entity.dto.ChatRequest;
import com.library.subscription.entity.dto.ChatResponse;

import java.util.List;

/**
 * AI助手服务接口
 */
public interface AiAssistantService {

    /**
     * 处理用户消息
     * 
     * @param userId  用户ID
     * @param request 聊天请求
     * @return 聊天响应
     */
    ChatResponse chat(Long userId, ChatRequest request);

    /**
     * 获取会话历史
     * 
     * @param userId    用户ID
     * @param sessionId 会话ID
     * @return 历史消息列表
     */
    List<ChatMessage> getHistory(Long userId, String sessionId);

    /**
     * 创建新会话
     * 
     * @param userId 用户ID
     * @return 会话ID
     */
    String createNewSession(Long userId);

    /**
     * 清除会话历史
     * 
     * @param userId    用户ID
     * @param sessionId 会话ID
     */
    void clearSession(Long userId, String sessionId);
}

