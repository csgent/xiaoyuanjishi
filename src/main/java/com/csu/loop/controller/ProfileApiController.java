package com.csu.loop.controller;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.common.Result;
import com.csu.loop.common.ResultCode;
import com.csu.loop.dto.UpdateProfileRequest;
import com.csu.loop.service.ProfileService;
import com.csu.loop.vo.ProfileVO;
import com.csu.loop.vo.UserRecordVO;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 个人资料与个人业务记录接口（API-44、API-45）。
 *
 * <p>记录查询只暴露一个入口，type 取 item、order、donation、skill；当前用户
 * 一律取自会话，不接受调用方指定用户 id。</p>
 */
@RestController
@RequestMapping("/api/profile")
public class ProfileApiController {

    private final ProfileService profileService;

    public ProfileApiController(ProfileService profileService) {
        this.profileService = profileService;
    }

    /**
     * API-44：聚合当前用户的资料、认证状态与信用信息。
     */
    @GetMapping
    public Result<ProfileVO> profile(HttpSession session) {
        return Result.ok(profileService.profile(session));
    }

    /**
     * API-44：修改当前用户的昵称、头像、校区、联系方式。
     */
    @PutMapping
    public Result<ProfileVO> updateProfile(@Valid @RequestBody(required = false) UpdateProfileRequest request,
                                           HttpSession session) {
        if (request == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "请求体不能为空");
        }
        return Result.ok(profileService.updateProfile(session, request));
    }

    /**
     * API-45：分页查询当前用户的 item、order、donation、skill 四类业务记录。
     */
    @GetMapping("/records")
    public Result<PageResult<UserRecordVO>> records(
            @RequestParam(value = "type", required = false) String type,
            PageQuery query, HttpSession session) {
        return Result.ok(profileService.records(session, type, query));
    }
}
