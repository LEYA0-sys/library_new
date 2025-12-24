package com.library.subscription.entity.dto;

import lombok.Data;

/**
 * 聊天请求DTO
 */
@Data
public class ChatRequest {

    /**
     * 用户消息
     */
    private String message;

    /**
     * 会话ID（可选，新会话不传）
     */
    private String sessionId;
}

