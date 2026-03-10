package top.hcode.hoj.manager.oj;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.springframework.stereotype.Component;
import top.hcode.hoj.common.exception.StatusFailException;
import top.hcode.hoj.common.exception.StatusForbiddenException;
import top.hcode.hoj.common.exception.StatusNotFoundException;
import top.hcode.hoj.config.IntegrationApiConfig;
import top.hcode.hoj.dao.contest.ContestEntityService;
import top.hcode.hoj.dao.judge.JudgeEntityService;
import top.hcode.hoj.dao.user.UserInfoEntityService;
import top.hcode.hoj.dao.user.UserRoleEntityService;
import top.hcode.hoj.pojo.entity.contest.Contest;
import top.hcode.hoj.pojo.entity.judge.Judge;
import top.hcode.hoj.pojo.entity.user.Role;
import top.hcode.hoj.pojo.entity.user.UserInfo;
import top.hcode.hoj.pojo.vo.ACMContestRankVO;
import top.hcode.hoj.pojo.vo.IntegrationSubmissionVO;
import top.hcode.hoj.pojo.vo.IntegrationUserVO;
import top.hcode.hoj.pojo.vo.OIContestRankVO;
import top.hcode.hoj.utils.Constants;
import top.hcode.hoj.utils.RedisUtils;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * @Author: Himit_ZH
 * @Date: 2026/2/12
 * @Description: HOJ对外集成API管理器
 */
@Component
public class IntegrationManager {

    @Resource
    private IntegrationApiConfig integrationApiConfig;

    @Resource
    private UserInfoEntityService userInfoEntityService;

    @Resource
    private UserRoleEntityService userRoleEntityService;

    @Resource
    private JudgeEntityService judgeEntityService;

    @Resource
    private ContestEntityService contestEntityService;

    @Resource
    private ContestRankManager contestRankManager;

    @Resource
    private RedisUtils redisUtils;

    public IntegrationUserVO getUserByUsername(String apiKey, String username)
            throws StatusForbiddenException, StatusFailException, StatusNotFoundException {
        validateApiKey(apiKey);

        if (StrUtil.isBlank(username)) {
            throw new StatusFailException("用户名不能为空！");
        }

        QueryWrapper<UserInfo> userQueryWrapper = new QueryWrapper<>();
        userQueryWrapper.eq("username", username.trim());
        UserInfo userInfo = userInfoEntityService.getOne(userQueryWrapper, false);
        if (userInfo == null) {
            throw new StatusNotFoundException("用户不存在！");
        }

        List<Role> roles = userRoleEntityService.getRolesByUid(userInfo.getUuid());
        IntegrationUserVO result = new IntegrationUserVO();
        result.setUid(userInfo.getUuid());
        result.setUsername(userInfo.getUsername());
        result.setNickname(userInfo.getNickname());
        result.setAvatar(userInfo.getAvatar());
        result.setTitleName(userInfo.getTitleName());
        result.setTitleColor(userInfo.getTitleColor());
        result.setSchool(userInfo.getSchool());
        result.setCourse(userInfo.getCourse());
        result.setNumber(userInfo.getNumber());
        result.setRealname(userInfo.getRealname());
        result.setEmail(userInfo.getEmail());
        result.setStatus(userInfo.getStatus());
        result.setGmtCreate(userInfo.getGmtCreate());
        result.setGmtModified(userInfo.getGmtModified());
        result.setRoles(roles.stream().map(Role::getRole).collect(Collectors.toList()));
        return result;
    }

    public List<IntegrationSubmissionVO> getSubmissions(String apiKey,
                                                        String username,
                                                        Integer status,
                                                        Long cid,
                                                        Long fromSubmitId,
                                                        Integer limit)
            throws StatusForbiddenException {
        validateApiKey(apiKey);

        int finalLimit = normalizeLimit(limit);
        QueryWrapper<Judge> queryWrapper = new QueryWrapper<>();
        queryWrapper.select(
                "submit_id",
                "pid",
                "display_pid",
                "uid",
                "username",
                "submit_time",
                "status",
                "time",
                "memory",
                "score",
                "oi_rank_score",
                "language",
                "cid",
                "cpid",
                "gid");

        if (StrUtil.isNotBlank(username)) {
            queryWrapper.eq("username", username.trim());
        }
        if (status != null) {
            queryWrapper.eq("status", status);
        }
        if (cid != null) {
            queryWrapper.eq("cid", cid);
        }
        if (fromSubmitId != null) {
            queryWrapper.lt("submit_id", fromSubmitId);
        }

        queryWrapper.orderByDesc("submit_id");
        queryWrapper.last("limit " + finalLimit);

        List<Judge> judgeList = judgeEntityService.list(queryWrapper);
        return judgeList.stream().map(this::toSubmissionVO).collect(Collectors.toList());
    }

