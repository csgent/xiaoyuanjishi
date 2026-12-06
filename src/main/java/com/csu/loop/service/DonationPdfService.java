package com.csu.loop.service;

import com.csu.loop.vo.DonationCredentialVO;

/**
 * 捐赠凭证 PDF 渲染服务。
 *
 * <p>实现基于 iText 5.5.13，嵌入中文字体子集，输出到内存字节流，不写磁盘文件。
 * 渲染失败由调用方转换为「稍后重新下载」提示，不影响已生效的审核结果。</p>
 */
public interface DonationPdfService {

    /**
     * 渲染一张捐赠凭证 PDF。
     *
     * @param vo 凭证只读信息（学号已脱敏）
     * @return PDF 文件字节
     */
    byte[] renderCredential(DonationCredentialVO vo);
}
