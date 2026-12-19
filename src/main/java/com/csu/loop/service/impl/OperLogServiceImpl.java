package com.csu.loop.service.impl;

import com.csu.loop.aspect.OperLogSanitizer;
import com.csu.loop.common.BusinessException;
import com.csu.loop.common.PageResult;
import com.csu.loop.common.ResultCode;
import com.csu.loop.dto.OperLogQuery;
import com.csu.loop.mapper.OperLogMapper;
import com.csu.loop.po.OperLog;
import com.csu.loop.service.OperLogService;
import com.csu.loop.vo.OperLogVO;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

/**
 * 操作日志查询与 POI 导出实现。
 */
@Service
public class OperLogServiceImpl implements OperLogService {

    private static final DateTimeFormatter DISPLAY_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter SPACE_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter SPACE_MINUTE_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String[] EXCEL_HEADERS = {
        "日志ID", "操作人ID", "操作人", "角色", "操作类型", "操作描述", "客户端IP", "操作时间"
    };
    private static final int[] EXCEL_WIDTHS = {
        12, 12, 18, 14, 24, 60, 20, 22
    };

    private final OperLogMapper operLogMapper;

    public OperLogServiceImpl(OperLogMapper operLogMapper) {
        this.operLogMapper = operLogMapper;
    }

    @Override
    public PageResult<OperLogVO> query(OperLogQuery query) {
        OperLogQuery criteria = normalizeQuery(query);
        long total = operLogMapper.countByQuery(criteria);
        if (total <= 0) {
            return new PageResult<>(0, criteria.getPageNum(), criteria.getPageSize(),
                    Collections.emptyList());
        }
        List<OperLog> rows = operLogMapper.selectPageByQuery(criteria);
        List<OperLogVO> list = toVOList(rows);
        return new PageResult<>(total, criteria.getPageNum(), criteria.getPageSize(), list);
    }

    @Override
    public byte[] exportExcel(OperLogQuery query) {
        OperLogQuery criteria = normalizeQuery(query);
        List<OperLogVO> list = toVOList(operLogMapper.selectAllByQuery(criteria));
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("操作日志");
            CellStyle headerStyle = headerStyle(workbook);
            Row header = sheet.createRow(0);
            for (int i = 0; i < EXCEL_HEADERS.length; i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(EXCEL_HEADERS[i]);
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(i, EXCEL_WIDTHS[i] * 256);
            }
            int rowIndex = 1;
            for (OperLogVO vo : list) {
                Row row = sheet.createRow(rowIndex++);
                setLongCell(row, 0, vo.getId());
                setLongCell(row, 1, vo.getUserId() == null ? null : vo.getUserId().longValue());
                row.createCell(2).setCellValue(nullToEmpty(vo.getUserName()));
                row.createCell(3).setCellValue(nullToEmpty(vo.getRole()));
                row.createCell(4).setCellValue(nullToEmpty(vo.getOperType()));
                row.createCell(5).setCellValue(nullToEmpty(vo.getOperDesc()));
                row.createCell(6).setCellValue(nullToEmpty(vo.getClientIp()));
                row.createCell(7).setCellValue(nullToEmpty(vo.getCreatedAt()));
            }
            sheet.createFreezePane(0, 1);
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "操作日志导出失败");
        }
    }

    private CellStyle headerStyle(XSSFWorkbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return style;
    }

    private void setLongCell(Row row, int column, Number value) {
        Cell cell = row.createCell(column);
        if (value == null) {
            cell.setBlank();
        } else {
            cell.setCellValue(value.doubleValue());
        }
    }

    private List<OperLogVO> toVOList(List<OperLog> rows) {
        if (rows == null || rows.isEmpty()) {
            return Collections.emptyList();
        }
        List<OperLogVO> result = new ArrayList<>(rows.size());
        for (OperLog row : rows) {
            if (row == null) {
                continue;
            }
            OperLogVO vo = new OperLogVO();
            vo.setId(row.getId());
            vo.setUserId(row.getUserId());
            vo.setUserName(OperLogSanitizer.maskStudentNumbers(row.getUserName()));
            vo.setRole(row.getRole());
            vo.setOperType(row.getOperType());
            vo.setOperDesc(OperLogSanitizer.maskStudentNumbers(row.getOperDesc()));
            vo.setClientIp(row.getClientIp());
            vo.setCreatedAt(row.getCreatedAt() == null
                    ? null : row.getCreatedAt().format(DISPLAY_TIME));
            result.add(vo);
        }
        return result;
    }

    private OperLogQuery normalizeQuery(OperLogQuery source) {
        OperLogQuery query = new OperLogQuery();
        if (source != null) {
            query.setPageNum(source.getPageNum());
            query.setPageSize(source.getPageSize());
            query.setUserId(source.getUserId());
            query.setUserName(trimToNull(source.getUserName()));
            query.setOperType(trimToNull(source.getOperType()));
            query.setRole(trimToNull(source.getRole()));
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime requestedStart = parseTime(source == null ? null : source.getStartTime(), false);
        LocalDateTime requestedEnd = parseTime(source == null ? null : source.getEndTime(), true);
        LocalDateTime start;
        LocalDateTime end;
        if (requestedStart == null && requestedEnd == null) {
            end = now;
            start = now.minusDays(7);
        } else if (requestedStart == null) {
            end = requestedEnd;
            start = end.minusDays(7);
        } else if (requestedEnd == null) {
            start = requestedStart;
            end = now;
        } else {
            start = requestedStart;
            end = requestedEnd;
        }
        if (end.isBefore(start)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "开始时间不能晚于结束时间");
        }
        if (start.isBefore(end.minusYears(1))) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "操作日志查询时间范围不能超过一年");
        }
        query.setStartAt(start);
        query.setEndAt(end);
        return query;
    }

    private LocalDateTime parseTime(String raw, boolean endOfDayForDateOnly) {
        String text = trimToNull(raw);
        if (text == null) {
            return null;
        }
        try {
            return LocalDateTime.parse(text, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        } catch (DateTimeParseException ignored) {
            // 尝试其他格式。
        }
        try {
            return OffsetDateTime.parse(text, DateTimeFormatter.ISO_OFFSET_DATE_TIME)
                    .toLocalDateTime();
        } catch (DateTimeParseException ignored) {
            // 尝试其他格式。
        }
        for (DateTimeFormatter formatter : new DateTimeFormatter[]{
                DateTimeFormatter.ISO_LOCAL_DATE_TIME, SPACE_TIME, SPACE_MINUTE_TIME}) {
            try {
                return LocalDateTime.parse(text, formatter);
            } catch (DateTimeParseException ignored) {
                // 尝试下一种格式。
            }
        }
        try {
            LocalDate date = LocalDate.parse(text, DateTimeFormatter.ISO_LOCAL_DATE);
            return endOfDayForDateOnly
                    ? date.atTime(23, 59, 59) : date.atStartOfDay();
        } catch (DateTimeParseException ignored) {
            throw new BusinessException(ResultCode.PARAM_ERROR,
                    "时间格式不正确，请使用 yyyy-MM-dd HH:mm:ss 或 yyyy-MM-dd");
        }
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
