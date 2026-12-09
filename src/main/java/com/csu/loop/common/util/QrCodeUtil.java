package com.csu.loop.common.util;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * 二维码工具（P-02-07 / DDD 工具类清单）。
 *
 * <p>服务端生成验真二维码 PNG：预约核销用 {@link #payload(long, String)} 拼载荷，
 * 捐赠凭证用凭证号本身。不落盘，直接返回字节数组。</p>
 */
public final class QrCodeUtil {

    private static final String APPOINTMENT_PREFIX = "LOOP-APPT:";
    private static final int DEFAULT_SIZE = 240;

    private QrCodeUtil() {
    }

    /**
     * 预约核销二维码载荷：LOOP-APPT:{orderId}:{code}。
     */
    public static String payload(long orderId, String verifyCode) {
        if (verifyCode == null || verifyCode.trim().isEmpty()) {
            throw new IllegalArgumentException("核销码不能为空");
        }
        return APPOINTMENT_PREFIX + orderId + ":" + verifyCode.trim();
    }

    /**
     * 生成二维码 PNG 字节；size 为输出边长（像素），小于等于 0 时用 240。
     */
    public static byte[] png(String content, int size) {
        if (content == null || content.trim().isEmpty()) {
            throw new IllegalArgumentException("二维码内容不能为空");
        }
        int edge = size > 0 ? size : DEFAULT_SIZE;
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.CHARACTER_SET, StandardCharsets.UTF_8.name());
        hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
        hints.put(EncodeHintType.MARGIN, 1);
        try {
            BitMatrix matrix = new QRCodeWriter().encode(
                    content.trim(), BarcodeFormat.QR_CODE, edge, edge, hints);
            return toPng(matrix);
        } catch (WriterException | IOException exception) {
            throw new IllegalStateException("二维码生成失败", exception);
        }
    }

    private static byte[] toPng(BitMatrix matrix) throws IOException {
        int width = matrix.getWidth();
        int height = matrix.getHeight();
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        int black = 0x000000;
        int white = 0xFFFFFF;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                image.setRGB(x, y, matrix.get(x, y) ? black : white);
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }
}
