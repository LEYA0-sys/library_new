package com.library.subscription.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.library.subscription.entity.*;
import com.library.subscription.entity.dto.ChatMessage;
import com.library.subscription.entity.dto.ChatRequest;
import com.library.subscription.entity.dto.ChatResponse;
import com.library.subscription.mapper.AiConfigMapper;
import com.library.subscription.mapper.ChatHistoryMapper;
import com.library.subscription.mapper.ChatSessionMapper;
import com.library.subscription.service.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * AI助手服务实现类
 */
@Service
public class AiAssistantServiceImpl implements AiAssistantService {

    private static final Logger log = LoggerFactory.getLogger(AiAssistantServiceImpl.class);
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Autowired
    private ChatHistoryMapper chatHistoryMapper;

    @Autowired
    private ChatSessionMapper chatSessionMapper;

    @Autowired
    private AiConfigMapper aiConfigMapper;

    @Autowired
    private AiService aiService;

    @Autowired
    private UserService userService;

    @Autowired
    private BookService bookService;

    @Autowired
    private BorrowService borrowService;

    @Override
    @Transactional
    public ChatResponse chat(Long userId, ChatRequest request) {
        String userMessage = request.getMessage();
        String sessionId = request.getSessionId();

        // 1. 如果没有sessionId，创建新会话
        if (sessionId == null || sessionId.isEmpty()) {
            sessionId = createNewSession(userId);
        }

        log.info("用户{}发起对话，会话ID：{}，消息：{}", userId, sessionId, userMessage);

        // 2. 保存用户消息
        saveChatMessage(userId, sessionId, "user", userMessage, null);

        // 3. 识别意图
        String intent = recognizeIntent(userMessage);
        log.info("识别意图：{}", intent);

        // 4. 获取对话历史（用于上下文）
        List<ChatHistory> history = getRecentHistory(userId, sessionId, 10);

        // 5. 构建上下文数据
        String contextData = buildContextData(userId, intent, userMessage);

        // 6. 构建完整Prompt
        String prompt = buildPrompt(userMessage, intent, contextData, history);

        // 7. 调用AI生成回复
        String aiResponse = aiService.chat(prompt);

        // 8. 保存AI回复
        saveChatMessage(userId, sessionId, "assistant", aiResponse, intent);

        // 9. 更新会话信息
        updateSession(userId, sessionId);

        // 10. 返回响应
        return ChatResponse.builder()
                .message(aiResponse)
                .sessionId(sessionId)
                .intent(intent)
                .build();
    }

    /**
     * 识别用户意图
     */
    private String recognizeIntent(String userMessage) {
        String msg = userMessage.toLowerCase();

        // 简单关键词匹配
        if (msg.contains("搜索") || msg.contains("找书") || msg.contains("查找") ||
                msg.contains("有没有") || msg.contains("哪些书") || msg.contains("推荐")) {
            return "SEARCH";
        } else if (msg.contains("简介") || msg.contains("讲什么") || msg.contains("内容") ||
                msg.contains("关于什么") || msg.contains("主要讲")) {
            return "EXPLAIN";
        } else if (msg.contains("借") || msg.contains("还") || msg.contains("信用") ||
                msg.contains("规则") || msg.contains("怎么") || msg.contains("多久") ||
                msg.contains("延期") || msg.contains("逾期")) {
            return "CONSULT";
        } else {
            return "GENERAL";
        }
    }

