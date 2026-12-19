package com.csu.loop.service;

import com.csu.loop.common.PageQuery;
import com.csu.loop.common.PageResult;
import com.csu.loop.dto.UpdateProfileRequest;
import com.csu.loop.vo.ProfileVO;
import com.csu.loop.vo.UserRecordVO;
import jakarta.servlet.http.HttpSession;

/**
 * 个人中心与个人业务记录服务（API-44、API-45）。
 *
 * <p>所有读取与写入都以会话中的当前用户为目标，不接受调用方传入用户 id。</p>
 */
public interface ProfileService {

    /**
     * 聚合当前用户的昵称、头像、校区、认证状态、信用分与等级等资料。
     */
    ProfileVO profile(HttpSession session);

    /**
     * 修改当前用户的昵称、头像、校区、联系方式；学号与认证状态不允许修改。
     */
    ProfileVO updateProfile(HttpSession session, UpdateProfileRequest request);

    /**
     * 分页查询当前用户的业务记录。
     *
     * @param type 记录类型：item、order、donation、skill
     */
    PageResult<UserRecordVO> records(HttpSession session, String type, PageQuery query);
}
