package top.hcode.hoj.controller.oj;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import top.hcode.hoj.annotation.AnonApi;
import top.hcode.hoj.service.oj.SsoService;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * @Author: Himit_ZH
 * @Date: 2026/2/12
 * @Description: 统一登录相关接口
 */
@RestController
@RequestMapping("/api/sso")
@AnonApi
public class SsoController {

    @Resource
    private SsoService ssoService;

    @GetMapping("/login")
    public void login(@RequestParam(value = "redirect", required = false) String redirect,
                      HttpServletRequest request,
                      HttpServletResponse response) throws IOException {
        ssoService.login(redirect, request, response);
    }

    @GetMapping("/callback")
    public void callback(@RequestParam(value = "ticket", required = false) String ticket,
                         @RequestParam(value = "state", required = false) String state,
                         @RequestParam(value = "redirect", required = false) String redirect,
                         HttpServletRequest request,
                         HttpServletResponse response) throws IOException {
        ssoService.callback(ticket, state, redirect, request, response);
    }

    @GetMapping("/logout")
    public void logout(@RequestParam(value = "redirect", required = false) String redirect,
                       HttpServletRequest request,
                       HttpServletResponse response) throws IOException {
        ssoService.logout(redirect, request, response);
    }
}
