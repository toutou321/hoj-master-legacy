package top.hcode.hoj.service.oj.impl;

import org.springframework.stereotype.Service;
import top.hcode.hoj.manager.oj.SsoManager;
import top.hcode.hoj.service.oj.SsoService;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * @Author: Himit_ZH
 * @Date: 2026/2/12
 * @Description:
 */
@Service
public class SsoServiceImpl implements SsoService {

    @Resource
    private SsoManager ssoManager;

    @Override
    public void login(String redirect, HttpServletRequest request, HttpServletResponse response) throws IOException {
        ssoManager.redirectToSsoLogin(redirect, request, response);
    }

    @Override
    public void callback(String ticket, String state, String redirect,
                         HttpServletRequest request, HttpServletResponse response) throws IOException {
        ssoManager.handleSsoCallback(ticket, state, redirect, request, response);
    }

    @Override
    public void logout(String redirect, HttpServletRequest request, HttpServletResponse response) throws IOException {
        ssoManager.ssoLogout(redirect, request, response);
    }
}
