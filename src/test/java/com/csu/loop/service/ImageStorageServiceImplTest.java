package com.csu.loop.service;

import com.csu.loop.common.BusinessException;
import com.csu.loop.service.impl.ImageStorageServiceImpl;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Properties;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class ImageStorageServiceImplTest {

    private Path tempDir;
    private ImageStorageServiceImpl service;

    @Before
    public void setUp() throws IOException {
        tempDir = Files.createTempDirectory("loop-image-test-");
        service = new ImageStorageServiceImpl(tempDir.resolve("uploads").toString(), "/uploads", 1200, 0.8f);
    }

    @After
    public void tearDown() throws IOException {
        if (tempDir != null && Files.exists(tempDir)) {
            try (java.util.stream.Stream<Path> paths = Files.walk(tempDir)) {
                paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException ignored) {
                        // 清理阶段忽略
                    }
                });
            }
        }
    }

    @Test
    public void fakeJpgByMagicIsRejectedWith20002() {
        byte[] content = "this is plain text, not an image".getBytes();
        try {
            service.store(new BytesMultipartFile("evil.jpg", "image/jpeg", content));
            fail("应当拒绝伪装成 jpg 的文本");
        } catch (BusinessException exception) {
            assertEquals(20002, exception.getCode());
        }
    }

    @Test
    public void oversizePngIsRejectedWith20003() {
        byte[] content = new byte[6 * 1024 * 1024];
        content[0] = (byte) 0x89;
        content[1] = 'P';
        content[2] = 'N';
        content[3] = 'G';
        try {
            service.store(new BytesMultipartFile("big.png", "image/png", content));
            fail("应当拒绝超过 5MB 的图片");
        } catch (BusinessException exception) {
            assertEquals(20003, exception.getCode());
        }
    }

    @Test
    public void normalPngIsCompressedToJpegUnderDateDirectory() throws IOException {
        byte[] png = pngBytes(1600, 900);
        String url = service.store(new BytesMultipartFile("photo.png", "image/png", png));

        assertTrue(url.matches("^/uploads/\\d{4}/\\d{2}/\\d{2}/[0-9a-f]{32}\\.jpg$"));
        Path stored = tempDir.resolve("uploads").resolve(url.substring("/uploads/".length()));
        assertTrue(Files.exists(stored));

        BufferedImage image = ImageIO.read(stored.toFile());
        assertEquals(1200, image.getWidth());
        assertEquals(675, image.getHeight());
    }

    @Test
    public void productionConfigMatchesManual() throws IOException {
        Properties properties = new Properties();
        InputStream input = getClass().getClassLoader().getResourceAsStream("upload.properties");
        assertNotNull(input);
        try (InputStream stream = input) {
            properties.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
        }

        assertEquals("1200", properties.getProperty("upload.max-edge"));
        assertEquals("0.8", properties.getProperty("upload.quality"));
        assertEquals("${user.home}/campus-loop/uploads", properties.getProperty("upload.dir"));
    }

    @Test
    public void batchIsRejectedBeforeWritingWhenAnyFileIsInvalid() throws IOException {
        java.util.List<MultipartFile> files = Arrays.asList(
                new BytesMultipartFile("ok.png", "image/png", pngBytes(100, 100)),
                new BytesMultipartFile("bad.jpg", "image/jpeg", "not image".getBytes()));
        try {
            service.storeBatch(files);
            fail("整批应当失败");
        } catch (BusinessException exception) {
            assertEquals(20002, exception.getCode());
        }
        try (java.util.stream.Stream<Path> paths = Files.walk(tempDir)) {
            long fileCount = paths.filter(Files::isRegularFile).count();
            assertEquals(0, fileCount);
        }
    }

    @Test
    public void deleteMovesFileToTrashDirectory() throws IOException {
        String url = service.store(new BytesMultipartFile("photo.png", "image/png", pngBytes(300, 300)));
        Path stored = tempDir.resolve("uploads").resolve(url.substring("/uploads/".length()));
        assertTrue(Files.exists(stored));

        service.delete(url);

        assertFalse(Files.exists(stored));
        Path trash = tempDir.resolve("uploads-deleted").resolve(url.substring("/uploads/".length()));
        assertTrue(Files.exists(trash));
    }

    private byte[] pngBytes(int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(new Color(30, 120, 200, 180));
            graphics.fillRect(0, 0, width, height);
        } finally {
            graphics.dispose();
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }

    private static final class BytesMultipartFile implements MultipartFile {

        private final String name;
        private final String originalFilename;
        private final String contentType;
        private final byte[] content;

        private BytesMultipartFile(String originalFilename, String contentType, byte[] content) {
            this.name = "file";
            this.originalFilename = originalFilename;
            this.contentType = contentType;
            this.content = content;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public String getOriginalFilename() {
            return originalFilename;
        }

        @Override
        public String getContentType() {
            return contentType;
        }

        @Override
        public boolean isEmpty() {
            return content.length == 0;
        }

        @Override
        public long getSize() {
            return content.length;
        }

        @Override
        public byte[] getBytes() {
            return content.clone();
        }

        @Override
        public InputStream getInputStream() {
            return new ByteArrayInputStream(content);
        }

        @Override
        public void transferTo(File dest) throws IOException {
            Files.write(dest.toPath(), content);
        }
    }
}
