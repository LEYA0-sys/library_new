package com.library.subscription.controller;

import com.library.subscription.common.R;
import com.library.subscription.entity.Book;
import com.library.subscription.service.AiService;
import com.library.subscription.service.BookService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 图书控制器
 */
@Api(tags = "图书管理")
@RestController
@RequestMapping("/book")
public class BookController {

    @Autowired
    private BookService bookService;

    @Autowired
    private AiService aiService;

    @ApiOperation("获取图书列表")
    @GetMapping("/list")
    public R<List<Book>> list(@RequestParam(required = false) String keyword) {
        try {
            List<Book> list = bookService.getBookList(keyword);
            return R.success(list);
        } catch (Exception e) {
            e.printStackTrace();
            return R.error("查询图书失败: " + e.getMessage());
        }
    }

    @ApiOperation("获取图书详情")
    @GetMapping("/detail/{id}")
    public R<Book> detail(@PathVariable String id) {
        Book book = bookService.getBookDetail(id);
        return R.success(book);
    }

    @ApiOperation("创建图书")
    @PostMapping("/create")
    public R<Void> create(@RequestBody Book book) {
        bookService.createBook(book);
        return R.success();
    }

    @ApiOperation("更新图书")
    @PostMapping("/update")
    public R<Void> update(@RequestBody Book book) {
        bookService.updateBook(book);
        return R.success();
    }

    @ApiOperation("删除图书")
    @PostMapping("/delete/{id}")
    public R<Void> delete(@PathVariable String id) {
        bookService.deleteBook(id);
        return R.success();
    }

    @ApiOperation("根据类型获取图书列表")
    @GetMapping("/type/{typeId}")
    public R<List<Book>> getBooksByType(@PathVariable String typeId) {
        List<Book> list = bookService.getBooksByType(typeId);
        return R.success(list);
    }

    @ApiOperation("AI生成图书简介")
    @GetMapping("/ai-description/{id}")
    public R<String> generateAiDescription(@PathVariable String id) {
        // 获取图书信息
        Book book = bookService.getBookDetail(id);
        if (book == null) {
            return R.error("图书不存在");
        }

        // 调用AI服务生成简介（带缓存）
        String aiDescription = aiService.generateBookDescriptionWithCache(
                book.getId(),
                book.getBookName(),
                book.getAuthor());

        return R.success(aiDescription);
    }
}