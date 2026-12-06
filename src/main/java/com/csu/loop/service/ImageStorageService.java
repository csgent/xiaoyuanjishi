package com.csu.loop.service;

import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 物品图片存储服务。
 */
public interface ImageStorageService {

    /**
     * 保存单张图片，返回可直接访问的相对地址。
     */
    String store(MultipartFile file);

    /**
     * 批量保存图片；任意一张校验或写入失败时，整批已写入文件全部回滚。
     */
    List<String> storeBatch(List<MultipartFile> files);

    /**
     * 逻辑删除图片：从访问目录移入回收目录，保留原文件。
     */
    void delete(String url);
}