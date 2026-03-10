package top.hcode.hoj.pojo.vo;

import lombok.Data;

import java.util.Date;
import java.util.List;

/**
 * @Author: Himit_ZH
 * @Date: 2026/2/12
 * @Description: 对外集成用户信息
 */
@Data
public class IntegrationUserVO {

    private String uid;

    private String username;

    private String nickname;

    private String avatar;

    private String titleName;

    private String titleColor;

    private String school;

    private String course;

    private String number;

    private String realname;

    private String email;

    private Integer status;

    private Date gmtCreate;

    private Date gmtModified;

    private List<String> roles;
}
