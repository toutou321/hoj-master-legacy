package top.hcode.hoj.service.oj;

import com.baomidou.mybatisplus.core.metadata.IPage;
import top.hcode.hoj.common.result.CommonResult;
import top.hcode.hoj.pojo.vo.IntegrationSubmissionVO;
import top.hcode.hoj.pojo.vo.IntegrationUserVO;

import java.util.List;
import java.util.Map;

/**
 * @Author: Himit_ZH
 * @Date: 2026/2/12
 * @Description: HOJ集成API服务
 */
public interface IntegrationService {

    CommonResult<IntegrationUserVO> getUserByUsername(String apiKey, String username);

    CommonResult<List<IntegrationSubmissionVO>> getSubmissions(String apiKey,
                                                               String username,
                                                               Integer status,
                                                               Long cid,
                                                               Long fromSubmitId,
                                                               Integer limit);

    CommonResult<IPage> getContestRank(String apiKey,
                                       Long cid,
                                       Integer currentPage,
                                       Integer limit,
                                       Boolean removeStar,
                                       Boolean forceRefresh,
                                       Boolean containsEnd,
                                       String keyword);

    CommonResult<Map<String, Object>> syncUserDecoration(String apiKey, List<Map<String, Object>> updates);
}