    public IPage<?> getContestRank(String apiKey,
                                   Long cid,
                                   Integer currentPage,
                                   Integer limit,
                                   Boolean removeStar,
                                   Boolean forceRefresh,
                                   Boolean containsEnd,
                                   String keyword)
            throws StatusForbiddenException, StatusFailException, StatusNotFoundException {
        validateApiKey(apiKey);

        if (cid == null) {
            throw new StatusFailException("比赛ID不能为空！");
        }

        Contest contest = contestEntityService.getById(cid);
        if (contest == null) {
            throw new StatusNotFoundException("比赛不存在！");
        }

        int finalCurrentPage = (currentPage == null || currentPage < 1) ? 1 : currentPage;
        int finalLimit = normalizeLimit(limit);
        boolean finalRemoveStar = removeStar != null && removeStar;
        boolean finalForceRefresh = forceRefresh != null && forceRefresh;
        boolean isContainsAfterContestJudge = Objects.equals(contest.getAllowEndSubmit(), true)
                && Objects.equals(containsEnd, true);
        boolean isOpenSealRank = calculateSealRank(contest, finalForceRefresh);

        if (Objects.equals(contest.getType(), Constants.Contest.TYPE_ACM.getCode())) {
            IPage<ACMContestRankVO> page = contestRankManager.getContestACMRankPage(
                    isOpenSealRank,
                    finalRemoveStar,
                    null,
                    new ArrayList<>(),
                    null,
                    contest,
                    finalCurrentPage,
                    finalLimit,
                    keyword,
                    isContainsAfterContestJudge);
            return page;
        } else {
            IPage<OIContestRankVO> page = contestRankManager.getContestOIRankPage(
                    isOpenSealRank,
                    finalRemoveStar,
                    null,
                    new ArrayList<>(),
                    null,
                    contest,
                    finalCurrentPage,
                    finalLimit,
                    keyword,
                    isContainsAfterContestJudge);
            return page;
        }
    }

    public Map<String, Object> syncUserDecoration(String apiKey, List<Map<String, Object>> updates)
            throws StatusForbiddenException, StatusFailException {
        validateApiKey(apiKey);

        if (updates == null || updates.isEmpty()) {
            throw new StatusFailException("同步数据不能为空！");
        }
        if (updates.size() > 500) {
            throw new StatusFailException("单次最多同步500条用户装饰数据！");
        }

        int updated = 0;
        int skipped = 0;
        List<Map<String, Object>> failed = new ArrayList<>();

        for (Map<String, Object> item : updates) {
            if (item == null) {
                failed.add(buildFailedItem(null, null, "同步项不能为空"));
                continue;
            }

            String uid = normalizeText(item.get("uid"));
            String username = normalizeText(item.get("username"));
            String titleName = normalizeText(item.get("titleName"));
            String titleColor = normalizeText(item.get("titleColor"));

            if (StrUtil.isBlank(uid) && StrUtil.isBlank(username)) {
                failed.add(buildFailedItem(uid, username, "缺少uid或username"));
                continue;
            }
            if (titleName != null && titleName.length() > 20) {
                failed.add(buildFailedItem(uid, username, "titleName长度不能超过20"));
                continue;
            }
            if (titleColor != null && titleColor.length() > 32) {
                failed.add(buildFailedItem(uid, username, "titleColor长度不能超过32"));
                continue;
            }

            QueryWrapper<UserInfo> queryWrapper = new QueryWrapper<>();
            queryWrapper.select("uuid", "username", "title_name", "title_color");
            if (StrUtil.isNotBlank(uid)) {
                queryWrapper.eq("uuid", uid);
            } else {
                queryWrapper.eq("username", username);
            }
            UserInfo userInfo = userInfoEntityService.getOne(queryWrapper, false);
            if (userInfo == null) {
                failed.add(buildFailedItem(uid, username, "用户不存在"));
                continue;
            }

            if (Objects.equals(normalizeText(userInfo.getTitleName()), titleName)
                    && Objects.equals(normalizeText(userInfo.getTitleColor()), titleColor)) {
                skipped++;
                continue;
            }

            UpdateWrapper<UserInfo> updateWrapper = new UpdateWrapper<>();
            updateWrapper.eq("uuid", userInfo.getUuid())
                    .set("title_name", titleName)
                    .set("title_color", titleColor);
            boolean ok = userInfoEntityService.update(updateWrapper);
            if (ok) {
                updated++;
            } else {
                failed.add(buildFailedItem(uid, username, "数据库更新失败"));
            }
        }

        if (updated > 0) {
            clearRankCache();
        }

        Map<String, Object> result = new HashMap<>();
        result.put("total", updates.size());
        result.put("updated", updated);
        result.put("skipped", skipped);
        result.put("failedCount", failed.size());
        result.put("failed", failed);
        return result;
    }

