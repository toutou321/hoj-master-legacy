package top.hcode.hoj.controller.oj;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.springframework.web.bind.annotation.*;
import top.hcode.hoj.annotation.AnonApi;
import top.hcode.hoj.common.result.CommonResult;
import top.hcode.hoj.pojo.vo.IntegrationSubmissionVO;
import top.hcode.hoj.pojo.vo.IntegrationUserVO;
import top.hcode.hoj.service.oj.IntegrationService;

import javax.annotation.Resource;
import java.util.List;
import java.util.Map;

/**
 * @Author: Himit_ZH
 * @Date: 2026/2/12
 * @Description: 对外集成接口
 */
@RestController
@RequestMapping("/api/integration")
@AnonApi
public class IntegrationController {

    @Resource
    private IntegrationService integrationService;

    @GetMapping("/users/{username}")
    public CommonResult<IntegrationUserVO> getUserByUsername(
            @RequestHeader(value = "X-Integration-Key", required = false) String apiKey,
            @PathVariable("username") String username) {
        return integrationService.getUserByUsername(apiKey, username);
    }

    @GetMapping("/submissions")
    public CommonResult<List<IntegrationSubmissionVO>> getSubmissions(
            @RequestHeader(value = "X-Integration-Key", required = false) String apiKey,
            @RequestParam(value = "username", required = false) String username,
            @RequestParam(value = "status", required = false) Integer status,
            @RequestParam(value = "cid", required = false) Long cid,
            @RequestParam(value = "fromSubmitId", required = false) Long fromSubmitId,
            @RequestParam(value = "limit", required = false) Integer limit) {
        return integrationService.getSubmissions(apiKey, username, status, cid, fromSubmitId, limit);
    }

    @GetMapping("/contests/{cid}/rank")
    public CommonResult<IPage> getContestRank(
            @RequestHeader(value = "X-Integration-Key", required = false) String apiKey,
            @PathVariable("cid") Long cid,
            @RequestParam(value = "currentPage", required = false) Integer currentPage,
            @RequestParam(value = "limit", required = false) Integer limit,
            @RequestParam(value = "removeStar", required = false) Boolean removeStar,
            @RequestParam(value = "forceRefresh", required = false) Boolean forceRefresh,
            @RequestParam(value = "containsEnd", required = false) Boolean containsEnd,
            @RequestParam(value = "keyword", required = false) String keyword) {
        return integrationService.getContestRank(apiKey, cid, currentPage, limit, removeStar, forceRefresh,
                containsEnd, keyword);
    }

    @PostMapping("/sync/user-decoration")
    public CommonResult<Map<String, Object>> syncUserDecoration(
            @RequestHeader(value = "X-Integration-Key", required = false) String apiKey,
            @RequestBody List<Map<String, Object>> updates) {
        return integrationService.syncUserDecoration(apiKey, updates);
    }
}
