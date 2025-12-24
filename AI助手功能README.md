# 🤖 AI 助手功能 - 完整实现文档

## 📋 功能概述

本项目成功集成了 AI 小助手"书小智"，基于 DeepSeek API 实现，提供智能图书搜索、内容解读、借阅咨询等核心功能。

### ✅ 已实现功能

| 功能            | 状态 | 说明                   |
| --------------- | ---- | ---------------------- |
| 🔍 智能图书搜索 | ✅   | 数据库搜索 + AI 推荐   |
| 📖 图书内容解读 | ✅   | AI 解读图书详情和特色  |
| 💬 借阅咨询助手 | ✅   | 解答规则、信用分等问题 |
| 🧠 多轮对话记忆 | ✅   | 理解上下文，连续对话   |

---

## 📁 新增文件清单

### 🗄️ 数据库文件

#### `library/src/main/resources/sql/ai_assistant_tables.sql`

```sql
-- AI助手相关数据表
-- 1. 对话历史表 (bs_chat_history)
-- 2. 会话管理表 (bs_chat_session)
-- 3. AI配置表 (bs_ai_config)
```

### 🏗️ 后端 Java 文件

#### 实体类 (Entity)

- `library/src/main/java/com/library/subscription/entity/ChatHistory.java`

  - 对话历史实体类
  - 存储用户与 AI 的对话记录

- `library/src/main/java/com/library/subscription/entity/ChatSession.java`

  - 会话管理实体类
  - 管理用户的聊天会话

- `library/src/main/java/com/library/subscription/entity/AiConfig.java`
  - AI 配置实体类
  - 存储系统角色、规则等配置

#### 数据传输对象 (DTO)

- `library/src/main/java/com/library/subscription/entity/dto/ChatRequest.java`

  - 聊天请求 DTO
  - 封装用户发送的消息

- `library/src/main/java/com/library/subscription/entity/dto/ChatResponse.java`

  - 聊天响应 DTO
  - 封装 AI 回复的消息

- `library/src/main/java/com/library/subscription/entity/dto/ChatMessage.java`
  - 聊天消息 DTO
  - 统一的消息格式

#### 数据访问层 (Mapper)

- `library/src/main/java/com/library/subscription/mapper/ChatHistoryMapper.java`

  - 对话历史数据访问接口

- `library/src/main/java/com/library/subscription/mapper/ChatSessionMapper.java`

  - 会话管理数据访问接口

- `library/src/main/java/com/library/subscription/mapper/AiConfigMapper.java`
  - AI 配置数据访问接口

#### 服务层 (Service)

- `library/src/main/java/com/library/subscription/service/AiAssistantService.java`

  - AI 助手服务接口
  - 定义核心业务方法

- `library/src/main/java/com/library/subscription/service/impl/AiAssistantServiceImpl.java` ⭐
  - **AI 助手服务实现类（核心文件）**
  - 包含所有业务逻辑：意图识别、上下文构建、数据库搜索等

#### 控制器层 (Controller)

- `library/src/main/java/com/library/subscription/controller/AiAssistantController.java`
  - AI 助手控制器
  - 提供 REST API 接口

#### 扩展的现有文件

- `library/src/main/java/com/library/subscription/service/AiService.java`

  - 新增 `chat(String prompt)` 方法

- `library/src/main/java/com/library/subscription/service/impl/AiServiceImpl.java`
  - 实现 `chat()` 方法，复用 DeepSeek API 调用

### 🎨 前端 Vue 文件

#### API 接口

- `library-ui/src/api/aiAssistant.js`
  - AI 助手 API 接口封装
  - 包含发送消息、获取历史、会话管理等接口

#### 组件

- `library-ui/src/components/AiAssistant.vue` ⭐
  - **AI 助手主组件（核心文件）**
  - 包含悬浮球、聊天窗口、消息列表等完整 UI

#### 布局集成

- `library-ui/src/views/user/Layout.vue` (修改)

  - 用户端集成 AI 助手组件

- `library-ui/src/views/admin/Layout.vue` (修改)
  - 管理员端集成 AI 助手组件

## 📊 数据库设计

### 1. 对话历史表 (bs_chat_history)

```sql
CREATE TABLE bs_chat_history (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    session_id VARCHAR(100) NOT NULL,
    role VARCHAR(20) NOT NULL,        -- user/assistant
    content TEXT NOT NULL,
    intent VARCHAR(50),               -- 识别的意图
    create_time VARCHAR(50),
    INDEX idx_user_session (user_id, session_id)
);
```

### 2. 会话管理表 (bs_chat_session)

```sql
CREATE TABLE bs_chat_session (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    session_id VARCHAR(100) NOT NULL,
    session_title VARCHAR(200),
    message_count INT DEFAULT 0,
    last_message_time VARCHAR(50),
    status VARCHAR(20) DEFAULT 'active',
    create_time VARCHAR(50),
    update_time VARCHAR(50)
);
```

### 3. AI 配置表 (bs_ai_config)

```sql
CREATE TABLE bs_ai_config (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    config_key VARCHAR(100) NOT NULL,
    config_value TEXT,
    config_type VARCHAR(50),          -- prompt/rule/setting
    description VARCHAR(500),
    enabled TINYINT DEFAULT 1,
    create_time VARCHAR(50),
    UNIQUE KEY uk_config_key (config_key)
);
```

---

## 🚀 部署说明

### 1. 数据库初始化

```bash
mysql -u root -p1234 library < library/src/main/resources/sql/ai_assistant_tables.sql
```

### 2. 配置 DeepSeek API

在 `application.yml` 中配置：

```yaml
ai:
  deepseek:
    api-key: sk-your-api-key-here
    api-url: https://api.deepseek.com/v1/chat/completions
    model: deepseek-chat
```

### 3. 启动服务

```bash
# 后端
cd library
mvn spring-boot:run

# 前端
cd library-ui
npm run dev
```

---

## 💬 使用示例

### 智能搜索

```
用户：帮我找科幻类的书
AI：为您找到以下科幻图书：
    《三体》- 刘慈欣 [科技] 可借
    这是中国科幻文学的里程碑作品...
```

### 内容解读

```
用户：《三体》讲什么？
AI：《三体》是刘慈欣创作的科幻小说，主要内容包括：
    【故事背景】在"文革"背景下...
    【核心主题】宇宙社会学、黑暗森林法则...
```

### 借阅咨询

```
用户：我的信用分不够怎么办？
AI：您当前信用分65分。提升方法：
    1. 按时归还图书：+2分
    2. 您当前借阅2本，按时归还可获得4分...
```

### 多轮对话

```
用户：推荐一些历史书
AI：为您推荐《明朝那些事儿》《人类简史》...
用户：第二本讲什么？
AI：《人类简史》主要讲述人类文明发展历程...
```
