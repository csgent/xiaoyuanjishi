package com.csu.loop.service.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.PageResult;
import com.csu.loop.dto.OperLogQuery;
import com.csu.loop.mapper.OperLogMapper;
import com.csu.loop.po.OperLog;
import com.csu.loop.service.OperLogService;
import com.csu.loop.vo.OperLogVO;
import java.io.ByteArrayInputStream;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.Test;

public class OperLogServiceImplTest {

    private static final DateTimeFormatter FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Test
    public void queryUsesSevenDaysByDefaultAndAppliesFilters() {
        StubMapper mapper = new StubMapper(25);
        OperLogService service = new OperLogServiceImpl(mapper);

        PageResult<OperLogVO> result = service.query(null);

        assertEquals(25L, result.getTotal());
        assertEquals(12, result.getList().size());
        LocalDateTime now = LocalDateTime.now();
        assertFalse(mapper.countQuery.getStartAt().isAfter(now.minusDays(7).plusSeconds(2)));
        assertFalse(mapper.countQuery.getStartAt().isBefore(now.minusDays(7).minusSeconds(2)));
        assertTrue(Math.abs(Duration.between(mapper.countQuery.getStartAt(),
                mapper.countQuery.getEndAt()).toMillis() - Duration.ofDays(7).toMillis()) < 2000L);
        assertTrue(mapper.countQuery.getEndAt().isBefore(now.plusSeconds(1)));

        OperLogQuery query = new OperLogQuery();
        query.setPageNum(2);
        query.setPageSize(10);
        query.setOperator("  admin  ");
        query.setType("  ITEM_AUDIT  ");
        query.setStartTime("2026-12-01 00:00:00");
        query.setEndTime("2026-12-19 23:59:59");
        result = service.query(query);

        assertEquals(10, result.getList().size());
        assertEquals(Long.valueOf(11L), result.getList().get(0).getId());
        assertEquals("admin", mapper.countQuery.getUserName());
        assertEquals("ITEM_AUDIT", mapper.countQuery.getOperType());
        assertEquals(LocalDateTime.of(2026, 12, 1, 0, 0), mapper.countQuery.getStartAt());
        assertEquals(LocalDateTime.of(2026, 12, 19, 23, 59, 59),
                mapper.countQuery.getEndAt());
        assertEquals(10, mapper.pageQuery.getPageSize());
        assertEquals(10L, mapper.pageQuery.getOffset());
    }

    @Test
    public void dateOnlyBoundsIncludeTheWholeEndDay() {
        StubMapper mapper = new StubMapper(0);
        OperLogService service = new OperLogServiceImpl(mapper);
        OperLogQuery query = new OperLogQuery();
        query.setStartTime("2026-12-01");
        query.setEndTime("2026-12-19");

        service.query(query);

        assertEquals(LocalDateTime.of(2026, 12, 1, 0, 0, 0), mapper.countQuery.getStartAt());
        assertEquals(LocalDateTime.of(2026, 12, 19, 23, 59, 59), mapper.countQuery.getEndAt());
    }

    @Test
    public void rejectsRangeLongerThanOneYearAndInvalidRange() {
        StubMapper mapper = new StubMapper(0);
        OperLogService service = new OperLogServiceImpl(mapper);
        LocalDateTime now = LocalDateTime.now();
        OperLogQuery query = new OperLogQuery();
        query.setStartTime(now.minusYears(1).minusDays(1).format(FORMAT));
        query.setEndTime(now.format(FORMAT));

        BusinessException error = assertThrows(BusinessException.class,
                () -> service.query(query));
        assertEquals(20001, error.getCode());

        OperLogQuery reversed = new OperLogQuery();
        reversed.setStartTime("2026-12-19 23:59:59");
        reversed.setEndTime("2026-12-01 00:00:00");
        assertEquals(20001, assertThrows(BusinessException.class,
                () -> service.query(reversed)).getCode());

        OperLogQuery invalid = new OperLogQuery();
        invalid.setStartTime("not-a-date");
        assertEquals(20001, assertThrows(BusinessException.class,
                () -> service.query(invalid)).getCode());
    }

