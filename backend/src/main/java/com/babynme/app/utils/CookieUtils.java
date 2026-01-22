package com.babynme.app.common.web;

import jakarta.servlet.http.Cookie;

public class CookieUtils {

    public static Cookie httpOnlyRefreshCookie(String name, String value, int maxAgeSec, boolean secure, String sameSite, String path) {
        Cookie cookie = new Cookie(name, value);
        cookie.setHttpOnly(true);
        cookie.setSecure(secure);     // HTTPS면 true 권장
        cookie.setPath(path);         // 보통 "/api/auth"
        cookie.setMaxAge(maxAgeSec);

        // javax/servlet Cookie는 SameSite 직접 세팅이 불편해서,
        // ResponseHeader에 Set-Cookie로 직접 넣는 방식도 많음.
        // 여기서는 Controller에서 ResponseCookie(스프링)로 세팅하는 걸 추천(아래에서 사용).
        return cookie;
    }
}
