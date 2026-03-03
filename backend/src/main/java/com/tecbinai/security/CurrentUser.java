package com.tecbinai.security;

import java.lang.annotation.*;

/**
 * 注入当前登录用户 ID
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface CurrentUser {
}