    private boolean calculateSealRank(Contest contest, boolean forceRefresh) {
        if (!Objects.equals(contest.getSealRank(), true)) {
            return false;
        }
        if (forceRefresh) {
            return false;
        }
        if (contest.getSealRankTime() == null || contest.getEndTime() == null) {
            return false;
        }
        Date now = new Date();
        if (now.after(contest.getSealRankTime()) && now.before(contest.getEndTime())) {
            return true;
        }
        return !Objects.equals(contest.getAutoRealRank(), true) && now.after(contest.getEndTime());
    }

    private IntegrationSubmissionVO toSubmissionVO(Judge judge) {
        IntegrationSubmissionVO vo = new IntegrationSubmissionVO();
        vo.setSubmitId(judge.getSubmitId());
        vo.setPid(judge.getPid());
        vo.setDisplayPid(judge.getDisplayPid());
        vo.setUid(judge.getUid());
        vo.setUsername(judge.getUsername());
        vo.setSubmitTime(judge.getSubmitTime());
        vo.setStatus(judge.getStatus());
        vo.setTime(judge.getTime());
        vo.setMemory(judge.getMemory());
        vo.setScore(judge.getScore());
        vo.setOiRankScore(judge.getOiRankScore());
        vo.setLanguage(judge.getLanguage());
        vo.setCid(judge.getCid());
        vo.setCpid(judge.getCpid());
        vo.setGid(judge.getGid());
        return vo;
    }

    private int normalizeLimit(Integer limit) {
        int maxLimit = integrationApiConfig.getMaxLimit() == null ? 200 : integrationApiConfig.getMaxLimit();
        if (maxLimit < 1) {
            maxLimit = 200;
        }
        if (limit == null || limit < 1) {
            return Math.min(50, maxLimit);
        }
        return Math.min(limit, maxLimit);
    }

    private void clearRankCache() {
        Set<String> acmKeys = redisUtils.keys(Constants.Account.ACM_RANK_CACHE.getCode());
        if (acmKeys != null && !acmKeys.isEmpty()) {
            redisUtils.del(acmKeys);
        }
        Set<String> oiKeys = redisUtils.keys(Constants.Account.OI_RANK_CACHE.getCode());
        if (oiKeys != null && !oiKeys.isEmpty()) {
            redisUtils.del(oiKeys);
        }
    }

    private String normalizeText(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    private Map<String, Object> buildFailedItem(String uid, String username, String reason) {
        Map<String, Object> item = new HashMap<>();
        item.put("uid", uid);
        item.put("username", username);
        item.put("reason", reason);
        return item;
    }

    private void validateApiKey(String apiKey) throws StatusForbiddenException {
        if (!Boolean.TRUE.equals(integrationApiConfig.getEnabled())) {
            throw new StatusForbiddenException("集成API未开启！");
        }
        String configuredKey = integrationApiConfig.getApiKey();
        if (StrUtil.isBlank(configuredKey)) {
            throw new StatusForbiddenException("集成API密钥未配置！");
        }
        if (!StrUtil.equals(configuredKey, StrUtil.blankToDefault(apiKey, ""))) {
            throw new StatusForbiddenException("集成API密钥错误！");
        }
    }
}
