package com.csu.loop.service.impl;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.ResultCode;
import com.csu.loop.service.ImageStorageService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.plugins.jpeg.JPEGImageWriteParam;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * 基于 JDK ImageIO 的图片存储实现。
 *
 * <p>文件按日期目录落盘，文件名使用 UUID；图片统一转 RGB 后以 JPEG 输出，
 * 最长边与压缩质量分别由 upload.max-edge、upload.quality 配置（当前配置为 1200px、0.8）。
 * JDK 自带 ImageIO 不含 WebP 解码器，遇到 WebP 且运行环境
 * 没有额外解码器时保留原文件，避免直接拒绝合法格式。</p>
 */
@Service
public class ImageStorageServiceImpl implements ImageStorageService {

    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final int MAX_COUNT = 6;
    private static final DateTimeFormatter DATE_PATH = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    private final Path uploadRoot;
    private final String urlPrefix;
    private final int maxEdge;
    private final float jpegQuality;

    public ImageStorageServiceImpl(@Value("${upload.dir}") String uploadDir,
                                   @Value("${upload.url-prefix}") String urlPrefix,
                                   @Value("${upload.max-edge}") int maxEdge,
                                   @Value("${upload.quality}") float jpegQuality) {
        if (uploadDir == null || uploadDir.trim().isEmpty()) {
            throw new IllegalArgumentException("upload.dir 未配置");
        }
        if (maxEdge <= 0) {
            throw new IllegalArgumentException("upload.max-edge 必须为正整数");
        }
        if (jpegQuality <= 0f || jpegQuality > 1f) {
            throw new IllegalArgumentException("upload.quality 需在 (0,1] 区间");
        }
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
        this.urlPrefix = normalizePrefix(urlPrefix);
        this.maxEdge = maxEdge;
        this.jpegQuality = jpegQuality;
    }

