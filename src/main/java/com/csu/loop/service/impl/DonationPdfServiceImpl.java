package com.csu.loop.service.impl;

import com.csu.loop.service.DonationPdfService;
import com.csu.loop.common.util.QrCodeUtil;
import com.csu.loop.vo.DonationCredentialVO;
import com.itextpdf.text.BaseColor;
import com.itextpdf.text.Document;
import com.itextpdf.text.DocumentException;
import com.itextpdf.text.Element;
import com.itextpdf.text.Font;
import com.itextpdf.text.Image;
import com.itextpdf.text.PageSize;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.pdf.BarcodeQRCode;
import com.itextpdf.text.pdf.BaseFont;
import com.itextpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * 捐赠凭证 PDF 渲染实现（iText 5.5.13）。
 *
 * <p>中文字体优先使用 classpath 内置的黑体（fonts/simhei.ttf），以 IDENTITY_H
 * 编码嵌入并按需子集化；内置字体缺失时依次回退到操作系统字体。整个渲染过程
 * 只使用内存字节流，不写磁盘文件。</p>
 */
@Service
public class DonationPdfServiceImpl implements DonationPdfService {

    /** classpath 内置字体资源。 */
    private static final String CLASSPATH_FONT = "/fonts/simhei.ttf";

    /** 系统字体回退候选（ttc 需带子字体索引）。 */
    private static final String[] SYSTEM_FONT_CANDIDATES = {
            "C:/Windows/Fonts/simhei.ttf",
            "C:/Windows/Fonts/msyh.ttc,0",
            "C:/Windows/Fonts/simsun.ttc,0",
            "/usr/share/fonts/truetype/wqy/wqy-zenhei.ttc,0"
    };

    /** BaseFont 创建开销大，懒加载一次后复用；BaseFont 本身线程安全。 */
    private volatile BaseFont cachedFont;

    @Override
    public byte[] renderCredential(DonationCredentialVO vo) {
        if (vo == null || vo.getCredentialNo() == null || vo.getCredentialNo().trim().isEmpty()) {
            throw new IllegalArgumentException("凭证信息不完整，无法渲染 PDF");
        }

        Document document = new Document(PageSize.A4, 48, 48, 48, 48);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            PdfWriter.getInstance(document, out);
            document.open();

            BaseFont baseFont = chineseFont();
            Font titleFont = new Font(baseFont, 22, Font.BOLD);
            Font noFont = new Font(baseFont, 15, Font.BOLD);
            Font labelFont = new Font(baseFont, 12, Font.NORMAL);
            Font noteFont = new Font(baseFont, 9, Font.NORMAL, BaseColor.GRAY);

            Paragraph title = new Paragraph("捐 赠 凭 证", titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            title.setSpacingAfter(12f);
            document.add(title);

            Paragraph credentialNo = new Paragraph("凭证号：" + vo.getCredentialNo(), noFont);
            credentialNo.setAlignment(Element.ALIGN_CENTER);
            credentialNo.setSpacingAfter(24f);
            document.add(credentialNo);

            addRow(document, labelFont, "捐赠人", withStudentNo(vo));
            addRow(document, labelFont, "捐赠物品", vo.getItemTitle());
            addRow(document, labelFont, "接收方", vo.getReceiverName());
            addRow(document, labelFont, "用途", vo.getPurpose());
            addRow(document, labelFont, "签发时间", vo.getIssuedAt());

            // 验真二维码：内容即凭证号，扫码后可在平台凭证查询页核验。
            Image qrImage = Image.getInstance(QrCodeUtil.png(vo.getCredentialNo(), 240));
            qrImage.scaleToFit(120f, 120f);
            qrImage.setAlignment(Element.ALIGN_CENTER);
            qrImage.setSpacingBefore(24f);
            document.add(qrImage);

            Paragraph note = new Paragraph("扫描上方二维码可核验凭证号，学号已脱敏展示。", noteFont);
            note.setAlignment(Element.ALIGN_CENTER);
            note.setSpacingBefore(8f);
            document.add(note);

            Paragraph footer = new Paragraph("校园闲置互助流转平台 · CampusLoop", noteFont);
            footer.setAlignment(Element.ALIGN_CENTER);
            footer.setSpacingBefore(36f);
            document.add(footer);

            document.close();
            return out.toByteArray();
        } catch (DocumentException | IOException e) {
            if (document.isOpen()) {
                document.close();
            }
            throw new IllegalStateException("凭证 PDF 渲染失败", e);
        }
    }

    private String withStudentNo(DonationCredentialVO vo) {
        String donorName = vo.getDonorName() == null ? "—" : vo.getDonorName();
        if (vo.getDonorStudentNo() == null || vo.getDonorStudentNo().isEmpty()) {
            return donorName;
        }
        return donorName + "（学号 " + vo.getDonorStudentNo() + "）";
    }

    private void addRow(Document document, Font font, String label, String value) throws DocumentException {
        Paragraph row = new Paragraph(label + "：" + (value == null || value.trim().isEmpty() ? "—" : value), font);
        row.setIndentationLeft(24f);
        row.setSpacingAfter(10f);
        document.add(row);
    }

    /**
     * 获取共享 BaseFont（双重检查懒加载）。
     */
    private BaseFont chineseFont() {
        BaseFont font = cachedFont;
        if (font == null) {
            synchronized (this) {
                font = cachedFont;
                if (font == null) {
                    font = loadChineseFont();
                    cachedFont = font;
                }
            }
        }
        return font;
    }

    private BaseFont loadChineseFont() {
        byte[] bundled = readClasspathFont();
        if (bundled != null) {
            try {
                return BaseFont.createFont("simhei.ttf", BaseFont.IDENTITY_H, BaseFont.EMBEDDED,
                        true, bundled, null);
            } catch (Exception ignored) {
                // 内置字体损坏时继续走系统字体回退。
            }
        }
        for (String candidate : SYSTEM_FONT_CANDIDATES) {
            try {
                return BaseFont.createFont(candidate, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
            } catch (Exception ignored) {
                // 尝试下一个候选字体。
            }
        }
        throw new IllegalStateException("未找到可用中文字体，无法渲染捐赠凭证");
    }

    private byte[] readClasspathFont() {
        try (InputStream in = DonationPdfServiceImpl.class.getResourceAsStream(CLASSPATH_FONT)) {
            if (in == null) {
                return null;
            }
            return in.readAllBytes();
        } catch (IOException e) {
            return null;
        }
    }
}