    @Test
    public void exportUsesSameFiltersIgnoresPaginationAndHasOneRowPerTotal() throws Exception {
        StubMapper mapper = new StubMapper(25);
        OperLogService service = new OperLogServiceImpl(mapper);
        OperLogQuery query = new OperLogQuery();
        query.setPageNum(2);
        query.setPageSize(10);
        query.setUserId(7);
        query.setOperator("admin");
        query.setType("ITEM_AUDIT");
        query.setStartTime("2026-12-01 00:00:00");
        query.setEndTime("2026-12-19 23:59:59");

        PageResult<OperLogVO> page = service.query(query);
        byte[] bytes = service.exportExcel(query);
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = workbook.getSheetAt(0);
            assertEquals("操作日志", sheet.getSheetName());
            assertEquals(page.getTotal(), sheet.getLastRowNum());
            Row header = sheet.getRow(0);
            assertEquals("日志ID", header.getCell(0).getStringCellValue());
            assertEquals("操作人", header.getCell(2).getStringCellValue());
            assertEquals("操作时间", header.getCell(7).getStringCellValue());
            Row firstData = sheet.getRow(1);
            assertEquals(1d, firstData.getCell(0).getNumericCellValue(), 0d);
            assertEquals("2021**01", firstData.getCell(2).getStringCellValue());
            assertEquals("admin", firstData.getCell(3).getStringCellValue());
            assertEquals("ITEM_AUDIT", firstData.getCell(4).getStringCellValue());
            assertEquals("审核学号2021**01", firstData.getCell(5).getStringCellValue());
            assertEquals("10.20.30.40", firstData.getCell(6).getStringCellValue());
            assertEquals("2026-12-19 12:00:01", firstData.getCell(7).getStringCellValue());
        }

        assertEquals(Long.valueOf(11L), page.getList().get(0).getId());
        assertEquals("admin", mapper.allQuery.getUserName());
        assertEquals("ITEM_AUDIT", mapper.allQuery.getOperType());
        assertEquals(Integer.valueOf(7), mapper.allQuery.getUserId());
        assertEquals(mapper.countQuery.getStartAt(), mapper.allQuery.getStartAt());
        assertEquals(mapper.countQuery.getEndAt(), mapper.allQuery.getEndAt());
        assertEquals(10L, mapper.pageQuery.getOffset());
    }

    private static class StubMapper implements OperLogMapper {
        private final List<OperLog> all = new ArrayList<>();
        private volatile OperLogQuery countQuery;
        private volatile OperLogQuery pageQuery;
        private volatile OperLogQuery allQuery;

        private StubMapper(int total) {
            for (int i = 1; i <= total; i++) {
                OperLog log = new OperLog();
                log.setId((long) i);
                log.setUserId(7);
                log.setUserName("20210001");
                log.setRole("admin");
                log.setOperType("ITEM_AUDIT");
                log.setOperDesc("审核学号20210001");
                log.setClientIp("10.20.30.40");
                log.setCreatedAt(LocalDateTime.of(2026, 12, 19, 12, 0, 1));
                all.add(log);
            }
        }

        @Override
        public int insert(OperLog log) {
            return 0;
        }

        @Override
        public int batchInsert(List<OperLog> logs) {
            return 0;
        }

        @Override
        public long countByQuery(OperLogQuery query) {
            countQuery = query;
            return all.size();
        }

        @Override
        public List<OperLog> selectPageByQuery(OperLogQuery query) {
            pageQuery = query;
            int from = (int) Math.min(query.getOffset(), all.size());
            int to = Math.min(from + query.getPageSize(), all.size());
            return new ArrayList<>(all.subList(from, to));
        }

        @Override
        public List<OperLog> selectAllByQuery(OperLogQuery query) {
            allQuery = query;
            return new ArrayList<>(all);
        }
    }
}
