# AI 图书简介生成功能使用说明

## 功能概述

本项目已集成 DeepSeek AI，可以为图书自动生成精彩的简介，提升用户体验。DeepSeek 是一个性能优异、价格实惠的国产大模型。

## 配置步骤

### 配置项目

打开 `library/src/main/resources/application.yml`，找到 AI 配置部分：

```yaml
# AI配置（DeepSeek）
ai:
  deepseek:
    # 将YOUR_API_KEY_HERE替换为你的API Key
    api-key: YOUR_API_KEY_HERE
    # API地址
    api-url: https://api.deepseek.com/v1/chat/completions
    # 模型选择：deepseek-chat（推荐）
    model: deepseek-chat
  # 缓存配置
  cache:
    enabled: true
    expire-hours: 168 # AI生成内容缓存7天
  # 请求配置
  request:
    timeout: 30000 # 请求超时时间（毫秒）
    max-tokens: 500 # 生成内容最大token数
    temperature: 0.7 # 创造性（0-2）
    top-p: 0.95 # 多样性（0-1）
```

## 技术架构

### 后端实现

```
BookController (接口层)
    ↓
AiService (服务层)
    ↓
OkHttp + GSON (HTTP客户端)
    ↓
DeepSeek API (兼容OpenAI格式)
    ↓
DeepSeek大模型
```

### 核心文件

- **后端：**

  - `library/src/main/java/com/library/subscription/service/AiService.java`
  - `library/src/main/java/com/library/subscription/service/impl/AiServiceImpl.java`
  - `library/src/main/java/com/library/subscription/controller/BookController.java`

- **前端：**
  - `library-ui/src/api/book.js`
  - `library-ui/src/views/user/Books.vue`

### 自定义生成提示词

编辑 `AiServiceImpl.java` 中的 `buildPrompt` 方法：

```java
private String buildPrompt(String bookName, String author) {
    return String.format(
        "请为《%s》这本书生成一段精彩的图书简介。\n" +
        "作者：%s\n\n" +
        "要求：\n" +
        "1. 字数控制在200字左右\n" +
        "2. 简洁明了，突出主题和特色\n" +
        // 可以在这里添加更多要求
        bookName, author
    );
}
```

### 调整生成参数

在 `application.yml` 中调整：

```yaml
ai:
  request:
    max-tokens: 500 # 最大token数（控制生成长度）
    temperature: 0.7 # 创造性（0-2，越高越有创意）
    top-p: 0.95 # 多样性（0-1，越高越多样）
    timeout: 30000 # 超时时间（毫秒）
```

**参数说明：**

- `temperature`：控制随机性
  - 0.0：非常确定，重复性高
  - 0.7：平衡（推荐）
  - 2.0：非常有创意，但可能不稳定
- `top_p`：控制多样性
  - 0.1：只考虑最可能的词
  - 0.95：考虑 95%概率的词（推荐）
  - 1.0：考虑所有可能的词

### 切换模型

DeepSeek 提供多个模型：

```yaml
ai:
  deepseek:
    model: deepseek-chat # 推荐
    # 或其他模型（如有）
```
