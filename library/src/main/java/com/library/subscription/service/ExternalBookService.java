package com.library.subscription.service;

import com.library.subscription.entity.Book;

public interface ExternalBookService {
    /**
     * 根据关键字（标题/ISBN）从外部知识库抓取并导入到本地数据库，返回导入的 Book 实体（若无则返回 null）
     */
    Book fetchAndImportByKeyword(String keyword);

    /**
     * 异步触发从外部知识库抓取并导入（不阻塞调用者）。返回一个 CompletableFuture 包含导入结果（可能为 null）。
     */
    java.util.concurrent.CompletableFuture<Book> fetchAndImportByKeywordAsync(String keyword);

    /**
     * 下载并缓存远程封面图片，返回缓存后的文件名（相对于 upload 目录），若失败返回 null。
     */
    String downloadAndCacheCover(String coverUrl);
}
