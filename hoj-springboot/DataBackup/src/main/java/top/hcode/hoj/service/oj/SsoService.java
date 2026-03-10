package top.hcode.hoj.service.oj;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * @Author: Himit_ZH
 * @Date: 2026/2/12
 * @Description: SSO服务
 */
public interface SsoService {

    void login(String redirect, HttpServletRequest request, HttpServletResponse response) throws IOException;

    void callback(String ticket, String state, String redirect, HttpServletRequest request, HttpServletResponse response)
            throws IOException;

    void logout(String redirect, HttpServletRequest request, HttpServletResponse response) throws IOException;
}
