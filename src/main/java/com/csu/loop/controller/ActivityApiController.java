package com.csu.loop.controller;

import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.common.Result;
import com.csu.loop.common.SessionKeys;
import com.csu.loop.service.ActivityService;
import com.csu.loop.vo.ActivityDetailVO;
import com.csu.loop.vo.ActivityJoinVO;
import com.csu.loop.vo.ActivityVO;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 校园活动 API-48 列表、API-49 详情、API-50 报名。
 */
@RestController
@RequestMapping("/api/activities")
public class ActivityApiController {

    private final ActivityService activityService;

    public ActivityApiController(ActivityService activityService) {
        this.activityService = activityService;
    }

    @GetMapping
    public Result<PageResult<ActivityVO>> list(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "12") int pageSize,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) Integer clubId,
            @RequestParam(required = false) String keyword) {
        return Result.ok(activityService.list(
                new PageQuery(pageNum, pageSize), status, clubId, keyword));
    }

    @GetMapping("/{id}")
    public Result<ActivityDetailVO> detail(@PathVariable Integer id, HttpSession session) {
        Integer userId = (Integer) session.getAttribute(SessionKeys.USER_ID);
        return Result.ok(activityService.detail(id, userId));
    }

    @PostMapping("/{id}/join")
    public Result<ActivityJoinVO> join(@PathVariable Integer id, HttpSession session) {
        Integer userId = (Integer) session.getAttribute(SessionKeys.USER_ID);
        return Result.ok(activityService.join(id, userId));
    }
}