    @Override
    public String store(MultipartFile file) {
        List<String> urls = storeBatch(Collections.singletonList(file));
        if (urls.isEmpty()) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "图片保存失败");
        }
        return urls.get(0);
    }

    @Override
    public List<String> storeBatch(List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            return Collections.emptyList();
        }
        if (files.size() > MAX_COUNT) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "最多上传6张图片");
        }
        for (MultipartFile file : files) {
            validate(file);
        }

        List<Path> written = new ArrayList<>();
        List<String> urls = new ArrayList<>();
        try {
            for (MultipartFile file : files) {
                Path path = write(file);
                written.add(path);
                urls.add(toUrl(path));
            }
            return urls;
        } catch (BusinessException exception) {
            rollback(written);
            throw exception;
        } catch (Exception exception) {
            rollback(written);
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "图片保存失败");
        }
    }

    @Override
    public void delete(String url) {
        Path source = resolveUrl(url);
        if (!Files.exists(source)) {
            return;
        }
        Path relative = uploadRoot.relativize(source);
        String rootName = uploadRoot.getFileName() == null
                ? "uploads" : uploadRoot.getFileName().toString();
        Path trashRoot = uploadRoot.resolveSibling(rootName + "-deleted");
        Path target = trashRoot.resolve(relative).normalize();
        if (!target.startsWith(trashRoot)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "图片地址不合法");
        }
        try {
            Files.createDirectories(target.getParent());
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "图片删除失败");
        }
    }

    private void validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "上传文件为空");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BusinessException(ResultCode.IMAGE_SIZE_EXCEEDED);
        }
        if (detectType(file) == null) {
            throw new BusinessException(ResultCode.IMAGE_TYPE_INVALID);
        }
    }

    /**
     * 只读取文件头判断真实类型，不信任文件名和 Content-Type。
     */
    private String detectType(MultipartFile file) {
        byte[] header;
        try (InputStream input = file.getInputStream()) {
            header = input.readNBytes(12);
        } catch (IOException exception) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "读取上传文件失败");
        }
        if (header.length >= 4
                && (header[0] & 0xFF) == 0xFF
                && (header[1] & 0xFF) == 0xD8
                && (header[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        if (header.length >= 4
                && (header[0] & 0xFF) == 0x89
                && header[1] == 'P'
                && header[2] == 'N'
                && header[3] == 'G') {
            return "png";
        }
        if (header.length >= 12
                && header[0] == 'R'
                && header[1] == 'I'
                && header[2] == 'F'
                && header[3] == 'F'
                && header[8] == 'W'
                && header[9] == 'E'
                && header[10] == 'B'
                && header[11] == 'P') {
            return "webp";
        }
        return null;
    }

    private Path write(MultipartFile file) {
        String type = detectType(file);
        Path directory = uploadRoot.resolve(LocalDate.now().format(DATE_PATH));
        try {
            Files.createDirectories(directory);
        } catch (IOException exception) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "图片目录创建失败");
        }

        BufferedImage source = readImage(file);
        if (source == null) {
            if ("webp".equals(type)) {
                return writeOriginal(file, directory, "webp");
            }
            throw new BusinessException(ResultCode.IMAGE_TYPE_INVALID, "图片内容无法解析");
        }
        return writeJpeg(resize(source), directory);
    }

    private BufferedImage readImage(MultipartFile file) {
        try (InputStream input = file.getInputStream()) {
            return ImageIO.read(input);
        } catch (IOException exception) {
            throw new BusinessException(ResultCode.IMAGE_TYPE_INVALID, "图片内容无法解析");
        }
    }

    private BufferedImage resize(BufferedImage source) {
        int width = source.getWidth();
        int height = source.getHeight();
        double scale = Math.min(1.0d, (double) maxEdge / Math.max(width, height));
        int targetWidth = Math.max(1, (int) Math.round(width * scale));
        int targetHeight = Math.max(1, (int) Math.round(height * scale));

        BufferedImage target = new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = target.createGraphics();
        try {
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, targetWidth, targetHeight);
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING,
                    RenderingHints.VALUE_RENDER_QUALITY);
            graphics.drawImage(source, 0, 0, targetWidth, targetHeight, null);
        } finally {
            graphics.dispose();
        }
        return target;
    }

    private Path writeJpeg(BufferedImage image, Path directory) {
        String filename = UUID.randomUUID().toString().replace("-", "") + ".jpg";
        Path target = directory.resolve(filename);
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        JPEGImageWriteParam parameter = new JPEGImageWriteParam(Locale.getDefault());
        parameter.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        parameter.setCompressionQuality(jpegQuality);
        try (ImageOutputStream output = ImageIO.createImageOutputStream(target.toFile())) {
            writer.setOutput(output);
            writer.write(null, new IIOImage(image, null, null), parameter);
            return target;
        } catch (IOException exception) {
            deleteQuietly(target);
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "图片压缩失败");
        } finally {
            writer.dispose();
        }
    }

    private Path writeOriginal(MultipartFile file, Path directory, String extension) {
        String filename = UUID.randomUUID().toString().replace("-", "") + "." + extension;
        Path target = directory.resolve(filename);
        try (InputStream input = file.getInputStream()) {
            Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
            return target;
        } catch (IOException exception) {
            deleteQuietly(target);
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "图片保存失败");
        }
    }

    private Path resolveUrl(String url) {
        if (url == null || url.trim().isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "图片地址不能为空");
        }
        String prefix = urlPrefix + "/";
        if (!url.startsWith(prefix)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "图片地址不合法");
        }
        String relative = url.substring(prefix.length());
        Path path = uploadRoot.resolve(relative).normalize();
        if (path.equals(uploadRoot) || !path.startsWith(uploadRoot)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "图片地址不合法");
        }
        return path;
    }

    private String toUrl(Path path) {
        String relative = uploadRoot.relativize(path).toString().replace('\\', '/');
        return urlPrefix + "/" + relative;
    }

    private void rollback(List<Path> written) {
        for (Path path : written) {
            deleteQuietly(path);
        }
    }

    private void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // 回滚阶段尽力删除，保留原始异常
        }
    }

    private String normalizePrefix(String prefix) {
        String value = prefix == null ? "" : prefix.trim();
        if (value.isEmpty()) {
            value = "/uploads";
        }
        if (!value.startsWith("/")) {
            value = "/" + value;
        }
        while (value.length() > 1 && value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        return value;
    }
}
