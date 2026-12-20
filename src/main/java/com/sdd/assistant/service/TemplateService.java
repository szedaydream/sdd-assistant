package com.sdd.assistant.service;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class TemplateService {
    private final List<FeatureTemplate> templates = List.of(
            new FeatureTemplate("login", "登录功能",
                    "用户名密码登录，带失败提示和会话管理",
                    "用户登录",
                    "做一个用户名密码登录功能，登录成功后进入系统，失败时给出明确提示",
                    "密码不能明文存储；连续登录失败要限速；登录后更新会话"),
            new FeatureTemplate("list", "列表查询",
                    "按条件分页查询列表",
                    "列表查询",
                    "做一个按关键词查询并分页展示的列表功能，支持翻页",
                    "查询使用参数化；返回字段要做权限校验；限制每页条数"),
            new FeatureTemplate("upload", "文件上传",
                    "上传图片或文档，限制类型和大小",
                    "文件上传",
                    "做一个上传图片文件的功能，上传后显示文件名称",
                    "只允许白名单类型和大小限制；文件名随机生成；禁止路径穿越"),
            new FeatureTemplate("weather", "天气海报生成",
                    "输入城市和日期生成可分享的天气海报",
                    "天气海报生成",
                    "做一个天气海报生成功能，要分享方便",
                    "需要输入城市和日期；输出PNG海报；要说明异常处理和访问频率限制")
    );

    public List<FeatureTemplate> list() {
        return templates;
    }

    public Optional<FeatureTemplate> find(String id) {
        return templates.stream().filter(t -> t.getId().equals(id)).findFirst();
    }
}