    /**
     * 从数据库搜索图书
     * 根据用户输入提取关键词，在数据库中搜索匹配的图书
     */
    private List<Book> searchBooksFromDatabase(String userMessage) {
        try {
            // 提取可能的搜索关键词
            String searchKeyword = extractSearchKeyword(userMessage);

            log.info("从数据库搜索图书，关键词：{}", searchKeyword);

            // 使用现有的搜索接口
            List<Book> results = bookService.getBookList(searchKeyword);

            // 如果有关键词但没找到结果，尝试模糊匹配
            if ((searchKeyword != null && !searchKeyword.isEmpty()) &&
                    (results == null || results.isEmpty())) {
                // 尝试不带关键词搜索，返回所有图书让AI来匹配
                results = bookService.getBookList(null);
                log.info("精确搜索无结果，返回所有图书供AI匹配");
            }

            return results != null ? results : new java.util.ArrayList<>();

        } catch (Exception e) {
            log.error("数据库搜索图书失败", e);
            return new java.util.ArrayList<>();
        }
    }

    /**
     * 从用户消息中提取搜索关键词
     */
    private String extractSearchKeyword(String userMessage) {
        // 移除常见的提问词
        String cleaned = userMessage
                .replace("帮我找", "")
                .replace("找一下", "")
                .replace("找找", "")
                .replace("搜索", "")
                .replace("查找", "")
                .replace("有没有", "")
                .replace("有什么", "")
                .replace("哪些", "")
                .replace("推荐", "")
                .replace("一些", "")
                .replace("关于", "")
                .replace("类型", "")
                .replace("的书", "")
                .replace("的图书", "")
                .replace("书籍", "")
                .trim();

        // 如果清理后还有内容，作为关键词
        if (!cleaned.isEmpty() && cleaned.length() > 1) {
            log.debug("提取的搜索关键词：{}", cleaned);
            return cleaned;
        }

        return null;
    }

    /**
     * 构建上下文数据
     */
    private String buildContextData(Long userId, String intent, String userMessage) {
        StringBuilder context = new StringBuilder();

        try {
            // 获取用户基本信息
            User user = userService.getUserDetail(userId.toString());
            if (user != null) {
                context.append("【用户信息】\n");
                context.append(String.format("- 姓名：%s\n", user.getName()));
                context.append(String.format("- 信用分：%d\n", user.getCredit()));
                context.append(String.format("- 历史借阅：%d本\n", user.getReadingCount()));
            }

            // 根据意图加载相关数据
            if ("SEARCH".equals(intent)) {
                // 搜索意图：先从数据库搜索匹配的图书
                List<Book> searchResults = searchBooksFromDatabase(userMessage);

                if (searchResults.isEmpty()) {
                    context.append("\n【搜索结果】\n");
                    context.append("未找到匹配的图书。\n");
                    // 提供所有可借图书供AI参考推荐
                    List<Book> allBooks = bookService.getBookList(null);
                    context.append("\n【所有可借图书】（供推荐参考）\n");
                    allBooks.stream().limit(10).forEach(book -> {
                        String types = book.getBookTypes() != null ? book.getBookTypes().stream()
                                .map(BookType::getTypeName)
                                .collect(Collectors.joining("、")) : "";
                        context.append(String.format("- 《%s》 作者：%s [%s] 状态：%s\n",
                                book.getBookName(),
                                book.getAuthor(),
                                types,
                                "available".equals(book.getStatus()) ? "可借" : "已借出"));
                    });
                } else {
                    context.append("\n【搜索结果】\n");
                    context.append(String.format("找到 %d 本相关图书：\n", searchResults.size()));
                    searchResults.forEach(book -> {
                        String types = book.getBookTypes() != null ? book.getBookTypes().stream()
                                .map(BookType::getTypeName)
                                .collect(Collectors.joining("、")) : "";
                        String description = book.getDescription() != null && !book.getDescription().isEmpty()
                                ? book.getDescription().substring(0, Math.min(book.getDescription().length(), 50))
                                        + "..."
                                : "暂无简介";
                        context.append(String.format("- 《%s》\n  作者：%s\n  分类：[%s]\n  状态：%s\n  简介：%s\n\n",
                                book.getBookName(),
                                book.getAuthor(),
                                types,
                                "available".equals(book.getStatus()) ? "可借" : "已借出",
                                description));
                    });
                }
            } else if ("CONSULT".equals(intent)) {
                // 咨询意图：提供借阅状态和规则
                List<Borrow> borrows = borrowService.getUserBorrowList(userId.toString(), null);

                context.append("\n【当前借阅】\n");
                if (borrows == null || borrows.isEmpty()) {
                    context.append("- 当前无借阅图书\n");
                } else {
                    borrows.stream()
                            .filter(borrow -> "borrowing".equals(borrow.getBorrowStatus())
                                    || "overdue".equals(borrow.getBorrowStatus()))
                            .forEach(borrow -> {
                                Book book = bookService.getBookDetail(borrow.getBookId().toString());
                                if (book != null) {
                                    context.append(String.format("- 《%s》 到期时间：%s 状态：%s\n",
                                            book.getBookName(),
                                            borrow.getExpectTime(),
                                            "borrowing".equals(borrow.getBorrowStatus()) ? "借阅中" : "逾期"));
                                }
                            });
                }

                // 添加系统规则
                context.append("\n【系统规则】\n");
                AiConfig creditRule = getConfig("credit.rules");
                if (creditRule != null) {
                    context.append(creditRule.getConfigValue()).append("\n");
                }
                AiConfig borrowRule = getConfig("borrow.rules");
                if (borrowRule != null) {
                    context.append(borrowRule.getConfigValue()).append("\n");
                }
            }

        } catch (Exception e) {
            log.error("构建上下文数据失败", e);
        }

        return context.toString();
    }

