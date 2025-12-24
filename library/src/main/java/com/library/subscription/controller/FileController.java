package com.library.subscription.controller;

import com.library.subscription.common.R;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.core.io.ByteArrayResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
// MalformedURLException not needed (UrlResource(URI) doesn't throw it)
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

/**
 * 文件上传控制器
 */
@RestController
@RequestMapping("/upload")
public class FileController {
    private static final Logger logger = LoggerFactory.getLogger(FileController.class);
    // 上传文件保存路径（从配置读取）
    @Value("${upload.path}")
    private String uploadDir;

    /**
     * 处理文件上传请求
     * 
     * @param file 上传的文件
     * @return 上传结果
     */
    @PostMapping
    public R<String> uploadFile(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            return R.error("上传的文件为空");
        }

        try {
            String userDir = System.getProperty("user.dir");
            Path basePath = Paths.get(uploadDir);
            Path resolvedBase;
            if (basePath.isAbsolute()) resolvedBase = basePath;
            else resolvedBase = Paths.get(userDir).resolve(basePath);
            File projectUploadDir = resolvedBase.toFile();
            if (!projectUploadDir.exists()) projectUploadDir.mkdirs();

            // 生成唯一文件名
            String originalFilename = file.getOriginalFilename();
            String extension = originalFilename.substring(originalFilename.lastIndexOf("."));
            String newFilename = UUID.randomUUID().toString() + extension;

            // 保存文件
            Path filePathProject = projectUploadDir.toPath().resolve(newFilename);
            Files.write(filePathProject, file.getBytes());

            // 返回可访问的URL
            String fileUrl = "/api/upload/files/" + newFilename;

            return R.success(fileUrl);
        } catch (IOException e) {
            e.printStackTrace();
            return R.error("文件上传失败：" + e.getMessage());
        }
    }

    /**
     * 获取上传的文件
     * 
     * @param filename 文件名
     * @return 文件资源
     */
    @GetMapping("/files/{filename:.+}")
    public ResponseEntity<Resource> getFile(@PathVariable String filename) {
        try {
            String userDir = System.getProperty("user.dir");
            Path basePath = Paths.get(uploadDir);
            Path resolvedBase = basePath.isAbsolute() ? basePath : Paths.get(userDir).resolve(basePath);

            Path target = resolvedBase.resolve(filename);
            Resource resource = null;
            Path found = null;
            try {
                if (Files.exists(target)) {
                    resource = new UrlResource(target.toUri());
                    found = target;
                }
            } catch (Exception e) {
                logger.warn("Error checking file path {}: {}", target, e.getMessage());
            }

            if (resource != null && resource.exists()) {
                // 尝试确定文件的内容类型
                String contentType = null;
                try {
                    contentType = Files.probeContentType(found);
                } catch (IOException e) {
                    logger.debug("probeContentType failed for {}: {}", found, e.getMessage());
                }

                // 如果无法确定内容类型，则根据扩展名推断
                if (contentType == null) {
                    String lower = filename.toLowerCase();
                    if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) contentType = "image/jpeg";
                    else if (lower.endsWith(".png")) contentType = "image/png";
                    else if (lower.endsWith(".webp")) contentType = "image/webp";
                    else if (lower.endsWith(".gif")) contentType = "image/gif";
                    else contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
                }

                return ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(contentType))
                        .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + resource.getFilename() + "\"")
                        .body(resource);
            } else {
                logger.info("File not found for {}. resolved upload dir={}", filename, resolvedBase.toAbsolutePath());
                // 返回一个简单的 SVG 占位图，避免前端断裂图像
                String svg = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
                        "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"200\" height=\"300\" viewBox=\"0 0 200 300\">" +
                        "<rect width=\"100%\" height=\"100%\" fill=\"#f3f3f3\"/>" +
                        "<text x=\"50%\" y=\"50%\" dominant-baseline=\"middle\" text-anchor=\"middle\" fill=\"#999\" font-family=\"Arial, Helvetica, sans-serif\" font-size=\"16\">" +
                        "No Cover" +
                        "</text></svg>";
                byte[] svgBytes = svg.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                ByteArrayResource bar = new ByteArrayResource(svgBytes);
                return ResponseEntity.ok()
                        .contentType(org.springframework.http.MediaType.parseMediaType("image/svg+xml"))
                        .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"default_cover.svg\"")
                        .body(bar);
            }
        } catch (Exception e) {
            logger.error("Unexpected error serving file {}", filename, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
}