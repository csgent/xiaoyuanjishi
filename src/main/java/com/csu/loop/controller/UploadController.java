package com.csu.loop.controller;

import com.csu.loop.common.Result;
import com.csu.loop.service.ImageStorageService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 图片上传入口。
 *
 * <p>Controller 只接收文件并转发给 {@link ImageStorageService}，压缩、类型校验与
 * 落盘全部在 Service 内完成；返回地址带上当前应用上下文，浏览器可直接访问。</p>
 */
@RestController
@RequestMapping("/api/upload")
public class UploadController {

    private final ImageStorageService imageStorageService;

    public UploadController(ImageStorageService imageStorageService) {
        this.imageStorageService = imageStorageService;
    }

    /**
     * 上传单张图片，返回可访问地址。
     */
    @PostMapping("/image")
    public Result<String> uploadImage(@RequestParam("file") MultipartFile file,
                                      HttpServletRequest request) {
        return Result.ok(withContext(imageStorageService.store(file), request));
    }

    /**
     * 批量上传，最多 6 张，任一失败整批作废。
     */
    @PostMapping("/images")
    public Result<List<String>> uploadImages(@RequestParam("files") List<MultipartFile> files,
                                             HttpServletRequest request) {
        List<String> stored = imageStorageService.storeBatch(files);
        List<String> urls = new ArrayList<>(stored.size());
        for (String url : stored) {
            urls.add(withContext(url, request));
        }
        return Result.ok(urls);
    }

    private String withContext(String url, HttpServletRequest request) {
        String contextPath = request.getContextPath();
        if (url != null && url.startsWith("/") && contextPath != null && !contextPath.isEmpty()) {
            return contextPath + url;
        }
        return url;
    }
}