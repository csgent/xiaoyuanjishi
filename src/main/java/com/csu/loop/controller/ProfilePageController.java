package com.csu.loop.controller;

import com.csu.loop.common.BusinessException;
import com.csu.loop.common.ResultCode;
import com.csu.loop.service.ProfileService;
import com.csu.loop.service.ViewUserService;
import com.csu.loop.vo.ProfileVO;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 个人中心与信用档案页面入口。
 *
 * <p>页面首屏直接使用当前登录用户的聚合资料；未登录或账号停用时渲染访客态，
 * 由页面提示登录，不把异常页面直接暴露给用户。</p>
 */
@Controller
public class ProfilePageController {

    private final ProfileService profileService;
    private final ViewUserService viewUserService;

    public ProfilePageController(ProfileService profileService, ViewUserService viewUserService) {
        this.profileService = profileService;
        this.viewUserService = viewUserService;
    }

    @GetMapping("/profile")
    public String profile(HttpSession session, Model model) {
        boolean loggedIn = fillProfile(session, model);
        model.addAttribute("pageTitle", "个人中心");
        model.addAttribute("activeNav", "profile");
        model.addAttribute("bodyClass", "page-profile");
        model.addAttribute("pageStyle", "profile.css");
        model.addAttribute("pageScript", "profile.js");
        model.addAttribute("guest", !loggedIn);
        return "profile";
    }

    @GetMapping("/credit")
    public String credit(HttpSession session, Model model) {
        boolean loggedIn = fillProfile(session, model);
        model.addAttribute("pageTitle", "信用档案");
        model.addAttribute("activeNav", "credit");
        model.addAttribute("bodyClass", "page-credit");
        model.addAttribute("pageStyle", "profile.css");
        model.addAttribute("pageScript", "credit.js");
        model.addAttribute("guest", !loggedIn);
        return "credit";
    }

    /**
     * 读取当前用户资料并填充页头所需摘要；仅把未登录与账号停用视为访客态。
     */
    private boolean fillProfile(HttpSession session, Model model) {
        try {
            ProfileVO profile = profileService.profile(session);
            model.addAttribute("profile", profile);
            model.addAttribute("currentUser", viewUserService.currentUserSummary(session));
            return true;
        } catch (BusinessException exception) {
            ResultCode code = exception.getResultCode();
            if (code == ResultCode.UNAUTHORIZED || code == ResultCode.ACCOUNT_DISABLED) {
                return false;
            }
            throw exception;
        }
    }
}
