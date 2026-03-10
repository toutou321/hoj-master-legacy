package top.hcode.hoj.service.oj.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.springframework.stereotype.Service;
import top.hcode.hoj.common.exception.StatusFailException;
import top.hcode.hoj.common.exception.StatusForbiddenException;
import top.hcode.hoj.common.exception.StatusNotFoundException;
import top.hcode.hoj.common.result.CommonResult;
import top.hcode.hoj.common.result.ResultStatus;
import top.hcode.hoj.manager.oj.IntegrationManager;
import top.hcode.hoj.pojo.vo.IntegrationSubmissionVO;
import top.hcode.hoj.pojo.vo.IntegrationUserVO;
import top.hcode.hoj.service.oj.IntegrationService;

import javax.annotation.Resource;
import java.util.List;
import java.util.Map;

/**
 * @Author: Himit_ZH
 * @Date: 2026/2/12
 * @Description:
 */
@Service
public class IntegrationServiceImpl implements IntegrationService {

    @Resource
    private IntegrationManager integrationManager;

    @Override
    public CommonResult<IntegrationUserVO> getUserByUsername(String apiKey, String username) {
        try {
            return CommonResult.successResponse(integrationManager.getUserByUsername(apiKey, username));
        } catch (StatusNotFoundException e) {
            return CommonResult.errorResponse(e.getMessage(), ResultStatus.NOT_FOUND);
        } catch (StatusForbiddenException e) {
            return CommonResult.errorResponse(e.getMessage(), ResultStatus.FORBIDDEN);
        } catch (StatusFailException e) {
            return CommonResult.errorResponse(e.getMessage());
        }
    }

    @Override
    public CommonResult<List<IntegrationSubmissionVO>> getSubmissions(String apiKey,
                                                                      String username,
                                                                      Integer status,
                                                                      Long cid,
                                                                      Long fromSubmitId,
                                                                      Integer limit) {
        try {
            return CommonResult.successResponse(
                    integrationManager.getSubmissions(apiKey, username, status, cid, fromSubmitId, limit));
        } catch (StatusForbiddenException e) {
            return CommonResult.errorResponse(e.getMessage(), ResultStatus.FORBIDDEN);
        }
    }

    @Override
    public CommonResult<IPage> getContestRank(String apiKey,
                                              Long cid,
                                              Integer currentPage,
                                              Integer limit,
                                              Boolean removeStar,
                                              Boolean forceRefresh,
                                              Boolean containsEnd,
                                              String keyword) {
        try {
            return CommonResult.successResponse(
                    integrationManager.getContestRank(apiKey, cid, currentPage, limit, removeStar, forceRefresh,
                            containsEnd, keyword));
        } catch (StatusNotFoundException e) {
            return CommonResult.errorResponse(e.getMessage(), ResultStatus.NOT_FOUND);
        } catch (StatusForbiddenException e) {
            return CommonResult.errorResponse(e.getMessage(), ResultStatus.FORBIDDEN);
        } catch (StatusFailException e) {
            return CommonResult.errorResponse(e.getMessage());
        }
    }

    @Override
    public CommonResult<Map<String, Object>> syncUserDecoration(String apiKey, List<Map<String, Object>> updates) {
        try {
            return CommonResult.successResponse(integrationManager.syncUserDecoration(apiKey, updates));
        } catch (StatusForbiddenException e) {
            return CommonResult.errorResponse(e.getMessage(), ResultStatus.FORBIDDEN);
        } catch (StatusFailException e) {
            return CommonResult.errorResponse(e.getMessage());
        }
    }
}
