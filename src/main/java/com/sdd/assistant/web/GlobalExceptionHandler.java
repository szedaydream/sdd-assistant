package com.sdd.assistant.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@ControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(IllegalArgumentException.class)
    public ModelAndView handleIllegalArgument(IllegalArgumentException e, HttpServletRequest request) {
        ModelAndView mav = new ModelAndView("error");
        mav.addObject("status", 400);
        mav.addObject("error", "请求无法处理");
        mav.addObject("message", e.getMessage());
        mav.setStatus(org.springframework.http.HttpStatus.BAD_REQUEST);
        return mav;
    }

    @ExceptionHandler(Exception.class)
    public ModelAndView handleUnexpected(Exception e, HttpServletRequest request) {
        log.error("Unhandled request error at {}", request.getRequestURI(), e);
        ModelAndView mav = new ModelAndView("error");
        mav.addObject("status", 500);
        mav.addObject("error", "系统暂时不可用");
        mav.addObject("message", "请求处理失败，请稍后重试");
        mav.setStatus(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR);
        return mav;
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ModelAndView handleNotFound(NoResourceFoundException e, HttpServletRequest request) {
        ModelAndView mav = new ModelAndView("error");
        mav.addObject("status", 404);
        mav.addObject("error", "页面不存在");
        mav.addObject("message", "访问的页面或资源不存在");
        mav.setStatus(org.springframework.http.HttpStatus.NOT_FOUND);
        return mav;
    }

}
