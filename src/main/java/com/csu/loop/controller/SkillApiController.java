package com.csu.loop.controller;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.PageResult;
import com.csu.loop.common.Result;
import com.csu.loop.common.ResultCode;
import com.csu.loop.dto.SkillInviteRequest;
import com.csu.loop.dto.SkillPublishRequest;
import com.csu.loop.service.SkillService;
import com.csu.loop.vo.SkillCardVO;
import com.csu.loop.vo.SkillDetailVO;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 技能交换接口（API-15/16/17/18）。
 * 只做参数接收与校验、调用 Service、封装 Result，不做业务判断。
 */
@RestController
@RequestMapping("/api/skills")
public class SkillApiController {

    private static final int DEFAULT_PAGE_SIZE = 10;

    private final SkillService skillService;

    public SkillApiController(SkillService skillService) {
        this.skillService = skillService;
    }

    /**
     * API-15 发布技能，返回新技能主键。
     */
    @PostMapping
    public Result<Integer> publish(@Valid @RequestBody(required = false) SkillPublishRequest body,
                                   HttpSession session) {
        if (body == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请求体不能为空");
        }
        return Result.ok(skillService.publish(session, body));
    }

    /**
     * API-16 技能大厅列表：匹配度降序，同分按发布时间倒序。
     */
    @GetMapping
    public Result<PageResult<SkillCardVO>> hall(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize,
            HttpSession session) {
        return Result.ok(skillService.hall(session, pageNum,
                pageSize < 1 ? DEFAULT_PAGE_SIZE : pageSize));
    }

    /**
     * API-17 技能详情。
     */
    @GetMapping("/{id}")
    public Result<SkillDetailVO> detail(@PathVariable("id") Integer id, HttpSession session) {
        return Result.ok(skillService.detail(session, id));
    }

    /**
     * API-18 发起互换邀约：校验可提供技能后留痕并发送站内消息。
     */
    @PostMapping("/{id}/invite")
    public Result<Void> invite(@PathVariable("id") Integer id,
                               @Valid @RequestBody(required = false) SkillInviteRequest body,
                               HttpSession session) {
        skillService.invite(session, id, body);
        return Result.ok();
    }
}
