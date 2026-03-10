package top.hcode.hoj.pojo.vo;

import lombok.Data;

import java.util.Date;

/**
 * @Author: Himit_ZH
 * @Date: 2026/2/12
 * @Description: 对外集成提交记录
 */
@Data
public class IntegrationSubmissionVO {

    private Long submitId;

    private Long pid;

    private String displayPid;

    private String uid;

    private String username;

    private Date submitTime;

    private Integer status;

    private Integer time;

    private Integer memory;

    private Integer score;

    private Integer oiRankScore;

    private String language;

    private Long cid;

    private Long cpid;

    private Long gid;
}
