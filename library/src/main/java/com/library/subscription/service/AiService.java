package com.library.subscription.service;

/**
 * AI服务接口
 */
public interface AiService {

    /**
     * 生成图书简介
     * 
     * @param bookName 图书名称
     * @param author   作者
     * @return AI生成的图书简介
     */
    String generateBookDescription(String bookName, String author);

    /**
     * 生成图书简介（带缓存）
     * 
     * @param bookId   图书ID
     * @param bookName 图书名称
     * @param author   作者
     * @return AI生成的图书简介
     */
    String generateBookDescriptionWithCache(Long bookId, String bookName, String author);

    /**
     * 通用AI对话（使用自定义prompt）
     * 
     * @param prompt 完整的prompt
     * @return AI生成的回复
     */
    String chat(String prompt);
}
