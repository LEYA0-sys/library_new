package com.library.subscription.controller;

import com.library.subscription.entity.Book;
import com.library.subscription.mapper.BookMapper;
import com.library.subscription.service.ExternalBookService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理接口：为已有书目批量下载并本地化远程封面。
 */
@RestController
@RequestMapping("/admin/cover")
public class CoverAdminController {

    @Autowired
    private BookMapper bookMapper;

    @Autowired
    private ExternalBookService externalBookService;

    /**
     * 批量处理：查找 cover 字段为外部 URL 或为空的书目并尝试下载封面。
     * 可通过 ?limit=50 控制每次处理量（默认 50）。
     */
    @PostMapping("/backfill")
    public ResponseEntity<?> backfill(@RequestParam(value = "limit", required = false, defaultValue = "50") int limit) {
        try {
            // 查询最近缺少本地封面的记录（cover IS NULL OR cover LIKE 'http%')
            List<Book> list = bookMapper.selectList(null).stream()
                    .filter(b -> b.getCover() == null || b.getCover().isBlank() || b.getCover().startsWith("http"))
                    .limit(limit).toList();

            int updated = 0;
            for (Book b : list) {
                String source = b.getCover();
                if (source == null || source.isBlank()) continue;
                try {
                    String local = externalBookService.downloadAndCacheCover(source);
                    if (local != null) {
                        b.setCover("/api/upload/files/" + local);
                        bookMapper.updateById(b);
                        updated++;
                    }
                } catch (Exception ignore) {}
            }

            Map<String, Object> resp = new HashMap<>();
            resp.put("processed", list.size());
            resp.put("updated", updated);
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }
}
