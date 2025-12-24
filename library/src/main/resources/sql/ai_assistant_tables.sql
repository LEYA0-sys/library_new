-- AI小助手相关数据表

-- 1. 对话历史表
CREATE TABLE IF NOT EXISTS bs_chat_history (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    session_id VARCHAR(100) NOT NULL COMMENT '会话ID（同一次对话用同一个）',
    role VARCHAR(20) NOT NULL COMMENT '角色：user-用户, assistant-AI',
    content TEXT NOT NULL COMMENT '消息内容',
    intent VARCHAR(50) COMMENT '意图识别结果',
    create_time VARCHAR(50) COMMENT '创建时间',
    INDEX idx_user_session (user_id, session_id),
    INDEX idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI对话历史表';

-- 2. 用户会话表
CREATE TABLE IF NOT EXISTS bs_chat_session (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    session_id VARCHAR(100) NOT NULL COMMENT '会话ID',
    session_title VARCHAR(200) COMMENT '会话标题（第一条消息）',
    message_count INT DEFAULT 0 COMMENT '消息数量',
    last_message_time VARCHAR(50) COMMENT '最后消息时间',
    status VARCHAR(20) DEFAULT 'active' COMMENT '状态：active-活跃, archived-归档',
    create_time VARCHAR(50) COMMENT '创建时间',
    update_time VARCHAR(50) COMMENT '更新时间',
    INDEX idx_user_id (user_id),
    INDEX idx_session_id (session_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI会话管理表';

-- 3. AI配置表（用于动态配置提示词等）
CREATE TABLE IF NOT EXISTS bs_ai_config (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    config_key VARCHAR(100) NOT NULL COMMENT '配置键',
    config_value TEXT COMMENT '配置值',
    config_type VARCHAR(50) COMMENT '配置类型：prompt, rule, setting',
    description VARCHAR(500) COMMENT '描述',
    enabled TINYINT DEFAULT 1 COMMENT '是否启用：0-否, 1-是',
    create_time VARCHAR(50) COMMENT '创建时间',
    update_time VARCHAR(50) COMMENT '更新时间',
    UNIQUE KEY uk_config_key (config_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI配置表';

-- 插入默认配置
INSERT INTO bs_ai_config (config_key, config_value, config_type, description, enabled, create_time) VALUES
('system.role', '你是"书小智"，一个专业、友好的图书馆AI助手。你能帮助用户搜索图书、解答借阅问题、提供阅读建议。', 'prompt', '系统角色定义', 1, NOW()),
('system.guidelines', '1. 语气友好、专业\n2. 回答简洁明了\n3. 基于实际数据回答\n4. 主动提供帮助', 'prompt', '回答准则', 1, NOW()),
('credit.rules', '按时归还：+2分\n逾期归还：-10分\n逾期未还：-5分/天\n最低借阅信用分：60分', 'rule', '信用分规则', 1, NOW()),
('borrow.rules', '最大借阅数量：3本\n借阅期限：30天\n可延期：1次（7天）', 'rule', '借阅规则', 1, NOW());