    /**
     * 构建完整Prompt
     */
    private String buildPrompt(String userMessage, String intent,
            String contextData, List<ChatHistory> history) {
        StringBuilder prompt = new StringBuilder();

        // 1. 系统角色
        AiConfig systemRole = getConfig("system.role");
        if (systemRole != null) {
            prompt.append(systemRole.getConfigValue()).append("\n\n");
        }

        // 2. 回答准则
        AiConfig guidelines = getConfig("system.guidelines");
        if (guidelines != null) {
            prompt.append("【回答准则】\n");
            prompt.append(guidelines.getConfigValue()).append("\n\n");
        }

        // 3. 对话历史（上下文记忆）
        if (!history.isEmpty()) {
            prompt.append("【对话历史】\n");
            history.forEach(h -> {
                String roleName = "user".equals(h.getRole()) ? "用户" : "助手";
                prompt.append(String.format("%s: %s\n", roleName, h.getContent()));
            });
            prompt.append("\n");
        }

        // 4. 当前上下文数据
        if (contextData != null && !contextData.isEmpty()) {
            prompt.append(contextData).append("\n");
        }

        // 5. 用户问题
        prompt.append("【用户问题】\n");
        prompt.append(userMessage).append("\n\n");

        // 6. 任务要求
        prompt.append("【任务要求】\n");
        if ("SEARCH".equals(intent)) {
            prompt.append("1. 上面的【搜索结果】是从数据库查询出的匹配图书\n");
            prompt.append("2. 如果找到了图书，向用户介绍这些图书，重点推荐最合适的\n");
            prompt.append("3. 如果没找到精确匹配，从【所有可借图书】中推荐相关的\n");
            prompt.append("4. 说明推荐理由，包括内容特点和适读人群\n");
        } else if ("EXPLAIN".equals(intent)) {
            prompt.append("1. 详细解读图书内容和特色\n");
            prompt.append("2. 说明适合的读者群体\n");
            prompt.append("3. 提供阅读建议\n");
        } else if ("CONSULT".equals(intent)) {
            prompt.append("1. 基于用户实际情况回答问题\n");
            prompt.append("2. 引用相关规则说明\n");
            prompt.append("3. 提供可操作的建议\n");
        } else {
            prompt.append("1. 友好、准确地回答用户问题\n");
            prompt.append("2. 主动提供相关帮助\n");
        }

        prompt.append("\n请直接回答用户问题，语气友好、专业。");

        return prompt.toString();
    }

