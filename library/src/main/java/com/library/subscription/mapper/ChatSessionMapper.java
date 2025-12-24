package com.library.subscription.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.library.subscription.entity.ChatSession;
import org.apache.ibatis.annotations.Mapper;

/**
 * 会话管理Mapper
 */
@Mapper
public interface ChatSessionMapper extends BaseMapper<ChatSession> {
}

