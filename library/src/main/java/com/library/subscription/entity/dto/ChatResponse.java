package com.library.subscription.entity.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 聊天响应DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatResponse {

    /**
     * AI回复内容
     */
    private String message;

    /**
     * 会话ID
     */
    private String sessionId;

    /**
     * 识别的意图
     */
    private String intent;

    /**
     * 建议操作（可选）
     */
    private String suggestedAction;
}