    /**
     * 保存聊天消息
     */
    private void saveChatMessage(Long userId, String sessionId, String role,
            String content, String intent) {
        ChatHistory history = new ChatHistory();
        history.setUserId(userId);
        history.setSessionId(sessionId);
        history.setRole(role);
        history.setContent(content);
        history.setIntent(intent);
        history.setCreateTime(LocalDateTime.now().format(FORMATTER));
        chatHistoryMapper.insert(history);
    }

    /**
     * 获取最近的对话历史
     */
    private List<ChatHistory> getRecentHistory(Long userId, String sessionId, int limit) {
        LambdaQueryWrapper<ChatHistory> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ChatHistory::getUserId, userId)
                .eq(ChatHistory::getSessionId, sessionId)
                .orderByDesc(ChatHistory::getId)
                .last("LIMIT " + limit);

        List<ChatHistory> list = chatHistoryMapper.selectList(wrapper);
        // 反转顺序，最早的在前
        java.util.Collections.reverse(list);
        return list;
    }

    /**
     * 更新会话信息
     */
    private void updateSession(Long userId, String sessionId) {
        LambdaQueryWrapper<ChatSession> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ChatSession::getUserId, userId)
                .eq(ChatSession::getSessionId, sessionId);

        ChatSession session = chatSessionMapper.selectOne(wrapper);
        if (session != null) {
            session.setMessageCount(session.getMessageCount() + 2); // 用户+AI各1条
            session.setLastMessageTime(LocalDateTime.now().format(FORMATTER));
            session.setUpdateTime(LocalDateTime.now().format(FORMATTER));
            chatSessionMapper.updateById(session);
        }
    }

    /**
     * 获取配置
     */
    private AiConfig getConfig(String key) {
        LambdaQueryWrapper<AiConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AiConfig::getConfigKey, key)
                .eq(AiConfig::getEnabled, 1);
        return aiConfigMapper.selectOne(wrapper);
    }

    @Override
    public List<ChatMessage> getHistory(Long userId, String sessionId) {
        LambdaQueryWrapper<ChatHistory> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ChatHistory::getUserId, userId)
                .eq(ChatHistory::getSessionId, sessionId)
                .orderByAsc(ChatHistory::getId);

        List<ChatHistory> historyList = chatHistoryMapper.selectList(wrapper);

        return historyList.stream()
                .map(h -> ChatMessage.builder()
                        .role(h.getRole())
                        .content(h.getContent())
                        .timestamp(h.getCreateTime())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    public String createNewSession(Long userId) {
        String sessionId = UUID.randomUUID().toString();

        ChatSession session = new ChatSession();
        session.setUserId(userId);
        session.setSessionId(sessionId);
        session.setMessageCount(0);
        session.setStatus("active");
        session.setCreateTime(LocalDateTime.now().format(FORMATTER));
        session.setUpdateTime(LocalDateTime.now().format(FORMATTER));

        chatSessionMapper.insert(session);

        log.info("为用户{}创建新会话：{}", userId, sessionId);
        return sessionId;
    }

    @Override
    @Transactional
    public void clearSession(Long userId, String sessionId) {
        // 删除对话历史
        LambdaQueryWrapper<ChatHistory> historyWrapper = new LambdaQueryWrapper<>();
        historyWrapper.eq(ChatHistory::getUserId, userId)
                .eq(ChatHistory::getSessionId, sessionId);
        chatHistoryMapper.delete(historyWrapper);

        // 删除会话
        LambdaQueryWrapper<ChatSession> sessionWrapper = new LambdaQueryWrapper<>();
        sessionWrapper.eq(ChatSession::getUserId, userId)
                .eq(ChatSession::getSessionId, sessionId);
        chatSessionMapper.delete(sessionWrapper);

        log.info("清除用户{}的会话：{}", userId, sessionId);
    }
}
